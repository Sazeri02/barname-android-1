package com.barname.prism.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barname.prism.model.Notes
import com.barname.prism.model.PitchColors
import com.barname.prism.model.SynthController
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType

@Composable
fun TopBar(
    controller: SynthController,
    panelOpen: Boolean,
    onTogglePanel: () -> Unit,
    onOpenScale: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Shed the least essential pieces first as the bar narrows.
        val width = maxWidth
        val showWord = width >= 1000.dp
        val roomy = width >= 870.dp
        val narrow = width < 690.dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (narrow) 10.dp else 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (narrow) 6.dp else 8.dp),
        ) {
            PrismMark(showWord = showWord)
            Spacer(Modifier.size(if (showWord) 8.dp else 2.dp))
            PresetSwitcher(controller, showArrows = roomy, onOpen = onTogglePanel)
            Spacer(Modifier.weight(1f))
            ScaleButton(controller, onOpenScale, short = !roomy)
            RangeStepper(controller)
            if (narrow) {
                Pill(onClick = { controller.fretless = !controller.fretless }, description = "Pitch: snap or free") {
                    Label(if (controller.fretless) "Free" else "Snap")
                }
            } else {
                Segmented(
                    options = listOf(false, true),
                    selected = controller.fretless,
                    label = { if (it) "Free" else "Snap" },
                    onSelect = { controller.fretless = it },
                )
            }
            Pill(onClick = { controller.hold = !controller.hold }, selected = controller.hold, description = "Hold notes") {
                Label("Hold")
            }
            Pill(onClick = onTogglePanel, selected = panelOpen, horizontalPadding = 14.dp, description = "Sound panel") {
                SliderGlyph(selected = panelOpen)
                if (roomy) Label("Sound")
            }
        }
    }
}

/** A white beam entering a prism and leaving as a fan of the spectrum. */
@Composable
fun PrismMark(showWord: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = "Prism" }, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 34.dp, height = 28.dp)) {
            val s = size.height
            val apex = Offset(size.width * 0.42f, s * 0.08f)
            val left = Offset(size.width * 0.12f, s * 0.92f)
            val right = Offset(size.width * 0.72f, s * 0.92f)
            val tri = Path().apply {
                moveTo(apex.x, apex.y); lineTo(right.x, right.y); lineTo(left.x, left.y); close()
            }
            val hit = Offset((apex.x + left.x) / 2f, (apex.y + left.y) / 2f)
            drawLine(PrismColors.Paper, Offset(0f, hit.y + s * 0.12f), hit, 1.6.dp.toPx(), StrokeCap.Round)
            val exit = Offset((apex.x + right.x) / 2f + 1f, (apex.y + right.y) / 2f)
            for (i in 0 until 6) {
                val c = PitchColors.glow(i * 2f)
                val end = Offset(size.width, exit.y - s * 0.22f + i * s * 0.11f)
                drawLine(c, exit, end, 1.5.dp.toPx(), StrokeCap.Round, blendMode = BlendMode.Plus)
            }
            drawPath(tri, PrismColors.Paper.copy(alpha = 0.10f))
            drawPath(tri, PrismColors.Paper, style = Stroke(1.6.dp.toPx(), join = StrokeJoin.Round))
        }
        if (showWord) {
            Spacer(Modifier.size(8.dp))
            Label("Prism", style = PrismType.wordmark, color = PrismColors.Paper)
        }
    }
}

@Composable
private fun PresetSwitcher(controller: SynthController, showArrows: Boolean, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(PrismColors.Dusk.copy(alpha = 0.72f))
            .border(1.dp, PrismColors.Paper.copy(alpha = 0.1f), CircleShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showArrows) RoundIcon("Previous sound", onClick = controller::previousPreset) { Chevron(left = true) }
        Row(
            modifier = Modifier
                .height(44.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onOpen,
                )
                .padding(horizontal = if (showArrows) 4.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Label(controller.presetName, style = PrismType.presetName, modifier = Modifier.widthIn(max = 170.dp))
            if (controller.presetEdited) Dot(PrismColors.Mist)
        }
        if (showArrows) RoundIcon("Next sound", onClick = controller::nextPreset) { Chevron(left = false) }
    }
}

@Composable
private fun ScaleButton(controller: SynthController, onClick: () -> Unit, short: Boolean) {
    val rootColor = PitchColors.lane(controller.root.toFloat())
    val scale = controller.scale
    val scaleName = (if (short) scale.shortName else scale.name).lowercase()
    Pill(onClick = onClick, description = "Key and scale", horizontalPadding = 14.dp) {
        Dot(rootColor, size = 10.dp)
        Label("${Notes.name(controller.root)} $scaleName", modifier = Modifier.widthIn(max = 180.dp))
    }
}

/** Shifts the whole surface by octaves; shows the lowest note on screen. */
@Composable
private fun RangeStepper(controller: SynthController) {
    Row(
        modifier = Modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(PrismColors.Dusk.copy(alpha = 0.72f))
            .border(1.dp, PrismColors.Paper.copy(alpha = 0.1f), CircleShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIcon("Octave down", enabled = controller.octave > SynthController.MIN_OCTAVE, onClick = { controller.shiftOctave(-1) }) {
            Minus()
        }
        Label(
            Notes.fullName((controller.octave + 1) * 12 + controller.root),
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        RoundIcon("Octave up", enabled = controller.octave < SynthController.MAX_OCTAVE, onClick = { controller.shiftOctave(1) }) {
            Plus()
        }
    }
}

@Composable
private fun RoundIcon(
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    size: Dp = 44.dp,
    icon: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalTint provides if (enabled) PrismColors.Paper else PrismColors.Paper.copy(alpha = 0.3f),
        ) { icon() }
    }
}

@Composable
private fun Chevron(left: Boolean) {
    val tint = LocalTint.current
    Canvas(Modifier.size(14.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (left) {
                moveTo(w * 0.65f, h * 0.15f); lineTo(w * 0.3f, h * 0.5f); lineTo(w * 0.65f, h * 0.85f)
            } else {
                moveTo(w * 0.35f, h * 0.15f); lineTo(w * 0.7f, h * 0.5f); lineTo(w * 0.35f, h * 0.85f)
            }
        }
        drawPath(path, tint, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun Minus() {
    val tint = LocalTint.current
    Canvas(Modifier.size(14.dp)) {
        drawLine(tint, Offset(size.width * 0.18f, size.height / 2), Offset(size.width * 0.82f, size.height / 2), 1.8.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun Plus() {
    val tint = LocalTint.current
    Canvas(Modifier.size(14.dp)) {
        val s = 1.8.dp.toPx()
        drawLine(tint, Offset(size.width * 0.18f, size.height / 2), Offset(size.width * 0.82f, size.height / 2), s, StrokeCap.Round)
        drawLine(tint, Offset(size.width / 2, size.height * 0.18f), Offset(size.width / 2, size.height * 0.82f), s, StrokeCap.Round)
    }
}

/** Three faders: the universal sign for "edit the sound". */
@Composable
private fun SliderGlyph(selected: Boolean) {
    val tint = LocalTint.current
    Canvas(Modifier.size(18.dp)) {
        val s = 1.6.dp.toPx()
        val knobs = floatArrayOf(0.3f, 0.65f, 0.45f)
        for (i in 0 until 3) {
            val x = size.width * (0.2f + 0.3f * i)
            drawLine(tint.copy(alpha = 0.45f), Offset(x, size.height * 0.1f), Offset(x, size.height * 0.9f), s, StrokeCap.Round)
            val y = size.height * (if (selected) 1f - knobs[i] else knobs[i])
            drawCircle(tint, radius = s * 1.6f, center = Offset(x, y))
        }
    }
}
