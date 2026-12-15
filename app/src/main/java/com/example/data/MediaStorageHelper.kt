package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class SelectedVideoInfo(
    val uri: Uri,
    val tempFile: File,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val thumbnail: Bitmap?
)

class MediaStorageHelper(private val context: Context) {

    private val creationsDir: File
        get() = File(context.filesDir, "creations").apply { mkdirs() }

    private val exportsDir: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    suspend fun saveBitmapToAppStorage(bitmap: Bitmap): File = withContext(Dispatchers.IO) {
        val file = File(creationsDir, "lumen_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        file
    }

    suspend fun exportBitmapToPhotos(bitmap: Bitmap, title: String): Boolean = withContext(Dispatchers.IO) {
        val fileName = "LumenStudio_${System.currentTimeMillis()}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.TITLE, title)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LumenStudio")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: return@withContext false
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } catch (_: Exception) {
                resolver.delete(uri, null, null)
                false
            }
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: return@withContext false
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            true
        }
    }

    suspend fun createShareUri(bitmap: Bitmap): Uri = withContext(Dispatchers.IO) {
        val file = File(exportsDir, "share_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun loadBitmapFromUri(uri: Uri, maxDim: Int = 1800): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val maxSide = maxOf(w, h)
                    if (maxSide > maxDim) {
                        val scale = maxDim.toFloat() / maxSide.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } ?: return@withContext null

            if (raw.config == Bitmap.Config.ARGB_8888) raw else raw.copy(Bitmap.Config.ARGB_8888, false)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadBitmapFromFile(path: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            BitmapFactory.decodeFile(path)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun prepareVideoFromUri(uri: Uri): SelectedVideoInfo? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "video/mp4"
            var displayName = "video_${System.currentTimeMillis()}.mp4"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        cursor.getString(idx)?.let { displayName = it }
                    }
                }
            }

            val videoCacheDir = File(context.cacheDir, "videos").apply { mkdirs() }
            videoCacheDir.listFiles()?.forEach { it.delete() }
            val tempFile = File(videoCacheDir, displayName.replace(Regex("[^A-Za-z0-9._-]"), "_"))

            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null

            val retriever = MediaMetadataRetriever()
            var durationMs = 0L
            var thumbnail: Bitmap? = null
            try {
                retriever.setDataSource(tempFile.absolutePath)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                thumbnail = retriever.getFrameAtTime(
                    (durationMs * 1000L / 4L).coerceAtLeast(0L),
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: retriever.frameAtTime
            } catch (_: Exception) {
                // Ignore thumbnail extraction failure
            } finally {
                runCatching { retriever.release() }
            }

            SelectedVideoInfo(
                uri = uri,
                tempFile = tempFile,
                displayName = displayName,
                mimeType = mimeType,
                sizeBytes = tempFile.length(),
                durationMs = durationMs,
                thumbnail = thumbnail
            )
        } catch (_: Exception) {
            null
        }
    }

    fun createGeneratedVideoFile(): File {
        val dir = File(context.filesDir, "generated_videos").apply { mkdirs() }
        return File(dir, "omni_video_${System.currentTimeMillis()}.mp4")
    }

    fun createShareFileUri(file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun prepareAudioFromUri(uri: Uri): Pair<File, String>? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "audio/mp4"
            val ext = when {
                mimeType.contains("wav") -> "wav"
                mimeType.contains("mpeg") || mimeType.contains("mp3") -> "mp3"
                mimeType.contains("ogg") -> "ogg"
                else -> "m4a"
            }
            val dir = File(context.cacheDir, "audio").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val tempFile = File(dir, "picked_audio_${System.currentTimeMillis()}.$ext")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            tempFile to mimeType
        } catch (_: Exception) {
            null
        }
    }

    fun createRecordingTempFile(): File {
        val dir = File(context.cacheDir, "audio").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        return File(dir, "voice_memo_${System.currentTimeMillis()}.m4a")
    }

    fun deleteFileIfExists(path: String) {
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }
}
