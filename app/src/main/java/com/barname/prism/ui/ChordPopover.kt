package com.barname.prism.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.barname.prism.model.*
import com.barname.prism.ui.play.PlayLayout
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType
import kotlin.math.roundToInt

/**
 * What one finger plays: a single note, or a chord built from the scale. Opens
 * beneath the Chords pill; a tap outside closes it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChordPopover(controller: SynthController, anchor: Rect, onClose: () -> Unit) {
    val density = LocalDensity.current
    val margin = with(density) { 10.dp.roundToPx() }
    val shape = RoundedCornerShape(26.dp)
    val rootColor = PitchColors.lane(controller.root.toFloat())
    Box(
        Modifier
            .fillMaxSize()
            .background(PrismColors.InkDeep.copy(alpha = 0.35f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
    ) {
        Column(
            modifier = Modifier
                // Centre under the pill, kept inside the screen.
                .layout { measurable, constraints ->
                    val maxW = (constraints.maxWidth - margin * 2).coerceAtLeast(0)
                    val maxH = (constraints.maxHeight - margin * 2).coerceAtLeast(0)
                    val p = measurable.measure(Constraints(maxWidth = minOf(maxW, 600.dp.roundToPx()), maxHeight = maxH))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val x = (anchor.center.x - p.width / 2f).roundToInt()
                            .coerceIn(margin, (constraints.maxWidth - p.width - margin).coerceAtLeast(margin))
                        // Just below the pill, or higher up when the screen is short.
                        val below = (anchor.bottom + 8.dp.toPx()).roundToInt()
                        val y = minOf(below, constraints.maxHeight - p.height - margin).coerceAtLeast(margin)
                        p.place(IntOffset(x, y))
                    }
                }
                .drawBehind { halo(rootColor, 0.5f, 26.dp.toPx()) }
                .clip(shape)
                .background(Brush.verticalGradient(listOf(PrismColors.Haze, PrismColors.Dusk, PrismColors.InkDeep)))
                .border(1.dp, PrismColors.glassRim, shape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Label(words("Chords", "هم‌صدایی"), style = PrismType.presetName.copy(fontSize = PrismType.presetName.fontSize * 1.1f))
            Label(
                words("One finger plays a chord from the key. Slide to walk its harmony.", "با یک انگشت چند صدا بنوازید و با لغزاندن آن هم‌صدایی را تغییر دهید."),
                style = PrismType.caption,
                maxLines = 2,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(14.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChordMode.entries.forEach { mode ->
                    val selected = controller.chordMode == mode
                    Chip(
                        text = mode.title(),
                        selected = selected,
                        onClick = { controller.chordMode = mode },
                        accent = rootColor,
                        leading = { ChordGlyph(mode, LocalTint.current, Modifier.size(18.dp)) },
                    )
                }
            }
            if (controller.chordMode.isChord) {
                Spacer(Modifier.height(12.dp))
                ChordPreview(controller)
            }
            Spacer(Modifier.height(16.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.alpha(if (controller.chordMode.isChord) 1f else 0.45f)) {
                    SectionLabel(words("Strum", "نحوهٔ نواختن"))
                    Segmented(
                        options = Strum.entries.toList(),
                        selected = controller.strum,
                        label = { it.title },
                        onSelect = { controller.strum = it },
                        accent = rootColor,
                    )
                }
                Column {
                    SectionLabel(words("Pitch", "زیر و بمی"))
                    Segmented(
                        options = listOf(false, true),
                        selected = controller.fretless,
                        label = { if (it) words("Slide freely", "لغزش آزاد") else words("Snap to notes", "پرده‌دار") },
                        onSelect = { controller.fretless = it },
                        accent = rootColor,
                    )
                }
            }
        }
    }
}

/** The chords on the first octave of lanes, each in its root's colour. */
@Composable
private fun ChordPreview(controller: SynthController) {
    val names = remember(controller.root, controller.scaleIndex, controller.chordMode) {
        val scale = controller.scale
        val count = minOf(scale.steps.size, 7)
        val notes = Notes.laneNotes(controller.root, scale, 4, count + 1)
        val layout = PlayLayout(1f, 1f, notes)
        List(count) { lane ->
            val intervals = controller.chordMode.intervals(lane, layout.steps.size) { layout.degreeNote(it) }
            notes[lane] to harmony(ChordNames.name(notes[lane], intervals))
        }
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(PrismColors.InkDeep.copy(alpha = 0.55f))
            .semantics(mergeDescendants = true) {
                contentDescription = words("Chords in this key: ", "هم‌صدایی‌های این گام ") + names.joinToString(words(", ", "، ")) { it.second }
            }
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        names.forEach { (note, name) ->
            Column {
                Label(name, style = PrismType.value, color = PitchColors.glow(note.toFloat()))
                Spacer(
                    Modifier
                        .padding(top = 4.dp)
                        .width(14.dp)
                        .height(2.dp)
                        .background(PitchColors.lane(note.toFloat())),
                )
            }
        }
    }
}
