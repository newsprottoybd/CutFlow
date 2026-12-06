package com.clipforge.editor.ui.editor

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.clipforge.editor.data.AudioItem

/**
 * Plays the audio lane during preview. One lightweight ExoPlayer per audio item;
 * [sync] is called on every playhead tick and starts/stops items as the playhead enters/leaves them.
 */
@UnstableApi
class AudioPreview(private val context: Context) {
    private val players = HashMap<Long, ExoPlayer>()
    private val sources = HashMap<Long, AudioItem>()

    fun sync(items: List<AudioItem>, playheadMs: Long, playing: Boolean) {
        // drop players for removed / changed items
        val ids = items.map { it.id }.toSet()
        players.keys.toList().forEach { id ->
            val changed = sources[id]?.let { old -> items.firstOrNull { it.id == id }?.let { n -> n.uri != old.uri || n.inMs != old.inMs || n.outMs != old.outMs } } ?: true
            if (id !in ids || changed) release(id)
        }
        for (item in items) {
            val p = players.getOrPut(item.id) { create(item) }
            sources[item.id] = item
            p.volume = item.volume
            val inRange = playheadMs >= item.startMs && playheadMs < item.endMs
            if (playing && inRange) {
                if (!p.isPlaying) {
                    p.seekTo(playheadMs - item.startMs)
                    p.play()
                }
            } else if (p.isPlaying || p.playWhenReady) {
                p.pause()
            }
        }
    }

    fun pauseAll() = players.values.forEach { it.pause() }

    fun release() {
        players.values.forEach { it.release() }
        players.clear(); sources.clear()
    }

    private fun release(id: Long) {
        players.remove(id)?.release()
        sources.remove(id)
    }

    private fun create(item: AudioItem): ExoPlayer = ExoPlayer.Builder(context).build().apply {
        setMediaItem(
            MediaItem.Builder().setUri(item.uri).setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(item.inMs).setEndPositionMs(item.outMs).build()
            ).build()
        )
        playWhenReady = false
        prepare()
    }
}
