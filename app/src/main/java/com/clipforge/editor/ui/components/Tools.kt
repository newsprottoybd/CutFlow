package com.clipforge.editor.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Feature roadmap lives here. A tool with phase == 1 is wired to real code;
 * phase > 1 shows a "coming soon" sheet. To ship a feature later: implement it,
 * set its phase to 1 and handle its [Tool.id] in EditorScreen.onTool().
 */
enum class ToolLevel { ROOT, EDIT, AUDIO, AUDIO_SELECTED, TEXT, TEXT_SELECTED, OVERLAY, CAPTIONS }

data class Tool(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val phase: Int = 1,
    val opens: ToolLevel? = null,
    val badge: String? = null,
)

object Tools {
    val root = listOf(
        Tool("edit", "Edit", Icons.Outlined.ContentCut, opens = ToolLevel.EDIT),
        Tool("audio", "Audio", Icons.Outlined.MusicNote, opens = ToolLevel.AUDIO),
        Tool("text", "Text", Icons.Outlined.TextFields, opens = ToolLevel.TEXT),
        Tool("effects", "Effects", Icons.Outlined.AutoAwesome, phase = 3),
        Tool("overlay", "Overlay", Icons.Outlined.PictureInPicture, opens = ToolLevel.OVERLAY),
        Tool("captions", "Captions", Icons.Outlined.ClosedCaption, opens = ToolLevel.CAPTIONS),
        Tool("filters", "Filters", Icons.Outlined.FilterVintage, phase = 3),
        Tool("format", "Format", Icons.Outlined.AspectRatio, phase = 2),
        Tool("adjust", "Adjust", Icons.Outlined.Tune, phase = 3),
        Tool("canvas", "Canvas", Icons.Outlined.Wallpaper, phase = 3),
    )

    val edit = listOf(
        Tool("split", "Split", Icons.Outlined.VerticalSplit),
        Tool("trim_start", "Trim start", Icons.Outlined.SkipPrevious),
        Tool("trim_end", "Trim end", Icons.Outlined.SkipNext),
        Tool("volume", "Volume", Icons.Outlined.VolumeUp),
        Tool("animations", "Animations", Icons.Outlined.Slideshow, phase = 3),
        Tool("clip_effects", "Effects", Icons.Outlined.AutoAwesome, phase = 3),
        Tool("delete", "Delete", Icons.Outlined.Delete),
        Tool("speed", "Speed", Icons.Outlined.Speed),
        Tool("duplicate", "Duplicate", Icons.Outlined.ContentCopy),
        Tool("rotate", "Rotate", Icons.Outlined.RotateRight),
        Tool("crop", "Crop", Icons.Outlined.Crop, phase = 3),
        Tool("reverse", "Reverse", Icons.Outlined.FastRewind, phase = 3),
        Tool("freeze", "Freeze", Icons.Outlined.AcUnit, phase = 3),
    )

    val audio = listOf(
        Tool("extract", "Extract", Icons.Outlined.AudioFile, badge = "Free"),
        Tool("sounds", "Sounds", Icons.Outlined.LibraryMusic),
        Tool("sound_fx", "Sound FX", Icons.Outlined.GraphicEq, phase = 3),
        Tool("record", "Record", Icons.Outlined.Mic),
        Tool("audio_gen", "Audio generator", Icons.Outlined.GraphicEq, phase = 4, badge = "AI"),
        Tool("tts", "Text to audio", Icons.Outlined.RecordVoiceOver, phase = 4),
    )

    val audioSelected = listOf(
        Tool("volume", "Volume", Icons.Outlined.VolumeUp),
        Tool("audio_split", "Split", Icons.Outlined.VerticalSplit),
        Tool("fade", "Fade", Icons.Outlined.Equalizer, phase = 3),
        Tool("delete", "Delete", Icons.Outlined.Delete),
        Tool("beats", "Beats", Icons.Outlined.MusicNote, phase = 3),
        Tool("voice_fx", "Voice FX", Icons.Outlined.RecordVoiceOver, phase = 4),
    )

    val text = listOf(
        Tool("add_text", "Add text", Icons.Outlined.TextFields),
        Tool("ai_text_fx", "AI text FX", Icons.Outlined.AutoAwesome, phase = 4, badge = "AI"),
        Tool("auto_captions", "Auto captions", Icons.Outlined.ClosedCaption, phase = 4),
        Tool("stickers", "Stickers", Icons.Outlined.EmojiEmotions, phase = 3),
        Tool("draw", "Draw", Icons.Outlined.Draw, phase = 3),
        Tool("text_template", "Text template", Icons.Outlined.Article, phase = 3),
    )

    val textSelected = listOf(
        Tool("add_text", "Add text", Icons.Outlined.TextFields),
        Tool("edit_text", "Edit", Icons.Outlined.Edit),
        Tool("text_split", "Split", Icons.Outlined.VerticalSplit, phase = 2),
        Tool("text_style", "Style", Icons.Outlined.FormatColorText, phase = 2),
        Tool("text_anim", "Animations", Icons.Outlined.Slideshow, phase = 3),
        Tool("delete", "Delete", Icons.Outlined.Delete),
        Tool("text_dup", "Duplicate", Icons.Outlined.ContentCopy, phase = 2),
    )

    val overlay = listOf(
        Tool("add_overlay", "Add overlay", Icons.Outlined.AddPhotoAlternate, phase = 2),
    )

    val captions = listOf(
        Tool("auto_captions", "Auto captions", Icons.Outlined.ClosedCaption, phase = 4),
        Tool("add_captions", "Add captions", Icons.Outlined.Subtitles, phase = 2),
        Tool("import_captions", "Import", Icons.Outlined.FileOpen, phase = 3),
    )

    fun forLevel(level: ToolLevel): List<Tool> = when (level) {
        ToolLevel.ROOT -> root
        ToolLevel.EDIT -> edit
        ToolLevel.AUDIO -> audio
        ToolLevel.AUDIO_SELECTED -> audioSelected
        ToolLevel.TEXT -> text
        ToolLevel.TEXT_SELECTED -> textSelected
        ToolLevel.OVERLAY -> overlay
        ToolLevel.CAPTIONS -> captions
    }
}
