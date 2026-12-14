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
import androidx.compose.ui.graphics.drawscope.scale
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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * The instrument itself: a full-bleed night sky of lanes, one per note. Fingers
 * become light in the colour of their pitch, chords hang between their notes
 * like constellations, and the live waveform runs across the middle as a beam
 * split into the same spectrum.
 */
@Composable
fun PlaySurface(
    controller: SynthController,
    field: PlayField,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
    showIntro: Boolean = false,
) {
    val view = LocalView.current
    val density = LocalDensity.current.density
    val textMeasurer = rememberTextMeasurer(cacheSize = 128)
    val light = remember { LightField() }
    val scope = remember { ScopeTrace() }
    val sky = remember { SkyState(if (showIntro) 0f else 1f) }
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
    val visuals = remember(layout) { layout?.let { SurfaceVisuals(it, textMeasurer, density) } }

    SideEffect {
        field.fretless = controller.fretless
        field.chordMode = controller.chordMode
        field.strum = controller.strum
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
                // Nothing is playing. With motion allowed the sky keeps a slow
                // twinkle at a low frame rate; otherwise wait for a finger.
                withTimeoutOrNull(if (reducedMotion) 500L else 40L) { wake.receive() }
                if (reducedMotion) last = 0L
            }
            withFrameNanos { now ->
                val dt = if (last == 0L) 1f / 60f else ((now - last) / 1e9f).coerceIn(1e-4f, 0.05f)
                last = now
                field.update(System.nanoTime(), dt)
                light.step(dt, field, density, reducedMotion)
                scope.update(field.engine, field.lowestSoundingNote())
                sky.step(dt, scope.energy)
                val nowSettled = field.touches.isEmpty() && light.count == 0 &&
                    light.rippleCount == 0 && scope.quiet && sky.intro >= 1f
                if (!(settled && nowSettled) || !reducedMotion) frameNanos = now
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
        drawSurface(v, field, light, scope, sky, textMeasurer, controller.fretless, time, reducedMotion)
    }
}

/** Slow-moving state of the sky behind the lanes. */
class SkyState(initialIntro: Float) {
    /** 0 to 1 over the opening sweep of light; 1 when there is no intro. */
    var intro = initialIntro
        private set
    /** Sound energy smoothed over a second or so, for the glow of the sky. */
    var energy = 0f
        private set
    fun step(dt: Float, scopeEnergy: Float) {
        if (intro < 1f) intro = (intro + dt / INTRO_SECONDS).coerceAtMost(1f)
        val rate = if (scopeEnergy > energy) 2.5f else 0.6f
        energy += (scopeEnergy - energy) * (rate * dt).coerceAtMost(1f)
    }

    companion object {
        const val INTRO_SECONDS = 1.9f
    }
}

/** Brushes, stars and text that only change when the lane layout does. */
class SurfaceVisuals(val layout: PlayLayout, textMeasurer: TextMeasurer, density: Float) {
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

    /** Darkens the corners so the eye settles on the middle of the field. */
    val vignette = Brush.radialGradient(
        0f to Color.Transparent,
        0.62f to Color.Transparent,
        1f to PrismColors.InkDeep.copy(alpha = 0.6f),
        center = Offset(layout.width / 2f, layout.height * 0.45f),
        radius = maxOf(layout.width, layout.height) * 0.72f,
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

    // A fixed field of stars, denser towards the top of the sky.
    private val random = Random(notes.size * 31 + layout.width.toInt())
    val starCount = ((layout.width * layout.height) / (density * density * 2600f)).toInt().coerceIn(30, 160)
    val starX = FloatArray(starCount) { random.nextFloat() * layout.width }
    val starY = FloatArray(starCount) { random.nextFloat().pow(1.6f) * layout.height * 0.8f }
    val starR = FloatArray(starCount) { (0.5f + random.nextFloat().pow(3f) * 1.3f) * density }
    val starPhase = FloatArray(starCount) { random.nextFloat() * 6.2831855f }
    val starRate = FloatArray(starCount) { 0.4f + random.nextFloat() * 1.3f }

    val beamPath = Path()
    val threadPath = Path()

    /** Horizontal position where [note] sounds, which may lie off either edge. */
    fun xOf(note: Float): Float = (layout.positionOf(note) + 0.5f) * layout.laneWidth
}

private val LabelShadow = Shadow(color = PrismColors.InkDeep.copy(alpha = 0.85f), offset = Offset(0f, 2f), blurRadius = 14f)

private fun smooth(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun DrawScope.drawSurface(
    v: SurfaceVisuals,
    field: PlayField,
    light: LightField,
    scope: ScopeTrace,
    sky: SkyState,
    textMeasurer: TextMeasurer,
    fretless: Boolean,
    time: Float,
    reducedMotion: Boolean,
) {
    val l = v.layout
    val w = l.laneWidth
    val h = size.height
    val dp = density

    // The opening: a beam of white light crosses the sky from the left and
    // leaves each lane lit in its own colour as it passes.
    val intro = sky.intro
    val sweepX = if (intro >= 1f) Float.MAX_VALUE else (1f - (1f - intro).pow(2.2f)) * size.width * 1.15f
    fun reveal(x: Float): Float = if (intro >= 1f) 1f else smooth(0f, size.width * 0.12f, sweepX - x)

    // ---- ground: night sky ---------------------------------------------------------------
    drawRect(v.background)

    // Stars, twinkling slowly; brighter when the instrument is loud.
    val starBoost = 0.7f + 0.6f * sky.energy
    for (i in 0 until v.starCount) {
        val twinkle = if (reducedMotion) 0.7f else 0.55f + 0.45f * sin(time * v.starRate[i] + v.starPhase[i])
        val a = (0.12f + 0.4f * twinkle) * starBoost * reveal(v.starX[i])
        if (a < 0.02f) continue
        drawCircle(PrismColors.Paper, v.starR[i], Offset(v.starX[i], v.starY[i]), alpha = a.coerceAtMost(0.8f))
    }

    // Nebula: the sky above each sounding note takes on its colour.
    for (t in field.touches) {
        val g = t.glow.coerceIn(0f, 1f)
        if (g < 0.02f) continue
        val c = PitchColors.glow(t.note)
        val r = h * 0.75f
        val center = Offset(t.x, -h * 0.08f)
        drawCircle(
            Brush.radialGradient(0f to c.copy(alpha = 0.16f * g), 1f to Color.Transparent, center = center, radius = r),
            radius = r, center = center, blendMode = BlendMode.Plus,
        )
    }

    // One tinted lane per note.
    for (i in v.notes.indices) {
        val r = reveal(l.laneCenter(i))
        if (r <= 0f) continue
        drawRect(v.washes[i], topLeft = Offset(i * w, 0f), size = Size(w, h), alpha = r)
    }
    if (fretless) {
        // Exact pitches sit on the lane centres; mark them with fine threads.
        for (i in v.notes.indices) {
            val x = l.laneCenter(i)
            drawLine(v.laneColors[i].copy(alpha = if (v.isRoot[i]) 0.35f else 0.16f), Offset(x, 0f), Offset(x, h), 1f * dp, alpha = reveal(x))
        }
    } else {
        for (i in 1 until v.notes.size) {
            val x = i * w
            drawLine(PrismColors.Paper.copy(alpha = 0.05f), Offset(x, 0f), Offset(x, h), 1f * dp, alpha = reveal(x))
        }
    }

    // ---- lanes lit by sounding notes, flashing as they are struck -------------------------
    for (t in field.touches) {
        val g = t.glow
        if (g < 0.01f) continue
        for (k in t.intervals.indices) {
            val note = t.note + t.intervals[k]
            val on = voiceOnset(t, k)
            if (on <= 0f) continue
            val c = PitchColors.glow(note)
            val cx = if (fretless || k > 0) v.xOf(note) else l.laneCenter(t.lane)
            if (cx < -w || cx > size.width + w) continue
            val weight = if (k == 0) 1f else 0.62f
            val fy = (t.y / h).coerceIn(0.01f, 0.99f)
            val brush = Brush.verticalGradient(
                0f to c.copy(alpha = 0.08f * g * weight),
                fy to c.copy(alpha = 0.38f * g * weight),
                1f to c.copy(alpha = 0.05f * g * weight),
                startY = 0f,
                endY = h,
            )
            drawRect(brush, topLeft = Offset(cx - w / 2f, 0f), size = Size(w, h), alpha = on, blendMode = BlendMode.Plus)
            val strike = t.strike * on
            if (strike > 0.02f) {
                drawRect(
                    PitchColors.pale(note), topLeft = Offset(cx - w / 2f, 0f), size = Size(w, h),
                    alpha = 0.22f * strike * weight, blendMode = BlendMode.Plus,
                )
            }
        }
    }

    // ---- lane names along the bottom ---------------------------------------------------------
    for (i in v.notes.indices) {
        val tl = v.labels[i]
        val color = if (v.isRoot[i]) v.laneColors[i] else PrismColors.Mist.copy(alpha = 0.55f)
        drawText(
            tl,
            color = color,
            topLeft = Offset(l.laneCenter(i) - tl.size.width / 2f, h - tl.size.height - 16f * dp),
            alpha = reveal(l.laneCenter(i)),
        )
    }

    // ---- the beam: live waveform, pinned at both edges like a string ----------------------
    val points = scope.points
    val path = v.beamPath
    path.reset()
    val mid = h * 0.5f
    val amp = h * 0.17f
    val beamEnd = minOf(sweepX, size.width)
    for (p in 0 until points) {
        val f = p.toFloat() / (points - 1)
        val x = f * size.width
        if (x > beamEnd) break
        val pin = sin(PI * f).toFloat().pow(0.7f)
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
    if (intro < 1f) drawIntroHead(sweepX, mid, intro)

    // ---- ripples where fingers landed: three rings, split like light through glass --------
    for (i in 0 until light.rippleCount) {
        val age = light.rippleAge[i] / LightField.RIPPLE_LIFE
        val ease = 1f - (1f - age).pow(3)
        val fade = (1f - age) * (1f - age)
        val center = Offset(light.rippleX[i], light.rippleY[i])
        val radius = (20f + 92f * ease) * dp
        for (k in -1..1) {
            drawCircle(
                PitchColors.glow(light.rippleNote[i] + k * 1.5f),
                radius = radius * (1f + 0.07f * k * ease),
                center = center,
                alpha = (if (k == 0) 0.7f else 0.4f) * fade,
                style = Stroke(width = (2.6f * (1f - age) + 0.6f) * dp),
                blendMode = BlendMode.Plus,
            )
        }
    }

    // ---- sparks --------------------------------------------------------------------------------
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

    // ---- constellation: fine lines joining the fingers that are sounding -----------------------
    drawConstellation(field)

    // ---- chord satellites: each extra voice glows in its own lane, tied to the finger ---------
    for (t in field.touches) {
        if (!t.isChord) continue
        val g = t.glow.coerceIn(0f, 1.2f)
        if (g < 0.01f) continue
        val root = Offset(t.x, t.y)
        for (k in 1 until t.intervals.size) {
            val on = voiceOnset(t, k)
            if (on <= 0f) continue
            val note = t.note + t.intervals[k]
            val c = PitchColors.glow(note)
            val x = v.xOf(note)
            // Voices climb a little as they go up, like a rolled chord.
            val center = Offset(x, t.y - k * 14f * dp)
            val thread = v.threadPath
            thread.reset()
            thread.moveTo(root.x, root.y)
            val lift = (22f + 12f * k) * dp
            thread.quadraticTo((root.x + center.x) / 2f, minOf(root.y, center.y) - lift, center.x, center.y)
            drawPath(
                thread,
                Brush.linearGradient(listOf(PitchColors.glow(t.note), c), start = root, end = center),
                alpha = 0.55f * g.coerceAtMost(1f) * on,
                style = Stroke(1.3f * dp, cap = StrokeCap.Round),
                blendMode = BlendMode.Plus,
            )
            val bloom = (26f + 18f * g) * dp * (0.6f + 0.4f * on)
            drawCircle(
                Brush.radialGradient(
                    0f to c.copy(alpha = 0.5f * g * on),
                    0.35f to c.copy(alpha = 0.16f * g * on),
                    1f to Color.Transparent,
                    center = center,
                    radius = bloom,
                ),
                radius = bloom, center = center, blendMode = BlendMode.Plus,
            )
            drawCircle(PitchColors.pale(note), radius = (4.5f + 2f * t.strike) * dp, center = center, alpha = 0.9f * on)
            drawCircle(c, radius = 11f * dp, center = center, alpha = 0.55f * on * g.coerceAtMost(1f), style = Stroke(1.2f * dp))
        }
    }

    // ---- fingers: trail, bloom, hot core, contact ring ----------------------------------------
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

        val bloom = (58f + 50f * g + 24f * t.strike) * dp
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
            drawCircle(core, radius = (32f + 6f * t.strike) * dp, center = center, alpha = 0.5f, style = Stroke(1.4f * dp))
        } else if (t.held) {
            // Held notes wear a slowly turning dashed ring.
            val dash = PathEffect.dashPathEffect(floatArrayOf(5f * dp, 6f * dp), phase = time * 18f * dp)
            drawCircle(core, radius = 28f * dp, center = center, alpha = 0.6f, style = Stroke(1.4f * dp, pathEffect = dash))
        }
    }

    // ---- what each finger plays, above it, in its own light ----------------------------------
    for (t in field.touches) {
        if (!t.sounding) continue
        val c = PitchColors.glow(t.note)
        val style = if (t.isChord) PrismType.chordBloom else PrismType.noteBloom
        val tl = textMeasurer.measure(t.label, style)
        val gap = 58f * dp
        val above = t.y - gap - tl.size.height - (if (t.isChord) 14f * dp * (t.intervals.size - 1) else 0f)
        val y = if (above > 64f * dp) above else t.y + gap
        val topLeft = Offset(t.x - tl.size.width / 2f, y)
        val pop = 1f + 0.14f * t.strike
        val a = t.glow.coerceIn(0f, 1f)
        scale(pop, pivot = Offset(t.x, y + tl.size.height / 2f)) {
            // A coloured glow first, then the crisp letters over it.
            drawText(tl, color = c, topLeft = topLeft, alpha = 0.55f * a, shadow = Shadow(c, Offset.Zero, 26f * dp))
            drawText(tl, color = PrismColors.Paper, topLeft = topLeft, alpha = a, shadow = LabelShadow)
        }
    }

    drawRect(v.vignette)
}

/** 0 before a strummed chord's [k]th note starts, rising to 1 as it sounds. */
private fun voiceOnset(t: Touch, k: Int): Float {
    if (k == 0 || t.strumSeconds <= 0f) return 1f
    return ((t.age - k * t.strumSeconds) / 0.06f + 1f).coerceIn(0f, 1f)
}

private fun DrawScope.drawConstellation(field: PlayField) {
    var count = 0
    for (t in field.touches) if (t.sounding && t.glow > 0.05f) count++
    if (count < 2) return
    val sounding = field.touches.filter { it.sounding && it.glow > 0.05f }.sortedBy { it.x }
    val dp = density
    for (i in 1 until sounding.size) {
        val a = sounding[i - 1]
        val b = sounding[i]
        val pa = Offset(a.x, a.y)
        val pb = Offset(b.x, b.y)
        val g = minOf(a.glow, b.glow).coerceIn(0f, 1f)
        val brush = Brush.linearGradient(listOf(PitchColors.glow(a.note), PitchColors.glow(b.note)), start = pa, end = pb)
        drawLine(brush, pa, pb, strokeWidth = 7f * dp, alpha = 0.07f * g, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
        drawLine(
            brush, pa, pb, strokeWidth = 1f * dp, alpha = 0.42f * g, cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f * dp, 5f * dp)),
            blendMode = BlendMode.Plus,
        )
    }
}

/** The bright head of the opening sweep, trailing white light. */
private fun DrawScope.drawIntroHead(x: Float, y: Float, intro: Float) {
    val fade = 1f - smooth(0.75f, 1f, intro)
    if (fade <= 0f) return
    val dp = density
    val tail = size.width * 0.45f
    drawRect(
        Brush.horizontalGradient(
            0f to Color.Transparent,
            1f to Color.White.copy(alpha = 0.85f * fade),
            startX = x - tail,
            endX = x,
        ),
        topLeft = Offset(x - tail, y - 1.2f * dp),
        size = Size(tail, 2.4f * dp),
        blendMode = BlendMode.Plus,
    )
    val r = 90f * dp
    drawCircle(
        Brush.radialGradient(
            0f to Color.White.copy(alpha = 0.9f * fade),
            0.15f to Color.White.copy(alpha = 0.35f * fade),
            1f to Color.Transparent,
            center = Offset(x, y),
            radius = r,
        ),
        radius = r,
        center = Offset(x, y),
        blendMode = BlendMode.Plus,
    )
    // A tall, thin flare as the light hits each lane.
    drawRect(
        Brush.verticalGradient(
            0f to Color.Transparent,
            0.5f to Color.White.copy(alpha = 0.4f * fade),
            1f to Color.Transparent,
        ),
        topLeft = Offset(x - 1f * dp, 0f),
        size = Size(2f * dp, size.height),
        blendMode = BlendMode.Plus,
    )
}
