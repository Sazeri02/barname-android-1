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
import com.barname.prism.model.Engine
import com.barname.prism.model.Param
import com.barname.prism.model.SynthController
import com.barname.prism.ui.theme.PrismColors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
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

/**
 * Pitch over time: a glide into the note, then vibrato fading in. The band
 * along the bottom is loudness, rippling with the tremolo's rotor.
 */
@Composable
fun MotionGraph(controller: SynthController, accent: Color, modifier: Modifier = Modifier) {
    val glide = controller[Param.Glide]
    val depth = controller[Param.VibratoDepth]
    val rate = controller[Param.VibratoRate]
    val tremolo = controller[Param.Tremolo]
    val rotor = controller[Param.TremoloRate]
    Canvas(modifier) {
        graphFrame()
        val seconds = 1.6f
        if (tremolo > 0.01f) {
            val band = Path()
            val m = 120
            band.moveTo(0f, size.height)
            for (i in 0..m) {
                val t = i.toFloat() / m * seconds
                val v = 0.26f * (1f - tremolo * 0.5f * (1f + sin(2f * PI.toFloat() * rotor * t)))
                band.lineTo(i.toFloat() / m * size.width, size.height * (1f - v))
            }
            band.lineTo(size.width, size.height)
            band.close()
            drawPath(band, Brush.verticalGradient(listOf(accent.copy(alpha = 0.35f), accent.copy(alpha = 0.05f)), size.height * 0.7f, size.height))
        }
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
        // Shimmer: the tail rising an octave at a time, as glints above it.
        val shimmer = controller[Param.Shimmer]
        if (shimmer > 0.01f) {
            val count = (4 + shimmer * 22f).toInt()
            for (i in 0 until count) {
                val f = (i * 0.618034f) % 1f
                val t = 0.1f + f * 0.85f
                val rise = (i % 5) / 5f
                val y = size.height * (0.75f - 0.6f * rise - 0.15f * t)
                drawCircle(
                    accent, radius = (0.8f + 1.2f * (1f - rise)).dp.toPx(),
                    center = Offset(t * size.width, y.coerceAtLeast(2f)),
                    alpha = (0.25f + 0.6f * shimmer) * (1f - t * 0.6f),
                    blendMode = BlendMode.Plus,
                )
            }
        }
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

/** What the current engine is doing, drawn the way a player would picture it. */
@Composable
fun SourceGraph(controller: SynthController, accent: Color, modifier: Modifier = Modifier) {
    val color = controller[Param.Color]
    when (controller.source) {
        Engine.Analog -> WaveGraph(controller, accent, modifier)
        Engine.Keys -> KeysGraph(color, accent, modifier)
        Engine.Pluck -> PluckGraph(color, controller[Param.Decay], accent, modifier)
        Engine.Organ -> OrganGraph(color, accent, modifier)
        Engine.Mallet -> MalletGraph(color, accent, modifier)
        Engine.Choir -> ChoirGraph(color, accent, modifier)
    }
}

/** An electric piano note: the bark of the attack settling into a pure tone. */
@Composable
private fun KeysGraph(bark: Float, accent: Color, modifier: Modifier) {
    Canvas(modifier) {
        graphFrame()
        val mid = size.height / 2f
        val amp = size.height * 0.44f
        val path = Path()
        val envelope = Path()
        val n = 220
        val cycles = 7f
        for (i in 0..n) {
            val t = i.toFloat() / n
            val env = exp(-t * 1.3f)
            val index = (0.3f + 3.2f * bark) * exp(-t * 3f)
            val ph = 2f * PI.toFloat() * cycles * t
            val tine = 0.18f * bark * sin(ph * 14f) * exp(-t * 9f)
            val v = (sin(ph + index * sin(ph)) + tine) * env
            val x = t * size.width
            if (i == 0) path.moveTo(x, mid - v * amp) else path.lineTo(x, mid - v * amp)
            if (i == 0) envelope.moveTo(x, mid - env * amp) else envelope.lineTo(x, mid - env * amp)
        }
        drawPath(envelope, accent, alpha = 0.3f, style = Stroke(1.dp.toPx()))
        strokeAndFill(path, accent, mid, closeFill = false)
    }
}

/** A plucked string: bright at first, its upper harmonics dying away. */
@Composable
private fun PluckGraph(bright: Float, decay: Float, accent: Color, modifier: Modifier) {
    Canvas(modifier) {
        graphFrame()
        val mid = size.height / 2f
        val amp = size.height * 0.46f
        val ring = (decay * 2.5f).coerceAtLeast(0.08f)
        val path = Path()
        val n = 260
        val cycles = 8f
        for (i in 0..n) {
            val t = i.toFloat() / n
            val ph = 2f * PI.toFloat() * cycles * t
            var v = 0f
            for (k in 1..8) {
                val damp = exp(-t * (0.6f + k * k * (1.15f - bright) * 0.5f) / ring)
                v += sin(ph * k) / k * damp
            }
            v *= 0.62f
            val x = t * size.width
            if (i == 0) path.moveTo(x, mid - v * amp) else path.lineTo(x, mid - v * amp)
        }
        strokeAndFill(path, accent, mid, closeFill = false)
    }
}

/** The nine drawbars of the registration, pulled out from the top. */
@Composable
private fun OrganGraph(color: Float, accent: Color, modifier: Modifier) {
    val registrations = arrayOf(
        floatArrayOf(0f, 0f, 8f, 5f, 0f, 0f, 0f, 0f, 0f),
        floatArrayOf(8f, 8f, 8f, 0f, 0f, 0f, 0f, 0f, 0f),
        floatArrayOf(8f, 8f, 8f, 8f, 0f, 0f, 0f, 0f, 2f),
        floatArrayOf(8f, 6f, 8f, 8f, 6f, 5f, 0f, 3f, 6f),
        floatArrayOf(8f, 8f, 8f, 8f, 8f, 8f, 8f, 8f, 8f),
    )
    Canvas(modifier) {
        graphFrame()
        val pos = color.coerceIn(0f, 1f) * 4f
        val i0 = pos.toInt().coerceAtMost(3)
        val t = pos - i0
        val gap = 4.dp.toPx()
        val w = (size.width - gap * 8) / 9f
        val r = androidx.compose.ui.geometry.CornerRadius(w / 2f)
        for (k in 0 until 9) {
            val level = (registrations[i0][k] + (registrations[i0 + 1][k] - registrations[i0][k]) * t) / 8f
            val x = k * (w + gap)
            // The slot the bar slides in, then the bar itself.
            drawRoundRect(PrismColors.Paper, Offset(x, 0f), Size(w, size.height), r, alpha = 0.05f)
            val h = (size.height - 2f) * level
            if (h > 0.5f) {
                // The two sub-octave bars are darker, as on the instrument.
                val a = if (k < 2) 0.6f else 1f
                drawRoundRect(
                    Brush.verticalGradient(listOf(accent.copy(alpha = 0.2f * a), accent.copy(alpha = a)), 0f, h),
                    Offset(x, 0f), Size(w, h), r,
                )
            }
        }
    }
}

/** The bar's partials along a stretched pitch axis: harmonic for marimba, wide for bell. */
@Composable
private fun MalletGraph(color: Float, accent: Color, modifier: Modifier) {
    val ratios = arrayOf(
        floatArrayOf(1f, 3.99f, 9.33f, 17.2f), floatArrayOf(1f, 4f, 10f, 15.6f), floatArrayOf(1f, 2.756f, 5.404f, 8.933f),
    )
    val amps = arrayOf(
        floatArrayOf(1f, 0.32f, 0.14f, 0.05f), floatArrayOf(1f, 0.26f, 0.1f, 0.04f), floatArrayOf(1f, 0.55f, 0.32f, 0.18f),
    )
    val decays = arrayOf(
        floatArrayOf(1.1f, 0.26f, 0.09f, 0.04f), floatArrayOf(5.5f, 1.8f, 0.55f, 0.2f), floatArrayOf(6f, 3.4f, 1.8f, 1f),
    )
    Canvas(modifier) {
        graphFrame()
        val pos = color.coerceIn(0f, 1f) * 2f
        val i0 = pos.toInt().coerceAtMost(1)
        val t = pos - i0
        fun lerp(a: FloatArray, b: FloatArray, k: Int) = a[k] + (b[k] - a[k]) * t
        val stroke = 2.dp.toPx()
        for (k in 0 until 4) {
            val ratio = lerp(ratios[i0], ratios[i0 + 1], k)
            val amp = sqrt(lerp(amps[i0], amps[i0 + 1], k))
            val ring = (lerp(decays[i0], decays[i0 + 1], k) / 6f).coerceIn(0.05f, 1f)
            val x = stroke + ln(ratio) / ln(20f) * (size.width - stroke * 2)
            val top = size.height * (1f - amp * 0.92f)
            // A halo whose width shows how long the partial rings.
            drawLine(accent, Offset(x, size.height), Offset(x, top), stroke * (1.5f + 5f * ring), StrokeCap.Round, alpha = 0.16f, blendMode = BlendMode.Plus)
            drawLine(accent, Offset(x, size.height), Offset(x, top), stroke, StrokeCap.Round)
            drawCircle(accent, radius = stroke * 1.5f, center = Offset(x, top))
        }
    }
}

/** A voice's harmonics shaped by the three formants of the vowel. */
@Composable
private fun ChoirGraph(color: Float, accent: Color, modifier: Modifier) {
    val formants = arrayOf(
        floatArrayOf(320f, 800f, 2400f), floatArrayOf(450f, 830f, 2800f), floatArrayOf(730f, 1150f, 2700f),
        floatArrayOf(530f, 1750f, 2500f), floatArrayOf(300f, 2200f, 3000f),
    )
    val gains = arrayOf(
        floatArrayOf(1f, 0.35f, 0.08f), floatArrayOf(1f, 0.5f, 0.12f), floatArrayOf(1f, 0.62f, 0.22f),
        floatArrayOf(1f, 0.5f, 0.24f), floatArrayOf(1f, 0.32f, 0.26f),
    )
    val widths = floatArrayOf(140f, 170f, 240f)
    Canvas(modifier) {
        graphFrame()
        val pos = color.coerceIn(0f, 1f) * 4f
        val i0 = pos.toInt().coerceAtMost(3)
        val t = pos - i0
        val f = FloatArray(3) { formants[i0][it] + (formants[i0 + 1][it] - formants[i0][it]) * t }
        val g = FloatArray(3) { gains[i0][it] + (gains[i0 + 1][it] - gains[i0][it]) * t }
        val lo = 120f
        val hi = 4200f
        fun response(hz: Float): Float {
            var v = 0f
            for (b in 0 until 3) {
                val d = (hz - f[b]) / widths[b]
                v += g[b] / (1f + d * d)
            }
            return v.coerceAtMost(1.1f)
        }
        fun xOf(hz: Float) = ln(hz / lo) / ln(hi / lo) * size.width
        // Harmonics of a low voice, as fine lines under the curve.
        var hz = 165f
        while (hz < hi) {
            val x = xOf(hz)
            val v = response(hz)
            drawLine(accent, Offset(x, size.height), Offset(x, size.height * (1f - v * 0.85f)), 1.dp.toPx(), alpha = 0.35f)
            hz += 165f
        }
        val path = Path()
        val n = 120
        for (i in 0..n) {
            val x = i.toFloat() / n * size.width
            val freq = lo * (hi / lo).pow(i.toFloat() / n)
            val y = size.height * (1f - response(freq) * 0.85f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        strokeAndFill(path, accent, size.height)
    }
}
