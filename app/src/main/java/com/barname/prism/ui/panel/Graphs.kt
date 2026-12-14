package com.barname.prism.ui.panel

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.barname.prism.model.Param
import com.barname.prism.model.SynthController
import com.barname.prism.ui.theme.PrismColors
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// Small live diagrams that sit above each group of knobs and show what the
// knobs below are doing to the sound.

private fun DrawScope.graphFrame() {
    drawLine(
        PrismColors.Paper.copy(alpha = 0.08f),
        Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1f,
    )
}

private fun DrawScope.strokeAndFill(path: Path, accent: Color, baseline: Float, closeFill: Boolean = true) {
    if (closeFill) {
        val fill = Path().apply {
            addPath(path)
            lineTo(size.width, baseline)
            lineTo(0f, baseline)
            close()
        }
        drawPath(
            fill,
            Brush.verticalGradient(listOf(accent.copy(alpha = 0.32f), accent.copy(alpha = 0f)), 0f, size.height),
        )
    }
    drawPath(
        path, accent, alpha = 0.25f,
        style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        blendMode = BlendMode.Plus,
    )
    drawPath(path, accent, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Two cycles of the oscillator, with ghost copies showing the unison spread. */
@Composable
fun WaveGraph(controller: SynthController, accent: Color, modifier: Modifier = Modifier) {
    val shape = controller[Param.Shape]
    val spread = controller[Param.Spread]
    val sub = controller[Param.Sub]
    Canvas(modifier) {
        graphFrame()
        val mid = size.height / 2f
        val amp = size.height * 0.4f
        fun wave(offset: Float, detune: Float): Path = Path().apply {
            val n = 120
            for (i in 0..n) {
                val t = i.toFloat() / n
                val phase = t * 2f * (1f + detune) + offset
                val x = t * size.width
                val y = mid - Waves.sample(phase, shape) * amp
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        if (sub > 0.01f) {
            val subPath = Path().apply {
                val n = 80
                for (i in 0..n) {
                    val t = i.toFloat() / n
                    val y = mid - sin(t * Math.PI.toFloat() * 2f) * amp * 0.9f
                    if (i == 0) moveTo(t * size.width, y) else lineTo(t * size.width, y)
                }
            }
            drawPath(subPath, accent, alpha = 0.35f * sub, style = Stroke(1.dp.toPx()))
        }
        if (spread > 0.01f) {
            for (k in listOf(-1f, 1f)) {
                drawPath(
                    wave(0.03f * k * spread, 0.05f * k * spread), accent, alpha = 0.16f + 0.16f * spread,
                    style = Stroke(0.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
        strokeAndFill(wave(0f, 0f), accent, mid, closeFill = false)
    }
}

/** Magnitude response of the two-stage low-pass filter. */
@Composable
fun FilterGraph(controller: SynthController, accent: Color, modifier: Modifier = Modifier) {
    val cutoff = controller[Param.Cutoff]
    val resonance = controller[Param.Resonance]
    Canvas(modifier) {
        graphFrame()
        val k = 2f - 1.88f * resonance
        val minHz = 20f
        val maxHz = 20_000f
        val topDb = 18f
        val bottomDb = -36f
        val path = Path()
        val n = 96
        for (i in 0..n) {
            val t = i.toFloat() / n
            val hz = minHz * (maxHz / minHz).pow(t)
            val w = hz / cutoff
            val w2 = w * w
            val stage1 = 1f / sqrt((1f - w2) * (1f - w2) + (k * w) * (k * w))
            val stage2 = 1f / sqrt((1f - w2) * (1f - w2) + 2f * w2)
            val db = (20f * log10(stage1 * stage2)).coerceIn(bottomDb, topDb)
            val y = (topDb - db) / (topDb - bottomDb) * size.height
            if (i == 0) path.moveTo(t * size.width, y) else path.lineTo(t * size.width, y)
        }
        // 0 dB reference
        val zero = topDb / (topDb - bottomDb) * size.height
        drawLine(PrismColors.Paper.copy(alpha = 0.06f), Offset(0f, zero), Offset(size.width, zero), 1f)
        strokeAndFill(path, accent, size.height)
    }
}

/** Attack, decay, sustain and release, with time stretched so short stages stay visible. */
@Composable
fun EnvelopeGraph(controller: SynthController, accent: Color, modifier: Modifier = Modifier) {
    val a = controller[Param.Attack]
    val d = controller[Param.Decay]
    val s = controller[Param.Sustain]
    val r = controller[Param.Release]
    Canvas(modifier) {
        graphFrame()
        fun span(seconds: Float) = sqrt(seconds.coerceAtLeast(0.001f))
        val hold = 0.55f
        val total = span(a) + span(d) + hold + span(r)
        val unit = size.width / total
        val top = size.height * 0.08f
        val bottom = size.height
        fun level(v: Float) = bottom - (bottom - top) * v

        val path = Path()
        path.moveTo(0f, bottom)
        val ax = span(a) * unit
        path.cubicTo(ax * 0.35f, level(0.7f), ax * 0.7f, level(0.98f), ax, level(1f))
        val dx = ax + span(d) * unit
        val steps = 24
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val v = s + (1f - s) * exp(-4.6f * t)
            path.lineTo(ax + (dx - ax) * t, level(v))
        }
        val hx = dx + hold * unit
        path.lineTo(hx, level(s))
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val v = s * exp(-6.9f * t)
            path.lineTo(hx + (size.width - hx) * t, level(v))
        }
        strokeAndFill(path, accent, bottom)
        // Mark where the finger lifts.
        drawLine(accent.copy(alpha = 0.4f), Offset(hx, top), Offset(hx, bottom), 1.dp.toPx())
    }
}

/** Pitch over time: a glide into the note, then vibrato fading in. */
@Composable
fun MotionGraph(controller: SynthController, accent: Color, modifier: Modifier = Modifier) {
    val glide = controller[Param.Glide]
    val depth = controller[Param.VibratoDepth]
    val rate = controller[Param.VibratoRate]
    Canvas(modifier) {
        graphFrame()
        val seconds = 1.6f
        val path = Path()
        val n = 160
        val tau = (glide / 3f).coerceAtLeast(0.004f)
        for (i in 0..n) {
            val t = i.toFloat() / n * seconds
            val glidePart = exp(-t / tau)
            val onset = ((t - 0f) * 2.2f).coerceIn(0f, 1f)
            val vib = sin(2f * Math.PI.toFloat() * rate * t) * depth * onset * onset
            val v = 0.55f - glidePart * 0.4f + vib * 0.28f
            val x = i.toFloat() / n * size.width
            val y = size.height * (1f - v.coerceIn(0.02f, 0.98f))
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        strokeAndFill(path, accent, size.height, closeFill = false)
    }
}

/** The dry hit, its echoes, and the reverb tail behind them. */
@Composable
fun SpaceGraph(controller: SynthController, accent: Color, modifier: Modifier = Modifier) {
    val time = controller[Param.DelayTime]
    val feedback = controller[Param.DelayFeedback]
    val echo = controller[Param.DelayMix]
    val size01 = controller[Param.ReverbSize]
    val reverb = controller[Param.ReverbMix]
    Canvas(modifier) {
        graphFrame()
        val seconds = 3f
        val rt60 = 0.6f + size01 * size01 * 11f
        // Reverb tail as a filled envelope.
        val tail = Path()
        tail.moveTo(0f, size.height)
        val n = 80
        for (i in 0..n) {
            val t = i.toFloat() / n * seconds
            val v = sqrt(reverb) * 0.7f * exp(-6.9f * t / rt60) * (1f - exp(-t * 30f))
            tail.lineTo(i.toFloat() / n * size.width, size.height * (1f - v))
        }
        tail.lineTo(size.width, size.height)
        tail.close()
        drawPath(
            tail,
            Brush.verticalGradient(listOf(accent.copy(alpha = 0.35f), accent.copy(alpha = 0.04f)), 0f, size.height),
        )
        val stroke = 2.dp.toPx()
        drawLine(accent, Offset(stroke, size.height), Offset(stroke, size.height * 0.06f), stroke, StrokeCap.Round)
        var t = time
        var level = sqrt(echo)
        while (t < seconds && level > 0.01f) {
            val x = t / seconds * size.width
            drawLine(
                accent, Offset(x, size.height), Offset(x, size.height * (1f - level * 0.9f)),
                stroke, StrokeCap.Round, alpha = 0.9f,
            )
            t += time
            level *= feedback
        }
    }
}

/** Output level as a rising row of bars. */
@Composable
fun VolumeGraph(controller: SynthController, accent: Color, modifier: Modifier = Modifier) {
    val volume = controller[Param.Volume]
    Canvas(modifier) {
        graphFrame()
        val bars = 9
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (bars - 1)) / bars
        val lit = volume * bars
        for (i in 0 until bars) {
            val h = size.height * (0.25f + 0.75f * (i + 1) / bars)
            val on = (lit - i).coerceIn(0f, 1f)
            drawRect(
                if (on > 0f) accent else PrismColors.Paper,
                topLeft = Offset(i * (w + gap), size.height - h),
                size = Size(w, h),
                alpha = if (on > 0f) 0.25f + 0.75f * on else 0.08f,
            )
        }
    }
}
