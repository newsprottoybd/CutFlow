package com.clipforge.editor.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

data class AudioAsset(val uri: Uri, val name: String, val durationMs: Long)

object AudioRepository {
    /** Music / recordings stored on the device (MediaStore.Audio). */
    fun load(context: Context): List<AudioAsset> {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DURATION,
        )
        val out = ArrayList<AudioAsset>()
        context.contentResolver.query(
            collection, projection, "${MediaStore.Audio.Media.DURATION} > 500", null,
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { c ->
            val id = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val name = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val dur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            while (c.moveToNext() && out.size < 500) {
                out += AudioAsset(
                    ContentUris.withAppendedId(collection, c.getLong(id)),
                    (c.getString(name) ?: "Audio").substringBeforeLast('.'),
                    c.getLong(dur),
                )
            }
        }
        return out
    }
}
