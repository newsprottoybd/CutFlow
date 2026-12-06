package com.clipforge.editor.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clipforge.editor.ui.theme.CF

/** Generic placeholder for features scheduled for a later phase. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureSheet(title: String, phase: Int, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = CF.Panel) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Outlined.Construction, null, tint = CF.Accent, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(12.dp))
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Coming in phase $phase. The interface is ready; the engine will be connected in a later update.",
                color = CF.TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = CF.Accent, contentColor = androidx.compose.ui.graphics.Color.Black),
            ) { Text("Got it") }
        }
    }
}

/** Text editor panel: real text input, style tabs are placeholders. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextEditorSheet(initial: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var value by remember { mutableStateOf(initial) }
    var tab by remember { mutableStateOf("Templates") }
    val tabs = listOf("Templates", "Fonts", "Styles", "Effects", "Animations", "Bubbles")
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = CF.Panel) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = value, onValueChange = { value = it },
                    placeholder = { Text("Enter text") },
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CF.Accent, unfocusedBorderColor = CF.PanelHigh,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = { onDone(value) }) {
                    Icon(Icons.Filled.Check, "Done", tint = CF.Accent)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                tabs.forEach { t ->
                    Text(
                        t, fontSize = 13.sp,
                        color = if (t == tab) CF.TextPrimary else CF.TextSecondary,
                        fontWeight = if (t == tab) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.clickable { tab = t }.padding(end = 20.dp, top = 4.dp, bottom = 4.dp),
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
                Text("$tab – coming in phase 2", color = CF.TextSecondary, fontSize = 13.sp)
            }
        }
    }
}

/** Transition picker (UI only for now). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransitionSheet(onDismiss: () -> Unit) {
    val cats = listOf("Trending", "New Year", "Clip", "Basic", "Light")
    val names = listOf(
        "None", "Mix", "Black Fade", "Overlapping", "Fade Zoom", "Warp Wipe", "Echo Shift",
        "Slanted Vision", "Fake Zoom", "Vignette Blend", "Flash Zoom", "Zoom-in Blur",
    )
    var cat by remember { mutableStateOf("Trending") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = CF.Panel) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                    cats.forEach { c ->
                        Text(
                            c, fontSize = 13.sp,
                            color = if (c == cat) CF.TextPrimary else CF.TextSecondary,
                            modifier = Modifier.clickable { cat = c }.padding(end = 18.dp, vertical = 6.dp),
                        )
                    }
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Check, "Done") }
            }
            Text("Apply to all  ·  coming in phase 3", color = CF.TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.height(260.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(names) { n ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp))
                                .background(CF.PanelHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (n == "None") Icon(Icons.Outlined.Block, null, tint = CF.TextSecondary)
                        }
                        Text(n, fontSize = 10.sp, color = CF.TextSecondary, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun RoundBadge(text: String, modifier: Modifier = Modifier) {
    Text(
        text, fontSize = 8.sp, fontWeight = FontWeight.Bold,
        color = androidx.compose.ui.graphics.Color.Black,
        modifier = modifier.clip(CircleShape).background(CF.Accent).padding(horizontal = 4.dp, vertical = 1.dp),
    )
}
