package app.pfm.finance.presentation.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

private const val MAX_IMAGE_DIMENSION = 1280
private const val JPEG_QUALITY = 80
private const val MIN_SCALED_DIMENSION = 1

object InMemoryImageLoader {
    fun bitmapToJpegBytes(bitmap: Bitmap): ByteArray {
        val scaled = scaleDownIfNeeded(bitmap)
        return try {
            ByteArrayOutputStream().use { output ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
                output.toByteArray()
            }
        } finally {
            if (scaled !== bitmap) {
                scaled.recycle()
            }
        }
    }

    fun uriToJpegBytes(context: Context, uri: Uri): ByteArray? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val decoded = BitmapFactory.decodeStream(stream)
                if (decoded == null) {
                    null
                } else {
                    try {
                        bitmapToJpegBytes(decoded)
                    } finally {
                        decoded.recycle()
                    }
                }
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap): Bitmap {
        val longestSide = max(bitmap.width, bitmap.height)
        return if (longestSide <= MAX_IMAGE_DIMENSION || longestSide <= 0) {
            bitmap
        } else {
            val scale = MAX_IMAGE_DIMENSION.toFloat() / longestSide.toFloat()
            val targetWidth = max(MIN_SCALED_DIMENSION, (bitmap.width * scale).roundToInt())
            val targetHeight = max(MIN_SCALED_DIMENSION, (bitmap.height * scale).roundToInt())
            Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        }
    }
}
