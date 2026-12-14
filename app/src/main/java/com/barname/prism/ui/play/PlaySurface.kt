package com.barname.prism.ui.play

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import com.barname.prism.model.Notes
import com.barname.prism.model.PitchColors
import com.barname.prism.model.SynthController
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The instrument itself: a full-bleed field of lanes, one per note. Fingers
 * become light in the colour of their pitch, and the live waveform runs across
 * the middle as a beam split into the same spectrum.
 */
@Composable
fun PlaySurface(
    controller: SynthController,
    field: PlayField,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
) {
    val view = LocalView.current
    val density = LocalDensity.current.density
    val textMeasurer = rememberTextMeasurer(cacheSize = 96)
    val light = remember { LightField() }
    val scope = remember { ScopeTrace() }
    val wake = remember { Channel<Unit>(Channel.CONFLATED) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var frameNanos by remember { mutableLongStateOf(0L) }

    val layout = remember(size, controller.root, controller.scaleIndex, controller.octave, controller.laneSize) {
        if (size.width == 0 || size.height == 0) {
            null
        } else {
            val lanes = (size.width / (controller.laneSize.widthDp * density)).roundToInt().coerceIn(5, 40)
            PlayLayout(
                size.width.toFloat(),
                size.height.toFloat(),
                Notes.laneNotes(controller.root, controller.scale, controller.octave, lanes),
            )
        }
    }
    val visuals = remember(layout) { layout?.let { SurfaceVisuals(it, textMeasurer) } }

    SideEffect {
        field.fretless = controller.fretless
        if (layout != null && field.layout !== layout) field.setLayout(layout)
    }
    LaunchedEffect(controller.hold) { field.setHold(controller.hold, System.nanoTime()) }

    val haptics by rememberUpdatedState(controller.haptics)
    val fretless by rememberUpdatedState(controller.fretless)
    DisposableEffect(field, view) {
        field.listener = object : PlayListener {
            override fun onTouchDown(touch: Touch) {
                wake.trySend(Unit)
                light.touchDown(touch.x, touch.y, touch.note, density, reducedMotion)
                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }

            override fun onLaneChanged(touch: Touch) {
                if (haptics && !fretless) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
        // Deliver touch samples as they arrive instead of batching them to the
        // next frame: slides and vibrato reach the engine sooner.
        if (Build.VERSION.SDK_INT >= 30) view.requestUnbufferedDispatch(InputDevice.SOURCE_TOUCHSCREEN)
        onDispose {
            field.listener = null
            field.releaseAll(System.nanoTime())
        }
    }

    LaunchedEffect(field) {
        var last = 0L
        var settled = false
        while (true) {
            if (settled) {
                // Nothing is moving: stop redrawing until a finger lands.
                withTimeoutOrNull(500) { wake.receive() }
                last = 0L
            }
            withFrameNanos { now ->
                val dt = if (last == 0L) 1f / 60f else ((now - last) / 1e9f).coerceIn(1e-4f, 0.05f)
                last = now
                field.update(System.nanoTime())
                light.step(dt, field, density, reducedMotion)
                scope.update(field.engine, field.lowestSoundingNote())
                val nowSettled = field.touches.isEmpty() && light.count == 0 &&
                    light.rippleCount == 0 && scope.quiet
                if (!(settled && nowSettled)) frameNanos = now
                settled = nowSettled
            }
        }
    }

    Canvas(
        modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .systemGestureExclusion()
            .semantics { contentDescription = "Play surface. Touch to play; higher is brighter." }
            .pointerInput(field) {
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val now = System.nanoTime()
                            for (change in event.changes) {
                                val id = change.id.value
                                when {
                                    change.changedToDownIgnoreConsumed() ->
                                        field.down(id, change.position.x, change.position.y, now)
                                    change.changedToUpIgnoreConsumed() -> field.up(id, now)
                                    change.pressed -> {
                                        // Replay batched samples so fast slides stay smooth.
                                        for (h in change.historical) field.move(id, h.position.x, h.position.y)
                                        field.move(id, change.position.x, change.position.y)
                                    }
                                }
                                change.consume()
                            }
                        }
                    }
                } finally {
                    field.releaseAll(System.nanoTime())
                }
            },
    ) {
        val time = frameNanos / 1e9f
        val v = visuals ?: return@Canvas
        drawSurface(v, field, light, scope, textMeasurer, controller.fretless, time)
    }
}

private val LabelShadow = Shadow(color = PrismColors.InkDeep.copy(alpha = 0.85f), offset = Offset(0f, 2f), blurRadius = 14f)

/** Brushes and text that only change when the lane layout does. */
class SurfaceVisuals(val layout: PlayLayout, textMeasurer: TextMeasurer) {
    val notes = layout.notes
    val laneColors = Array(notes.size) { PitchColors.lane(notes[it].toFloat()) }
    val isRoot = BooleanArray(notes.size) { Notes.pitchClass(notes[it]) == Notes.pitchClass(notes[0]) }

    val background = Brush.verticalGradient(
        0f to Color(0xFF1B1E55),
        0.55f to PrismColors.Ink,
        1f to PrismColors.InkDeep,
        startY = 0f,
        endY = layout.height,
    )

    val washes = Array(notes.size) { i ->
        val c = laneColors[i]
        val a = if (isRoot[i]) 0.24f else 0.15f
        Brush.verticalGradient(
            0f to c.copy(alpha = a),
            0.6f to c.copy(alpha = a * 0.35f),
            1f to c.copy(alpha = a * 0.12f),
            startY = 0f,
            endY = layout.height,
        )
    }

    private fun beam(color: (Float) -> Color): Brush {
        val stops = Array(notes.size) { i ->
            (layout.laneCenter(i) / layout.width) to color(notes[i].toFloat())
        }
        return Brush.horizontalGradient(*stops, startX = 0f, endX = layout.width)
    }

    val beamBrush = beam { PitchColors.glow(it) }
    val beamCoreBrush = beam { PitchColors.pale(it) }

    val labels: Array<TextLayoutResult> = Array(notes.size) { i ->
        val text = if (isRoot[i]) Notes.fullName(notes[i]) else Notes.name(notes[i])
        textMeasurer.measure(text, PrismType.laneLabel)
    }

    val beamPath = Path()
}

private fun DrawScope.drawSurface(
    v: SurfaceVisuals,
    field: PlayField,
    light: LightField,
    scope: ScopeTrace,
    textMeasurer: TextMeasurer,
    fretless: Boolean,
    time: Float,
) {
    val l = v.layout
    val w = l.laneWidth
    val h = size.height
    val dp = density

    // ---- ground: night sky with one tinted lane per note -------------------------
    drawRect(v.background)
    for (i in v.notes.indices) {
        drawRect(v.washes[i], topLeft = Offset(i * w, 0f), size = Size(w, h))
    }
    if (fretless) {
        // Exact pitches sit on the lane centres; mark them with fine threads.
        for (i in v.notes.indices) {
            val x = l.laneCenter(i)
            drawLine(v.laneColors[i].copy(alpha = if (v.isRoot[i]) 0.35f else 0.16f), Offset(x, 0f), Offset(x, h), 1f * dp)
        }
    } else {
        for (i in 1 until v.notes.size) {
            val x = i * w
            drawLine(PrismColors.Paper.copy(alpha = 0.05f), Offset(x, 0f), Offset(x, h), 1f * dp)
        }
    }

    // ---- light columns under each sounding note -----------------------------------
    for (t in field.touches) {
        val g = t.glow
        if (g < 0.01f) continue
        val c = PitchColors.glow(t.note)
        val cx = if (fretless) t.x else l.laneCenter(t.lane)
        val fy = (t.y / h).coerceIn(0.01f, 0.99f)
        val brush = Brush.verticalGradient(
            0f to c.copy(alpha = 0.08f * g),
            fy to c.copy(alpha = 0.38f * g),
            1f to c.copy(alpha = 0.05f * g),
            startY = 0f,
            endY = h,
        )
        drawRect(brush, topLeft = Offset(cx - w / 2f, 0f), size = Size(w, h), blendMode = BlendMode.Plus)
    }

    // ---- lane names along the bottom ---------------------------------------------
    for (i in v.notes.indices) {
        val tl = v.labels[i]
        val color = if (v.isRoot[i]) v.laneColors[i] else PrismColors.Mist.copy(alpha = 0.55f)
        drawText(
            tl,
            color = color,
            topLeft = Offset(l.laneCenter(i) - tl.size.width / 2f, h - tl.size.height - 16f * dp),
        )
    }

    // ---- the beam: live waveform, pinned at both edges like a string -------------
    val points = scope.points
    val path = v.beamPath
    path.reset()
    val mid = h * 0.5f
    val amp = h * 0.17f
    for (p in 0 until points) {
        val f = p.toFloat() / (points - 1)
        val pin = sin(PI * f).toFloat().pow(0.7f)
        val x = f * size.width
        val y = mid - scope.values[p] * amp * pin
        if (p == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    val e = scope.energy
    drawPath(
        path, v.beamBrush, alpha = 0.08f + 0.22f * e,
        style = Stroke(width = (12f + 18f * e) * dp, cap = StrokeCap.Round, join = StrokeJoin.Round),
        blendMode = BlendMode.Plus,
    )
    drawPath(
        path, v.beamBrush, alpha = 0.32f + 0.5f * e,
        style = Stroke(width = (2.5f + 2.5f * e) * dp, cap = StrokeCap.Round, join = StrokeJoin.Round),
        blendMode = BlendMode.Plus,
    )
    drawPath(
        path, v.beamCoreBrush, alpha = 0.2f + 0.7f * e,
        style = Stroke(width = 1.1f * dp, cap = StrokeCap.Round, join = StrokeJoin.Round),
        blendMode = BlendMode.Plus,
    )

    // ---- ripples where fingers landed -----------------------------------------------
    for (i in 0 until light.rippleCount) {
        val age = light.rippleAge[i] / LightField.RIPPLE_LIFE
        val ease = 1f - (1f - age).pow(3)
        val fade = (1f - age) * (1f - age)
        drawCircle(
            PitchColors.glow(light.rippleNote[i]),
            radius = (20f + 92f * ease) * dp,
            center = Offset(light.rippleX[i], light.rippleY[i]),
            alpha = 0.75f * fade,
            style = Stroke(width = (3f * (1f - age) + 0.6f) * dp),
            blendMode = BlendMode.Plus,
        )
    }

    // ---- sparks ---------------------------------------------------------------------------
    for (i in 0 until light.count) {
        val f = light.life[i] / light.maxLife[i]
        drawCircle(
            PitchColors.glow(light.note[i]),
            radius = light.size[i] * (0.5f + 0.5f * f),
            center = Offset(light.px[i], light.py[i]),
            alpha = (f * 1.4f).coerceAtMost(1f) * 0.85f,
            blendMode = BlendMode.Plus,
        )
    }

    // ---- fingers: trail, bloom, hot core, contact ring ---------------------------
    for (t in field.touches) {
        val g = t.glow.coerceIn(0f, 1.2f)
        if (g < 0.01f) continue
        val c = PitchColors.glow(t.note)
        val core = PitchColors.pale(t.note)
        val center = Offset(t.x, t.y)

        val trail = t.trailSize
        for (k in 1 until trail) {
            val a = t.trailIndex(k - 1)
            val b = t.trailIndex(k)
            val fade = 1f - k.toFloat() / Touch.TRAIL
            drawLine(
                c,
                Offset(t.trailX[a], t.trailY[a]),
                Offset(t.trailX[b], t.trailY[b]),
                strokeWidth = (14f * fade + 1f) * dp,
                cap = StrokeCap.Round,
                alpha = 0.28f * g * fade,
                blendMode = BlendMode.Plus,
            )
        }

        val bloom = (58f + 50f * g) * dp
        drawCircle(
            Brush.radialGradient(
                0f to c.copy(alpha = 0.55f * g),
                0.3f to c.copy(alpha = 0.22f * g),
                1f to Color.Transparent,
                center = center,
                radius = bloom,
            ),
            radius = bloom,
            center = center,
            blendMode = BlendMode.Plus,
        )
        val hot = (16f + 10f * g) * dp
        drawCircle(
            Brush.radialGradient(
                0f to Color.White.copy(alpha = 0.95f * g.coerceAtMost(1f)),
                0.45f to core.copy(alpha = 0.55f * g),
                1f to Color.Transparent,
                center = center,
                radius = hot,
            ),
            radius = hot,
            center = center,
            blendMode = BlendMode.Plus,
        )
        if (t.down) {
            drawCircle(core, radius = 32f * dp, center = center, alpha = 0.5f, style = Stroke(1.4f * dp))
        } else if (t.held) {
            // Held notes wear a slowly turning dashed ring.
            val dash = PathEffect.dashPathEffect(floatArrayOf(5f * dp, 6f * dp), phase = time * 18f * dp)
            drawCircle(core, radius = 28f * dp, center = center, alpha = 0.6f, style = Stroke(1.4f * dp, pathEffect = dash))
        }
    }

    // ---- note names above fingers ------------------------------------------------------
    for (t in field.touches) {
        if (!t.sounding) continue
        val midi = if (fretless) t.note.roundToInt() else v.notes[t.lane]
        val tl = textMeasurer.measure(Notes.fullName(midi), PrismType.noteBloom)
        val gap = 58f * dp
        val above = t.y - gap - tl.size.height
        val y = if (above > 64f * dp) above else t.y + gap
        drawText(
            tl,
            color = PrismColors.Paper,
            topLeft = Offset(t.x - tl.size.width / 2f, y),
            alpha = t.glow.coerceIn(0f, 1f),
            shadow = LabelShadow,
        )
    }
}
