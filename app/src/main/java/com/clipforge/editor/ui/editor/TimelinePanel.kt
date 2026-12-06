package com.clipforge.editor.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.clipforge.editor.data.Clip
import com.clipforge.editor.data.Timeline
import com.clipforge.editor.ui.theme.CF
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Timeline zoom: dp per millisecond (50 dp per second). */
private const val DP_PER_MS = 0.05f
private val RULER_H = 22.dp
private val TRACK_H = 56.dp
private val LANE_H = 28.dp

fun fmtTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(s / 60, s % 60)
}

/**
 * CapCut-style timeline: the playhead is fixed in the centre and the tracks scroll under it.
 * Scrolling by hand seeks; playback scrolls the content automatically.
 */
@Composable
fun TimelinePanel(
    timeline: Timeline,
    playheadMs: Long,
    selectedClipId: Long?,
    selectedTextId: Long?,
    selectedAudioId: Long?,
    muted: Boolean,
    onSeek: (Long) -> Unit,
    onSelectClip: (Long) -> Unit,
    onSelectText: (Long) -> Unit,
    onSelectAudio: (Long) -> Unit,
    onToggleMute: () -> Unit,
    onAddAudio: () -> Unit,
    onAddMedia: () -> Unit,
    onAddText: () -> Unit,
    onTransition: () -> Unit,
    onPlaceholder: (String, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val pxPerMs = with(density) { DP_PER_MS.dp.toPx() }
    val half = (LocalConfiguration.current.screenWidthDp / 2).dp
    val scroll = rememberScrollState()
    val dragged by scroll.interactionSource.collectIsDraggedAsState()
    val total = timeline.totalMs

    val seek by rememberUpdatedState(onSeek)
    val playhead by rememberUpdatedState(playheadMs)
    val totalNow by rememberUpdatedState(total)
    val programmatic = remember { BooleanArray(1) }

    // user scroll -> seek
    LaunchedEffect(scroll, pxPerMs) {
        snapshotFlow { scroll.value }.collect { v ->
            if (scroll.isScrollInProgress && !programmatic[0]) {
                val ms = (v / pxPerMs).toLong().coerceIn(0L, totalNow)
                if (abs(ms - playhead) > 30) seek(ms)
            }
        }
    }
    // playhead -> scroll
    LaunchedEffect(playheadMs, total) {
        val busy = dragged || (scroll.isScrollInProgress && !programmatic[0])
        if (!busy) {
            programmatic[0] = true
            scroll.scrollTo((playheadMs * pxPerMs).roundToInt())
            programmatic[0] = false
        }
    }

    Box(modifier.fillMaxWidth().height(RULER_H + TRACK_H + LANE_H * 2 + 28.dp)) {
        // scrolled content
        Column(Modifier.horizontalScroll(scroll)) {
            // ruler
            Row(Modifier.height(RULER_H)) {
                Spacer(Modifier.width(half))
                val steps = (total / 2000).toInt() + 1
                repeat(steps) { i ->
                    Box(Modifier.width((2000 * DP_PER_MS).dp)) {
                        Text(fmtTime(i * 2000L), fontSize = 9.sp, color = CF.TextSecondary,
                            modifier = Modifier.align(Alignment.CenterStart))
                    }
                }
                Spacer(Modifier.width(half))
            }
            // main track
            Row(Modifier.height(TRACK_H), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.width(half).fillMaxHeight().padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TrackButton(
                        if (muted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                        if (muted) "Unmute" else "Mute clip",
                        onToggleMute,
                    )
                    TrackButton(Icons.Outlined.ContentCut, "AI clipper") { onPlaceholder("AI clipper", 4) }
                    TrackButton(Icons.Outlined.Edit, "Cover") { onPlaceholder("Cover", 3) }
                }
                timeline.clips.forEachIndexed { i, c ->
                    ClipTile(
                        clip = c,
                        selected = c.id == selectedClipId,
                        showTransition = i < timeline.clips.lastIndex,
                        onClick = { onSelectClip(c.id) },
                        onTransition = onTransition,
                    )
                }
                Spacer(Modifier.width(half))
            }
            Spacer(Modifier.height(8.dp))
            // audio lane
            Row(Modifier.height(LANE_H)) {
                Spacer(Modifier.width(half))
                Box(Modifier.width(maxOf((total * DP_PER_MS).dp, 140.dp)).fillMaxHeight()) {
                    Box(
                        Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)).background(CF.Panel)
                            .clickable(onClick = onAddAudio).padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) { Text("+ Add audio", fontSize = 10.sp, color = CF.TextSecondary) }
                    timeline.audios.forEach { a ->
                        val sel = a.id == selectedAudioId
                        Row(
                            Modifier.offset(x = (a.startMs * DP_PER_MS).dp)
                                .width((a.durationMs * DP_PER_MS).dp).fillMaxHeight()
                                .clip(RoundedCornerShape(4.dp)).background(Color(0xFF1C8C88))
                                .then(if (sel) Modifier.border(BorderStroke(2.dp, Color.White), RoundedCornerShape(4.dp)) else Modifier)
                                .clickable { onSelectAudio(a.id) }.padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.MusicNote, null, tint = Color.White, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(a.name, fontSize = 10.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.width(half))
            }
            Spacer(Modifier.height(6.dp))
            // text lane
            Row(Modifier.height(LANE_H)) {
                Spacer(Modifier.width(half))
                Box(Modifier.width(maxOf((total * DP_PER_MS).dp, 140.dp)).fillMaxHeight()) {
                    Box(
                        Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)).background(CF.Panel)
                            .clickable(onClick = onAddText).padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) { Text("+ Add text", fontSize = 10.sp, color = CF.TextSecondary) }
                    timeline.texts.forEach { t ->
                        val sel = t.id == selectedTextId
                        Box(
                            Modifier.offset(x = (t.startMs * DP_PER_MS).dp)
                                .width((t.durationMs * DP_PER_MS).dp).fillMaxHeight()
                                .clip(RoundedCornerShape(4.dp)).background(CF.TextClip)
                                .then(if (sel) Modifier.border(BorderStroke(2.dp, Color.White), RoundedCornerShape(4.dp)) else Modifier)
                                .clickable { onSelectText(t.id) }.padding(horizontal = 6.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(t.text, fontSize = 10.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.width(half))
            }
        }

        // fixed overlays
        Text(
            "${fmtTime(playheadMs)} / ${fmtTime(total)}", fontSize = 9.sp, color = CF.TextSecondary,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 8.dp, top = 5.dp)
                .background(CF.Bg).padding(end = 6.dp),
        )
        Column(
            Modifier.align(Alignment.BottomStart).padding(bottom = 6.dp).background(CF.Bg.copy(alpha = 0.85f)),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LaneIcon(Icons.Outlined.MusicNote)
            LaneIcon(Icons.Outlined.TextFields)
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(top = RULER_H + 10.dp, end = 8.dp)
                .size(36.dp).clip(RoundedCornerShape(8.dp)).background(Color.White)
                .clickable(onClick = onAddMedia),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Add, "Add media", tint = Color.Black) }
        Box(Modifier.align(Alignment.TopCenter).width(2.dp).fillMaxHeight().background(Color.White))
    }
}

@Composable
private fun LaneIcon(icon: ImageVector) {
    Box(Modifier.size(width = 30.dp, height = LANE_H).clip(RoundedCornerShape(6.dp)).background(CF.Panel),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = CF.TextSecondary, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun TrackButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.size(width = 40.dp, height = 44.dp).clip(RoundedCornerShape(8.dp))
            .background(CF.Panel).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(15.dp))
        Text(label, fontSize = 6.sp, color = CF.TextSecondary, maxLines = 1)
    }
}

@Composable
private fun ClipTile(
    clip: Clip,
    selected: Boolean,
    showTransition: Boolean,
    onClick: () -> Unit,
    onTransition: () -> Unit,
) {
    val ctx = LocalContext.current
    val width: Dp = (clip.durationMs * DP_PER_MS).dp
    // keep the number of decoded thumbnails bounded for long clips
    val tileW = maxOf(56f, width.value / 20f)
    val tiles = ceil(width.value / tileW).toInt().coerceAtLeast(1)

    Box(Modifier.width(width).height(TRACK_H)) {
        Row(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick)) {
            repeat(tiles) { i ->
                val frameMs = clip.inMs + (i * tileW / DP_PER_MS).toLong()
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(clip.uri)
                        .apply { if (clip.isVideo) videoFrameMillis(frameMs) }
                        .build(),
                    contentDescription = null,
                    modifier = Modifier.width(tileW.dp).fillMaxHeight(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Text(
            fmtTime(clip.durationMs) + (if (clip.isVideo && clip.speed != 1f) "  ${clip.speed}x" else "") +
                (if (clip.volume == 0f) "  🔇" else "") +
                (if (clip.rotation != 0) "  ⟳${clip.rotation}°" else ""),
            fontSize = 8.sp, color = Color.White,
            modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
                .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(3.dp)).padding(horizontal = 3.dp),
        )
        if (selected) {
            Box(Modifier.fillMaxSize().border(BorderStroke(2.dp, Color.White), RoundedCornerShape(6.dp)))
            Handle(Modifier.align(Alignment.CenterStart))
            Handle(Modifier.align(Alignment.CenterEnd))
        }
        if (showTransition) {
            Box(
                Modifier.align(Alignment.CenterEnd).offset(x = 10.dp).size(20.dp)
                    .clip(RoundedCornerShape(5.dp)).background(Color.White)
                    .clickable(onClick = onTransition),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.width(2.dp).height(10.dp).background(Color.Black)) }
        }
    }
}

@Composable
private fun Handle(modifier: Modifier) {
    Box(modifier.width(10.dp).fillMaxHeight().background(Color.White, RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center) {
        Box(Modifier.width(2.dp).height(16.dp).background(Color.Gray))
    }
}
