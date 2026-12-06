package com.clipforge.editor.ui.picker

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import coil.compose.AsyncImage
import com.clipforge.editor.data.MediaAsset
import com.clipforge.editor.data.MediaRepository
import com.clipforge.editor.ui.components.FeatureSheet
import com.clipforge.editor.ui.theme.CF
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun requiredPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33)
        arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_IMAGES)
    else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

@Composable
fun MediaPickerScreen(onClose: () -> Unit, onAdd: (List<MediaAsset>) -> Unit) {
    val ctx = LocalContext.current
    var granted by remember {
        mutableStateOf(requiredPermissions().all {
            ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
        })
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        granted = res.values.any { it }
    }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(requiredPermissions()) }

    var videosTab by remember { mutableStateOf(true) }
    var videos by remember { mutableStateOf<List<MediaAsset>>(emptyList()) }
    var photos by remember { mutableStateOf<List<MediaAsset>>(emptyList()) }
    val selected: SnapshotStateList<MediaAsset> = remember { mutableStateListOf() }
    var sheet by remember { mutableStateOf<Pair<String, Int>?>(null) }

    LaunchedEffect(granted) {
        if (granted) withContext(Dispatchers.IO) {
            val v = MediaRepository.load(ctx, true)
            val p = MediaRepository.load(ctx, false)
            withContext(Dispatchers.Main) { videos = v; photos = p }
        }
    }

    Column(Modifier.fillMaxSize().background(CF.Bg).systemBarsPadding()) {
        // top row: close, Recent, Generated, Stock
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close") }
            Row(
                Modifier.clip(CircleShape).background(CF.PanelHigh).padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Recent", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Filled.KeyboardArrowDown, null, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(18.dp))
            Text("Generated", color = CF.TextSecondary, fontSize = 13.sp,
                modifier = Modifier.clickable { sheet = "Generated media" to 4 })
            Spacer(Modifier.width(18.dp))
            Text("Stock", color = CF.TextSecondary, fontSize = 13.sp,
                modifier = Modifier.clickable { sheet = "Stock library" to 3 })
        }
        // Videos / Photos
        Row(Modifier.fillMaxWidth()) {
            listOf("Videos" to true, "Photos" to false).forEach { (label, isVideos) ->
                val on = videosTab == isVideos
                Column(
                    Modifier.weight(1f).clickable { videosTab = isVideos }.padding(top = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(label, fontSize = 14.sp, color = if (on) Color.White else CF.TextSecondary,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.height(2.dp).width(120.dp).background(if (on) CF.Accent else Color.Transparent))
                }
            }
        }

        val shown = if (videosTab) videos else photos
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (!granted) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Allow access to your videos and photos", color = CF.TextSecondary)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { launcher.launch(requiredPermissions()) },
                        colors = ButtonDefaults.buttonColors(containerColor = CF.Accent, contentColor = Color.Black),
                    ) { Text("Allow") }
                }
            } else if (shown.isEmpty()) {
                Text("Nothing here yet", color = CF.TextSecondary, modifier = Modifier.align(Alignment.Center))
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(top = 6.dp),
                ) {
                    items(shown, key = { it.uri.toString() }) { a ->
                        val order = selected.indexOfFirst { it.uri == a.uri }
                        Cell(a, order) {
                            if (order >= 0) selected.removeAt(order) else selected.add(a)
                        }
                    }
                }
            }
        }

        // bottom bar: HD + Add
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(16.dp).border(BorderStroke(1.dp, CF.TextSecondary), CircleShape))
            Spacer(Modifier.width(6.dp))
            Text("HD", fontSize = 12.sp, color = CF.TextSecondary)
            Spacer(Modifier.weight(1f))
            val ready = selected.isNotEmpty()
            Button(
                onClick = { onAdd(selected.toList()) },
                enabled = ready,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CF.Accent, contentColor = Color.Black,
                    disabledContainerColor = CF.Accent.copy(alpha = 0.25f), disabledContentColor = Color.Black.copy(alpha = 0.5f),
                ),
                modifier = Modifier.width(110.dp),
            ) { Text(if (ready) "Add (${selected.size})" else "Add", fontWeight = FontWeight.SemiBold) }
        }
    }
    sheet?.let { (n, p) -> FeatureSheet(n, p) { sheet = null } }
}

@Composable
private fun Cell(asset: MediaAsset, order: Int, onClick: () -> Unit) {
    Box(Modifier.aspectRatio(1f).background(CF.PanelHigh).clickable(onClick = onClick)) {
        AsyncImage(asset.uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (order >= 0) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
        if (asset.isVideo) {
            val s = asset.durationMs / 1000
            val label = if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60)
            else "%02d:%02d".format(s / 60, s % 60)
            Text(label, fontSize = 10.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp))
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(5.dp).size(20.dp).clip(CircleShape)
                .background(if (order >= 0) CF.Accent else Color.Transparent)
                .border(BorderStroke(1.5.dp, if (order >= 0) CF.Accent else Color.White), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (order >= 0) Text("${order + 1}", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
