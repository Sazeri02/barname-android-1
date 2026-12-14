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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.sp
import com.barname.prism.model.*
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun TopBar(
    controller: SynthController,
    panelOpen: Boolean,
    chordsOpen: Boolean,
    onTogglePanel: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenScale: () -> Unit,
    onOpenChords: (anchor: Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val roomy = maxWidth >= 810.dp
        val wide = maxWidth >= 1050.dp
        val width = maxOf(610.dp, maxWidth)
        val chordAnchor = remember { AnchorHolder() }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).width(width)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (roomy) 9.dp else 6.dp),
        ) {
            if (width >= 670.dp) PrismMark(showWord = roomy)
            Box(Modifier.weight(1f)) {
                PresetSwitcher(controller, showArrows = wide, onOpen = onOpenLibrary)
            }
            ScaleButton(controller, onOpenScale, short = !wide)
            Pill(
                onClick = { onOpenChords(chordAnchor.rect) },
                selected = controller.chordMode.isChord || chordsOpen,
                accent = Color(0xFF8CECD5),
                description = words("Chords and strum", "هم‌صدایی و شیوهٔ نواختن"),
                horizontalPadding = if (roomy) 12.dp else 0.dp,
                modifier = Modifier.onGloballyPositioned { chordAnchor.rect = it.boundsInRoot() },
            ) {
                ChordGlyph(controller.chordMode, LocalTint.current, Modifier.size(22.dp))
                if (roomy) Label(controller.chordMode.title(true))
            }
            RangeStepper(controller)
            if (width >= 715.dp) {
                Pill(onClick = { controller.fretless = !controller.fretless },
                    selected = controller.fretless, accent = Color(0xFF7CDEFF),
                    horizontalPadding = if (wide) 14.dp else 0.dp,
                    description = words("Toggle free pitch", "تغییر لغزش آزاد")) {
                    PitchModeGlyph(controller.fretless)
                    if (wide) Label(if (controller.fretless) words("Free", "آزاد") else words("Snap", "پرده‌دار"))
                }
            }
            Pill(
                onClick = { controller.hold = !controller.hold },
                selected = controller.hold, accent = Color(0xFFFFBC72),
                description = words("Hold notes", "نگه داشتن صداها"), horizontalPadding = 13.dp,
            ) { Label(words("Hold", "نگه‌دار")) }
            Pill(
                onClick = onTogglePanel,
                selected = true, accent = if (panelOpen) PrismColors.Paper else Color(0xFFC0A7FF),
                horizontalPadding = if (roomy) 14.dp else 0.dp,
                description = words("Sound panel", "تنظیم صدا"),
            ) {
                SliderGlyph(selected = panelOpen)
                if (roomy) Label(if (panelOpen) words("Done", "بستن") else words("Studio", "صدا"))
            }
        }
    }
}

/** Where the chord pill sits, so the popover can open beneath it. Read only on tap. */
private class AnchorHolder {
    var rect: Rect = Rect.Zero
}

@Composable
fun PrismMark(showWord: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.padding(end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(33.dp)) {
            val w = size.width
            fun facet(x: Float, y: Float, end: Float, a: Color, b: Color) {
                val path = Path().apply {
                    moveTo(w * .5f, w * .04f)
                    lineTo(w * x, w * y)
                    lineTo(w * end, w * .89f)
                    close()
                }
                drawPath(path, Brush.verticalGradient(listOf(a, b)))
            }
            facet(0f, .89f, .37f, Color.White, Color(0xFF43F1FF))
            facet(.29f, .89f, .72f, Color(0xFFF0DEFF), Color(0xFF856BFF))
            facet(.62f, .89f, 1f, Color.White, Color(0xFFFF62A9))
        }
        if (showWord) Label(words("Prism", "منشور"), Modifier.padding(start = 7.dp), PrismType.wordmark)
    }
}

/**
 * The current sound. Swipe it sideways to step through the library, tap it to
 * open the library. Its glyph shows the engine, tinted with the sound's colour.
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
            .fillMaxWidth()
            .glass()
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(words("Next sound", "صدای بعدی")) { step(1); true },
                    CustomAccessibilityAction(words("Previous sound", "صدای پیشین")) { step(-1); true },
                )
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showArrows) RoundIcon(words("Previous sound", "صدای پیشین"), onClick = { step(-1) }) { Chevron(left = !persian) }
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val dx = drag.value * if (persian) -1f else 1f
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
                    onClickLabel = words("Open sound panel", "گشودن مجموعهٔ صداها"),
                    onClick = onOpen,
                )
                .padding(start = if (showArrows) 2.dp else 10.dp, end = if (showArrows) 2.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AnimatedContent(
                targetState = controller.presetIndex,
                transitionSpec = {
                    val d = if (persian) -direction else direction
                    (slideInHorizontally(tween(260)) { d * it / 2 } + fadeIn(tween(200)))
                        .togetherWith(slideOutHorizontally(tween(220)) { -d * it / 2 } + fadeOut(tween(160)))
                        .using(SizeTransform(clip = true))
                },
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        // Follow the finger a little, so the swipe feels attached.
                        translationX = drag.value * 0.35f
                        alpha = 1f - (abs(drag.value) / (threshold * 4f)).coerceAtMost(0.5f)
                    },
                label = "preset",
            ) { index ->
                val preset = Presets.all[index]
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    val tint = PitchColors.glow(preset.hue)
                    Box(Modifier.size(32.dp).background(tint.copy(alpha = .16f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        EngineGlyph(preset.engine, tint, Modifier.size(21.dp, 17.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Label(preset.title, style = PrismType.presetName.copy(fontSize = 12.sp))
                        Label(preset.category.title, style = PrismType.caption, color = tint)
                    }
                }
            }
            if (controller.presetEdited) Dot(PrismColors.Mist)
            if (!showArrows) Box(Modifier.graphicsLayer { rotationZ = 90f }) { Chevron(left = false) }
        }
        if (showArrows) RoundIcon(words("Next sound", "صدای بعدی"), onClick = { step(1) }) { Chevron(left = persian) }
    }
}

@Composable
private fun ScaleButton(controller: SynthController, onClick: () -> Unit, short: Boolean) {
    val rootColor = PitchColors.lane(controller.root.toFloat())
    val scaleName = controller.scale.title(short)
    Pill(onClick = onClick, accent = rootColor, description = words("Key and scale", "پایه و گام"), horizontalPadding = 11.dp) {
        GlowDot(rootColor, size = 9.dp)
        Label("${pitch(controller.root)} $scaleName",
            style = PrismType.control.copy(fontSize = if (short && persian) 13.sp else 15.sp),
            modifier = Modifier.widthIn(max = if (short) 120.dp else 188.dp))
    }
}

/** Shifts the whole surface by octaves; shows the lowest note on screen. */
@Composable
private fun RangeStepper(controller: SynthController) {
    Row(
        modifier = Modifier.height(48.dp).glass(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIcon(words("Octave down", "یک هنگام بم‌تر"), enabled = controller.octave > SynthController.MIN_OCTAVE, onClick = { controller.shiftOctave(-1) }) {
            Minus()
        }
        Label(
            pitch((controller.octave + 1) * 12 + controller.root, octave = true),
            modifier = Modifier.semantics { contentDescription = words("Lowest note", "بم‌ترین صدا") },
        )
        RoundIcon(words("Octave up", "یک هنگام زیرتر"), enabled = controller.octave < SynthController.MAX_OCTAVE, onClick = { controller.shiftOctave(1) }) {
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
