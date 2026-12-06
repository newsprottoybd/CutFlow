package com.clipforge.editor.data

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

/**
 * Single source of truth for the project being edited.
 * Every timeline edit goes through [commit], which gives undo/redo for free —
 * new features only need to produce a new [Timeline].
 */
class EditorViewModel(app: Application) : AndroidViewModel(app) {

    var timeline by mutableStateOf(Timeline()); private set
    var canUndo by mutableStateOf(false); private set
    var canRedo by mutableStateOf(false); private set

    var playheadMs by mutableLongStateOf(0L)
    var selectedClipId by mutableStateOf<Long?>(null); private set
    var selectedTextId by mutableStateOf<Long?>(null); private set
    var selectedAudioId by mutableStateOf<Long?>(null); private set
    var exportHeight by mutableIntStateOf(1080)
    var message by mutableStateOf<String?>(null)

    val drafts = mutableStateListOf<Draft>()

    private val store = DraftStore(app)

    private val undoStack = ArrayDeque<Timeline>()
    private val redoStack = ArrayDeque<Timeline>()
    private var nextId = 1L // set in init
    private var currentDraftId: Long? = null

    init {
        drafts.addAll(store.load())
        // continue ids after the highest one already used so restored drafts never collide
        nextId = (drafts.flatMap { d ->
            listOf(d.id) + d.timeline.clips.map { it.id } + d.timeline.texts.map { it.id } + d.timeline.audios.map { it.id }
        }.maxOrNull() ?: 0L) + 1L
    }

    // ---------- project lifecycle ----------

    fun newProject() = reset(Timeline(), null)

    fun openDraft(d: Draft) = reset(d.timeline, d.id)

    fun saveDraft() {
        if (timeline.clips.isEmpty()) return
        val id = currentDraftId ?: nextId++.also { currentDraftId = it }
        val draft = Draft(id, timeline, timeline.clips.first().uri)
        val i = drafts.indexOfFirst { it.id == id }
        if (i >= 0) drafts[i] = draft else drafts.add(0, draft)
        store.save(drafts.toList())
    }

    fun deleteDraft(id: Long) {
        drafts.removeAll { it.id == id }
        if (currentDraftId == id) currentDraftId = null
        store.save(drafts.toList())
    }

    private fun reset(t: Timeline, draftId: Long?) {
        timeline = t
        currentDraftId = draftId
        undoStack.clear(); redoStack.clear()
        playheadMs = 0L
        selectedClipId = null; selectedTextId = null; selectedAudioId = null
        refreshFlags()
    }

    // ---------- undo / redo ----------

    private fun commit(new: Timeline) {
        undoStack.addLast(timeline)
        redoStack.clear()
        timeline = new
        afterChange()
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(timeline)
        timeline = prev
        afterChange()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(timeline)
        timeline = next
        afterChange()
    }

    private fun afterChange() {
        if (timeline.clips.none { it.id == selectedClipId }) selectedClipId = null
        if (timeline.texts.none { it.id == selectedTextId }) selectedTextId = null
        if (timeline.audios.none { it.id == selectedAudioId }) selectedAudioId = null
        playheadMs = playheadMs.coerceIn(0L, timeline.totalMs)
        refreshFlags()
    }

    private fun refreshFlags() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    // ---------- selection ----------

    fun selectClip(id: Long?) { selectedClipId = id; selectedTextId = null; selectedAudioId = null }
    fun selectText(id: Long?) { selectedTextId = id; selectedClipId = null; selectedAudioId = null }
    fun selectAudio(id: Long?) { selectedAudioId = id; selectedClipId = null; selectedTextId = null }
    fun clearSelection() { selectedClipId = null; selectedTextId = null; selectedAudioId = null }

    fun toast(msg: String) { message = msg }

    // ---------- media ----------

    fun addAssets(list: List<MediaAsset>) {
        if (list.isEmpty()) return
        val new = list.map { a ->
            val d = if (a.isVideo) a.durationMs.coerceAtLeast(100L) else PHOTO_MS
            Clip(nextId++, a.uri, a.isVideo, d, 0L, d)
        }
        commit(timeline.copy(clips = timeline.clips + new))
    }

    /** Returns (clip index, offset inside that clip) for a timeline position. */
    fun locate(ms: Long): Pair<Int, Long>? {
        val clips = timeline.clips
        if (clips.isEmpty()) return null
        var acc = 0L
        for ((i, c) in clips.withIndex()) {
            if (ms < acc + c.durationMs || i == clips.lastIndex) {
                return i to (ms - acc).coerceIn(0L, c.durationMs)
            }
            acc += c.durationMs
        }
        return null
    }

    private fun clipStart(index: Int): Long = timeline.clips.take(index).sumOf { it.durationMs }

    // ---------- edit tools ----------

    fun split() {
        val (idx, off) = locate(playheadMs) ?: return toast("Add a clip first")
        val c = timeline.clips[idx]
        if (off < MIN_MS || c.durationMs - off < MIN_MS) return toast("Move the playhead inside a clip to split")
        val left: Clip
        val right: Clip
        if (c.isVideo) {
            val srcOff = (off * c.speed).toLong()
            left = c.copy(outMs = c.inMs + srcOff)
            right = c.copy(id = nextId++, inMs = c.inMs + srcOff)
        } else {
            left = c.copy(inMs = 0L, outMs = off)
            right = c.copy(id = nextId++, inMs = 0L, outMs = c.durationMs - off)
        }
        val list = timeline.clips.toMutableList().apply { set(idx, left); add(idx + 1, right) }
        commit(timeline.copy(clips = list))
        selectedClipId = left.id
    }

    /** Cuts away everything before the playhead in the selected (or current) clip. */
    fun trimStart() = trim(fromStart = true)

    /** Cuts away everything after the playhead in the selected (or current) clip. */
    fun trimEnd() = trim(fromStart = false)

    private fun trim(fromStart: Boolean) {
        val idx = targetClipIndex() ?: return toast("Add a clip first")
        val c = timeline.clips[idx]
        val off = playheadMs - clipStart(idx)
        if (off < MIN_MS || c.durationMs - off < MIN_MS) return toast("Move the playhead inside the clip to trim")
        val srcOff = (off * c.speed).toLong()
        val trimmed = when {
            c.isVideo && fromStart -> c.copy(inMs = c.inMs + srcOff)
            c.isVideo -> c.copy(outMs = c.inMs + srcOff)
            fromStart -> c.copy(outMs = c.durationMs - off)
            else -> c.copy(outMs = off)
        }
        val list = timeline.clips.toMutableList().apply { set(idx, trimmed) }
        commit(timeline.copy(clips = list))
        if (fromStart) playheadMs = clipStart(idx)
    }

    fun delete() {
        val textId = selectedTextId
        if (textId != null) {
            commit(timeline.copy(texts = timeline.texts.filterNot { it.id == textId }))
            return
        }
        val audioId = selectedAudioId
        if (audioId != null) {
            commit(timeline.copy(audios = timeline.audios.filterNot { it.id == audioId }))
            return
        }
        val idx = targetClipIndex(requireSelected = true) ?: return toast("Select a clip to delete")
        commit(timeline.copy(clips = timeline.clips.filterIndexed { i, _ -> i != idx }))
    }

    fun duplicate() {
        val idx = targetClipIndex(requireSelected = true) ?: return toast("Select a clip to duplicate")
        val copy = timeline.clips[idx].copy(id = nextId++)
        val list = timeline.clips.toMutableList().apply { add(idx + 1, copy) }
        commit(timeline.copy(clips = list))
    }

    private fun targetClipIndex(requireSelected: Boolean = false): Int? {
        val sel = selectedClipId
        if (sel != null) {
            val i = timeline.clips.indexOfFirst { it.id == sel }
            if (i >= 0) return i
        }
        if (requireSelected) return null
        return locate(playheadMs)?.first
    }

    // ---------- volume / speed ----------

    fun selectedClip(): Clip? = timeline.clips.firstOrNull { it.id == selectedClipId }
    fun selectedAudio(): AudioItem? = timeline.audios.firstOrNull { it.id == selectedAudioId }

    /** Sets the volume of the selected clip or audio item (0..1). */
    fun setVolume(v: Float) {
        val vol = v.coerceIn(0f, 1f)
        selectedClipId?.let { id ->
            commit(timeline.copy(clips = timeline.clips.map { if (it.id == id) it.copy(volume = vol) else it }))
            return
        }
        selectedAudioId?.let { id ->
            commit(timeline.copy(audios = timeline.audios.map { if (it.id == id) it.copy(volume = vol) else it }))
            return
        }
        toast("Select a clip or audio first")
    }

    fun toggleMute(clipId: Long) {
        val c = timeline.clips.firstOrNull { it.id == clipId } ?: return
        val vol = if (c.volume > 0f) 0f else 1f
        commit(timeline.copy(clips = timeline.clips.map { if (it.id == clipId) it.copy(volume = vol) else it }))
    }

    /** Muting for the whole main track is the common one-tap action in the timeline. */
    fun allMuted(): Boolean = timeline.clips.isNotEmpty() && timeline.clips.all { it.volume == 0f }

    fun toggleMuteAll() {
        val vol = if (allMuted()) 1f else 0f
        commit(timeline.copy(clips = timeline.clips.map { it.copy(volume = vol) }))
    }

    /** Rotates the selected clip 90° clockwise. */
    fun rotate() {
        val c = selectedClip() ?: return toast("Select a clip first")
        commit(timeline.copy(clips = timeline.clips.map { if (it.id == c.id) it.copy(rotation = (it.rotation + 90) % 360) else it }))
    }

    fun setSpeed(speed: Float) {
        val c = selectedClip() ?: return toast("Select a clip first")
        if (!c.isVideo) return toast("Speed works on videos only")
        val s = speed.coerceIn(0.25f, 4f)
        // keep playhead at the same place relative to the clip start
        commit(timeline.copy(clips = timeline.clips.map { if (it.id == c.id) it.copy(speed = s) else it }))
    }

    // ---------- audio ----------

    fun addAudio(uri: android.net.Uri, name: String, durationMs: Long, startMs: Long = playheadMs) {
        if (durationMs < MIN_MS) return toast("Audio is too short")
        val item = AudioItem(nextId++, uri, name, 0L, durationMs, startMs.coerceAtLeast(0L))
        commit(timeline.copy(audios = timeline.audios + item))
        selectAudio(item.id)
    }

    /** Copies the audio of the selected (or current) video clip to the audio lane and mutes the clip. */
    fun extractAudio() {
        val sel = selectedClip() ?: locate(playheadMs)?.first?.let { timeline.clips[it] }
            ?: return toast("Add a video first")
        if (!sel.isVideo) return toast("Photos have no audio")
        val start = timeline.clips.takeWhile { it.id != sel.id }.sumOf { it.durationMs }
        val item = AudioItem(nextId++, sel.uri, "Extracted audio", sel.inMs, sel.outMs, start, sel.volume.coerceAtLeast(0.01f))
        // extracted audio plays at normal rate; if the clip was sped up, its length follows the clip
        commit(
            timeline.copy(
                audios = timeline.audios + item,
                clips = timeline.clips.map { if (it.id == sel.id) it.copy(volume = 0f) else it },
            )
        )
        selectAudio(item.id)
        toast("Audio extracted – original clip muted")
    }

    fun splitAudio() {
        val a = selectedAudio() ?: return toast("Select an audio clip first")
        val off = playheadMs - a.startMs
        if (off < MIN_MS || a.durationMs - off < MIN_MS) return toast("Move the playhead inside the audio to split")
        val left = a.copy(outMs = a.inMs + off)
        val right = a.copy(id = nextId++, inMs = a.inMs + off, startMs = playheadMs)
        val list = timeline.audios.toMutableList().apply { val i = indexOfFirst { it.id == a.id }; set(i, left); add(i + 1, right) }
        commit(timeline.copy(audios = list))
        selectedAudioId = left.id
    }

    // ---------- text ----------

    fun addText(text: String) {
        if (text.isBlank()) return
        val start = playheadMs.coerceAtMost((timeline.totalMs - 1000L).coerceAtLeast(0L))
        val item = TextItem(nextId++, text.trim(), start, TEXT_MS)
        commit(timeline.copy(texts = timeline.texts + item))
        selectText(item.id)
    }

    fun updateText(id: Long, text: String) {
        if (text.isBlank()) return
        commit(timeline.copy(texts = timeline.texts.map { if (it.id == id) it.copy(text = text.trim()) else it }))
    }

    companion object {
        const val PHOTO_MS = 3000L
        const val TEXT_MS = 3000L
        const val MIN_MS = 200L
    }
}
