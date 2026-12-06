package com.clipforge.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clipforge.editor.ui.components.RoundBadge
import com.clipforge.editor.ui.components.Tool
import com.clipforge.editor.ui.theme.CF

@Composable
fun EditorToolbar(
    tools: List<Tool>,
    showBack: Boolean,
    onBack: () -> Unit,
    onTool: (Tool) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().background(CF.Bg).navigationBarsPadding().height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
            Box(
                Modifier.padding(start = 8.dp).size(width = 36.dp, height = 44.dp)
                    .clip(RoundedCornerShape(8.dp)).background(CF.Panel).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.ChevronLeft, "Back") }
        }
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            tools.forEach { t ->
                Box(Modifier.width(66.dp).clickable { onTool(t) }.padding(vertical = 6.dp)) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(t.icon, t.label, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.height(4.dp))
                        Text(t.label, fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center)
                    }
                    t.badge?.let { RoundBadge(it, Modifier.align(Alignment.TopEnd).padding(end = 8.dp)) }
                }
            }
        }
    }
}
