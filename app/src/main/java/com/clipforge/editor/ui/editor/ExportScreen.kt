package com.clipforge.editor.ui.editor

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.clipforge.editor.data.EditorViewModel
import com.clipforge.editor.export.ExportEngine
import com.clipforge.editor.ui.theme.CF

private sealed interface ExportUi {
    data class Running(val progress: Float) : ExportUi
    data class Done(val uri: Uri) : ExportUi
    data class Failed(val message: String) : ExportUi
}

@OptIn(UnstableApi::class)
@Composable
fun ExportScreen(vm: EditorViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val engine = remember { ExportEngine(ctx.applicationContext) }
    var attempt by remember { mutableIntStateOf(0) }
    var ui by remember { mutableStateOf<ExportUi>(ExportUi.Running(0f)) }

    LaunchedEffect(attempt) {
        ui = ExportUi.Running(0f)
        engine.start(vm.timeline, vm.exportHeight, object : ExportEngine.Listener {
            override fun onProgress(fraction: Float) { ui = ExportUi.Running(fraction) }
            override fun onDone(uri: Uri) { ui = ExportUi.Done(uri) }
            override fun onError(message: String) { ui = ExportUi.Failed(message) }
        })
    }
    DisposableEffect(Unit) { onDispose { if (ui is ExportUi.Running) engine.cancel() } }
    BackHandler { if (ui is ExportUi.Running) engine.cancel(); onBack() }

    Column(
        Modifier.fillMaxSize().background(CF.Bg).systemBarsPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (val s = ui) {
            is ExportUi.Running -> {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { s.progress }, modifier = Modifier.size(120.dp),
                        color = CF.Accent, trackColor = CF.PanelHigh, strokeWidth = 6.dp,
                    )
                    Text("${(s.progress * 100).toInt()}%", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(24.dp))
                Text("Exporting video…", fontSize = 16.sp)
                Text("Keep the app open until it finishes", color = CF.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(24.dp))
                OutlinedButton(onClick = { engine.cancel(); onBack() }) { Text("Cancel") }
            }
            is ExportUi.Done -> {
                Icon(Icons.Filled.CheckCircle, null, tint = CF.Accent, modifier = Modifier.size(72.dp))
                Spacer(Modifier.height(16.dp))
                Text("Saved to your gallery", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("Movies/ClipForge", color = CF.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, s.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        ctx.startActivity(Intent.createChooser(send, "Share video"))
                    }) { Text("Share") }
                    Button(
                        onClick = onDone,
                        colors = ButtonDefaults.buttonColors(containerColor = CF.Accent, contentColor = Color.Black),
                    ) { Text("Done") }
                }
            }
            is ExportUi.Failed -> {
                Icon(Icons.Filled.ErrorOutline, null, tint = CF.Danger, modifier = Modifier.size(72.dp))
                Spacer(Modifier.height(16.dp))
                Text("Export failed", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(s.message, color = CF.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onBack) { Text("Back") }
                    Button(
                        onClick = { attempt++ },
                        colors = ButtonDefaults.buttonColors(containerColor = CF.Accent, contentColor = Color.Black),
                    ) { Text("Retry") }
                }
            }
        }
    }
}
