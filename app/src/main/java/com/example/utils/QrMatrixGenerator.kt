package com.example.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.config.AppConfig
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream

/**
 * Generates standard ISO-18004 QR Code matrices and crisp printable PNG entrance posters
 * with zero-permission MediaStore saving and FileProvider sharing.
 */
object QrMatrixGenerator {

    fun encode(content: String): Array<BooleanArray> {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 0,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val bitMatrix = QRCodeWriter().encode(
            content,
            BarcodeFormat.QR_CODE,
            0,
            0,
            hints
        )
        return Array(bitMatrix.height) { row ->
            BooleanArray(bitMatrix.width) { col ->
                bitMatrix.get(col, row)
            }
        }
    }

    /**
     * Renders a crisp square black-on-white bitmap for the QR matrix with a quiet zone.
     */
    fun renderQrBitmap(
        matrix: Array<BooleanArray>,
        moduleSizePx: Int = 24,
        quietModules: Int = 4
    ): Bitmap {
        val count = matrix.size.coerceAtLeast(1)
        val totalModules = count + quietModules * 2
        val safeModulePx = moduleSizePx.coerceAtLeast(4)
        val dim = totalModules * safeModulePx
        val pixels = IntArray(dim * dim) { Color.WHITE }

        for (r in 0 until count) {
            val rowStartPx = (r + quietModules) * safeModulePx
            for (c in 0 until count) {
                if (matrix[r][c]) {
                    val colStartPx = (c + quietModules) * safeModulePx
                    for (py in 0 until safeModulePx) {
                        val rowOffset = (rowStartPx + py) * dim + colStartPx
                        for (px in 0 until safeModulePx) {
                            pixels[rowOffset + px] = Color.BLACK
                        }
                    }
                }
            }
        }
        return Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, dim, 0, 0, dim, dim)
        }
    }

    /**
     * Renders a print-ready high-resolution entrance poster PNG containing the single official QR code.
     */
    fun renderPrintablePosterBitmap(
        entrancePayload: String = AppConfig.COMMON_ENTRANCE_QR_CODE,
        clubTitle: String = AppConfig.APP_NAME
    ): Bitmap {
        val width = 1080
        val height = 1360
        val poster = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(poster)
        canvas.drawColor(Color.WHITE)

        val outerCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.rgb(226, 232, 240)
        }
        canvas.drawRoundRect(RectF(42f, 42f, width - 42f, height - 42f), 48f, 48f, outerCardPaint)

        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 32f
            color = Color.rgb(14, 165, 233)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        canvas.drawText("OFFICIAL ENTRANCE CHECK-IN", width / 2f, 138f, eyebrowPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 72f
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(clubTitle.ifBlank { AppConfig.APP_NAME }, width / 2f, 224f, titlePaint)

        val matrix = encode(entrancePayload)
        val qrSizePx = 760
        val modulePx = (qrSizePx / (matrix.size + 8)).coerceAtLeast(16)
        val rawQr = renderQrBitmap(matrix = matrix, moduleSizePx = modulePx, quietModules = 4)
        val scaledQr = Bitmap.createScaledBitmap(rawQr, qrSizePx, qrSizePx, false)
        if (scaledQr !== rawQr) rawQr.recycle()

        val qrLeft = (width - qrSizePx) / 2f
        val qrTop = 290f
        val qrFramePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.rgb(203, 213, 225)
        }
        canvas.drawRoundRect(
            RectF(qrLeft - 24f, qrTop - 24f, qrLeft + qrSizePx + 24f, qrTop + qrSizePx + 24f),
            36f,
            36f,
            qrFramePaint
        )
        canvas.drawBitmap(scaledQr, qrLeft, qrTop, null)
        scaledQr.recycle()

        val footerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 38f
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Scan to Check In", width / 2f, 1170f, footerTitlePaint)

        val footerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 28f
            color = Color.rgb(100, 116, 139)
        }
        canvas.drawText(
            "Open ${clubTitle.ifBlank { AppConfig.APP_NAME }} -> Check-In -> Point camera here",
            width / 2f,
            1228f,
            footerSubPaint
        )

        val codeLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 22f
            color = Color.rgb(148, 163, 184)
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText(entrancePayload, width / 2f, 1286f, codeLabelPaint)

        return poster
    }

    /**
     * Saves the official entrance QR poster PNG to device gallery (`Pictures/GymSlot`) with zero
     * storage permissions on Android 10+, falling back cleanly on Android 7..9.
     */
    fun saveOfficialEntranceQrToDevice(
        context: Context,
        entrancePayload: String = AppConfig.COMMON_ENTRANCE_QR_CODE,
        clubTitle: String = AppConfig.APP_NAME
    ): Result<String> = runCatching {
        val poster = renderPrintablePosterBitmap(entrancePayload = entrancePayload, clubTitle = clubTitle)
        val fileName = "GymSlot_Entrance_QR_${System.currentTimeMillis() / 1000L}.png"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/GymSlot")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create MediaStore entry")
                resolver.openOutputStream(uri)?.use { out ->
                    if (!poster.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        error("Failed to write PNG bitmap")
                    }
                } ?: error("Failed to open image output stream")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Saved QR poster to Pictures/GymSlot/$fileName"
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.cacheDir
                val outDir = File(dir, "GymSlot").apply { mkdirs() }
                val outFile = File(outDir, fileName)
                FileOutputStream(outFile).use { out ->
                    if (!poster.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        error("Failed to write PNG bitmap")
                    }
                }
                "Saved QR poster to ${outFile.absolutePath}"
            }
        } finally {
            poster.recycle()
        }
    }

    /**
     * Writes the printable QR poster PNG into app cache and returns a FileProvider Uri for Share / Print.
     */
    fun createShareableQrUri(
        context: Context,
        entrancePayload: String = AppConfig.COMMON_ENTRANCE_QR_CODE,
        clubTitle: String = AppConfig.APP_NAME
    ): Result<Uri> = runCatching {
        val poster = renderPrintablePosterBitmap(entrancePayload = entrancePayload, clubTitle = clubTitle)
        try {
            val exportDir = File(context.cacheDir, "qr_exports").apply { mkdirs() }
            val outFile = File(exportDir, "GymSlot_Entrance_QR.png")
            FileOutputStream(outFile).use { out ->
                if (!poster.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    error("Failed to encode QR poster PNG")
                }
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        } finally {
            poster.recycle()
        }
    }
}
