package com.barname.prism.ui.panel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barname.prism.model.Category
import com.barname.prism.model.Engine
import com.barname.prism.model.Param
import com.barname.prism.model.PitchColors
import com.barname.prism.model.Preset
import com.barname.prism.model.Presets
import com.barname.prism.model.SynthController
import com.barname.prism.ui.Dot
import com.barname.prism.ui.EngineGlyph
import com.barname.prism.ui.GlowDot
import com.barname.prism.ui.Label
import com.barname.prism.ui.LocalHaptics
import com.barname.prism.ui.Pill
import com.barname.prism.ui.halo
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType
import kotlinx.coroutines.launch

private val KnobColumn: Dp = 74.dp
private val GraphHeight: Dp = 34.dp
private val EngineTileWidth: Dp = 70.dp
private val EngineTileHeight: Dp = 64.dp

/** Each section takes its accent from the next part of the spectrum, left to right. */
private object GroupHue {
    val engine = PitchColors.glow(0f)
    val source = PitchColors.glow(1.3f)
    val filter = PitchColors.glow(2.6f)
    val envelope = PitchColors.glow(4.6f)
    val motion = PitchColors.glow(7f)
    val space = PitchColors.glow(9.2f)
    val output = PitchColors.glow(10.8f)
}

/** A knob and how to name its value. */
private class KnobSpec(
    val param: Param,
    val label: String = param.label,
    val format: (Float) -> String = param::format,
    val detents: Int = 10,
)

/**
 * The sound editor, sliding up over the lower part of the surface. The strip of
 * surface left above it stays playable, so a held note can be shaped live.
 * Swipe down on the library to put it away.
 */
@Composable
fun SoundPanel(
    controller: SynthController,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spectrum = remember { PrismColors.spectrumBrush() }
    val scope = rememberCoroutineScope()
    val pull = remember { Animatable(0f) }
    val closeDistance = with(LocalDensity.current) { 64.dp.toPx() }
    val haptics = LocalHaptics.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = pull.value }
            .background(
                Brush.verticalGradient(
                    listOf(PrismColors.Dusk.copy(alpha = 0.97f), PrismColors.InkDeep.copy(alpha = 0.985f)),
                ),
            )
            // Swallow touches so nothing falls through to the play surface.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent()
                }
            }
            .drawBehind {
                drawRect(spectrum, size = Size(size.width, 1.5.dp.toPx()))
                // Grab bar: the panel can be pulled down and away.
                val bar = Size(36.dp.toPx(), 4.dp.toPx())
                drawRoundRect(
                    PrismColors.Paper, topLeft = Offset((size.width - bar.width) / 2f, 6.dp.toPx()), size = bar,
                    cornerRadius = CornerRadius(bar.height / 2f), alpha = 0.22f,
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(top = 12.dp, bottom = 10.dp),
    ) {
        Box(
            Modifier.pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (pull.value > closeDistance) {
                            haptics.tap()
                            onClose()
                        } else {
                            scope.launch { pull.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 500f)) }
                        }
                    },
                    onDragCancel = { scope.launch { pull.animateTo(0f) } },
                ) { change, dy ->
                    change.consume()
                    scope.launch { pull.snapTo((pull.value + dy).coerceAtLeast(0f)) }
                }
            },
        ) {
            PresetLibrary(controller, onClose)
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
        ) {
            EngineGroup(controller)
            GroupDivider()
            val source = controller.source
            val first = if (source.usesShape) {
                KnobSpec(Param.Shape, detents = 3)
            } else {
                KnobSpec(
                    Param.Color, label = source.colorLabel, format = source::formatColor,
                    detents = if (source.stopCount > 1) source.stopCount - 1 else 10,
                )
            }
            Group("Source", GroupHue.source, controller, listOf(first, KnobSpec(Param.Spread), KnobSpec(Param.Sub), KnobSpec(Param.Noise)), 2) {
                SourceGraph(controller, GroupHue.source, it)
            }
            GroupDivider()
            Group(
                "Filter", GroupHue.filter, controller,
                listOf(Param.Cutoff, Param.Resonance, Param.Drive, Param.TouchDepth, Param.FilterEnv, Param.FilterDecay).map { KnobSpec(it) }, 3,
            ) {
                FilterGraph(controller, GroupHue.filter, it)
            }
            GroupDivider()
            Group("Envelope", GroupHue.envelope, controller, listOf(Param.Attack, Param.Decay, Param.Sustain, Param.Release).map { KnobSpec(it) }, 2) {
                EnvelopeGraph(controller, GroupHue.envelope, it)
            }
            GroupDivider()
            Group(
                "Motion", GroupHue.motion, controller,
                listOf(Param.Glide, Param.VibratoDepth, Param.VibratoRate, Param.Tremolo, Param.TremoloRate).map { KnobSpec(it) }, 3,
            ) {
                MotionGraph(controller, GroupHue.motion, it)
            }
            GroupDivider()
            Group(
                "Space", GroupHue.space, controller,
                listOf(Param.Chorus, Param.DelayMix, Param.DelayTime, Param.DelayFeedback, Param.ReverbMix, Param.ReverbSize, Param.Shimmer)
                    .map { KnobSpec(it) },
                4,
            ) {
                SpaceGraph(controller, GroupHue.space, it)
            }
            GroupDivider()
            Group("Output", GroupHue.output, controller, listOf(KnobSpec(Param.Volume), KnobSpec(Param.Tape)), 1) {
                VolumeGraph(controller, GroupHue.output, it)
            }
            LatencyNote(controller)
        }
    }
}

/** Every preset, filed by category, with the current one kept in view. */
@Composable
private fun PresetLibrary(controller: SynthController, onClose: () -> Unit) {
    // Category names sit inline, ahead of their sounds.
    val library = remember {
        buildList {
            for (category in Category.entries) {
                add(category)
                Presets.all.forEachIndexed { i, p -> if (p.category == category) add(i) }
            }
        }
    }
    val itemOf = { preset: Int -> library.indexOf(preset) }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (itemOf(controller.presetIndex) - 1).coerceAtLeast(0))
    LaunchedEffect(controller.presetIndex) {
        val target = itemOf(controller.presetIndex)
        val visible = state.layoutInfo.visibleItemsInfo
        val shown = visible.firstOrNull { it.index == target }
        val viewport = state.layoutInfo.viewportEndOffset
        if (shown == null || shown.offset < 0 || shown.offset + shown.size > viewport) {
            state.animateScrollToItem((target - 1).coerceAtLeast(0))
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LazyRow(
            state = state,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(library.size, key = { library[it].toString() }) { i ->
                when (val item = library[i]) {
                    is Category -> CategoryLabel(item, first = i == 0)
                    is Int -> {
                        val preset = Presets.all[item]
                        PresetTile(
                            preset = preset,
                            selected = item == controller.presetIndex,
                            edited = item == controller.presetIndex && controller.presetEdited,
                            onClick = { controller.loadPreset(item) },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Pill(onClick = onClose, description = "Close sound panel") {
            Label("Done")
        }
    }
}

@Composable
private fun CategoryLabel(category: Category, first: Boolean) {
    Row(
        modifier = Modifier.padding(start = if (first) 0.dp else 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!first) {
            Box(Modifier.padding(end = 14.dp).width(1.dp).height(22.dp).background(PrismColors.Paper.copy(alpha = 0.1f)))
        }
        Label(category.label, style = PrismType.caption)
    }
}

@Composable
private fun PresetTile(preset: Preset, selected: Boolean, edited: Boolean, onClick: () -> Unit) {
    val haptics = LocalHaptics.current
    val spectrum = remember { PrismColors.spectrumBrush() }
    val hue = PitchColors.glow(preset.hue)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.55f), label = "tileScale")
    val lit by animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "tileLit")
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .drawBehind { halo(hue, lit * 0.55f, 14.dp.toPx()) }
            .height(48.dp)
            .clip(shape)
            .background(PrismColors.Paper.copy(alpha = 0.03f + 0.06f * lit))
            .border(1.dp, hue.copy(alpha = 0.45f * lit), shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Tab) {
                if (!selected) haptics.tick()
                onClick()
            }
            .semantics { this.selected = selected }
            .drawBehind {
                if (lit > 0f) {
                    val h = 2.dp.toPx()
                    val w = (size.width - 28.dp.toPx()) * lit
                    drawRect(spectrum, topLeft = Offset((size.width - w) / 2f, size.height - h - 3.dp.toPx()), size = Size(w, h))
                }
            }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EngineGlyph(preset.engine, hue.copy(alpha = 0.55f + 0.45f * lit), Modifier.size(width = 20.dp, height = 16.dp), strokeWidth = 1.4.dp)
            Label(
                preset.name,
                style = PrismType.presetName.copy(fontSize = PrismType.presetName.fontSize * 0.86f),
                color = if (selected) PrismColors.Paper else PrismColors.Mist,
            )
            if (edited) Dot(PrismColors.Paper.copy(alpha = 0.7f))
        }
    }
}

/** The six sound sources, as a grid of glyphs. */
@Composable
private fun EngineGroup(controller: SynthController) {
    val accent = GroupHue.engine
    Column(modifier = Modifier.padding(horizontal = 8.dp)) {
        GroupTitle("Engine", accent)
        Spacer(Modifier.height(8.dp))
        Engine.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { engine ->
                    EngineTile(engine, selected = controller.source == engine, accent = accent) {
                        controller.selectSource(engine)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(2.dp))
        Label(
            controller.source.blurb,
            style = PrismType.caption,
            modifier = Modifier.width(EngineTileWidth * 3 + 12.dp),
            maxLines = 2,
        )
    }
}

@Composable
private fun EngineTile(engine: Engine, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, spring(dampingRatio = 0.5f), label = "engineScale")
    val lit by animateFloatAsState(if (selected) 1f else 0f, tween(200), label = "engineLit")
    val ink by animateColorAsState(if (selected) PrismColors.Ink else PrismColors.Paper, tween(200), label = "engineInk")
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .drawBehind { halo(accent, lit * 0.8f, 16.dp.toPx()) }
            .size(EngineTileWidth, EngineTileHeight)
            .clip(shape)
            .background(PrismColors.glassFill)
            .drawBehind { if (lit > 0f) drawRect(accent, alpha = 0.92f * lit) }
            .border(1.dp, PrismColors.glassRim, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.RadioButton) {
                if (!selected) haptics.confirm()
                onClick()
            }
            .semantics {
                this.selected = selected
                contentDescription = "${engine.label} engine: ${engine.blurb}"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EngineGlyph(engine, if (selected) ink else accent, Modifier.size(width = 30.dp, height = 22.dp))
        Spacer(Modifier.height(5.dp))
        Label(engine.label, style = PrismType.caption, color = if (selected) ink else PrismColors.Paper)
    }
}

@Composable
private fun GroupTitle(title: String, accent: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GlowDot(accent, size = 7.dp)
        Label(title, style = PrismType.groupTitle)
    }
}

@Composable
private fun Group(
    title: String,
    accent: Color,
    controller: SynthController,
    knobs: List<KnobSpec>,
    columns: Int,
    graph: @Composable (Modifier) -> Unit,
) {
    val width = KnobColumn * columns
    val card = RoundedCornerShape(12.dp)
    Column(modifier = Modifier.width(width + 16.dp).padding(horizontal = 8.dp)) {
        GroupTitle(title, accent)
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .width(width)
                .clip(card)
                .background(Brush.verticalGradient(listOf(PrismColors.Paper.copy(alpha = 0.05f), PrismColors.Paper.copy(alpha = 0.015f))))
                .border(1.dp, PrismColors.Paper.copy(alpha = 0.06f), card)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            graph(Modifier.fillMaxWidth().height(GraphHeight))
        }
        Spacer(Modifier.height(6.dp))
        knobs.chunked(columns).forEach { row ->
            Row {
                row.forEach { spec ->
                    Box(Modifier.width(KnobColumn), contentAlignment = Alignment.Center) {
                        Knob(
                            param = spec.param,
                            value = controller[spec.param],
                            accent = accent,
                            onChange = { controller.set(spec.param, it) },
                            label = spec.label,
                            format = spec.format,
                            detents = spec.detents,
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun GroupDivider() {
    Box(
        Modifier
            .padding(vertical = 4.dp)
            .width(1.dp)
            .height(196.dp)
            .background(
                Brush.verticalGradient(
                    listOf(PrismColors.Paper.copy(alpha = 0f), PrismColors.Paper.copy(alpha = 0.09f), PrismColors.Paper.copy(alpha = 0f)),
                ),
            ),
    )
}

@Composable
private fun LatencyNote(controller: SynthController) {
    val latency = remember(controller) { controller.engine.latencyMillis() }
    val rate = controller.engine.sampleRate
    Column(
        modifier = Modifier
            .width(120.dp)
            .padding(start = 4.dp, top = 30.dp),
    ) {
        if (latency > 0) {
            Label("${latency.toInt()} ms", style = PrismType.value)
            Label("output latency", style = PrismType.label)
        }
        if (rate > 0) {
            Spacer(Modifier.height(10.dp))
            Label("${rate / 1000f} kHz".replace(".0 ", " "), style = PrismType.value)
            Label("sample rate", style = PrismType.label)
        }
    }
}
