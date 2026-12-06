package com.clipforge.editor.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.clipforge.editor.data.AudioAsset
import com.clipforge.editor.data.AudioRepository
import com.clipforge.editor.ui.editor.fmtTime
import com.clipforge.editor.ui.theme.CF
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/** Slider sheet shared by Volume (0–100 %) and used for clips or audio items. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VolumeSheet(title: String, initial: Float, onDone: (Float) -> Unit, onDismiss: () -> Unit) {
    var v by remember { mutableFloatStateOf(initial) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = CF.Panel) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IconButton(onClick = { onDone(v) }) { Icon(Icons.Filled.Check, "Apply", tint = CF.Accent) }
            }
            Text("${(v * 100).toInt()}%", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = CF.Accent)
            Slider(
                value = v, onValueChange = { v = it }, valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = CF.Accent, activeTrackColor = CF.Accent),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0f to "Mute", 0.5f to "50%", 1f to "100%").forEach { (value, label) ->
                    OutlinedButton(onClick = { v = value }) { Text(label, fontSize = 12.sp) }
                }
            }
        }
    }
}

/** Speed 0.25x–4x with presets; shows the resulting clip length. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedSheet(initial: Float, sourceSpanMs: Long, onDone: (Float) -> Unit, onDismiss: () -> Unit) {
    var s by remember { mutableFloatStateOf(initial) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = CF.Panel) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Speed", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IconButton(onClick = { onDone(s) }) { Icon(Icons.Filled.Check, "Apply", tint = CF.Accent) }
            }
            Text("%.2fx".format(s), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = CF.Accent)
            Text(
                "Duration ${fmtTime(sourceSpanMs)} → ${fmtTime((sourceSpanMs / s).toLong())}",
                color = CF.TextSecondary, fontSize = 12.sp,
            )
            Slider(
                value = s, onValueChange = { s = (Math.round(it * 20f) / 20f) }, valueRange = 0.25f..4f,
                colors = SliderDefaults.colors(thumbColor = CF.Accent, activeTrackColor = CF.Accent),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.5f, 1f, 1.5f, 2f, 3f).forEach { p ->
                    OutlinedButton(onClick = { s = p }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                        Text("${p}x", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

/** Lists audio files on the device; tap to add at the playhead. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundsSheet(onPick: (AudioAsset) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    fun hasPermission() = ContextCompat.checkSelfPermission(
        ctx, if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    ) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(hasPermission()) }
    var list by remember { mutableStateOf<List<AudioAsset>?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val perm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    LaunchedEffect(Unit) { if (!granted) launcher.launch(perm) }
    LaunchedEffect(granted) {
        if (granted) list = withContext(Dispatchers.IO) { AudioRepository.load(ctx) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = CF.Panel) {
        Column(Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 460.dp).padding(horizontal = 16.dp)) {
            Text("Sounds", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("Audio on this device", color = CF.TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            when {
                !granted -> Button(
                    onClick = { launcher.launch(perm) },
                    colors = ButtonDefaults.buttonColors(containerColor = CF.Accent, contentColor = Color.Black),
                ) { Text("Allow access to audio") }
                list == null -> CircularProgressIndicator(color = CF.Accent)
                list!!.isEmpty() -> Text("No audio files found", color = CF.TextSecondary)
                else -> LazyColumn {
                    items(list!!, key = { it.uri.toString() }) { a ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(a) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(CF.PanelHigh),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Outlined.MusicNote, null, tint = CF.TextSecondary) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(a.name, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(fmtTime(a.durationMs), fontSize = 11.sp, color = CF.TextSecondary)
                            }
                            Text("+", color = CF.Accent, fontSize = 22.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Voice recorder: records an .m4a into app storage and hands it back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordSheet(onRecorded: (File, Long) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var recording by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }
    val holder = remember { arrayOfNulls<MediaRecorder>(1) }
    val file = remember { File(ctx.filesDir, "rec_${System.currentTimeMillis()}.m4a") }

    fun stop(save: Boolean) {
        val r = holder[0] ?: return
        holder[0] = null
        try { r.stop() } catch (_: Exception) { /* too short */ }
        r.release()
        recording = false
        if (save && file.exists() && elapsed > 300) onRecorded(file, elapsed) else file.delete()
    }

    fun start() {
        try {
            @Suppress("DEPRECATION")
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(128_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(file.absolutePath)
            r.prepare(); r.start()
            holder[0] = r
            elapsed = 0; recording = true; error = null
        } catch (e: Exception) {
            error = "Could not start recording"
        }
    }

    LaunchedEffect(recording) {
        val t0 = System.currentTimeMillis()
        while (recording) { elapsed = System.currentTimeMillis() - t0; delay(100) }
    }
    DisposableEffect(Unit) { onDispose { stop(save = false) } }

    ModalBottomSheet(onDismissRequest = { stop(false); onDismiss() }, containerColor = CF.Panel) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Record", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(16.dp))
            Text(fmtTime(elapsed), fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text(
                error ?: if (recording) "Recording… tap to stop and add" else "Recording is added at the playhead",
                color = if (error != null) CF.Danger else CF.TextSecondary, fontSize = 12.sp,
            )
            Spacer(Modifier.height(20.dp))
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(if (recording) CF.Danger else CF.Accent)
                    .clickable {
                        when {
                            !granted -> launcher.launch(Manifest.permission.RECORD_AUDIO)
                            recording -> stop(true)
                            else -> start()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (recording) Icons.Filled.Stop else Icons.Filled.Mic, null, tint = Color.Black, modifier = Modifier.size(32.dp))
            }
        }
    }
}
