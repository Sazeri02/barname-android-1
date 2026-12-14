package com.barname.prism.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barname.prism.model.*
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private val WheelSize: Dp = 216.dp
private val NodeSize: Dp = 40.dp

/** Pitch classes around the circle of fifths, C at the top. */
private val Fifths = IntArray(12) { (it * 7) % 12 }

/** Key, scale and how the surface is laid out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScaleSheet(controller: SynthController, onClose: () -> Unit) {
    val rootColor = PitchColors.lane(controller.root.toFloat())
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PrismColors.InkDeep.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose,
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 880.dp)
                .drawBehind { halo(rootColor, 0.45f, 28.dp.toPx()) }
                .clip(shape)
                .background(Brush.verticalGradient(listOf(PrismColors.Haze, PrismColors.Dusk, PrismColors.InkDeep)))
                .border(1.dp, PrismColors.glassRim, shape)
                // Taps inside the sheet must not close it.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(words("Key and scale", "پایه و گام"), style = PrismType.presetName.copy(fontSize = PrismType.presetName.fontSize * 1.2f))
                Spacer(Modifier.weight(1f))
                Pill(onClick = onClose, description = words("Close key and scale", "بستن گزینش گام")) { Label(words("Done", "انجام شد")) }
            }
            Spacer(Modifier.height(8.dp))
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val choices = if (maxWidth >= 540.dp) maxWidth - WheelSize - 21.dp else maxWidth
                FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    KeyWheel(controller)
                    Column(Modifier.width(choices)) {
                        SectionLabel(words("Scale", "گام"))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Scales.all.forEachIndexed { i, scale ->
                                Chip(
                                    scale.title(),
                                    selected = controller.scaleIndex == i,
                                    onClick = { controller.scaleIndex = i },
                                    accent = rootColor,
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column {
                                SectionLabel(words("Lane width", "پهنای پرده"))
                                Segmented(
                                    options = LaneSize.entries.toList(),
                                    selected = controller.laneSize,
                                    label = { it.title },
                                    onSelect = { controller.laneSize = it },
                                )
                            }
                            Column {
                                SectionLabel(words("Haptics", "لرزش لمسی"))
                                Segmented(
                                    options = listOf(true, false),
                                    selected = controller.haptics,
                                    label = { if (it) words("On", "روشن") else words("Off", "خاموش") },
                                    onSelect = { controller.haptics = it },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The twelve keys around the circle of fifths, neighbours a fifth apart. The
 * current scale is drawn as a shape joining its notes. Tap a key, or drag
 * round the ring to scrub through them.
 */
@Composable
private fun KeyWheel(controller: SynthController) {
    val haptics = LocalHaptics.current
    val root by rememberUpdatedState(controller.root)
    val scale = controller.scale
    val rootColor = PitchColors.lane(controller.root.toFloat())
    val inScale = remember(controller.root, controller.scaleIndex) {
        BooleanArray(12).also { set -> scale.steps.forEach { set[(controller.root + it) % 12] = true } }
    }

    fun select(pc: Int) {
        if (pc == root) return
        haptics.tick()
        controller.root = pc
    }

    Box(
        modifier = Modifier
            .size(WheelSize)
            .pointerInput(Unit) {
                val ring = (WheelSize / 2 - NodeSize / 2).toPx()
                fun keyAt(p: Offset): Int? {
                    val d = p - Offset(size.width / 2f, size.height / 2f)
                    // The hub in the middle is not part of the ring.
                    if (hypot(d.x, d.y) < ring * 0.45f) return null
                    val angle = atan2(d.x, -d.y) // 0 at the top, clockwise
                    val slot = ((angle / (2f * PI.toFloat()) * 12f).roundToInt() + 12) % 12
                    return Fifths[slot]
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    keyAt(down.position)?.let { select(it) }
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        keyAt(change.position)?.let { select(it) }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // The scale's shape, and a faint ring joining every key.
        Canvas(Modifier.size(WheelSize)) {
            val ring = (WheelSize / 2 - NodeSize / 2).toPx()
            fun at(slot: Int): Offset {
                val a = slot / 12f * 2f * PI.toFloat()
                return center + Offset(sin(a) * ring, -cos(a) * ring)
            }
            drawCircle(PrismColors.Paper, radius = ring, alpha = 0.06f, style = Stroke(1.dp.toPx()))
            val shapePath = Path()
            var first = true
            for (slot in 0 until 12) {
                if (!inScale[Fifths[slot]]) continue
                val p = at(slot)
                if (first) shapePath.moveTo(p.x, p.y) else shapePath.lineTo(p.x, p.y)
                first = false
            }
            shapePath.close()
            drawPath(
                shapePath,
                Brush.radialGradient(listOf(rootColor.copy(alpha = 0.28f), rootColor.copy(alpha = 0.06f)), center, ring),
            )
            drawPath(shapePath, rootColor, alpha = 0.55f, style = Stroke(1.4.dp.toPx(), join = StrokeJoin.Round), blendMode = BlendMode.Plus)
        }
        // The hub: the key's name, large, in its own colour.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Label(
                pitch(controller.root),
                style = PrismType.chordBloom.copy(fontSize = 30.sp, textAlign = TextAlign.Center),
                color = PitchColors.glow(controller.root.toFloat()),
            )
            Label(
                scale.title(true),
                style = PrismType.caption.copy(textAlign = TextAlign.Center),
                modifier = Modifier.widthIn(max = 96.dp),
            )
        }
        for (slot in 0 until 12) {
            val pc = Fifths[slot]
            KeyNode(
                pitchClass = pc,
                slot = slot,
                selected = controller.root == pc,
                inScale = inScale[pc],
                onClick = { select(pc) },
            )
        }
    }
}

@Composable
private fun KeyNode(pitchClass: Int, slot: Int, selected: Boolean, inScale: Boolean, onClick: () -> Unit) {
    val color = PitchColors.lane(pitchClass.toFloat())
    val lit by animateFloatAsState(if (selected) 1f else 0f, tween(180), label = "keyLit")
    val pop by animateFloatAsState(if (selected) 1.12f else 1f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "keyPop")
    val ring = WheelSize / 2 - NodeSize / 2
    val a = slot / 12f * 2f * PI.toFloat()
    Box(
        modifier = Modifier
            .absoluteOffset { IntOffset((sin(a) * ring.toPx()).roundToInt(), (-cos(a) * ring.toPx()).roundToInt()) }
            .graphicsLayer { scaleX = pop; scaleY = pop }
            .drawBehind { halo(color, lit, size.minDimension / 2f) }
            .size(NodeSize)
            .clip(CircleShape)
            .background(PrismColors.InkDeep)
            .drawBehind {
                drawRect(color, alpha = if (inScale) 0.26f else 0.1f)
                if (lit > 0f) drawRect(color, alpha = lit)
            }
            .border(
                1.dp,
                when {
                    selected -> Color.White.copy(alpha = 0.8f)
                    inScale -> color.copy(alpha = 0.7f)
                    else -> color.copy(alpha = 0.25f)
                },
                CircleShape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics {
                contentDescription = words("Key of ", "پایهٔ ") + pitch(pitchClass)
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Label(
            pitch(pitchClass),
            color = when {
                selected -> PrismColors.Ink
                inScale -> PrismColors.Paper
                else -> PrismColors.Paper.copy(alpha = 0.5f)
            },
        )
    }
}
