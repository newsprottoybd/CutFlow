package com.clipforge.editor.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore

object MediaRepository {
    private const val LIMIT = 600

    fun load(context: Context, videos: Boolean): List<MediaAsset> {
        val collection = if (videos) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = if (videos)
            arrayOf(MediaStore.MediaColumns._ID, MediaStore.Video.Media.DURATION)
        else arrayOf(MediaStore.MediaColumns._ID)
        val out = ArrayList<MediaAsset>()
        context.contentResolver.query(
            collection, projection, null, null,
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val durCol = if (videos) c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION) else -1
            while (c.moveToNext() && out.size < LIMIT) {
                val id = c.getLong(idCol)
                val dur = if (videos) c.getLong(durCol) else 0L
                if (videos && dur <= 0L) continue
                out += MediaAsset(id, ContentUris.withAppendedId(collection, id), videos, dur)
            }
        }
        return out
    }
}
