package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.core.MediaStorageHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Spark-plan (100% Free) media encoder for Firestore.
 * Compresses images to compact JPEG Base64 data URIs stored directly inside Firestore documents,
 * encodes compact voice/audio/clips (< 520 KB) as Base64 data URIs, and preserves larger local
 * video files via internal storage fallback so Bobi stays 100% online with zero paid Storage plan.
 */
object FirebaseStorageHelper {
    private const val MAX_AVATAR_RAW_BYTES = 120_000
    private const val MAX_IMAGE_RAW_BYTES = 300_000
    private const val MAX_BINARY_RAW_BYTES = 520_000

    suspend fun uploadMedia(
        context: Context,
        localPathOrUri: String,
        folder: String,
        userId: String,
        ext: String,
        contentType: String,
        onProgress: (Float) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        if (localPathOrUri.isBlank() ||
            localPathOrUri.startsWith("res://") ||
            localPathOrUri.startsWith("https://") ||
            localPathOrUri.startsWith("http://") ||
            localPathOrUri.startsWith("data:")
        ) {
            onProgress(1f)
            return@withContext Result.success(localPathOrUri)
        }

        try {
            onProgress(0.25f)
            if (contentType.startsWith("image/", ignoreCase = true)) {
                val isAvatarLike = folder == "avatars" || folder == "groups"
                val maxDim = if (isAvatarLike) 384 else 900
                val maxBytes = if (isAvatarLike) MAX_AVATAR_RAW_BYTES else MAX_IMAGE_RAW_BYTES
                val encoded = encodeImageAsBase64DataUri(context, localPathOrUri, maxDim, maxBytes)
                onProgress(1f)
                return@withContext Result.success(encoded)
            }

            // For voice notes, small audio clips, short videos, or compact attachments:
            // encode as Base64 Data URI when under Firestore 1 MiB document budget.
            val rawBytes = readBytesIfWithinLimit(context, localPathOrUri, MAX_BINARY_RAW_BYTES)
            if (rawBytes != null) {
                onProgress(0.75f)
                val safeMime = contentType.ifBlank { "application/octet-stream" }
                val base64 = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                onProgress(1f)
                return@withContext Result.success("data:$safeMime;base64,$base64")
            }

            // Large video/file (> 520 KB): preserve locally in internal media directory
            // without requiring a paid Firebase Storage Blaze plan.
            val persistedPath = if (localPathOrUri.startsWith("content://")) {
                MediaStorageHelper.copyUriToInternalFile(
                    context = context,
                    sourceUri = Uri.parse(localPathOrUri),
                    prefix = folder.substringBefore('/').ifBlank { "media" },
                    fallbackExt = ext.ifBlank { "mp4" }
                ).getOrNull()?.absolutePath ?: localPathOrUri
            } else {
                localPathOrUri
            }
            onProgress(1f)
            Result.success(persistedPath)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("FirestoreMedia", "Failed encoding media for $folder ($localPathOrUri): ${e.message}", e)
            Result.failure(IllegalStateException("Could not prepare media for Firestore sync: ${e.localizedMessage}", e))
        }
    }

    private fun readBytesIfWithinLimit(
        context: Context,
        localPathOrUri: String,
        maxBytes: Int
    ): ByteArray? {
        val stream = when {
            localPathOrUri.startsWith("content://") ->
                context.contentResolver.openInputStream(Uri.parse(localPathOrUri))
            else -> {
                val file = File(localPathOrUri)
                if (!file.exists()) return null
                if (file.length() > maxBytes.toLong()) return null
                file.inputStream()
            }
        } ?: return null

        return stream.use { input ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(chunk)
                if (read <= 0) break
                total += read
                if (total > maxBytes) return@use null
                buffer.write(chunk, 0, read)
            }
            buffer.toByteArray()
        }
    }

    private fun encodeImageAsBase64DataUri(
        context: Context,
        localPathOrUri: String,
        maxDimension: Int,
        maxRawBytes: Int
    ): String {
        val decoded = decodeSampledAndOrientedBitmap(context, localPathOrUri, maxDimension)
            ?: error("Unable to read image")

        val resized = resizeToMaxEdge(decoded, maxDimension)
        if (resized !== decoded) decoded.recycle()

        var quality = 82
        var compressed: ByteArray
        do {
            val out = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
            compressed = out.toByteArray()
            quality -= 10
        } while (compressed.size > maxRawBytes && quality >= 35)

        // If still larger than budget at quality 35, shrink dimensions further once
        if (compressed.size > maxRawBytes) {
            val smaller = resizeToMaxEdge(resized, (maxDimension * 0.6f).roundToInt().coerceAtLeast(192))
            if (smaller !== resized) {
                resized.recycle()
                val out = ByteArrayOutputStream()
                smaller.compress(Bitmap.CompressFormat.JPEG, 60, out)
                compressed = out.toByteArray()
                smaller.recycle()
            } else {
                resized.recycle()
            }
        } else {
            resized.recycle()
        }

        val b64 = Base64.encodeToString(compressed, Base64.NO_WRAP)
        return "data:image/jpeg;base64,$b64"
    }

    private fun decodeSampledAndOrientedBitmap(
        context: Context,
        localPathOrUri: String,
        reqSize: Int
    ): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openMediaStream(context, localPathOrUri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (maxSide / sampleSize > reqSize * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = openMediaStream(context, localPathOrUri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val rotation = readExifRotation(context, localPathOrUri)
        if (rotation == 0f) return raw

        val matrix = Matrix().apply { postRotate(rotation) }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated !== raw) raw.recycle()
        return rotated
    }

    private fun readExifRotation(context: Context, localPathOrUri: String): Float {
        return runCatching {
            val exif = openMediaStream(context, localPathOrUri)?.use { ExifInterface(it) } ?: return 0f
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
    }

    private fun resizeToMaxEdge(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxEdge || longest <= 0) return bitmap
        val scale = maxEdge.toFloat() / longest.toFloat()
        val newW = (w * scale).roundToInt().coerceAtLeast(1)
        val newH = (h * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun openMediaStream(context: Context, localPathOrUri: String) = when {
        localPathOrUri.startsWith("content://") ->
            context.contentResolver.openInputStream(Uri.parse(localPathOrUri))
        else -> {
            val f = File(localPathOrUri)
            if (f.exists()) f.inputStream() else null
        }
    }
}
