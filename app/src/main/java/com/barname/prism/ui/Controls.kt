package com.barname.prism.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType

/** Colour for text and glyphs inside a control, set by the control's state. */
val LocalTint = compositionLocalOf { PrismColors.Paper }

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

/**
 * The toolbar's control shape. [selected] fills it with light so on/off state
 * reads at a glance across a dark room.
 */
@Composable
fun Pill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    height: Dp = 44.dp,
    horizontalPadding: Dp = 16.dp,
    description: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(90), label = "pillScale")
    val background by animateColorAsState(
        if (selected) PrismColors.Paper else PrismColors.Dusk.copy(alpha = 0.72f),
        tween(160), label = "pillBg",
    )
    val tint = if (selected) PrismColors.Ink else PrismColors.Paper
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .height(height)
            .defaultMinSize(minWidth = height)
            .clip(CircleShape)
            .background(background)
            .border(1.dp, PrismColors.Paper.copy(alpha = if (selected) 0f else 0.1f), CircleShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .let { m -> if (description != null) m.semantics { contentDescription = description } else m }
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        CompositionLocalProvider(LocalTint provides tint) { content() }
    }
}

/** Two or more mutually exclusive options sharing one pill. */
@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
) {
    Row(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .background(PrismColors.Dusk.copy(alpha = 0.72f))
            .border(1.dp, PrismColors.Paper.copy(alpha = 0.1f), CircleShape)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (option in options) {
            val isSelected = option == selected
            val bg by animateColorAsState(
                if (isSelected) PrismColors.Paper else Color.Transparent, tween(160), label = "segBg",
            )
            Box(
                modifier = Modifier
                    .height(height - 8.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.RadioButton,
                    ) { onSelect(option) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Label(label(option), color = if (isSelected) PrismColors.Ink else PrismColors.Paper)
            }
        }
    }
}

/** A plain chip used inside sheets. */
@Composable
fun Chip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = PrismColors.Paper,
) {
    val bg by animateColorAsState(
        if (selected) accent.copy(alpha = 0.95f) else PrismColors.Paper.copy(alpha = 0.06f),
        tween(160), label = "chipBg",
    )
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Label(text, color = if (selected) PrismColors.Ink else PrismColors.Paper)
    }
}

/** Small round dot, e.g. to mark an edited preset. */
@Composable
fun Dot(color: Color, modifier: Modifier = Modifier, size: Dp = 6.dp) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Label(text, modifier = modifier.padding(bottom = 8.dp), style = PrismType.label, color = PrismColors.Mist)
}
