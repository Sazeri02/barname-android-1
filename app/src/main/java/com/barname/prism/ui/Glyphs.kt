package com.barname.prism.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barname.prism.model.ChordMode
import com.barname.prism.model.Engine
import kotlin.math.exp

/** A small line drawing of how each engine makes its sound. */
@Composable
fun EngineGlyph(engine: Engine, color: Color, modifier: Modifier = Modifier, strokeWidth: Dp = 1.6.dp) {
    Canvas(modifier) { drawEngineGlyph(engine, color, strokeWidth.toPx()) }
}

fun DrawScope.drawEngineGlyph(engine: Engine, color: Color, sw: Float) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (engine) {
        Engine.Analog -> {
            // Two teeth of a saw wave.
            val p = Path().apply {
                moveTo(w * 0.06f, h * 0.72f)
                lineTo(w * 0.40f, h * 0.24f)
                lineTo(w * 0.40f, h * 0.76f)
                lineTo(w * 0.74f, h * 0.28f)
                lineTo(w * 0.74f, h * 0.72f)
                lineTo(w * 0.94f, h * 0.50f)
            }
            drawPath(p, color, style = stroke)
        }
        Engine.Keys -> {
            // A short keyboard: three white keys and two black.
            val top = h * 0.2f
            val bottom = h * 0.82f
            drawRoundRect(color, Offset(w * 0.1f, top), Size(w * 0.8f, bottom - top), CornerRadius(sw * 1.5f), style = stroke)
            for (i in 1..2) {
                val x = w * (0.1f + 0.8f * i / 3f)
                drawLine(color, Offset(x, h * 0.55f), Offset(x, bottom), sw, StrokeCap.Round)
                drawRoundRect(color, Offset(x - w * 0.07f, top), Size(w * 0.14f, h * 0.36f), CornerRadius(sw))
            }
        }
        Engine.Pluck -> {
            // A string pulled aside, and the arc it will swing back through.
            val y = h * 0.6f
            val p = Path().apply {
                moveTo(w * 0.06f, y)
                lineTo(w * 0.36f, h * 0.24f)
                lineTo(w * 0.94f, y)
            }
            drawPath(p, color, style = stroke)
            drawLine(color, Offset(w * 0.06f, y), Offset(w * 0.94f, y), sw * 0.7f, StrokeCap.Round, alpha = 0.45f)
            drawCircle(color, sw * 1.4f, Offset(w * 0.06f, y))
            drawCircle(color, sw * 1.4f, Offset(w * 0.94f, y))
        }
        Engine.Organ -> {
            // Drawbars pulled out to different lengths.
            val lengths = floatArrayOf(0.62f, 0.62f, 0.62f, 0.3f, 0.45f)
            for (i in lengths.indices) {
                val x = w * (0.14f + 0.18f * i)
                val end = h * (0.16f + lengths[i])
                drawLine(color, Offset(x, h * 0.14f), Offset(x, end), sw, StrokeCap.Round)
                drawCircle(color, sw * 1.6f, Offset(x, end + sw * 1.2f))
            }
        }
        Engine.Mallet -> {
            // Bars getting shorter, and a mallet about to strike.
            for (i in 0 until 3) {
                val bw = w * (0.78f - i * 0.17f)
                val y = h * (0.42f + i * 0.2f)
                drawRoundRect(color, Offset(w * 0.1f, y), Size(bw, h * 0.1f), CornerRadius(h * 0.05f), style = Stroke(sw * 0.9f))
            }
            drawLine(color, Offset(w * 0.6f, h * 0.3f), Offset(w * 0.9f, h * 0.08f), sw, StrokeCap.Round)
            drawCircle(color, h * 0.09f, Offset(w * 0.56f, h * 0.33f))
        }
        Engine.Choir -> {
            // A spectrum with three formant peaks: the shape of a vowel.
            val p = Path()
            val n = 40
            for (i in 0..n) {
                val t = i.toFloat() / n
                val v = 0.9f * exp(-((t - 0.18f) / 0.08f).let { it * it }) +
                    0.6f * exp(-((t - 0.5f) / 0.09f).let { it * it }) +
                    0.38f * exp(-((t - 0.8f) / 0.08f).let { it * it })
                val x = w * (0.06f + 0.88f * t)
                val y = h * (0.82f - 0.6f * v)
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            drawPath(p, color, style = stroke)
        }
    }
}

/** A stack of dots: one for single notes, more for each chord voice. */
@Composable
fun ChordGlyph(mode: ChordMode, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = size.minDimension * 0.11f
        val heights = when (mode) {
            // A single note, with the chord it could be as a ghost behind it.
            ChordMode.Off -> floatArrayOf(0.8f, 0.5f, 0.2f)
            ChordMode.Triad -> floatArrayOf(0.8f, 0.5f, 0.2f)
            ChordMode.Seventh -> floatArrayOf(0.86f, 0.62f, 0.38f, 0.14f)
            ChordMode.Ninth -> floatArrayOf(0.86f, 0.62f, 0.3f, 0.1f)
            ChordMode.Quartal -> floatArrayOf(0.88f, 0.6f, 0.36f, 0.12f)
            ChordMode.Power -> floatArrayOf(0.84f, 0.5f, 0.16f)
        }
        val n = heights.size
        val ghost = mode == ChordMode.Off
        // Stems rise to the right like a rolled chord.
        for (i in 0 until n) {
            val x = size.width * (0.22f + 0.56f * i / (n - 1))
            val y = size.height * heights[i]
            if (ghost && i > 0) {
                drawCircle(color, r * 0.8f, Offset(x, y), alpha = 0.5f, style = Stroke(r * 0.35f))
            } else {
                drawCircle(color, r, Offset(x, y))
            }
            if (i > 0 && !ghost) {
                val px = size.width * (0.22f + 0.56f * (i - 1) / (n - 1))
                val py = size.height * heights[i - 1]
                drawLine(color, Offset(px, py), Offset(x, y), r * 0.55f, StrokeCap.Round, alpha = 0.55f)
            }
        }
    }
}
