package com.clipforge.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.clipforge.editor.data.Clip
import com.clipforge.editor.data.EditorViewModel
import com.clipforge.editor.ui.components.*
import com.clipforge.editor.ui.theme.CF
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
private fun Clip.toMediaItem(): MediaItem {
    val b = MediaItem.Builder().setUri(uri)
    if (isVideo) {
        b.setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(inMs).setEndPositionMs(outMs).build()
        )
    } else {
        b.setImageDurationMs(durationMs)
    }
    return b.build()
}

@OptIn(UnstableApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    vm: EditorViewModel,
    onClose: () -> Unit,
    onAddMedia: () -> Unit,
    onExport: () -> Unit,
) {
    val ctx = LocalContext.current
    val player = remember { ExoPlayer.Builder(ctx).build().apply { playWhenReady = false } }
    var isPlaying by remember { mutableStateOf(false) }
    var level by remember { mutableStateOf(ToolLevel.ROOT) }
    var feature by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var showTransitions by remember { mutableStateOf(false) }
    var textEditor by remember { mutableStateOf<Long?>(null) } // -1 = new text, otherwise item id
    var resMenu by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<String?>(null) } // volume | speed | sounds | record
    val audioPreview = remember { AudioPreview(ctx) }

    val timeline = vm.timeline
    val clips = timeline.clips

    // per-clip volume and speed for the clip that is currently under the playhead
    fun applyClipParams(index: Int) {
        val c = vm.timeline.clips.getOrNull(index) ?: return
        player.volume = c.volume
        player.playbackParameters = PlaybackParameters(if (c.isVideo) c.speed else 1f, 1f)
    }

    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                applyClipParams(player.currentMediaItemIndex)
            }
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    player.pause()
                    audioPreview.pauseAll()
                    player.seekTo(0, 0)
                    vm.playheadMs = 0
                }
            }
        }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release(); audioPreview.release() }
    }

    fun seekGlobal(ms: Long) {
        val target = ms.coerceIn(0L, vm.timeline.totalMs)
        vm.playheadMs = target
        val loc = vm.locate(target) ?: return
        if (player.mediaItemCount > loc.first) {
            applyClipParams(loc.first)
            val c = vm.timeline.clips[loc.first]
            // timeline offset -> source offset (speed)
            player.seekTo(loc.first, if (c.isVideo) (loc.second * c.speed).toLong() else loc.second)
        }
    }

    // rebuild playlist when the timeline changes (also covers volume/speed edits)
    LaunchedEffect(clips) {
        if (clips.isEmpty()) {
            player.clearMediaItems()
        } else {
            player.setMediaItems(clips.map { it.toMediaItem() })
            player.prepare()
            seekGlobal(vm.playheadMs)
        }
    }

    // playhead follows playback
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            val idx = player.currentMediaItemIndex
            val before = vm.timeline.clips.take(idx).sumOf { it.durationMs }
            val c = vm.timeline.clips.getOrNull(idx)
            val speed = if (c != null && c.isVideo) c.speed else 1f
            vm.playheadMs = before + (player.currentPosition.coerceAtLeast(0L) / speed).toLong()
            audioPreview.sync(vm.timeline.audios, vm.playheadMs, true)
            delay(33)
        }
        audioPreview.pauseAll()
    }

    // autosave: shortly after every change, and when the editor is left in any way
    LaunchedEffect(timeline) { delay(1500); vm.saveDraft() }
    DisposableEffect(Unit) { onDispose { vm.saveDraft() } }

    LaunchedEffect(vm.message) {
        if (vm.message != null) { delay(1800); vm.message = null }
    }

    val activeLevel = when {
        vm.selectedTextId != null -> ToolLevel.TEXT_SELECTED
        vm.selectedAudioId != null -> ToolLevel.AUDIO_SELECTED
        vm.selectedClipId != null -> ToolLevel.EDIT
        else -> level
    }

    fun back() {
        vm.clearSelection()
        level = ToolLevel.ROOT
    }

    BackHandler(enabled = activeLevel != ToolLevel.ROOT) { back() }

    fun onTool(t: Tool) {
        t.opens?.let { level = it; return }
        if (t.phase > 1) { feature = t.label to t.phase; return }
        when (t.id) {
            "split" -> vm.split()
            "trim_start" -> vm.trimStart()
            "trim_end" -> vm.trimEnd()
            "delete" -> vm.delete()
            "duplicate" -> vm.duplicate()
            "add_text" -> textEditor = -1L
            "edit_text" -> vm.selectedTextId?.let { textEditor = it }
            "volume" -> if (vm.selectedClip() != null || vm.selectedAudio() != null) sheet = "volume"
                else vm.toast("Select a clip or audio first")
            "speed" -> if (vm.selectedClip()?.isVideo == true) sheet = "speed"
                else vm.toast("Select a video clip first")
            "extract" -> vm.extractAudio()
            "sounds" -> sheet = "sounds"
            "record" -> sheet = "record"
            "audio_split" -> vm.splitAudio()
            "rotate" -> vm.rotate()
        }
    }

    Column(Modifier.fillMaxSize().background(CF.Bg).statusBarsPadding()) {
        // ----- top bar -----
        Row(
            Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close") }
            IconButton(onClick = { feature = "Search" to 3 }) { Icon(Icons.Outlined.Search, "Search") }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.clip(RoundedCornerShape(8.dp)).background(CF.Panel)
                    .clickable { feature = "Pro features" to 4 }.padding(8.dp),
            ) { Icon(Icons.Outlined.Diamond, "Pro", tint = CF.Gem, modifier = Modifier.size(16.dp)) }
            Spacer(Modifier.width(8.dp))
            Box {
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp)).background(CF.Panel)
                        .clickable { resMenu = true }.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(resLabel(vm.exportHeight), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Filled.ArrowDropDown, null, modifier = Modifier.size(16.dp))
                }
                DropdownMenu(expanded = resMenu, onDismissRequest = { resMenu = false }) {
                    listOf(480, 720, 1080, 1440, 2160).forEach { h ->
                        DropdownMenuItem(
                            text = { Text(resLabel(h)) },
                            onClick = { vm.exportHeight = h; resMenu = false },
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    if (clips.isEmpty()) vm.toast("Add a clip before exporting")
                    else { player.pause(); onExport() }
                },
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CF.Accent, contentColor = Color.Black),
            ) { Text("Export", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        }

        // ----- preview -----
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)) {
                // rotation of the clip under the playhead (approximation: assumes a 16:9 frame)
                val rotation = vm.locate(vm.playheadMs)?.first?.let { clips.getOrNull(it)?.rotation } ?: 0
                val turned = rotation == 90 || rotation == 270
                AndroidView(
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        rotationZ = rotation.toFloat()
                        val sc = if (turned) 9f / 16f else 1f
                        scaleX = sc; scaleY = sc
                    },
                    factory = { c ->
                        PlayerView(c).apply {
                            useController = false
                            this.player = player
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                        }
                    },
                )
                timeline.texts.filter { vm.playheadMs >= it.startMs && vm.playheadMs < it.startMs + it.durationMs }
                    .forEach {
                        Text(
                            it.text, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        )
                    }
                if (clips.isEmpty()) {
                    Text("Tap + to add media", color = CF.TextSecondary, fontSize = 13.sp,
                        modifier = Modifier.align(Alignment.Center))
                }
            }
            vm.message?.let {
                Text(
                    it, fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                        .background(Color(0xCC000000), RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }

        // ----- playback row -----
        Box(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 6.dp)) {
            IconButton(onClick = { feature = "Fullscreen preview" to 2 }, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.Outlined.Fullscreen, "Fullscreen", modifier = Modifier.size(20.dp))
            }
            IconButton(
                onClick = {
                    if (clips.isEmpty()) return@IconButton
                    if (isPlaying) player.pause() else {
                        if (vm.playheadMs >= vm.timeline.totalMs) seekGlobal(0)
                        player.play()
                    }
                },
                modifier = Modifier.align(Alignment.Center),
            ) {
                Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play/Pause")
            }
            Row(Modifier.align(Alignment.CenterEnd)) {
                IconButton(onClick = { feature = "Keyframes" to 3 }) {
                    Icon(Icons.Outlined.Diamond, "Keyframe", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { vm.undo() }, enabled = vm.canUndo) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, "Undo", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { vm.redo() }, enabled = vm.canRedo) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, "Redo", modifier = Modifier.size(20.dp))
                }
            }
        }

        // ----- timeline -----
        TimelinePanel(
            timeline = timeline,
            playheadMs = vm.playheadMs,
            selectedClipId = vm.selectedClipId,
            selectedTextId = vm.selectedTextId,
            selectedAudioId = vm.selectedAudioId,
            muted = vm.allMuted(),
            onSeek = { if (isPlaying) player.pause(); seekGlobal(it) },
            onSelectClip = { id -> if (vm.selectedClipId == id) back() else vm.selectClip(id) },
            onSelectText = { id -> if (vm.selectedTextId == id) back() else vm.selectText(id) },
            onSelectAudio = { id -> if (vm.selectedAudioId == id) back() else vm.selectAudio(id) },
            onToggleMute = { vm.toggleMuteAll() },
            onAddAudio = { sheet = "sounds" },
            onAddMedia = onAddMedia,
            onAddText = { textEditor = -1L },
            onTransition = { showTransitions = true },
            onPlaceholder = { n, p -> feature = n to p },
            modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(6.dp))

        // ----- bottom toolbar -----
        EditorToolbar(
            tools = Tools.forLevel(activeLevel),
            showBack = activeLevel != ToolLevel.ROOT,
            onBack = ::back,
            onTool = ::onTool,
        )
    }

    when (sheet) {
        "volume" -> {
            val c = vm.selectedClip(); val a = vm.selectedAudio()
            VolumeSheet(
                title = if (a != null) "Audio volume" else "Clip volume",
                initial = a?.volume ?: c?.volume ?: 1f,
                onDone = { vm.setVolume(it); sheet = null },
                onDismiss = { sheet = null },
            )
        }
        "speed" -> vm.selectedClip()?.let { c ->
            SpeedSheet(
                initial = c.speed, sourceSpanMs = c.spanMs,
                onDone = { vm.setSpeed(it); sheet = null },
                onDismiss = { sheet = null },
            )
        }
        "sounds" -> SoundsSheet(
            onPick = { vm.addAudio(it.uri, it.name, it.durationMs); sheet = null },
            onDismiss = { sheet = null },
        )
        "record" -> RecordSheet(
            onRecorded = { f, ms -> vm.addAudio(f.toUri(), "Recording", ms); sheet = null },
            onDismiss = { sheet = null },
        )
    }
    feature?.let { (n, p) -> FeatureSheet(n, p) { feature = null } }
    if (showTransitions) TransitionSheet { showTransitions = false }
    textEditor?.let { id ->
        val initial = timeline.texts.firstOrNull { it.id == id }?.text ?: ""
        TextEditorSheet(
            initial = initial,
            onDone = { text -> if (id == -1L) vm.addText(text) else vm.updateText(id, text); textEditor = null },
            onDismiss = { textEditor = null },
        )
    }
}

private fun resLabel(h: Int) = when (h) {
    480 -> "480p"
    720 -> "720p"
    1080 -> "1080p"
    1440 -> "2K"
    else -> "4K"
}
