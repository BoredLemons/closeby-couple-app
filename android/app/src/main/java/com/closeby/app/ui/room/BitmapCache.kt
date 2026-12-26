package com.closeby.app.ui.room

import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Process-wide downsampled LRU cache for Base64 images so Compose screens
 * never decode full-resolution JPEGs synchronously on the Main thread.
 */
object BitmapCache {
    private val cache = object : LruCache<String, ImageBitmap>(48) {}

    fun decodeBase64Downsampled(base64: String, targetSizePx: Int): ImageBitmap? {
        if (base64.isBlank()) return null
        val key = "${base64.hashCode()}_${base64.length}_$targetSizePx"
        cache.get(key)?.let { return it }

        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val maxDim = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxDim / (sample * 2) >= targetSizePx) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@runCatching null
            val imageBmp = decoded.asImageBitmap()
            cache.put(key, imageBmp)
            imageBmp
        }.getOrNull()
    }
}

@Composable
fun rememberDecodedBase64Bitmap(base64: String, targetSizePx: Int): ImageBitmap? {
    val state by produceState<ImageBitmap?>(initialValue = null, base64, targetSizePx) {
        value = if (base64.isBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                BitmapCache.decodeBase64Downsampled(base64, targetSizePx)
            }
        }
    }
    return state
}
