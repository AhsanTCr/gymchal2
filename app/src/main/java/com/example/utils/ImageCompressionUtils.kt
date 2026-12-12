package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/**
 * Decodes, crops, and compresses user-selected profile pictures from Android Photo Picker into
 * lightweight <= 220px JPEG data URIs that store safely in Firestore (<= 110 KB).
 */
object ImageCompressionUtils {

    private const val MAX_DIMENSION_PX = 200
    private const val CROP_OUTPUT_PX = 220
    private const val JPEG_QUALITY = 76
    private const val MAX_BASE64_LENGTH = 110_000

    suspend fun decodeSampledPreviewBitmap(
        context: Context,
        uriString: String?,
        maxDim: Int = 1024
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (uriString.isNullOrBlank()) return@withContext null
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null

        return@withContext runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

            var sampleSize = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            if (longest > maxDim) {
                while ((longest / sampleSize) > maxDim * 2) {
                    sampleSize *= 2
                }
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@runCatching null

            val orientation = resolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val oriented = applyExifOrientation(decoded, orientation)
            if (oriented != decoded) decoded.recycle()

            val scaled = scaleBitmap(oriented, maxDim)
            if (scaled != oriented) oriented.recycle()
            scaled
        }.getOrNull()
    }

    suspend fun cropAndCompressBitmapToDataUri(
        source: Bitmap,
        cropLeftNorm: Float,
        cropTopNorm: Float,
        cropWidthNorm: Float,
        cropHeightNorm: Float,
        outputSizePx: Int = CROP_OUTPUT_PX
    ): String? = withContext(Dispatchers.IO) {
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return@withContext null
        return@withContext runCatching {
            val w = source.width
            val h = source.height
            val srcLeft = (cropLeftNorm * w).roundToInt().coerceIn(0, (w - 1).coerceAtLeast(0))
            val srcTop = (cropTopNorm * h).roundToInt().coerceIn(0, (h - 1).coerceAtLeast(0))
            val desiredW = (cropWidthNorm * w).roundToInt().coerceAtLeast(1)
            val desiredH = (cropHeightNorm * h).roundToInt().coerceAtLeast(1)
            val srcRight = (srcLeft + desiredW).coerceAtMost(w)
            val srcBottom = (srcTop + desiredH).coerceAtMost(h)

            val output = Bitmap.createBitmap(outputSizePx, outputSizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val srcRect = Rect(srcLeft, srcTop, srcRight.coerceAtLeast(srcLeft + 1), srcBottom.coerceAtLeast(srcTop + 1))
            val dstRect = Rect(0, 0, outputSizePx, outputSizePx)
            canvas.drawBitmap(source, srcRect, dstRect, null)

            var resultUri: String? = null
            for (quality in listOf(82, 74, 65, 55)) {
                val baos = ByteArrayOutputStream()
                output.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                val dataUri = "data:image/jpeg;base64,$encoded"
                if (dataUri.length <= MAX_BASE64_LENGTH) {
                    resultUri = dataUri
                    break
                }
            }
            output.recycle()
            resultUri
        }.getOrNull()
    }

    suspend fun compressUriToDataUri(context: Context, uriString: String?): String? = withContext(Dispatchers.IO) {
        if (uriString.isNullOrBlank()) return@withContext null
        if (uriString.startsWith("data:image/") && uriString.length <= MAX_BASE64_LENGTH) {
            return@withContext uriString
        }
        val preview = decodeSampledPreviewBitmap(context, uriString, MAX_DIMENSION_PX) ?: return@withContext null
        return@withContext runCatching {
            val baos = ByteArrayOutputStream()
            preview.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos)
            preview.recycle()

            val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            val dataUri = "data:image/jpeg;base64,$encoded"
            if (dataUri.length <= MAX_BASE64_LENGTH) dataUri else null
        }.getOrNull()
    }

    /**
     * Compresses a gallery image into a crisp <= 90 KB JPEG data URI (max ~122 KB base64)
     * safe for Firestore chat message documents.
     */
    suspend fun compressChatPhotoToDataUri(context: Context, uriString: String?): String? = withContext(Dispatchers.IO) {
        if (uriString.isNullOrBlank()) return@withContext null
        val maxRawBytes = 90 * 1024
        val maxDataUriChars = 122_000
        if (uriString.startsWith("data:image/") && uriString.length <= maxDataUriChars) {
            return@withContext uriString
        }
        for (targetDim in listOf(720, 540, 400)) {
            val preview = decodeSampledPreviewBitmap(context, uriString, targetDim) ?: return@withContext null
            try {
                for (quality in listOf(82, 72, 62, 52, 42)) {
                    val baos = ByteArrayOutputStream()
                    preview.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    val bytes = baos.toByteArray()
                    if (bytes.size <= maxRawBytes) {
                        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        val dataUri = "data:image/jpeg;base64,$encoded"
                        if (dataUri.length <= maxDataUriChars) {
                            return@withContext dataUri
                        }
                    }
                }
            } finally {
                if (!preview.isRecycled) preview.recycle()
            }
        }
        null
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    private fun scaleBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDim && h <= maxDim) return source
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    fun decodeBase64DataUri(dataUri: String?): Bitmap? {
        if (dataUri.isNullOrBlank() || !dataUri.startsWith("data:image/")) return null
        val commaIndex = dataUri.indexOf(',')
        if (commaIndex < 0) return null
        val base64Part = dataUri.substring(commaIndex + 1)
        return runCatching {
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
}
