package com.clipforge.editor.data

import android.net.Uri

/** An item found in the device gallery. */
data class MediaAsset(
    val id: Long,
    val uri: Uri,
    val isVideo: Boolean,
    val durationMs: Long,
)

/**
 * A segment on the main track. For videos [inMs]..[outMs] is the used range of the source.
 * For photos only [durationMs] matters (inMs is always 0).
 */
data class Clip(
    val id: Long,
    val uri: Uri,
    val isVideo: Boolean,
    val sourceMs: Long,
    val inMs: Long,
    val outMs: Long,
    val speed: Float = 1f,   // videos only, 0.25..4
    val volume: Float = 1f,  // 0..1 (0 = muted)
    val rotation: Int = 0,   // 0, 90, 180, 270 (clockwise)
) {
    /** Length of the used source range. */
    val spanMs: Long get() = outMs - inMs

    /** Length on the timeline (source span divided by speed; photos ignore speed). */
    val durationMs: Long get() = if (isVideo) (spanMs / speed).toLong().coerceAtLeast(1L) else spanMs
}

/** An audio segment placed on the audio lane. [startMs] is its timeline position. */
data class AudioItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val inMs: Long,
    val outMs: Long,
    val startMs: Long,
    val volume: Float = 1f,
) {
    val durationMs: Long get() = outMs - inMs
    val endMs: Long get() = startMs + durationMs
}

data class TextItem(
    val id: Long,
    val text: String,
    val startMs: Long,
    val durationMs: Long,
)

data class Timeline(
    val clips: List<Clip> = emptyList(),
    val texts: List<TextItem> = emptyList(),
    val audios: List<AudioItem> = emptyList(),
) {
    val totalMs: Long get() = clips.sumOf { it.durationMs }
}

data class Draft(
    val id: Long,
    val timeline: Timeline,
    val thumb: Uri?,
)
