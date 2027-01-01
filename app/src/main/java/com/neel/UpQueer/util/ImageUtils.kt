package com.neel.UpQueer.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object ImageUtils {

    private val bitmapCache: LruCache<String, ImageBitmap> = run {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        // Use ~10% of heap, bounded between 8 MB and 24 MB for low/mid-range safety
        val cacheKb = (maxKb / 10).coerceIn(8 * 1024, 24 * 1024)
        object : LruCache<String, ImageBitmap>(cacheKb) {
            override fun sizeOf(key: String, value: ImageBitmap): Int {
                return (value.width * value.height * 4 / 1024).coerceAtLeast(1)
            }
        }
    }

    fun clearMemoryCache() {
        bitmapCache.evictAll()
    }

    suspend fun encodeUriToBase64Jpeg(
        context: Context,
        uri: Uri,
        maxDimension: Int = 640,
        quality: Int = 72,
        maxBase64Length: Int = 460_000
    ): String? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }

            val width = boundsOptions.outWidth
            val height = boundsOptions.outHeight
            if (width <= 0 || height <= 0) return@withContext null

            var inSampleSize = 1
            while ((width / inSampleSize) > maxDimension * 2 || (height / inSampleSize) > maxDimension * 2) {
                inSampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext null

            val scaled = scaleDown(decoded, maxDimension)
            if (scaled !== decoded) decoded.recycle()

            var currentQuality = quality.coerceIn(40, 95)
            var encoded: String
            while (true) {
                val output = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, currentQuality, output)
                encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                if (encoded.length <= maxBase64Length || currentQuality <= 50) {
                    break
                }
                currentQuality = (currentQuality - 10).coerceAtLeast(50)
            }
            scaled.recycle()
            encoded
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Decodes a Base64 image into an ImageBitmap with LRU caching and optional
     * power-of-2 downsampling via [maxDimension]. Safe to call from a background thread;
     * cache hits return immediately in O(1).
     */
    fun decodeBase64ToImageBitmap(raw: String?, maxDimension: Int = 0): ImageBitmap? {
        if (raw.isNullOrBlank()) return null
        val key = buildCacheKey(raw, maxDimension)
        bitmapCache.get(key)?.let { return it }

        return try {
            val bytes = if (raw.startsWith("http://") || raw.startsWith("https://")) {
                val url = java.net.URL(raw)
                val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    doInput = true
                }
                conn.inputStream.use { it.readBytes() }
            } else {
                val clean = raw.substringAfter("base64,", raw)
                Base64.decode(clean, Base64.DEFAULT)
            }
            val bitmap = if (maxDimension > 0) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sampleSize = 1
                if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                    while ((bounds.outWidth / sampleSize) > maxDimension * 2 ||
                        (bounds.outHeight / sampleSize) > maxDimension * 2
                    ) {
                        sampleSize *= 2
                    }
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            } else {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } ?: return null

            val imageBitmap = bitmap.asImageBitmap()
            bitmapCache.put(key, imageBitmap)
            imageBitmap
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Compose-friendly image loader: supports both Firebase Storage URLs and legacy Base64 strings.
     * Returns cached bitmaps synchronously and decodes/downloads cache misses off the main thread.
     */
    @Composable
    fun rememberDecodedImageBitmap(raw: String?, maxDimension: Int = 0): ImageBitmap? {
        if (raw.isNullOrBlank()) return null
        val key = buildCacheKey(raw, maxDimension)
        val cached = bitmapCache.get(key)
        val result by produceState<ImageBitmap?>(initialValue = cached, key1 = key) {
            value = cached ?: withContext(Dispatchers.IO) {
                decodeBase64ToImageBitmap(raw, maxDimension)
            }
        }
        return cached ?: result
    }

    private fun buildCacheKey(raw: String, maxDimension: Int): String {
        val len = raw.length
        val prefix = raw.substring(0, minOf(24, len))
        val midStart = (len / 2).coerceAtMost((len - 16).coerceAtLeast(0))
        val mid = raw.substring(midStart, minOf(midStart + 16, len))
        val suffix = raw.substring((len - 24).coerceAtLeast(0), len)
        return "$maxDimension|$len|$prefix|$mid|$suffix"
    }

    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDimension && h <= maxDimension) return bitmap
        val ratio = minOf(maxDimension.toFloat() / w, maxDimension.toFloat() / h)
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
