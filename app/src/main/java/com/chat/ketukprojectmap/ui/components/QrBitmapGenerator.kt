package com.chat.ketukprojectmap.ui.components

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Utilitas pembuat dan pengurai QR Pairing Ketuk berbasis ZXing Core.
 * Menghasilkan bitmap hitam-putih tajam (512x512) agar selalu mudah dipindai
 * baik di Light Mode maupun Dark Mode.
 */
object QrBitmapGenerator {

    const val PAYLOAD_PREFIX = "ketuk://pair?code="
    private val CODE_REGEX = Regex("KETUK-[A-Z0-9]{4,12}", RegexOption.IGNORE_CASE)

    fun buildPayload(code: String): String = "$PAYLOAD_PREFIX${code.trim().uppercase()}"

    /**
     * Mengekstrak kode pairing (`KETUK-XXXXXX`) dari payload URL QR atau input manual.
     */
    fun extractPairingCode(rawValue: String): String? {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) return null

        // 1. Format URI: ketuk://pair?code=KETUK-XXXXXX
        if (trimmed.startsWith("ketuk://", ignoreCase = true)) {
            val queryPart = trimmed.substringAfter('?', "")
            val codeParam = queryPart
                .split('&')
                .mapNotNull { pair ->
                    val kv = pair.split('=', limit = 2)
                    if (kv.size == 2 && kv[0].equals("code", ignoreCase = true)) kv[1] else null
                }
                .firstOrNull()
                ?.trim()
            if (!codeParam.isNullOrBlank()) {
                return codeParam.uppercase()
            }
        }

        // 2. Cocokkan langsung pola KETUK-XXXXXX di mana pun dalam string
        CODE_REGEX.find(trimmed)?.let { match ->
            return match.value.uppercase()
        }

        return null
    }

    /**
     * Menghasilkan [ImageBitmap] QR code beresolusi [sizePx] x [sizePx] dengan latar putih solid.
     */
    fun generateQrImageBitmap(payload: String, sizePx: Int = 512): ImageBitmap? {
        if (payload.isBlank() || sizePx <= 0) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 1
            )
            val matrix = QRCodeWriter().encode(
                payload,
                BarcodeFormat.QR_CODE,
                sizePx,
                sizePx,
                hints
            )
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val rowOffset = y * width
                for (x in 0 until width) {
                    pixels[rowOffset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
            bitmap.asImageBitmap()
        }.getOrNull()
    }
}
