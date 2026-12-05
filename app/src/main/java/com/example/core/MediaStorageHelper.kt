package com.example.core

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

object MediaStorageHelper {

    fun isDataUri(value: String): Boolean = value.startsWith("data:")

    fun decodeBase64DataUri(dataUri: String): ByteArray? {
        if (!dataUri.startsWith("data:")) return null
        val commaIdx = dataUri.indexOf(',')
        if (commaIdx <= 0 || commaIdx >= dataUri.lastIndex) return null
        return runCatching {
            Base64.decode(dataUri.substring(commaIdx + 1), Base64.DEFAULT)
        }.getOrNull()
    }

    fun materializeDataUriToCache(
        context: Context,
        dataUri: String,
        extHint: String = "bin"
    ): File? {
        val bytes = decodeBase64DataUri(dataUri) ?: return null
        val header = dataUri.substringBefore(',').lowercase()
        val ext = when {
            header.contains("image/jpeg") || header.contains("image/jpg") -> "jpg"
            header.contains("image/png") -> "png"
            header.contains("image/webp") -> "webp"
            header.contains("video/mp4") -> "mp4"
            header.contains("audio/mpeg") -> "mp3"
            header.contains("audio/mp4") || header.contains("audio/m4a") -> "m4a"
            else -> extHint.ifBlank { "bin" }
        }
        val dest = File(context.cacheDir, "bobi_b64_${dataUri.hashCode()}.$ext")
        if (!dest.exists() || dest.length().toInt() != bytes.size) {
            dest.outputStream().use { it.write(bytes) }
        }
        return dest
    }

    fun mediaDir(context: Context): File {
        return File(context.filesDir, "bobi_media").apply { if (!exists()) mkdirs() }
    }

    suspend fun copyUriToInternalFile(
        context: Context,
        sourceUri: Uri,
        prefix: String,
        fallbackExt: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val mime = context.contentResolver.getType(sourceUri).orEmpty()
            val ext = when {
                mime.contains("mp4") -> "mp4"
                mime.contains("video") -> "mp4"
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
                mime.contains("mp3") || mime.contains("mpeg") -> "mp3"
                mime.contains("m4a") || mime.contains("mp4a") -> "m4a"
                mime.contains("wav") -> "wav"
                mime.contains("pdf") -> "pdf"
                else -> fallbackExt
            }
            val dest = File(mediaDir(context), "${prefix}_${UUID.randomUUID()}.$ext")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Unable to open selected file")
            dest
        }
    }

    fun getFileDisplayName(context: Context, uri: Uri): String {
        var name = "file"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                name = cursor.getString(idx) ?: "file"
            }
        }
        return name
    }

    fun getVideoDurationMs(context: Context, uriOrPath: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            when {
                isDataUri(uriOrPath) -> {
                    val file = materializeDataUriToCache(context, uriOrPath, "mp4") ?: return 0L
                    retriever.setDataSource(file.absolutePath)
                }
                uriOrPath.startsWith("http://") || uriOrPath.startsWith("https://") -> {
                    retriever.setDataSource(uriOrPath, emptyMap())
                }
                uriOrPath.startsWith("content://") -> {
                    retriever.setDataSource(context, Uri.parse(uriOrPath))
                }
                else -> {
                    retriever.setDataSource(uriOrPath)
                }
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun downloadRemoteMediaToCache(
        context: Context,
        remoteUrl: String,
        ext: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dest = File(context.cacheDir, "bobi_dl_${UUID.randomUUID()}.$ext")
            val conn = (URL(remoteUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            conn.inputStream.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            dest
        }
    }

    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        displayName: String = "Bobi_${System.currentTimeMillis()}.png"
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Bobi")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create gallery entry")
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: error("Could not write gallery image")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }
    }

    suspend fun saveMediaToGallery(
        context: Context,
        mediaPath: String,
        isVideo: Boolean
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = "Bobi_${System.currentTimeMillis()}.${if (isVideo) "mp4" else "jpg"}"
            val collection = if (isVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val values = ContentValues().apply {
                if (isVideo) {
                    put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Bobi")
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    }
                } else {
                    put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Bobi")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
            }
            val destUri = resolver.insert(collection, values)
                ?: error("Could not create MediaStore entry")
            resolver.openOutputStream(destUri)?.use { out ->
                when {
                    isDataUri(mediaPath) -> {
                        val bytes = decodeBase64DataUri(mediaPath) ?: error("Invalid embedded media")
                        out.write(bytes)
                    }
                    mediaPath.startsWith("http://") || mediaPath.startsWith("https://") -> {
                        val conn = (URL(mediaPath).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 15_000
                            readTimeout = 30_000
                            instanceFollowRedirects = true
                        }
                        conn.inputStream.use { input -> input.copyTo(out) }
                    }
                    mediaPath.startsWith("res://") -> {
                        context.resources.openRawResource(com.example.R.drawable.bobi_logo).use { input ->
                            input.copyTo(out)
                        }
                    }
                    mediaPath.startsWith("content://") -> {
                        resolver.openInputStream(Uri.parse(mediaPath))?.use { input ->
                            input.copyTo(out)
                        } ?: error("Cannot read media")
                    }
                    else -> {
                        FileInputStream(File(mediaPath)).use { input -> input.copyTo(out) }
                    }
                }
            } ?: error("Cannot open gallery output stream")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(destUri, values, null, null)
            }
            destUri
        }
    }
}
