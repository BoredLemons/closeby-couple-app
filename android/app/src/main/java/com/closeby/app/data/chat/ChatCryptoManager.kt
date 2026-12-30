package com.closeby.app.data.chat

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.util.UUID
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedBlob(
    val ciphertext: ByteArray,
    val iv: ByteArray
)

data class PublicKeyInfo(
    val publicKeyB64: String,
    val publicKeyBytes: ByteArray,
    val keyId: String
)

/**
 * Pure JVM-testable cryptographic primitives for CloseBy E2EE chat.
 * Uses ECDH (secp256r1 / P-256) + HKDF-SHA256 + AES-256-GCM (12-byte random IV, 128-bit tag).
 */
object ChatCryptoCore {
    private const val EC_CURVE = "secp256r1"
    private const val AES_GCM = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private const val AES_KEY_BYTES = 32
    private val secureRandom = SecureRandom()

    fun generateEcKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec(EC_CURVE), secureRandom)
        return generator.generateKeyPair()
    }

    fun decodePublicKey(encodedX509: ByteArray): java.security.PublicKey {
        val factory = KeyFactory.getInstance("EC")
        return factory.generatePublic(X509EncodedKeySpec(encodedX509))
    }

    fun decodePrivateKey(encodedPkcs8: ByteArray): PrivateKey {
        val factory = KeyFactory.getInstance("EC")
        return factory.generatePrivate(PKCS8EncodedKeySpec(encodedPkcs8))
    }

    fun computeKeyId(publicKeyBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBytes)
        return digest.take(4).joinToString("") { "%02x".format(it) }
    }

    fun deriveSharedKey(
        myPrivateKey: PrivateKey,
        partnerPublicKeyBytes: ByteArray,
        coupleId: String,
        keyIdA: String,
        keyIdB: String
    ): SecretKey {
        val partnerPublicKey = decodePublicKey(partnerPublicKeyBytes)
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(myPrivateKey)
        agreement.doPhase(partnerPublicKey, true)
        val sharedSecret = agreement.generateSecret()

        val sortedIds = listOf(keyIdA, keyIdB).sorted().joinToString(":")
        val salt = "closeby-e2ee-v1|$coupleId".toByteArray(Charsets.UTF_8)
        val info = "chat-aes-256-gcm|$sortedIds".toByteArray(Charsets.UTF_8)
        val okm = hkdfSha256(sharedSecret, salt, info, AES_KEY_BYTES)
        return SecretKeySpec(okm, "AES")
    }

    /**
     * Order-independent 24-digit safety code so both devices show the exact same digits.
     */
    fun computeSafetyCode(coupleId: String, pubKeyA: ByteArray, pubKeyB: ByteArray): String {
        val aB64 = Base64.getEncoder().encodeToString(pubKeyA)
        val bB64 = Base64.getEncoder().encodeToString(pubKeyB)
        val sorted = listOf(aB64, bB64).sorted()
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("closeby-safety-v1|$coupleId|".toByteArray(Charsets.UTF_8))
        digest.update(Base64.getDecoder().decode(sorted[0]))
        digest.update("|".toByteArray(Charsets.UTF_8))
        digest.update(Base64.getDecoder().decode(sorted[1]))
        val hash = digest.digest()

        // Derive 6 groups of 4 decimal digits (24 digits total)
        val groups = (0 until 6).map { groupIdx ->
            val offset = groupIdx * 4
            val raw = ((hash[offset].toInt() and 0x7F) shl 24) or
                ((hash[offset + 1].toInt() and 0xFF) shl 16) or
                ((hash[offset + 2].toInt() and 0xFF) shl 8) or
                (hash[offset + 3].toInt() and 0xFF)
            "%04d".format(raw % 10000)
        }
        return "${groups[0]} • ${groups[1]} • ${groups[2]}\n${groups[3]} • ${groups[4]} • ${groups[5]}"
    }

    fun generateRandomAesKey(): SecretKey {
        val generator = KeyGenerator.getInstance("AES")
        generator.init(256, secureRandom)
        return generator.generateKey()
    }

    fun encryptAesGcm(
        key: SecretKey,
        plaintext: ByteArray,
        aad: ByteArray? = null
    ): EncryptedBlob {
        val iv = ByteArray(GCM_IV_BYTES)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null) {
            cipher.updateAAD(aad)
        }
        val ciphertext = cipher.doFinal(plaintext)
        return EncryptedBlob(ciphertext = ciphertext, iv = iv)
    }

    fun decryptAesGcm(
        key: SecretKey,
        ciphertext: ByteArray,
        iv: ByteArray,
        aad: ByteArray? = null
    ): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null) {
            cipher.updateAAD(aad)
        }
        return cipher.doFinal(ciphertext)
    }

    fun isWithinPhotoLimit(byteSize: Long): Boolean {
        return byteSize in 1L..ChatUiState.MAX_PHOTO_BYTES
    }

    /**
     * Tries candidate partner public keys in order (for key-rotation overlap).
     * Returns decrypted plaintext bytes on first match, or null if none succeed.
     */
    fun tryDecryptWithKeys(
        myPrivateKey: PrivateKey,
        candidatePartnerPubKeys: List<ByteArray>,
        coupleId: String,
        myKeyId: String,
        ciphertext: ByteArray,
        iv: ByteArray,
        aad: ByteArray? = null
    ): ByteArray? {
        for (partnerPubBytes in candidatePartnerPubKeys) {
            val decrypted = runCatching {
                val partnerKeyId = computeKeyId(partnerPubBytes)
                val sharedKey = deriveSharedKey(
                    myPrivateKey = myPrivateKey,
                    partnerPublicKeyBytes = partnerPubBytes,
                    coupleId = coupleId,
                    keyIdA = myKeyId,
                    keyIdB = partnerKeyId
                )
                decryptAesGcm(sharedKey, ciphertext, iv, aad)
            }.getOrNull()
            if (decrypted != null) return decrypted
        }
        return null
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val prk = hmacSha256(salt, ikm)
        val output = ByteArray(length)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < length) {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(prk, "HmacSHA256"))
            mac.update(t)
            mac.update(info)
            mac.update(counter.toByte())
            t = mac.doFinal()
            val copyLen = minOf(t.size, length - offset)
            System.arraycopy(t, 0, output, offset, copyLen)
            offset += copyLen
            counter++
        }
        return output
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }
}

class ChatKeyStoreUnavailableException(
    message: String,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

/**
 * Android Keystore-backed ECDH key manager safe on API 26–35.
 * Wraps the EC private key (PKCS#8) and public key (X.509) with a hardware-backed/Keystore
 * AES-256-GCM master key (valid on API 23+, avoiding API 31+ PURPOSE_AGREE_KEY restrictions).
 *
 * Never overwrites existing key files on transient Keystore errors (e.g., locked screen).
 */
class ChatCryptoManager(private val context: Context) {
    private val keysDir = File(context.filesDir, "chat_keys")
    private val privFile = File(keysDir, "ecdh_private.enc")
    private val pubFile = File(keysDir, "ecdh_public.der")
    private val deviceIdFile = File(keysDir, "device_id.txt")

    @Volatile
    private var cachedKeyPair: KeyPair? = null

    @Volatile
    private var cachedDeviceId: String? = null

    fun getOrCreateDeviceId(): String {
        cachedDeviceId?.let { return it }
        synchronized(this) {
            cachedDeviceId?.let { return it }
            if (!keysDir.exists()) keysDir.mkdirs()
            val existing = runCatching {
                if (deviceIdFile.exists()) deviceIdFile.readText().trim() else ""
            }.getOrDefault("")
            if (existing.isNotBlank()) {
                cachedDeviceId = existing
                return existing
            }
            val fresh = UUID.randomUUID().toString()
            val tmp = File(keysDir, "device_id.txt.tmp")
            tmp.writeText(fresh)
            if (deviceIdFile.exists()) deviceIdFile.delete()
            if (!tmp.renameTo(deviceIdFile)) {
                deviceIdFile.writeText(fresh)
                tmp.delete()
            }
            cachedDeviceId = fresh
            return fresh
        }
    }

    fun getOrCreateKeyPair(): KeyPair {
        cachedKeyPair?.let { return it }
        synchronized(this) {
            cachedKeyPair?.let { return it }
            val hasExistingFiles = privFile.exists() && pubFile.exists()
            if (hasExistingFiles) {
                val loaded = try {
                    loadKeyPair()
                } catch (e: Exception) {
                    throw ChatKeyStoreUnavailableException(
                        "Keystore temporarily unavailable; preserving existing identity key",
                        e
                    )
                }
                if (loaded == null) {
                    throw ChatKeyStoreUnavailableException(
                        "Existing identity key files could not be parsed; refusing to overwrite"
                    )
                }
                cachedKeyPair = loaded
                return loaded
            }
            val fresh = ChatCryptoCore.generateEcKeyPair()
            saveKeyPair(fresh)
            cachedKeyPair = fresh
            return fresh
        }
    }

    fun getOrCreatePublicKeyInfo(): PublicKeyInfo {
        val pair = getOrCreateKeyPair()
        val pubBytes = pair.public.encoded
        val pubB64 = Base64.getEncoder().encodeToString(pubBytes)
        return PublicKeyInfo(
            publicKeyB64 = pubB64,
            publicKeyBytes = pubBytes,
            keyId = ChatCryptoCore.computeKeyId(pubBytes)
        )
    }

    fun deriveSharedKey(partnerPublicKeyB64: String, coupleId: String): SecretKey {
        val pair = getOrCreateKeyPair()
        val myPubBytes = pair.public.encoded
        val myKeyId = ChatCryptoCore.computeKeyId(myPubBytes)
        val partnerPubBytes = Base64.getDecoder().decode(partnerPublicKeyB64)
        val partnerKeyId = ChatCryptoCore.computeKeyId(partnerPubBytes)
        return ChatCryptoCore.deriveSharedKey(
            myPrivateKey = pair.private,
            partnerPublicKeyBytes = partnerPubBytes,
            coupleId = coupleId,
            keyIdA = myKeyId,
            keyIdB = partnerKeyId
        )
    }

    fun computeSafetyCode(partnerPublicKeyB64: String, coupleId: String): String {
        val myPubBytes = getOrCreateKeyPair().public.encoded
        val partnerPubBytes = Base64.getDecoder().decode(partnerPublicKeyB64)
        return ChatCryptoCore.computeSafetyCode(coupleId, myPubBytes, partnerPubBytes)
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun saveKeyPair(keyPair: KeyPair) {
        if (!keysDir.exists()) keysDir.mkdirs()
        val masterKey = getOrCreateMasterKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val iv = cipher.iv
        val wrapped = cipher.doFinal(keyPair.private.encoded)
        val combined = ByteArray(1 + iv.size + wrapped.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(wrapped, 0, combined, 1 + iv.size, wrapped.size)

        val privTmp = File(keysDir, "ecdh_private.enc.tmp")
        privTmp.writeBytes(combined)
        if (privFile.exists()) privFile.delete()
        if (!privTmp.renameTo(privFile)) {
            privFile.writeBytes(combined)
            privTmp.delete()
        }

        val pubTmp = File(keysDir, "ecdh_public.der.tmp")
        pubTmp.writeBytes(keyPair.public.encoded)
        if (pubFile.exists()) pubFile.delete()
        if (!pubTmp.renameTo(pubFile)) {
            pubFile.writeBytes(keyPair.public.encoded)
            pubTmp.delete()
        }
    }

    private fun loadKeyPair(): KeyPair? {
        if (!privFile.exists() || !pubFile.exists()) return null
        val combined = privFile.readBytes()
        if (combined.size < 2) return null
        val ivLen = combined[0].toInt() and 0xFF
        if (ivLen <= 0 || combined.size <= 1 + ivLen) return null
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val wrapped = combined.copyOfRange(1 + ivLen, combined.size)

        val masterKey = getOrCreateMasterKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(128, iv))
        val privBytes = cipher.doFinal(wrapped)
        val pubBytes = pubFile.readBytes()
        return KeyPair(
            ChatCryptoCore.decodePublicKey(pubBytes),
            ChatCryptoCore.decodePrivateKey(privBytes)
        )
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val MASTER_KEY_ALIAS = "closeby_chat_master_key"
    }
}
