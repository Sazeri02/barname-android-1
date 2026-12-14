package com.barname.prism.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.barname.prism.model.LaneSize
import com.barname.prism.model.Notes
import com.barname.prism.model.PitchColors
import com.barname.prism.model.Scales
import com.barname.prism.model.SynthController
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType

/** Key, scale and how the surface is laid out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScaleSheet(controller: SynthController, onClose: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PrismColors.InkDeep.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose,
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(PrismColors.Dusk)
                .border(1.dp, PrismColors.Paper.copy(alpha = 0.08f), RoundedCornerShape(28.dp))
                // Taps inside the sheet must not close it.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("Key and scale", style = PrismType.presetName.copy(fontSize = PrismType.presetName.fontSize * 1.2f))
                Spacer(Modifier.weight(1f))
                Pill(onClick = onClose, height = 40.dp) { Label("Done") }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Column {
                    SectionLabel("Key")
                    for (row in 0 until 3) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (col in 0 until 4) {
                                val pc = row * 4 + col
                                KeyDot(pc, selected = controller.root == pc) { controller.root = pc }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    SectionLabel("Lane width")
                    Segmented(
                        options = LaneSize.entries.toList(),
                        selected = controller.laneSize,
                        label = { it.label },
                        onSelect = { controller.laneSize = it },
                        height = 40.dp,
                    )
                }
                Column(Modifier.weight(1f)) {
                    SectionLabel("Scale")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Scales.all.forEachIndexed { i, scale ->
                            Chip(scale.name, selected = controller.scaleIndex == i, onClick = { controller.scaleIndex = i })
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    SectionLabel("Haptics")
                    Segmented(
                        options = listOf(true, false),
                        selected = controller.haptics,
                        label = { if (it) "On" else "Off" },
                        onSelect = { controller.haptics = it },
                        height = 40.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyDot(pitchClass: Int, selected: Boolean, onClick: () -> Unit) {
    val color = PitchColors.lane(pitchClass.toFloat())
    val bg by animateColorAsState(if (selected) color else color.copy(alpha = 0.16f), tween(160), label = "keyBg")
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, if (selected) Color.White.copy(alpha = 0.7f) else color.copy(alpha = 0.45f), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics {
                contentDescription = "Key of ${Notes.name(pitchClass)}"
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Label(Notes.name(pitchClass), color = if (selected) PrismColors.Ink else PrismColors.Paper)
    }
}
