package com.barname.prism.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barname.prism.model.*
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType
import kotlinx.coroutines.launch

/** Colour for text and glyphs inside a control, set by the control's state. */
val LocalTint = compositionLocalOf { PrismColors.Paper }

/** Touch feedback that follows the player's haptics setting. */
class Haptics(private val view: View?, private val enabled: () -> Boolean) {
    /** A light detent: a knob passing a step, a key wheel passing a key. */
    fun tick() = perform(HapticFeedbackConstants.CLOCK_TICK)

    /** A press on a control. */
    fun tap() = perform(HapticFeedbackConstants.VIRTUAL_KEY)

    /** A choice landing: a preset loaded, a panel dismissed by a swipe. */
    fun confirm() = perform(
        if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY,
    )

    private fun perform(constant: Int) {
        if (enabled()) view?.performHapticFeedback(constant)
    }
}

val LocalHaptics = staticCompositionLocalOf { Haptics(null) { false } }

@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = PrismType.control,
    color: Color = Color.Unspecified,
    maxLines: Int = 1,
) {
    // Explicit colour first, then the style's own, then the enclosing control's tint.
    val resolved = color.takeOrElse { style.color.takeOrElse { LocalTint.current } }
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(color = resolved),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A soft halo of [color] around a rounded shape, drawn outside the bounds. */
fun DrawScope.halo(color: Color, strength: Float, radius: Float = size.height / 2f) {
    if (strength <= 0.01f) return
    val spread = 10.dp.toPx()
    for (i in 3 downTo 1) {
        val grow = spread * i / 3f
        drawRoundRect(
            color,
            topLeft = Offset(-grow, -grow),
            size = Size(size.width + grow * 2, size.height + grow * 2),
            cornerRadius = CornerRadius(radius + grow),
            alpha = 0.09f * strength,
            blendMode = BlendMode.Plus,
        )
    }
}

/**
 * The toolbar's control shape: glass lit from above. [selected] fills it with
 * light so on/off state reads at a glance across a dark room, and [accent]
 * tints the glow around a selected pill.
 */
@Composable
fun Pill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accent: Color = PrismColors.Paper,
    height: Dp = 48.dp,
    horizontalPadding: Dp = 16.dp,
    description: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.93f else 1f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "pillScale",
    )
    val lit by animateFloatAsState(if (selected) 1f else 0f, tween(200), label = "pillLit")
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(90), label = "pillPress")
    val tint = if (selected) PrismColors.Ink else PrismColors.Paper
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .drawBehind { halo(accent, lit + press * 0.6f) }
            .height(height)
            .defaultMinSize(minWidth = height)
            .clip(RoundedCornerShape(16.dp))
            .background(PrismColors.glassFill)
            .drawBehind {
                if (lit > 0f) drawRect(accent, alpha = lit)
                if (press > 0f) drawRect(accent, alpha = 0.16f * press, blendMode = BlendMode.Plus)
            }
            .border(1.dp, PrismColors.glassRim, RoundedCornerShape(16.dp))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptics.tap()
                onClick()
            }
            .let { m -> if (description != null) m.semantics { contentDescription = description } else m }
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        CompositionLocalProvider(LocalTint provides tint) { content() }
    }
}

/** Glass background shared by grouped controls. */
fun Modifier.glass(shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp)): Modifier = this
    .clip(shape)
    .background(PrismColors.glassFill)
    .border(1.dp, PrismColors.glassRim, shape)

/**
 * Two or more mutually exclusive options sharing one pill. The light slides
 * from the old choice to the new one.
 */
@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    accent: Color = PrismColors.Paper,
) {
    val haptics = LocalHaptics.current
    val lefts = remember(options.size) { mutableStateListOf(*Array(options.size) { 0f }) }
    val widths = remember(options.size) { mutableStateListOf(*Array(options.size) { 0f }) }
    val index = options.indexOf(selected).coerceAtLeast(0)
    val thumbLeftAnim = remember { Animatable(0f) }
    val thumbWidthAnim = remember { Animatable(0f) }
    val targetLeft = lefts[index]
    val targetWidth = widths[index]
    LaunchedEffect(targetLeft, targetWidth) {
        if (targetWidth <= 0f) return@LaunchedEffect
        if (thumbWidthAnim.value <= 0f) {
            // First placement: appear in place rather than sliding in from the edge.
            thumbLeftAnim.snapTo(targetLeft)
            thumbWidthAnim.snapTo(targetWidth)
        } else {
            val motion = spring<Float>(dampingRatio = 0.72f, stiffness = 520f)
            launch { thumbLeftAnim.animateTo(targetLeft, motion) }
            launch { thumbWidthAnim.animateTo(targetWidth, motion) }
        }
    }
    val thumbLeft = thumbLeftAnim.value
    val thumbWidth = thumbWidthAnim.value
    Row(
        modifier = modifier
            .height(height)
            .glass()
            .padding(4.dp)
            .drawBehind {
                if (thumbWidth > 0f) {
                    drawRoundRect(
                        PrismColors.Paper,
                        topLeft = Offset(thumbLeft, 0f),
                        size = Size(thumbWidth, size.height),
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                    drawRoundRect(
                        accent,
                        topLeft = Offset(thumbLeft, 0f),
                        size = Size(thumbWidth, size.height),
                        cornerRadius = CornerRadius(size.height / 2f),
                        alpha = 0.12f,
                    )
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { i, option ->
            val isSelected = i == index
            val color by animateColorAsState(
                if (isSelected) PrismColors.Ink else PrismColors.Paper, tween(180), label = "segText",
            )
            Box(
                modifier = Modifier
                    .height(height - 8.dp)
                    .onPlaced {
                        // Relative to the row's content, where the thumb is drawn.
                        lefts[i] = it.positionInParent().x
                        widths[i] = it.size.width.toFloat()
                    }
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.RadioButton,
                    ) {
                        if (!isSelected) haptics.tick()
                        onSelect(option)
                    }
                    .semantics { this.selected = isSelected }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Label(label(option), color = color)
            }
        }
    }
}

/** A choice chip used inside sheets; lit with [accent] when selected. */
@Composable
fun Chip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = PrismColors.Paper,
    leading: (@Composable () -> Unit)? = null,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.55f), label = "chipScale")
    val bg by animateColorAsState(
        if (selected) accent.copy(alpha = 0.95f) else PrismColors.Paper.copy(alpha = 0.06f),
        tween(180), label = "chipBg",
    )
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .drawBehind { if (selected) halo(accent, 0.8f, 14.dp.toPx()) }
            .height(48.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, if (selected) Color.Transparent else PrismColors.Paper.copy(alpha = 0.08f), shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.RadioButton) {
                if (!selected) haptics.tick()
                onClick()
            }
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CompositionLocalProvider(LocalTint provides if (selected) PrismColors.Ink else PrismColors.Paper) {
            leading?.invoke()
            Label(text)
        }
    }
}

/** Small round dot, e.g. to mark an edited preset. */
@Composable
fun Dot(color: Color, modifier: Modifier = Modifier, size: Dp = 6.dp) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}

/** A dot that glows, for marking colour-coded things on dark glass. */
@Composable
fun GlowDot(color: Color, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    Box(
        modifier
            .size(size)
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent), radius = this.size.minDimension * 1.6f),
                    radius = this.size.minDimension * 1.6f,
                )
                drawCircle(color)
            },
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Label(text, modifier = modifier.padding(bottom = 8.dp), style = PrismType.label, color = PrismColors.Mist)
}
