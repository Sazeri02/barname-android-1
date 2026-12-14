package com.barname.prism.ui.panel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barname.prism.model.*
import com.barname.prism.ui.Chip
import com.barname.prism.ui.EngineGlyph
import com.barname.prism.ui.GlowDot
import com.barname.prism.ui.Label
import com.barname.prism.ui.LocalHaptics
import com.barname.prism.ui.Pill
import com.barname.prism.ui.halo
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType
import kotlin.math.sin
import kotlinx.coroutines.launch

internal val StudioHeight = 298.dp
private val KnobColumn: Dp = 80.dp
private val GraphHeight: Dp = 24.dp
private val EngineTileWidth: Dp = 70.dp
private val EngineTileHeight: Dp = 60.dp

/** Each section takes its accent from the next part of the spectrum, left to right. */
private object GroupHue {
    val engine = PitchColors.glow(0f)
    val source = PitchColors.glow(1.3f)
    val filter = PitchColors.glow(2.6f)
    val envelope = PitchColors.glow(4.6f)
}

/** A knob and how to name its value. */
private class KnobSpec(
    val param: Param,
    val label: String = param.title,
    val format: (Float) -> String = param::format,
    val detents: Int = 10,
)

enum class Page(val title: String) {
    Sounds(words("Sounds", "صداها")),
    Voice(words("Voice", "ساز")),
    Motion(words("Motion", "جنبش")),
    Space(words("Space", "فضا")),
    Master(words("Master", "خروجی")),
}

/**
 * The sound editor, sliding up over the lower part of the surface. The strip of
 * surface left above it stays playable, so a held note can be shaped live.
 * Swipe down on the tab row to put it away.
 */
@Composable
fun SoundPanel(
    controller: SynthController,
    page: Page,
    onPage: (Page) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val availableForTitle = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 805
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
                    listOf(PrismColors.Dusk, PrismColors.InkDeep),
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
            .height(StudioHeight)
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
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Page.entries.forEach { tab ->
                        Chip(tab.title, selected = page == tab, accent = orchid, onClick = { onPage(tab) })
                    }
                }
                Box(Modifier.widthIn(max = 165.dp)) {
                    if (availableForTitle) {
                        Label(controller.preset.title, Modifier.padding(horizontal = 14.dp),
                            PrismType.presetName.copy(fontSize = 12.sp), PitchColors.glow(controller.preset.hue))
                    }
                }
                if (page != Page.Sounds) {
                    Pill(onClick = { controller.loadPreset(controller.presetIndex) },
                        horizontalPadding = 10.dp, description = words("Restore preset", "بازگرداندن صدای نخست")) {
                        Label(words("Reset", "بازنشانی"))
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Pill(onClick = onClose, description = words("Close sound panel", "بستن تنظیم صدا"),
                    selected = true, accent = mint, horizontalPadding = 14.dp) {
                    Label(words("Done", "بستن"))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().height(218.dp).padding(horizontal = 10.dp)) {
            val available = maxWidth
            when (page) {
                Page.Sounds -> Library(controller)
                Page.Voice -> Row(Modifier.horizontalScroll(rememberScrollState())) {
                    EngineGroup(controller)
                    GroupDivider()
                    val source = controller.source
                    val first = if (source.usesShape) KnobSpec(Param.Shape, detents = 3) else
                        KnobSpec(Param.Color, source.timbre, source::formatColor,
                            if (source.stopCount > 1) source.stopCount - 1 else 10)
                    Group(words("Source", "سرچشمه"), GroupHue.source, controller,
                        listOf(first, KnobSpec(Param.Spread), KnobSpec(Param.Sub), KnobSpec(Param.Noise)), 2) {
                        SourceGraph(controller, GroupHue.source, it)
                    }
                    GroupDivider()
                    Group(words("Filter", "پالایش"), GroupHue.filter, controller,
                        specs(Param.Cutoff, Param.Resonance, Param.Drive, Param.TouchDepth, Param.FilterEnv, Param.FilterDecay), 3) {
                        FilterGraph(controller, GroupHue.filter, it)
                    }
                    GroupDivider()
                    Group(words("Envelope", "پوش صدا"), GroupHue.envelope, controller,
                        specs(Param.Attack, Param.Decay, Param.Sustain, Param.Release), 2) {
                        EnvelopeGraph(controller, GroupHue.envelope, it)
                    }
                }
                Page.Motion -> Row(Modifier.horizontalScroll(rememberScrollState())) {
                    Column(Modifier.width((available * .44f).coerceAtLeast(230.dp)).padding(horizontal = 14.dp)) {
                        GroupTitle(words("Pitch", "زیر و بمی"), sky)
                        Spacer(Modifier.height(12.dp))
                        MotionGraph(controller, sky, Modifier.fillMaxWidth().height(84.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            for (param in listOf(Param.Glide, Param.VibratoDepth, Param.VibratoRate)) {
                                Knob(param, controller[param], sky, { controller.set(param, it) })
                            }
                        }
                    }
                    GroupDivider()
                    for ((amount, rate, color) in listOf(
                        Triple(Param.Tremolo, Param.TremoloRate, orchid),
                        Triple(Param.Chorus, Param.ChorusRate, mint),
                    )) {
                        Column(Modifier.width((available * .275f).coerceAtLeast(165.dp)).padding(horizontal = 14.dp)) {
                            GroupTitle(amount.title, color)
                            Spacer(Modifier.height(12.dp))
                            Fader(controller, amount, color)
                            Fader(controller, rate, color)
                        }
                    }
                }
                Page.Space -> Row(Modifier.horizontalScroll(rememberScrollState())) {
                    Group(words("Echo", "پژواک"), sky, controller,
                        specs(Param.DelayMix, Param.DelayTime, Param.DelayFeedback, Param.DelayTone), 2) {
                        SpaceGraph(controller, sky, it)
                    }
                    SpacePad(controller, Modifier.width((available - 362.dp).coerceAtLeast(250.dp))
                        .fillMaxHeight().padding(horizontal = 12.dp, vertical = 3.dp))
                    Group(words("Hall", "تالار"), orchid, controller,
                        specs(Param.ReverbMix, Param.ReverbSize, Param.Air, Param.Shimmer), 2) {
                        SpaceGraph(controller, orchid, it)
                    }
                }
                Page.Master -> Row(Modifier.horizontalScroll(rememberScrollState())) {
                    Column(Modifier.width(178.dp).padding(horizontal = 12.dp)) {
                        GroupTitle(words("Output", "خروجی"), mint)
                        Spacer(Modifier.height(10.dp))
                        VolumeGraph(controller, mint, Modifier.fillMaxWidth().height(54.dp))
                        Spacer(Modifier.height(12.dp))
                        Knob(Param.Tape, controller[Param.Tape], melon, { controller.set(Param.Tape, it) },
                            Modifier.align(Alignment.CenterHorizontally), diameter = 74.dp)
                    }
                    Column(Modifier.width((available - 320.dp).coerceAtLeast(250.dp)).padding(horizontal = 16.dp)) {
                        GroupTitle(words("Effects", "جلوه‌های صوتی"), orchid)
                        Spacer(Modifier.height(8.dp))
                        Fader(controller, Param.Fx, orchid)
                        Fader(controller, Param.Width, melon)
                        Fader(controller, Param.Volume, mint)
                    }
                    LatencyNote(controller)
                }
            }
        }
    }
}

private fun specs(vararg params: Param) = params.map { KnobSpec(it) }

@Composable
private fun Library(controller: SynthController) {
    var category by rememberSaveable { mutableStateOf(controller.preset.category) }
    LaunchedEffect(controller.presetIndex) { category = controller.preset.category }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.width(112.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Category.entries.forEach { c ->
                Chip(c.title, selected = category == c, accent = mint, onClick = { category = c })
            }
        }
        val sounds = remember(category) { Presets.all.indices.filter { Presets.all[it].category == category }.chunked(2) }
        val list = rememberLazyListState()
        LaunchedEffect(category, controller.presetIndex) {
            val i = sounds.indexOfFirst { controller.presetIndex in it }
            if (i < 0) list.scrollToItem(0)
            else if (list.layoutInfo.visibleItemsInfo.none { it.index == i && it.offset >= 0 &&
                    it.offset + it.size <= list.layoutInfo.viewportEndOffset }) list.scrollToItem(i)
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val cardWidth = ((maxWidth - 10.dp * (sounds.size - 1)) / sounds.size).coerceIn(165.dp, 300.dp)
            LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(sounds.size) { index ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        sounds[index].forEach { id ->
                            SoundCard(id, controller, cardWidth)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundCard(id: Int, c: SynthController, width: Dp) {
    val p = Presets.all[id]
    val selected = c.presetIndex == id
    val tint = PitchColors.glow(p.hue)
    val other = PitchColors.glow(p.hue + 3f)
    val shape = RoundedCornerShape(18.dp)
    val haptics = LocalHaptics.current
    Box(
        Modifier.size(width, 101.dp).clip(shape)
            .background(Brush.linearGradient(listOf(tint.copy(.27f), PrismColors.Ink, other.copy(.32f))))
            .border(if (selected) 2.dp else 1.dp, tint.copy(if (selected) 1f else .23f), shape)
            .clickable(role = Role.RadioButton) { haptics.confirm(); c.loadPreset(id) }
            .semantics { this.selected = selected },
    ) {
        Canvas(Modifier.fillMaxWidth().height(51.dp)) {
            val wave = Path()
            val ink = Brush.horizontalGradient(listOf(tint, other))
            for (j in 0..13) {
                wave.reset()
                for (i in 0..80) {
                    val x = i / 80f
                    val y = .54f + .19f * sin(8f * x + id + j * .14f) +
                        .16f * sin((12 + id % 7) * x + j * .08f) + .016f * (j - 6)
                    if (i == 0) wave.moveTo(0f, y * size.height) else wave.lineTo(x * size.width, y * size.height)
                }
                drawPath(wave, ink, alpha = .35f + j * .04f, style = Stroke(.72.dp.toPx()))
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 9.dp)) {
            Label(p.title, style = PrismType.presetName.copy(fontSize = 12.sp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                EngineGlyph(p.engine, tint, Modifier.size(18.dp, 13.dp))
                Label(p.engine.title, style = PrismType.caption, color = tint)
                if (selected) GlowDot(tint, size = 6.dp)
            }
        }
    }
}

/** The six sound sources, as a grid of glyphs. */
@Composable
private fun EngineGroup(controller: SynthController) {
    val accent = GroupHue.engine
    Column(modifier = Modifier.padding(horizontal = 8.dp)) {
        GroupTitle(words("Engine", "ساز"), accent)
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
            controller.source.description,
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
                contentDescription = engine.title + " · " + engine.description
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EngineGlyph(engine, if (selected) ink else accent, Modifier.size(width = 30.dp, height = 22.dp))
        Spacer(Modifier.height(5.dp))
        Label(engine.title, style = PrismType.caption, color = if (selected) ink else PrismColors.Paper)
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
                            diameter = 51.dp,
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
            Label(reading("${latency.toInt()} ms"), style = PrismType.value, maxLines = 2)
            Label(words("Output latency", "درنگ خروجی"), style = PrismType.label)
        }
        if (rate > 0) {
            Spacer(Modifier.height(10.dp))
            Label(reading("${rate / 1000f} kHz".replace(".0 ", " ")), style = PrismType.value, maxLines = 2)
            Label(words("Sample rate", "نرخ نمونه‌برداری"), style = PrismType.label)
        }
    }
}
