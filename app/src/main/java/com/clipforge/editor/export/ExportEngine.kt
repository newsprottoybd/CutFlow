package com.clipforge.editor.export

import android.content.ContentValues
import android.content.Context
import android.media.MediaExtractor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import androidx.core.net.toUri
import androidx.media3.common.Effect
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.clipforge.editor.data.AudioItem
import com.clipforge.editor.data.Clip
import com.clipforge.editor.data.TextItem
import com.clipforge.editor.data.Timeline
import com.google.common.collect.ImmutableList
import java.io.File

/**
 * Renders a [Timeline] to an MP4 with Media3 Transformer.
 * Must be started from the main thread.
 */
@UnstableApi
class ExportEngine(private val context: Context) {

    interface Listener {
        fun onProgress(fraction: Float)
        fun onDone(uri: Uri)
        fun onError(message: String)
    }

    private val main = Handler(Looper.getMainLooper())
    private var transformer: Transformer? = null
    private var running = false
    private var outFile: File? = null

    fun start(timeline: Timeline, height: Int, listener: Listener) {
        if (timeline.clips.isEmpty()) { listener.onError("Nothing to export"); return }

        // Photos have no audio track, and Transformer needs every item of a sequence to agree.
        // So when photos and videos are mixed, the main sequence is video-only and the clips' own
        // audio goes into a separate audio sequence (silence stands in for photos).
        val mixed = timeline.clips.any { !it.isVideo } && timeline.clips.any { it.isVideo }
        val videoSequence = EditedMediaItemSequence(timeline.clips.map { clipItem(it, keepAudio = !mixed) })
        val audioSequences =
            (if (mixed) listOf(clipAudioSequence(timeline)) else emptyList()) + buildAudioSequences(timeline)

        val videoEffects = ArrayList<Effect>()
        videoEffects += Presentation.createForHeight(height)
        if (timeline.texts.isNotEmpty()) {
            videoEffects += OverlayEffect(ImmutableList.copyOf(timeline.texts.map<TextItem, TextureOverlay> { timedText(it) }))
        }

        val composition = Composition.Builder(*(listOf(videoSequence) + audioSequences).toTypedArray())
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val file = File(context.cacheDir, "export_${System.currentTimeMillis()}.mp4").also { outFile = it }
        val t = Transformer.Builder(context)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    running = false
                    try { listener.onDone(saveToGallery(file)) }
                    catch (e: Exception) { listener.onError(e.message ?: "Could not save file") }
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    running = false
                    listener.onError(exportException.message ?: "Export failed")
                }
            })
            .build()
        transformer = t
        running = true
        t.start(composition, file.absolutePath)
        poll(t, listener)
    }

    fun cancel() {
        running = false
        transformer?.cancel()
        outFile?.delete()
    }

    private fun poll(t: Transformer, listener: Listener) {
        if (!running) return
        val holder = ProgressHolder()
        if (t.getProgress(holder) != Transformer.PROGRESS_STATE_NOT_STARTED) {
            listener.onProgress(holder.progress / 100f)
        }
        main.postDelayed({ poll(t, listener) }, 300)
    }

    private fun clipMediaItem(c: Clip): MediaItem = MediaItem.Builder().setUri(c.uri).apply {
        if (c.isVideo) setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(c.inMs).setEndPositionMs(c.outMs).build()
        )
    }.build()

    private fun speedAudio(c: Clip): List<AudioProcessor> {
        val fx = ArrayList<AudioProcessor>()
        if (c.isVideo && c.speed != 1f) fx += SonicAudioProcessor().apply { setSpeed(c.speed); setPitch(1f) }
        if (c.volume != 1f) fx += GainAudioProcessor(c.volume)
        return fx
    }

    /** One main-track item: picture (speed, rotation) and, if [keepAudio], its own sound (speed, volume). */
    private fun clipItem(c: Clip, keepAudio: Boolean): EditedMediaItem =
        EditedMediaItem.Builder(clipMediaItem(c)).apply {
            if (!c.isVideo) { setDurationUs(c.durationMs * 1000L); setFrameRate(30) }
            val videoFx = ArrayList<Effect>()
            if (c.isVideo && c.speed != 1f) videoFx += SpeedChangeEffect(c.speed)
            if (c.rotation != 0) {
                // Media3 rotates counter-clockwise; our rotation is clockwise
                videoFx += ScaleAndRotateTransformation.Builder().setRotationDegrees(-c.rotation.toFloat()).build()
            }
            val audioFx = if (keepAudio) speedAudio(c) else emptyList()
            if (!keepAudio) setRemoveAudio(true)
            if (audioFx.isNotEmpty() || videoFx.isNotEmpty()) setEffects(Effects(audioFx, videoFx))
        }.build()

    /** Audio-only twin of the main track, same order and lengths; silent where a clip has no sound. */
    private fun clipAudioSequence(timeline: Timeline): EditedMediaItemSequence {
        val items = timeline.clips.map { c ->
            if (c.isVideo && hasAudioTrack(c.uri)) {
                EditedMediaItem.Builder(clipMediaItem(c)).apply {
                    setRemoveVideo(true)
                    val fx = speedAudio(c)
                    if (fx.isNotEmpty()) setEffects(Effects(fx, emptyList()))
                }.build()
            } else silence(c.durationMs)
        }
        return EditedMediaItemSequence(items)
    }

    private fun hasAudioTrack(uri: Uri): Boolean {
        val ex = MediaExtractor()
        return try {
            ex.setDataSource(context, uri, null)
            (0 until ex.trackCount).any { ex.getTrackFormat(it).getString("mime")?.startsWith("audio/") == true }
        } catch (e: Exception) {
            false
        } finally {
            ex.release()
        }
    }

    /**
     * Turns the audio lane into audio-only sequences. Items that overlap go to separate sequences
     * (Transformer mixes sequences); gaps are filled with silent WAV files.
     */
    private fun buildAudioSequences(timeline: Timeline): List<EditedMediaItemSequence> {
        val total = timeline.totalMs
        val clamped = timeline.audios.mapNotNull { a ->
            if (a.startMs >= total) null
            else a.copy(outMs = a.inMs + minOf(a.durationMs, total - a.startMs))
        }.sortedBy { it.startMs }
        if (clamped.isEmpty()) return emptyList()

        val lanes = ArrayList<MutableList<AudioItem>>()
        for (a in clamped) {
            val lane = lanes.firstOrNull { it.last().endMs <= a.startMs }
            if (lane != null) lane += a else lanes += mutableListOf(a)
        }
        return lanes.map { lane ->
            val items = ArrayList<EditedMediaItem>()
            var cursor = 0L
            for (a in lane) {
                val gap = a.startMs - cursor
                if (gap >= 50L) items += silence(gap)
                val mi = MediaItem.Builder().setUri(a.uri).setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(a.inMs).setEndPositionMs(a.outMs).build()
                ).build()
                items += EditedMediaItem.Builder(mi).apply {
                    setRemoveVideo(true)
                    if (a.volume != 1f) setEffects(Effects(listOf(GainAudioProcessor(a.volume)), emptyList()))
                }.build()
                cursor = a.endMs
            }
            EditedMediaItemSequence(items)
        }
    }

    private fun silence(ms: Long): EditedMediaItem {
        val f = File(context.cacheDir, "silence_${ms}_${System.nanoTime()}.wav")
        SilentWav.create(f, ms)
        return EditedMediaItem.Builder(MediaItem.fromUri(f.toUri())).setRemoveVideo(true).build()
    }

    /** Text that only appears between start and end of its timeline item. */
    private fun timedText(item: TextItem): TextOverlay {
        val startUs = item.startMs * 1000L
        val endUs = (item.startMs + item.durationMs) * 1000L
        return object : TextOverlay() {
            override fun getText(presentationTimeUs: Long): SpannableString {
                val visible = presentationTimeUs in startUs until endUs
                val s = SpannableString(if (visible) item.text else "")
                if (visible) {
                    s.setSpan(ForegroundColorSpan(android.graphics.Color.WHITE), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    s.setSpan(AbsoluteSizeSpan(64), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                return s
            }
        }
    }

    private fun saveToGallery(file: File): Uri {
        val name = "ClipForge_${System.currentTimeMillis()}.mp4"
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/ClipForge")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create gallery entry")
            resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            file.delete()
            return uri
        }
        // API 26-28: keep in app-specific storage (no write permission needed)
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        val dest = File(dir, name)
        file.copyTo(dest, overwrite = true)
        file.delete()
        return Uri.fromFile(dest)
    }
}
