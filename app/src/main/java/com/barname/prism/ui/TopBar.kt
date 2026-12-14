package com.barname.prism.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barname.prism.model.Notes
import com.barname.prism.model.PitchColors
import com.barname.prism.model.Presets
import com.barname.prism.model.SynthController
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun TopBar(
    controller: SynthController,
    panelOpen: Boolean,
    chordsOpen: Boolean,
    onTogglePanel: () -> Unit,
    onOpenScale: () -> Unit,
    onOpenChords: (anchor: Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Shed the least essential pieces first as the bar narrows. The preset
        // name is last in line: it shrinks into the space that is left.
        val width = maxWidth
        val wide = width >= 1040.dp
        val roomy = width >= 860.dp
        val gap = if (roomy) 8.dp else 6.dp
        val rootColor = PitchColors.lane(controller.root.toFloat())
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (roomy) 14.dp else 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (wide) 14.dp else 8.dp),
            ) {
                PrismMark(showWord = width >= 1200.dp)
                PresetSwitcher(controller, showArrows = wide, onOpen = onTogglePanel)
            }
            val chordAnchor = remember { AnchorHolder() }
            Pill(
                onClick = { onOpenChords(chordAnchor.rect) },
                selected = controller.chordMode.isChord || chordsOpen,
                accent = rootColor,
                description = "Chords and strum",
                horizontalPadding = if (roomy) 16.dp else 0.dp,
                modifier = Modifier.onGloballyPositioned { chordAnchor.rect = it.boundsInRoot() },
            ) {
                ChordGlyph(controller.chordMode, LocalTint.current, Modifier.size(22.dp))
                if (roomy) Label(controller.chordMode.short)
            }
            ScaleButton(controller, onOpenScale, short = !wide)
            RangeStepper(controller)
            if (wide) {
                Segmented(
                    options = listOf(false, true),
                    selected = controller.fretless,
                    label = { if (it) "Free" else "Snap" },
                    onSelect = { controller.fretless = it },
                )
            } else if (roomy) {
                Pill(onClick = { controller.fretless = !controller.fretless }, description = "Pitch: snap to notes or slide freely") {
                    PitchModeGlyph(controller.fretless)
                    Label(if (controller.fretless) "Free" else "Snap")
                }
            }
            Pill(
                onClick = { controller.hold = !controller.hold },
                selected = controller.hold,
                accent = rootColor,
                description = "Hold notes",
            ) {
                Label("Hold")
            }
            Pill(
                onClick = onTogglePanel,
                selected = panelOpen,
                horizontalPadding = if (wide) 16.dp else 0.dp,
                description = "Sound panel",
            ) {
                SliderGlyph(selected = panelOpen)
                if (wide) Label("Sound")
            }
        }
    }
}

/** Where the chord pill sits, so the popover can open beneath it. Read only on tap. */
private class AnchorHolder {
    var rect: Rect = Rect.Zero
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

/**
 * The current sound. Swipe it sideways to step through the library, tap it to
 * open the sound panel. Its glyph shows the engine, tinted with the sound's colour.
 */
@Composable
private fun PresetSwitcher(controller: SynthController, showArrows: Boolean, onOpen: () -> Unit) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val threshold = with(LocalDensity.current) { 36.dp.toPx() }
    val drag = remember { Animatable(0f) }
    var direction by remember { mutableIntStateOf(1) }

    fun step(delta: Int) {
        direction = delta
        haptics.confirm()
        if (delta > 0) controller.nextPreset() else controller.previousPreset()
    }

    Row(
        modifier = Modifier
            .height(48.dp)
            .glass()
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Next sound") { step(1); true },
                    CustomAccessibilityAction("Previous sound") { step(-1); true },
                )
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showArrows) RoundIcon("Previous sound", onClick = { step(-1) }) { Chevron(left = true) }
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .height(48.dp)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val dx = drag.value
                            when {
                                dx < -threshold -> step(1)
                                dx > threshold -> step(-1)
                            }
                            scope.launch { drag.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 700f)) }
                        },
                        onDragCancel = { scope.launch { drag.animateTo(0f) } },
                    ) { change, dx ->
                        change.consume()
                        scope.launch { drag.snapTo(drag.value + dx) }
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClickLabel = "Open sound panel",
                    onClick = onOpen,
                )
                .padding(start = if (showArrows) 2.dp else 16.dp, end = if (showArrows) 2.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AnimatedContent(
                targetState = controller.presetIndex,
                transitionSpec = {
                    val d = direction
                    (slideInHorizontally(tween(260)) { d * it / 2 } + fadeIn(tween(200)))
                        .togetherWith(slideOutHorizontally(tween(220)) { -d * it / 2 } + fadeOut(tween(160)))
                        .using(SizeTransform(clip = true))
                },
                modifier = Modifier
                    .weight(1f, fill = false)
                    .graphicsLayer {
                        // Follow the finger a little, so the swipe feels attached.
                        translationX = drag.value * 0.35f
                        alpha = 1f - (abs(drag.value) / (threshold * 4f)).coerceAtMost(0.5f)
                    },
                label = "preset",
            ) { index ->
                val preset = Presets.all[index]
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    EngineGlyph(preset.engine, PitchColors.glow(preset.hue), Modifier.size(width = 22.dp, height = 18.dp))
                    Label(preset.name, style = PrismType.presetName, modifier = Modifier.widthIn(max = 168.dp))
                }
            }
            if (controller.presetEdited) Dot(PrismColors.Mist)
        }
        if (showArrows) RoundIcon("Next sound", onClick = { step(1) }) { Chevron(left = false) }
    }
}

@Composable
private fun ScaleButton(controller: SynthController, onClick: () -> Unit, short: Boolean) {
    val rootColor = PitchColors.lane(controller.root.toFloat())
    val scale = controller.scale
    val scaleName = (if (short) scale.shortName else scale.name).lowercase()
    Pill(onClick = onClick, accent = rootColor, description = "Key and scale", horizontalPadding = 15.dp) {
        GlowDot(rootColor, size = 9.dp)
        Label("${Notes.name(controller.root)} $scaleName", modifier = Modifier.widthIn(max = 180.dp))
    }
}

/** Shifts the whole surface by octaves; shows the lowest note on screen. */
@Composable
private fun RangeStepper(controller: SynthController) {
    Row(
        modifier = Modifier.height(48.dp).glass(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIcon("Octave down", enabled = controller.octave > SynthController.MIN_OCTAVE, onClick = { controller.shiftOctave(-1) }) {
            Minus()
        }
        Label(
            Notes.fullName((controller.octave + 1) * 12 + controller.root),
            modifier = Modifier.semantics { contentDescription = "Lowest note" },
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
    size: Dp = 48.dp,
    icon: @Composable () -> Unit,
) {
    val haptics = LocalHaptics.current
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Button,
            ) {
                haptics.tap()
                onClick()
            }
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

/** Snapped pitch climbs in steps; free pitch slides in one smooth line. */
@Composable
fun PitchModeGlyph(fretless: Boolean, modifier: Modifier = Modifier) {
    val tint = LocalTint.current
    Canvas(modifier.size(18.dp)) {
        val sw = 1.7.dp.toPx()
        if (fretless) {
            val p = Path().apply {
                moveTo(0f, size.height * 0.85f)
                cubicTo(size.width * 0.45f, size.height * 0.85f, size.width * 0.55f, size.height * 0.15f, size.width, size.height * 0.15f)
            }
            drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round))
        } else {
            val p = Path().apply {
                moveTo(0f, size.height * 0.85f)
                lineTo(size.width / 3f, size.height * 0.85f)
                lineTo(size.width / 3f, size.height * 0.5f)
                lineTo(size.width * 2f / 3f, size.height * 0.5f)
                lineTo(size.width * 2f / 3f, size.height * 0.15f)
                lineTo(size.width, size.height * 0.15f)
            }
            drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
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
