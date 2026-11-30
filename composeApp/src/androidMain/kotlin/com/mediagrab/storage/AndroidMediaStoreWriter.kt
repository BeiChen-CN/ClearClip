package com.mediagrab.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/**
 * Writes completed videos, images, audio tracks, and danmaku files via Scoped Storage MediaStore API.
 */
class AndroidMediaStoreWriter(private val context: Context) {

    private fun sanitizeName(name: String, fallback: String = "media"): String =
        name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().take(80).ifBlank { fallback }

    private fun writeFileToCollection(
        collection: Uri,
        relativePathColumn: String,
        relativePath: String,
        displayName: String,
        mimeType: String,
        sourceFile: File
    ): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(relativePathColumn, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val itemUri = resolver.insert(collection, values) ?: return null
        return runCatching {
            resolver.openOutputStream(itemUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: error("无法打开 MediaStore 输出流")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
            }
            itemUri
        }.onFailure {
            resolver.delete(itemUri, null, null)
        }.getOrNull()
    }

    fun saveVideoToGallery(sourceFile: File, displayName: String, subFolder: String = "MediaGrab"): Uri? {
        val safeName = sanitizeName(displayName, "video")
        val fileName = if (safeName.endsWith(".mp4", ignoreCase = true)) safeName else "$safeName.mp4"
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        return writeFileToCollection(
            collection = collection,
            relativePathColumn = MediaStore.Video.Media.RELATIVE_PATH,
            relativePath = "${Environment.DIRECTORY_MOVIES}/$subFolder",
            displayName = fileName,
            mimeType = "video/mp4",
            sourceFile = sourceFile
        )
    }

    fun saveImageToGallery(
        sourceFile: File,
        displayName: String,
        mimeType: String = "image/jpeg",
        subFolder: String = "MediaGrab",
        suffix: String = "_cover"
    ): Uri? {
        val safeName = sanitizeName(displayName, "image")
        val ext = when {
            "png" in mimeType.lowercase() -> "png"
            "webp" in mimeType.lowercase() -> "webp"
            else -> "jpg"
        }
        val fileName = if (safeName.endsWith(".$ext", ignoreCase = true)) safeName else "${safeName}$suffix.$ext"
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        return writeFileToCollection(
            collection = collection,
            relativePathColumn = MediaStore.Images.Media.RELATIVE_PATH,
            relativePath = "${Environment.DIRECTORY_PICTURES}/$subFolder",
            displayName = fileName,
            mimeType = mimeType,
            sourceFile = sourceFile
        )
    }

    fun saveAudioToMusic(
        sourceFile: File,
        displayName: String,
        mimeType: String = "audio/mp4",
        subFolder: String = "MediaGrab"
    ): Uri? {
        val safeName = sanitizeName(displayName, "audio")
        val ext = if ("mpeg" in mimeType.lowercase() || "mp3" in mimeType.lowercase()) "mp3" else "m4a"
        val fileName = if (safeName.endsWith(".$ext", ignoreCase = true)) safeName else "$safeName.$ext"
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        return writeFileToCollection(
            collection = collection,
            relativePathColumn = MediaStore.Audio.Media.RELATIVE_PATH,
            relativePath = "${Environment.DIRECTORY_MUSIC}/$subFolder",
            displayName = fileName,
            mimeType = mimeType,
            sourceFile = sourceFile
        )
    }

    fun saveDanmakuToDownloads(
        sourceFile: File,
        displayName: String,
        subFolder: String = "MediaGrab"
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val safeName = sanitizeName(displayName, "danmaku")
        val fileName = if (safeName.endsWith(".xml", ignoreCase = true)) safeName else "${safeName}_danmaku.xml"
        return writeFileToCollection(
            collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
            relativePathColumn = MediaStore.Downloads.RELATIVE_PATH,
            relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$subFolder",
            displayName = fileName,
            mimeType = "application/xml",
            sourceFile = sourceFile
        )
    }
}
