package com.clipforge.editor.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForwardIos
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.clipforge.editor.data.Draft
import com.clipforge.editor.data.EditorViewModel
import com.clipforge.editor.ui.components.FeatureSheet
import com.clipforge.editor.ui.theme.CF

private data class HomeTool(val label: String, val icon: ImageVector, val phase: Int)

private val homeTools = listOf(
    HomeTool("AutoCut", Icons.Outlined.MovieCreation, 4),
    HomeTool("Retouch", Icons.Outlined.Face, 4),
    HomeTool("AI generator", Icons.Outlined.AutoAwesome, 4),
    HomeTool("Photo tools", Icons.Outlined.PhotoLibrary, 3),
    HomeTool("Shoot and record", Icons.Outlined.PhotoCamera, 3),
    HomeTool("Auto enhance", Icons.Outlined.AutoFixHigh, 4),
    HomeTool("Cover maker", Icons.Outlined.Image, 3),
    HomeTool("Auto captions", Icons.Outlined.ClosedCaption, 4),
    HomeTool("AI clipper", Icons.Outlined.ContentCut, 4),
    HomeTool("Remove", Icons.Outlined.PersonRemove, 4),
    HomeTool("AI photo editor", Icons.Outlined.AddPhotoAlternate, 4),
    HomeTool("Space", Icons.Outlined.Cloud, 4),
)

@Composable
fun HomeScreen(vm: EditorViewModel, onNewVideo: () -> Unit, onOpenDraft: (Draft) -> Unit) {
    var sheet by remember { mutableStateOf<Pair<String, Int>?>(null) }

    Scaffold(
        containerColor = CF.Bg,
        bottomBar = { HomeBottomBar { name, phase -> sheet = name to phase } },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())
                .verticalScroll(rememberScrollState()),
        ) {
            Hero(
                onNewVideo = onNewVideo,
                onPlaceholder = { n, p -> sheet = n to p },
            )
            DraftStrip(vm.drafts, onOpenDraft) { vm.deleteDraft(it.id) }
            Spacer(Modifier.height(8.dp))
            homeTools.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
                    row.forEach { t ->
                        Column(
                            Modifier.weight(1f).clickable { sheet = t.label to t.phase },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(t.icon, t.label, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(t.label, fontSize = 12.sp, color = CF.TextSecondary.copy(alpha = 0.95f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
    sheet?.let { (n, p) -> FeatureSheet(n, p) { sheet = null } }
}

@Composable
private fun Hero(onNewVideo: () -> Unit, onPlaceholder: (String, Int) -> Unit) {
    Box(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(CF.HeroTop, CF.HeroMid, CF.Bg)))
            .statusBarsPadding().padding(horizontal = 14.dp).padding(bottom = 12.dp),
    ) {
        Column {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.28f))
                        .clickable { onPlaceholder("Subscription", 4) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Diamond, null, tint = CF.Gem, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Try Pro for 7 days", fontSize = 12.sp)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { onPlaceholder("Search", 3) }) { Icon(Icons.Outlined.Search, "Search") }
            }
            Spacer(Modifier.height(90.dp))
            Text("Want stunning videos?", fontSize = 13.sp, color = Color.White.copy(alpha = 0.9f))
            Row(
                Modifier.clickable { onPlaceholder("AI chat to create", 4) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Chat to bring ideas alive", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Outlined.ArrowForwardIos, null, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigCard("New video", Icons.Outlined.AddCircleOutline, Modifier.weight(1f), onNewVideo)
                BigCard("Edit photo", Icons.Outlined.Photo, Modifier.weight(1f)) { onPlaceholder("Edit photo", 3) }
            }
        }
    }
}

@Composable
private fun BigCard(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(96.dp).clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.16f)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(8.dp))
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DraftStrip(drafts: List<Draft>, onOpen: (Draft) -> Unit, onDelete: (Draft) -> Unit) {
    var menuFor by remember { mutableStateOf<Long?>(null) }
    if (drafts.isEmpty()) {
        Text(
            "Your drafts will appear here (long-press a draft to delete)",
            color = CF.TextSecondary, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        )
        return
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(drafts, key = { it.id }) { d ->
            Box(
                Modifier.size(width = 76.dp, height = 76.dp).clip(RoundedCornerShape(10.dp))
                    .background(CF.PanelHigh)
                    .combinedClickable(onClick = { onOpen(d) }, onLongClick = { menuFor = d.id }),
            ) {
                DropdownMenu(expanded = menuFor == d.id, onDismissRequest = { menuFor = null }) {
                    DropdownMenuItem(
                        text = { Text("Delete draft") },
                        onClick = { menuFor = null; onDelete(d) },
                    )
                }
                AsyncImage(d.thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Text(
                    secs(d.timeline.totalMs), fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                )
            }
        }
    }
}

private fun secs(ms: Long): String {
    val s = ms / 1000
    return "%02d:%02d".format(s / 60, s % 60)
}

@Composable
private fun HomeBottomBar(onPlaceholder: (String, Int) -> Unit) {
    val items = listOf(
        Triple("Edit", Icons.Outlined.ContentCut, 0),
        Triple("Templates", Icons.Outlined.Dashboard, 3),
        Triple("AI Lab", Icons.Outlined.Biotech, 4),
        Triple("Library", Icons.Outlined.FolderOpen, 2),
        Triple("Me", Icons.Outlined.PersonOutline, 2),
    )
    Row(
        Modifier.fillMaxWidth().background(CF.Bg).navigationBarsPadding().padding(vertical = 8.dp),
    ) {
        items.forEach { (label, icon, phase) ->
            val selected = phase == 0
            Column(
                Modifier.weight(1f).clickable(enabled = !selected) { onPlaceholder(label, phase) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(icon, label, tint = if (selected) Color.White else CF.TextSecondary, modifier = Modifier.size(24.dp))
                Text(label, fontSize = 11.sp, color = if (selected) Color.White else CF.TextSecondary)
            }
        }
    }
}
