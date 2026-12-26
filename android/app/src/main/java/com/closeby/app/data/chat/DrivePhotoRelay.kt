package com.closeby.app.data.chat

import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import java.util.UUID

sealed class DriveAuthResult {
    data class Authorized(val accessToken: String) : DriveAuthResult()
    data class NeedsConsent(val pendingIntent: PendingIntent) : DriveAuthResult()
    data class Error(val message: String) : DriveAuthResult()
}

data class DriveUploadResult(
    val fileId: String,
    val photoKeyB64: String,
    val photoIvB64: String,
    val byteSize: Long
)

/**
 * Ephemeral uncompressed photo relay via Google Drive (`drive.file` scope).
 * Only AES-256-GCM encrypted `.enc` blobs are ever uploaded; blobs are permanently
 * deleted (bypassing Trash) once the partner acknowledges delivery.
 */
object DrivePhotoRelay {
    private const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"

    suspend fun authorizeDrive(context: Context): DriveAuthResult {
        return runCatching {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
                .build()
            val result = Identity.getAuthorizationClient(context).authorize(request).await()
            if (result.hasResolution()) {
                val intent = result.pendingIntent
                    ?: return DriveAuthResult.Error("Google Drive authorization intent missing.")
                DriveAuthResult.NeedsConsent(intent)
            } else {
                val token = result.accessToken
                    ?: return DriveAuthResult.Error("Google Drive access token unavailable.")
                DriveAuthResult.Authorized(token)
            }
        }.getOrElse { e ->
            DriveAuthResult.Error(e.localizedMessage ?: "Google Drive authorization failed.")
        }
    }

    fun extractTokenFromIntent(context: Context, data: Intent?): String? {
        if (data == null) return null
        return runCatching {
            Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
                .accessToken
        }.getOrNull()
    }

    suspend fun uploadEncryptedPhoto(
        accessToken: String,
        messageId: String,
        rawPhotoBytes: ByteArray,
        onProgress: (Float) -> Unit = {}
    ): DriveUploadResult = withContext(Dispatchers.IO) {
        require(ChatCryptoCore.isWithinPhotoLimit(rawPhotoBytes.size.toLong())) {
            "Photo exceeds 25 MB limit."
        }

        onProgress(0f)
        val photoKey = ChatCryptoCore.generateRandomAesKey()
        val encrypted = ChatCryptoCore.encryptAesGcm(photoKey, rawPhotoBytes)
        onProgress(0.05f)

        val boundary = "closeby_${UUID.randomUUID().toString().replace("-", "")}"
        val metadataJson = JSONObject()
            .put("name", "cb_${messageId}.enc")
            .put("mimeType", "application/octet-stream")
            .toString()

        val part1 = buildString {
            append("--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadataJson)
            append("\r\n--$boundary\r\n")
            append("Content-Type: application/octet-stream\r\n\r\n")
        }.toByteArray(Charsets.UTF_8)
        val partEnd = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)
        val totalBytes = part1.size.toLong() + encrypted.ciphertext.size.toLong() + partEnd.size.toLong()

        val uploadUrl = URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id")
        val conn = (uploadUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20_000
            readTimeout = 60_000
            setFixedLengthStreamingMode(totalBytes)
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
        }

        val fileId = try {
            conn.outputStream.use { out ->
                out.write(part1)
                val cipherBytes = encrypted.ciphertext
                val cipherTotal = cipherBytes.size.coerceAtLeast(1)
                var offset = 0
                val chunkSize = 32 * 1024
                while (offset < cipherBytes.size) {
                    val len = minOf(chunkSize, cipherBytes.size - offset)
                    out.write(cipherBytes, offset, len)
                    offset += len
                    val fraction = offset.toFloat() / cipherTotal.toFloat()
                    onProgress(0.05f + 0.90f * fraction)
                }
                out.write(partEnd)
                out.flush()
            }

            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Drive upload failed ($code): ${body.take(180)}")
            }
            JSONObject(body).getString("id")
        } finally {
            conn.disconnect()
        }

        // Mark ONLY the encrypted ciphertext blob as link-readable so partner can fetch with API key
        makeBlobAnyoneReadable(accessToken, fileId)
        onProgress(1f)

        DriveUploadResult(
            fileId = fileId,
            photoKeyB64 = Base64.getEncoder().encodeToString(photoKey.encoded),
            photoIvB64 = Base64.getEncoder().encodeToString(encrypted.iv),
            byteSize = rawPhotoBytes.size.toLong()
        )
    }

    private fun makeBlobAnyoneReadable(accessToken: String, fileId: String) {
        val permUrl = URL("https://www.googleapis.com/drive/v3/files/$fileId/permissions")
        val conn = (permUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        try {
            val payload = JSONObject()
                .put("role", "reader")
                .put("type", "anyone")
                .toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IllegalStateException("Drive share failed ($code): ${err.take(180)}")
            }
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadAndDecryptPhoto(
        context: Context,
        fileId: String,
        photoKeyB64: String,
        photoIvB64: String,
        messageId: String,
        mimeType: String
    ): File = withContext(Dispatchers.IO) {
        val apiKey = getGoogleApiKey(context)
            ?: throw IllegalStateException("google_api_key missing in google-services.json.")

        val downloadUrl = URL("https://www.googleapis.com/drive/v3/files/$fileId?alt=media&key=$apiKey")
        val conn = (downloadUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 60_000
        }
        val ciphertext = try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IllegalStateException("Drive download failed ($code): ${err.take(160)}")
            }
            conn.inputStream.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(chunk)
                    if (read == -1) break
                    total += read
                    if (total > ChatUiState.MAX_PHOTO_BYTES + 1024L) {
                        throw IllegalStateException("Downloaded photo exceeds 25 MB limit.")
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            }
        } finally {
            conn.disconnect()
        }

        val keyBytes = Base64.getDecoder().decode(photoKeyB64)
        val ivBytes = Base64.getDecoder().decode(photoIvB64)
        val photoKey = javax.crypto.spec.SecretKeySpec(keyBytes, "AES")
        val plaintext = ChatCryptoCore.decryptAesGcm(photoKey, ciphertext, ivBytes)

        val mediaDir = File(context.filesDir, "chat_media")
        if (!mediaDir.exists()) mediaDir.mkdirs()
        val ext = mimeToExtension(mimeType)
        val destFile = File(mediaDir, "${messageId}.$ext")
        destFile.writeBytes(plaintext)
        destFile
    }

    suspend fun deleteDriveFile(accessToken: String, fileId: String): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val deleteUrl = URL("https://www.googleapis.com/drive/v3/files/$fileId")
                val conn = (deleteUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "DELETE"
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    setRequestProperty("Authorization", "Bearer $accessToken")
                }
                try {
                    val code = conn.responseCode
                    code in 200..299 || code == 404
                } finally {
                    conn.disconnect()
                }
            }.getOrDefault(false)
        }

    suspend fun savePhotoToGallery(context: Context, localFile: File, mimeType: String): Boolean =
        withContext(Dispatchers.IO) {
            if (!localFile.exists()) return@withContext false
            runCatching {
                val resolver = context.contentResolver
                val safeMime = mimeType.ifBlank { "image/jpeg" }
                val ext = mimeToExtension(safeMime)
                val displayName = "CloseBy_${System.currentTimeMillis()}.$ext"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Images.Media.MIME_TYPE, safeMime)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/CloseBy")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching false
                resolver.openOutputStream(uri)?.use { out ->
                    localFile.inputStream().use { input -> input.copyTo(out) }
                } ?: return@runCatching false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    resolver.update(uri, doneValues, null, null)
                }
                true
            }.getOrDefault(false)
        }

    fun copyOriginalToAppMedia(
        context: Context,
        messageId: String,
        rawBytes: ByteArray,
        mimeType: String
    ): File {
        val mediaDir = File(context.filesDir, "chat_media")
        if (!mediaDir.exists()) mediaDir.mkdirs()
        val file = File(mediaDir, "${messageId}.${mimeToExtension(mimeType)}")
        file.writeBytes(rawBytes)
        return file
    }

    private fun getGoogleApiKey(context: Context): String? {
        val resId = context.resources.getIdentifier("google_api_key", "string", context.packageName)
        return if (resId != 0) context.getString(resId).takeIf { it.isNotBlank() } else null
    }

    private fun mimeToExtension(mimeType: String): String {
        return when {
            mimeType.contains("png", ignoreCase = true) -> "png"
            mimeType.contains("webp", ignoreCase = true) -> "webp"
            mimeType.contains("heic", ignoreCase = true) -> "heic"
            mimeType.contains("gif", ignoreCase = true) -> "gif"
            else -> "jpg"
        }
    }
}
