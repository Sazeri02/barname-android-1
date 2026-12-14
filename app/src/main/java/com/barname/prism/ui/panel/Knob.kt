package com.barname.prism.ui.panel

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.barname.prism.model.*
import com.barname.prism.ui.Label
import com.barname.prism.ui.LocalHaptics
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * A ring knob. Drag up or down anywhere on it or its name (a full turn is a
 * 180 dp drag), double-tap to return to the default. While it turns, the value
 * floats above the finger and small ticks mark every tenth of the travel.
 * Horizontal swipes pass through so the panel can still scroll.
 */
@Composable
fun Knob(
    param: Param,
    value: Float,
    accent: Color,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 56.dp,
    label: String = param.title,
    format: (Float) -> String = param::format,
    /** Haptic ticks across the travel; named stops can ask for fewer. */
    detents: Int = 10,
) {
    val haptics = LocalHaptics.current
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val steps by rememberUpdatedState(detents)
    var positionOnDrag by remember { mutableStateOf(0f) }
    var active by remember { mutableStateOf(false) }
    var lastDetent by remember { mutableIntStateOf(-1) }
    val travel = with(LocalDensity.current) { 180.dp.toPx() }
    val position = param.toNormalized(value)
    val emphasis by animateFloatAsState(if (active) 1f else 0f, tween(140), label = "knobActive")
    val bubble by animateFloatAsState(
        if (active) 1f else 0f,
        if (active) spring(dampingRatio = 0.55f, stiffness = 600f) else tween(160),
        label = "knobBubble",
    )
    val formatted = reading(format(value))

    fun detentOf(p: Float) = floor(p * steps + 0.0001f).toInt().coerceIn(0, steps)

    Column(
        modifier = modifier
            .zIndex(if (active) 1f else 0f)
            .width(diameter + 22.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                stateDescription = formatted
                progressBarRangeInfo = ProgressBarRangeInfo(position, 0f..1f)
                setProgress { target ->
                    change(param.fromNormalized(target))
                    true
                }
            }
            .pointerInput(param) {
                detectVerticalDragGestures(
                    onDragStart = {
                        active = true
                        positionOnDrag = param.toNormalized(current)
                        lastDetent = detentOf(positionOnDrag)
                        haptics.tick()
                    },
                    onDragEnd = { active = false },
                    onDragCancel = { active = false },
                ) { pointer, dy ->
                    pointer.consume()
                    // Move away from the dial horizontally for fine adjustment.
                    val precision = 1f + kotlin.math.abs(pointer.position.x - size.width / 2f) / size.width
                    val next = (positionOnDrag - dy / (travel * precision)).coerceIn(0f, 1f)
                    positionOnDrag = next
                    val detent = detentOf(next)
                    if (detent != lastDetent) {
                        lastDetent = detent
                        haptics.tick()
                    }
                    change(param.fromNormalized(next))
                }
            }
            .pointerInput(param) {
                detectTapGestures(onDoubleTap = {
                    haptics.confirm()
                    change(param.default)
                })
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            modifier = Modifier
                .size(diameter)
                .drawBehind { drawKnob(position, accent, emphasis) },
            contentAlignment = Alignment.Center,
        ) {
            if (param == Param.Shape) {
                WaveGlyph(value, accent, Modifier.size(diameter * 0.42f))
            } else {
                val scale = when {
                    formatted.length >= 7 -> 0.74f
                    formatted.length >= 5 -> 0.84f
                    else -> 1f
                }
                val compact = if (persian && formatted.length > 7) {
                    // The lifted value bubble always spells out the full unit.
                    formatted.substringBefore(" ")
                } else formatted
                Label(compact, style = PrismType.value.copy(fontSize = PrismType.value.fontSize * scale))
            }
            if (bubble > 0.01f) ValueBubble(formatted, accent, bubble, lift = diameter)
        }
        Label(
            if (param == Param.Shape) formatted else label,
            style = PrismType.label,
            color = if (active) PrismColors.Paper else PrismColors.Mist,
        )
    }
}

/** The value, large, floating above the knob while a finger turns it. */
@Composable
private fun ValueBubble(text: String, accent: Color, progress: Float, lift: Dp) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            // Sit above the knob without taking up layout space.
            .layout { measurable, _ ->
                val p = measurable.measure(androidx.compose.ui.unit.Constraints())
                layout(0, 0) { p.place(-p.width / 2, -lift.roundToPx() / 2 - p.height - 10.dp.roundToPx()) }
            }
            .graphicsLayer {
                alpha = progress.coerceIn(0f, 1f)
                scaleX = 0.7f + 0.3f * progress
                scaleY = 0.7f + 0.3f * progress
                transformOrigin = TransformOrigin(0.5f, 1f)
            },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .clip(shape)
                    .background(accent)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Label(text, style = PrismType.bubble, color = PrismColors.Ink)
            }
            Canvas(Modifier.size(width = 12.dp, height = 6.dp)) {
                val p = Path().apply {
                    moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2f, size.height); close()
                }
                drawPath(p, accent)
            }
        }
    }
}

private fun DrawScope.drawKnob(position: Float, accent: Color, emphasis: Float) {
    val stroke = 3.5.dp.toPx()
    val inset = stroke * 1.6f
    val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
    val topLeft = Offset(inset, inset)
    val sweep = 270f * position

    drawArc(
        PrismColors.Paper.copy(alpha = 0.09f), 135f, 270f, false, topLeft, arcSize,
        style = Stroke(stroke, cap = StrokeCap.Round),
    )
    // Tick marks around the track, brighter where the arc has reached.
    val r0 = arcSize.width / 2f + stroke * 1.25f
    for (i in 0..10) {
        val a = Math.toRadians((135f + 27f * i).toDouble())
        val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
        val lit = i / 10f <= position + 0.001f
        drawCircle(
            if (lit) accent else PrismColors.Paper,
            radius = 0.6.dp.toPx(),
            center = center + dir * r0,
            alpha = if (lit) 0.5f + 0.4f * emphasis else 0.14f,
        )
    }
    if (sweep > 0.5f) {
        drawArc(
            accent, 135f, sweep, false, topLeft, arcSize, alpha = 0.12f + 0.26f * emphasis,
            style = Stroke(stroke * 3.4f, cap = StrokeCap.Round), blendMode = BlendMode.Plus,
        )
        // The arc brightens towards its tip, so the eye finds the value.
        rotate(135f) {
            val end = (sweep / 360f).coerceAtLeast(0.01f)
            drawArc(
                Brush.sweepGradient(0f to accent.copy(alpha = 0.45f), end to accent, center = center),
                0f, sweep, false, topLeft, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
    }

    val faceRadius = size.minDimension / 2f - inset - stroke * 1.7f
    drawCircle(
        Brush.radialGradient(
            listOf(PrismColors.Haze, PrismColors.Dusk),
            center = center + Offset(-faceRadius * 0.35f, -faceRadius * 0.45f),
            radius = faceRadius * 1.7f,
        ),
        radius = faceRadius,
    )
    drawCircle(
        PrismColors.Paper.copy(alpha = 0.07f + 0.25f * emphasis),
        radius = faceRadius,
        style = Stroke(1.dp.toPx()),
    )

    val angle = Math.toRadians((135f + sweep).toDouble())
    val r = arcSize.width / 2f
    val dot = center + Offset((cos(angle) * r).toFloat(), (sin(angle) * r).toFloat())
    if (emphasis > 0f) drawCircle(accent, radius = stroke * (1.2f + 1.4f * emphasis), center = dot, alpha = 0.35f * emphasis)
    drawCircle(PrismColors.Paper, radius = stroke * (0.8f + 0.25f * emphasis), center = dot)
}

/** The oscillator's current shape, drawn small enough to sit inside a knob. */
@Composable
fun WaveGlyph(shape: Float, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val path = Path()
        val n = 48
        for (i in 0..n) {
            val t = i.toFloat() / n
            val x = t * size.width
            val y = size.height / 2f - Waves.sample(t, shape) * size.height * 0.42f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Naive versions of the engine's oscillator shapes, for drawing only. */
object Waves {
    fun sample(phase: Float, shape: Float): Float {
        val t = phase - kotlin.math.floor(phase)
        val s = shape.coerceIn(0f, 3f)
        return when {
            s < 1f -> lerp(sine(t), triangle(t), s)
            s < 2f -> lerp(triangle(t), saw(t), s - 1f)
            else -> lerp(saw(t), square(t), s - 2f)
        }
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
    private fun sine(t: Float) = sin(2.0 * Math.PI * t).toFloat()
    private fun triangle(t: Float): Float {
        var u = t + 0.25f
        if (u >= 1f) u -= 1f
        return 1f - 4f * kotlin.math.abs(u - 0.5f)
    }
    private fun saw(t: Float): Float {
        var u = t + 0.5f
        if (u >= 1f) u -= 1f
        return 2f * u - 1f
    }
    private fun square(t: Float) = if (t < 0.5f) 0.8f else -0.8f
}
