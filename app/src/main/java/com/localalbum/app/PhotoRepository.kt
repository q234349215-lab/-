package com.localalbum.app

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore

data class PhotoLoadResult(
    val photos: List<PhotoItem>,
    val count: Int,
    val error: String? = null
)

object PhotoRepository {
    fun loadImages(context: Context): PhotoLoadResult {
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.SIZE
        )
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
        val result = mutableListOf<PhotoItem>()

        return try {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val nameColumn = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    result += PhotoItem(
                        id = id,
                        uri = uri,
                        dateAdded = cursor.getLong(dateColumn),
                        displayName = if (nameColumn >= 0) cursor.getString(nameColumn) ?: "photo.jpg" else "photo.jpg"
                    )
                }
            }
            PhotoLoadResult(result, result.size)
        } catch (t: Throwable) {
            PhotoLoadResult(result, result.size, t.message ?: t.javaClass.simpleName)
        }
    }
}
