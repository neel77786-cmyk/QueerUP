package com.neel.UpQueer.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object ImageUtils {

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

    fun decodeBase64ToImageBitmap(raw: String?): ImageBitmap? {
        if (raw.isNullOrBlank()) return null
        return try {
            val clean = raw.substringAfter("base64,", raw)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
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
