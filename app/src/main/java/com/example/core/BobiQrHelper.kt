package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter

object BobiQrHelper {
    const val QR_PREFIX = "bobi://user/"

    fun payloadForUser(userId: String): String = "$QR_PREFIX$userId"

    fun extractUserId(rawPayload: String): String? {
        val trimmed = rawPayload.trim()
        return when {
            trimmed.startsWith(QR_PREFIX) -> trimmed.removePrefix(QR_PREFIX).trim().takeIf {
                it.matches(Regex("^[a-zA-Z0-9_\\-]{4,128}$"))
            }
            trimmed.matches(Regex("^[a-zA-Z0-9_\\-]{16,128}$")) -> trimmed
            else -> null
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 720): Bitmap {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val pixels = IntArray(sizePx * sizePx)
        val darkBrown = Color.rgb(0x4A, 0x2F, 0x1D)
        val white = Color.WHITE
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix.get(x, y)) darkBrown else white
            }
        }
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    fun decodeFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null
            decodeBitmap(bitmap)
        }.getOrNull()
    }

    fun decodeBitmap(bitmap: Bitmap): String? {
        val scaled = if (bitmap.width > 1200 || bitmap.height > 1200) {
            val ratio = 1200f / maxOf(bitmap.width, bitmap.height)
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val width = scaled.width
        val height = scaled.height
        val intArray = IntArray(width * height)
        scaled.getPixels(intArray, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, intArray)
        val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
        return runCatching {
            MultiFormatReader().decode(binaryBitmap).text
        }.getOrNull()
    }

    fun decodeImageProxy(image: ImageProxy): String? {
        return runCatching {
            val plane = image.planes.firstOrNull() ?: return null
            val buffer = plane.buffer
            val data = ByteArray(buffer.remaining())
            buffer.get(data)
            val source = PlanarYUVLuminanceSource(
                data,
                plane.rowStride,
                image.height,
                0,
                0,
                image.width,
                image.height,
                false
            )
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            MultiFormatReader().decode(binaryBitmap).text
        }.getOrNull()
    }
}
