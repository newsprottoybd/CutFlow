package com.clipforge.editor.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Saves drafts as one small JSON file in app storage (survives app restarts). */
class DraftStore(context: Context) {
    private val file = File(context.filesDir, "drafts.json")

    fun load(): List<Draft> = try {
        if (!file.exists()) emptyList()
        else {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { draftFrom(arr.getJSONObject(it)) }
        }
    } catch (e: Exception) {
        emptyList() // corrupt file: start fresh rather than crash
    }

    fun save(drafts: List<Draft>) {
        try {
            val arr = JSONArray()
            drafts.forEach { arr.put(draftTo(it)) }
            val tmp = File(file.parentFile, "drafts.json.tmp")
            tmp.writeText(arr.toString())
            tmp.renameTo(file)
        } catch (_: Exception) { /* best effort */ }
    }

    // ---- json mapping ----

    private fun draftTo(d: Draft) = JSONObject().apply {
        put("id", d.id)
        put("thumb", d.thumb?.toString() ?: JSONObject.NULL)
        put("clips", JSONArray().also { a ->
            d.timeline.clips.forEach { c ->
                a.put(JSONObject().apply {
                    put("id", c.id); put("uri", c.uri.toString()); put("isVideo", c.isVideo)
                    put("sourceMs", c.sourceMs); put("inMs", c.inMs); put("outMs", c.outMs)
                    put("speed", c.speed.toDouble()); put("volume", c.volume.toDouble()); put("rotation", c.rotation)
                })
            }
        })
        put("texts", JSONArray().also { a ->
            d.timeline.texts.forEach { t ->
                a.put(JSONObject().apply {
                    put("id", t.id); put("text", t.text); put("startMs", t.startMs); put("durationMs", t.durationMs)
                })
            }
        })
        put("audios", JSONArray().also { a ->
            d.timeline.audios.forEach { x ->
                a.put(JSONObject().apply {
                    put("id", x.id); put("uri", x.uri.toString()); put("name", x.name)
                    put("inMs", x.inMs); put("outMs", x.outMs); put("startMs", x.startMs)
                    put("volume", x.volume.toDouble())
                })
            }
        })
    }

    private fun draftFrom(o: JSONObject): Draft {
        val clips = o.getJSONArray("clips").let { a ->
            (0 until a.length()).map {
                val c = a.getJSONObject(it)
                Clip(
                    c.getLong("id"), Uri.parse(c.getString("uri")), c.getBoolean("isVideo"),
                    c.getLong("sourceMs"), c.getLong("inMs"), c.getLong("outMs"),
                    c.optDouble("speed", 1.0).toFloat(), c.optDouble("volume", 1.0).toFloat(), c.optInt("rotation", 0),
                )
            }
        }
        val texts = o.getJSONArray("texts").let { a ->
            (0 until a.length()).map {
                val t = a.getJSONObject(it)
                TextItem(t.getLong("id"), t.getString("text"), t.getLong("startMs"), t.getLong("durationMs"))
            }
        }
        val audios = o.optJSONArray("audios")?.let { a ->
            (0 until a.length()).map {
                val x = a.getJSONObject(it)
                AudioItem(
                    x.getLong("id"), Uri.parse(x.getString("uri")), x.getString("name"),
                    x.getLong("inMs"), x.getLong("outMs"), x.getLong("startMs"),
                    x.optDouble("volume", 1.0).toFloat(),
                )
            }
        } ?: emptyList()
        return Draft(
            o.getLong("id"), Timeline(clips, texts, audios),
            if (o.isNull("thumb")) null else Uri.parse(o.getString("thumb")),
        )
    }
}
