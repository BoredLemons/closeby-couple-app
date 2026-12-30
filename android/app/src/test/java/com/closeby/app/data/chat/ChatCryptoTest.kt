package com.closeby.app.data.chat

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.AEADBadTagException

class ChatCryptoTest {

    @Test
    fun ecdhSharedKey_matchesOnBothDevices() {
        val alice = ChatCryptoCore.generateEcKeyPair()
        val bob = ChatCryptoCore.generateEcKeyPair()
        val aliceKeyId = ChatCryptoCore.computeKeyId(alice.public.encoded)
        val bobKeyId = ChatCryptoCore.computeKeyId(bob.public.encoded)

        val aliceShared = ChatCryptoCore.deriveSharedKey(
            myPrivateKey = alice.private,
            partnerPublicKeyBytes = bob.public.encoded,
            coupleId = "couple_123",
            keyIdA = aliceKeyId,
            keyIdB = bobKeyId
        )
        val bobShared = ChatCryptoCore.deriveSharedKey(
            myPrivateKey = bob.private,
            partnerPublicKeyBytes = alice.public.encoded,
            coupleId = "couple_123",
            keyIdA = bobKeyId,
            keyIdB = aliceKeyId
        )

        assertArrayEquals(aliceShared.encoded, bobShared.encoded)
    }

    @Test
    fun aesGcm_roundTripAndTamperRejection() {
        val key = ChatCryptoCore.generateRandomAesKey()
        val plaintext = "Meet at the café at 5pm!".toByteArray(Charsets.UTF_8)

        val encrypted = ChatCryptoCore.encryptAesGcm(key, plaintext)
        val decrypted = ChatCryptoCore.decryptAesGcm(key, encrypted.ciphertext, encrypted.iv)
        assertArrayEquals(plaintext, decrypted)

        // Flip a byte in ciphertext — must throw AEADBadTagException
        val tampered = encrypted.ciphertext.copyOf()
        tampered[0] = (tampered[0].toInt() xor 0xFF).toByte()
        var threw = false
        try {
            ChatCryptoCore.decryptAesGcm(key, tampered, encrypted.iv)
        } catch (_: AEADBadTagException) {
            threw = true
        }
        assertTrue("Expected AEADBadTagException on tampered ciphertext", threw)
    }

    @Test
    fun safetyCode_isOrderIndependentAndFormatted() {
        val alice = ChatCryptoCore.generateEcKeyPair()
        val bob = ChatCryptoCore.generateEcKeyPair()

        val codeA = ChatCryptoCore.computeSafetyCode("couple_abc", alice.public.encoded, bob.public.encoded)
        val codeB = ChatCryptoCore.computeSafetyCode("couple_abc", bob.public.encoded, alice.public.encoded)

        assertEquals(codeA, codeB)
        assertEquals(24, codeA.count { it.isDigit() })
    }

    @Test
    fun photoSizeLimit_enforces25MbCap() {
        assertFalse(ChatCryptoCore.isWithinPhotoLimit(0L))
        assertTrue(ChatCryptoCore.isWithinPhotoLimit(4L * 1024L * 1024L))
        assertTrue(ChatCryptoCore.isWithinPhotoLimit(ChatUiState.MAX_PHOTO_BYTES))
        assertFalse(ChatCryptoCore.isWithinPhotoLimit(ChatUiState.MAX_PHOTO_BYTES + 1L))
    }

    @Test
    fun tryDecryptWithKeys_findsMatchingPartnerKeyInRing() {
        val aliceOld = ChatCryptoCore.generateEcKeyPair()
        val aliceNew = ChatCryptoCore.generateEcKeyPair()
        val bob = ChatCryptoCore.generateEcKeyPair()
        val coupleId = "couple_ring"

        val aliceOldKeyId = ChatCryptoCore.computeKeyId(aliceOld.public.encoded)
        val bobKeyId = ChatCryptoCore.computeKeyId(bob.public.encoded)
        val plaintext = "Sent just before key rotation".toByteArray(Charsets.UTF_8)

        val sharedOld = ChatCryptoCore.deriveSharedKey(
            myPrivateKey = aliceOld.private,
            partnerPublicKeyBytes = bob.public.encoded,
            coupleId = coupleId,
            keyIdA = aliceOldKeyId,
            keyIdB = bobKeyId
        )
        val blob = ChatCryptoCore.encryptAesGcm(sharedOld, plaintext)

        // New key first (wrong), old key second (right) — ring fallback must succeed
        val decrypted = ChatCryptoCore.tryDecryptWithKeys(
            myPrivateKey = bob.private,
            candidatePartnerPubKeys = listOf(aliceNew.public.encoded, aliceOld.public.encoded),
            coupleId = coupleId,
            myKeyId = bobKeyId,
            ciphertext = blob.ciphertext,
            iv = blob.iv
        )
        assertArrayEquals(plaintext, decrypted)

        // Without old key in ring, must return null instead of throwing
        val failed = ChatCryptoCore.tryDecryptWithKeys(
            myPrivateKey = bob.private,
            candidatePartnerPubKeys = listOf(aliceNew.public.encoded),
            coupleId = coupleId,
            myKeyId = bobKeyId,
            ciphertext = blob.ciphertext,
            iv = blob.iv
        )
        assertEquals(null, failed)
    }

    @Test
    fun resendReencryption_recoversAfterRecipientKeyChange() {
        val alice = ChatCryptoCore.generateEcKeyPair()
        val bobOld = ChatCryptoCore.generateEcKeyPair()
        val bobNew = ChatCryptoCore.generateEcKeyPair()
        val coupleId = "couple_resend"
        val aliceKeyId = ChatCryptoCore.computeKeyId(alice.public.encoded)
        val bobOldKeyId = ChatCryptoCore.computeKeyId(bobOld.public.encoded)
        val bobNewKeyId = ChatCryptoCore.computeKeyId(bobNew.public.encoded)
        val plaintext = "Goodnight! Text me when you wake up".toByteArray(Charsets.UTF_8)

        // Alice originally encrypts to Bob's old key
        val oldShared = ChatCryptoCore.deriveSharedKey(
            myPrivateKey = alice.private,
            partnerPublicKeyBytes = bobOld.public.encoded,
            coupleId = coupleId,
            keyIdA = aliceKeyId,
            keyIdB = bobOldKeyId
        )
        val oldBlob = ChatCryptoCore.encryptAesGcm(oldShared, plaintext)

        // Bob reinstalled with bobNew — cannot decrypt old blob
        val cannotDecrypt = ChatCryptoCore.tryDecryptWithKeys(
            myPrivateKey = bobNew.private,
            candidatePartnerPubKeys = listOf(alice.public.encoded),
            coupleId = coupleId,
            myKeyId = bobNewKeyId,
            ciphertext = oldBlob.ciphertext,
            iv = oldBlob.iv
        )
        assertEquals(null, cannotDecrypt)

        // Alice fulfills RESEND_REQUEST by re-encrypting plaintext to bobNew
        val newShared = ChatCryptoCore.deriveSharedKey(
            myPrivateKey = alice.private,
            partnerPublicKeyBytes = bobNew.public.encoded,
            coupleId = coupleId,
            keyIdA = aliceKeyId,
            keyIdB = bobNewKeyId
        )
        val newBlob = ChatCryptoCore.encryptAesGcm(newShared, plaintext)

        val recovered = ChatCryptoCore.tryDecryptWithKeys(
            myPrivateKey = bobNew.private,
            candidatePartnerPubKeys = listOf(alice.public.encoded),
            coupleId = coupleId,
            myKeyId = bobNewKeyId,
            ciphertext = newBlob.ciphertext,
            iv = newBlob.iv
        )
        assertArrayEquals(plaintext, recovered)
    }
}
