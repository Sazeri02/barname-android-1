package com.barname.prism.ui.panel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barname.prism.model.*
import com.barname.prism.ui.*
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType

internal val mint = Color(0xFF65F4C7)
internal val sky = Color(0xFF69CFFF)
internal val orchid = Color(0xFFC09AFF)
internal val melon = Color(0xFFFF9374)

// Take the first contact immediately. Other fingers can keep playing the
// instrument, or operate a second fader, without waiting for touch slop.
private fun Modifier.pad(c: SynthController, x: Param, y: Param? = null) = pointerInput(c, x, y) {
    awaitEachGesture {
        val first = awaitFirstDown()
        fun update(at: Offset) {
            val fraction = at.x / size.width
            c.set(x, x.fromNormalized(if (persian) 1f - fraction else fraction))
            y?.let { c.set(it, it.fromNormalized(1f - at.y / size.height)) }
        }
        first.consume()
        update(first.position)
        while (true) {
            val move = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
            if (!move.pressed) break
            move.consume()
            update(move.position)
        }
    }
}

@Composable
fun PerformanceDock(c: SynthController) {
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Fader(c, Param.Cutoff, melon, Modifier.weight(1f))
        Fader(c, Param.DelayMix, sky, Modifier.weight(1f))
        Fader(c, Param.ReverbMix, orchid, Modifier.weight(1f))
        Fader(c, Param.Volume, mint, Modifier.weight(1f))
    }
}

@Composable
internal fun Fader(c: SynthController, param: Param, color: Color, modifier: Modifier = Modifier) {
    val amount = param.toNormalized(c[param])
    val value = if (persian && param == Param.Cutoff) {
        digits(c[param].toInt().toString()) + " دور در ثانیه"
    } else reading(param.format(c[param]))
    Column(
        modifier.height(56.dp).pad(c, param).semantics(mergeDescendants = true) {
            contentDescription = param.title
            stateDescription = value
            progressBarRangeInfo = ProgressBarRangeInfo(amount, 0f..1f)
            setProgress { c.set(param, param.fromNormalized(it)); true }
        },
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(param.title, style = PrismType.control)
            Spacer(Modifier.weight(1f))
            Label(value, style = PrismType.value.copy(fontSize = if (value.length > 13) 10.sp else 13.sp), color = color)
        }
        Canvas(Modifier.fillMaxWidth().height(22.dp)) {
            val r = 5.dp.toPx()
            val start = if (persian) size.width - r else r
            val end = size.width - start
            val knob = Offset(start + (end - start) * amount, center.y)
            val origin = Offset(start, center.y)
            drawLine(PrismColors.Haze, origin, Offset(end, center.y), r, StrokeCap.Round)
            drawLine(color, origin, knob, r, StrokeCap.Round)
            drawCircle(color, r * 1.9f, knob, .18f)
            drawCircle(color, r * 1.15f, knob)
            drawCircle(PrismColors.Paper, r * .55f, knob)
        }
    }
}

@Composable
internal fun SpacePad(c: SynthController, modifier: Modifier) {
    val x = Param.DelayMix
    val y = Param.ReverbMix
    val desc = words("Drag across for echo, up for reverb", "برای پژواک به چپ و برای طنین به بالا بکشید")
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Label(desc, style = PrismType.label)
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF432961), Color(0xFF142040), Color(0xFF12465F))))
                .pad(c, x, y).semantics { contentDescription = desc },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val at = Offset((if (persian) 1f - c[x] else c[x]) * size.width, (1f - c[y]) * size.height)
                for (i in 1..15) for (j in 1..7) {
                    drawCircle(Color.White, .85.dp.toPx(), Offset(size.width * i / 16, size.height * j / 8), .32f)
                }
                drawLine(sky, Offset(at.x, 0f), Offset(at.x, size.height), 1.dp.toPx(), alpha = .54f)
                drawLine(orchid, Offset(0f, at.y), Offset(size.width, at.y), 1.dp.toPx(), alpha = .54f)
                val radius = 52.dp.toPx()
                drawCircle(Brush.radialGradient(listOf(orchid, Color.Transparent), at, radius), radius, at, .7f)
                drawCircle(Color.White, 13.dp.toPx(), at, style = Stroke(1.5.dp.toPx()))
                drawCircle(Color.White, 6.dp.toPx(), at)
            }
        }
    }
}
