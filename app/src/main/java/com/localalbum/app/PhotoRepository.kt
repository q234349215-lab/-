package com.localalbum.app

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File

data class PhotoLoadResult(
    val photos: List<PhotoItem>,
    val count: Int,
    val error: String? = null,
    val debug: String = ""
)

object PhotoRepository {
    fun loadImages(context: Context): PhotoLoadResult {
        val errors = mutableListOf<String>()
        val media = queryMediaStore(context, errors)
        if (media.isNotEmpty()) {
            return PhotoLoadResult(media, media.size, null, "MediaStore=${media.size}")
        }

        val files = scanFiles(context, errors)
        if (files.isNotEmpty()) {
            return PhotoLoadResult(files, files.size, null, "FileScan=${files.size}")
        }

        val detail = (errors + listOf(
            "SDK=${Build.VERSION.SDK_INT}",
            "MediaStore=0",
            "FileScan=0"
        )).joinToString("\n")
        return PhotoLoadResult(emptyList(), 0, errors.firstOrNull(), detail)
    }

    private fun queryMediaStore(context: Context, errors: MutableList<String>): List<PhotoItem> {
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DISPLAY_NAME
        )
        val result = mutableListOf<PhotoItem>()
        try {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val nameColumn = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    result += PhotoItem(
                        id = id,
                        uri = uri,
                        dateAdded = cursor.getLong(dateColumn),
                        displayName = if (nameColumn >= 0) cursor.getString(nameColumn) ?: "photo.jpg" else "photo.jpg"
                    )
                }
            } ?: errors.add("MediaStore query returned null")
        } catch (t: Throwable) {
            errors.add("MediaStore: ${t.message ?: t.javaClass.simpleName}")
        }
        return result
    }

    private fun scanFiles(context: Context, errors: MutableList<String>): List<PhotoItem> {
        val roots = mutableListOf<File>()
        context.getExternalFilesDir(null)?.parentFile?.let { roots.add(it) }
        @Suppress("DEPRECATION")
        android.os.Environment.getExternalStorageDirectory()?.let { roots.add(it) }
        val seen = mutableSetOf<String>()
        val result = mutableListOf<PhotoItem>()
        val extensions = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp", "avif")

        for (root in roots.distinct()) {
            try {
                walk(root, 0, seen, result, extensions)
            } catch (t: Throwable) {
                errors.add("Scan ${root.absolutePath}: ${t.message ?: t.javaClass.simpleName}")
            }
        }
        return result.sortedByDescending { it.dateAdded }
    }

    private fun walk(
        dir: File,
        depth: Int,
        seen: MutableSet<String>,
        result: MutableList<PhotoItem>,
        extensions: Set<String>
    ) {
        if (depth > 6 || !dir.isDirectory) return
        val children = dir.listFiles() ?: return
        for (file in children) {
            if (file.isDirectory) {
                val name = file.name.lowercase()
                if (name in setOf("android", "data", "obb", "system", "lost.dir", ".thumbnails")) continue
                walk(file, depth + 1, seen, result, extensions)
            } else if (file.isFile) {
                val ext = file.extension.lowercase()
                if (ext !in extensions || !file.exists() || file.length() <= 0) continue
                val path = file.absolutePath
                if (!seen.add(path)) continue
                val uri = Uri.fromFile(file)
                result += PhotoItem(
                    id = path.hashCode().toLong(),
                    uri = uri,
                    dateAdded = file.lastModified() / 1000,
                    displayName = file.name
                )
            }
        }
    }
}
