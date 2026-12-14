package com.barname.prism.ui.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barname.prism.model.Param
import com.barname.prism.model.PitchColors
import com.barname.prism.model.Presets
import com.barname.prism.model.SynthController
import com.barname.prism.ui.Dot
import com.barname.prism.ui.Label
import com.barname.prism.ui.Pill
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType

private val KnobColumn: Dp = 74.dp
private val GraphHeight: Dp = 38.dp

/** Each section takes its accent from a different part of the spectrum. */
private object GroupHue {
    val oscillator = PitchColors.glow(0f)
    val filter = PitchColors.glow(2f)
    val envelope = PitchColors.glow(4.6f)
    val motion = PitchColors.glow(7f)
    val space = PitchColors.glow(9.2f)
    val output = PitchColors.glow(10.8f)
}

/**
 * The sound editor, sliding up over the lower part of the surface. The strip of
 * surface left above it stays playable, so a held note can be shaped live.
 */
@Composable
fun SoundPanel(
    controller: SynthController,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spectrum = remember { PrismColors.spectrumBrush() }
    Column(
        modifier = modifier
            .fillMaxWidth()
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
                drawRect(spectrum, size = androidx.compose.ui.geometry.Size(size.width, 1.5.dp.toPx()))
            }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(top = 10.dp, bottom = 12.dp),
    ) {
        PresetRow(controller, onClose)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            Group("Oscillator", GroupHue.oscillator, controller, listOf(Param.Shape, Param.Spread, Param.Sub, Param.Noise), 2) {
                WaveGraph(controller, GroupHue.oscillator, it)
            }
            GroupDivider()
            Group(
                "Filter", GroupHue.filter, controller,
                listOf(Param.Cutoff, Param.Resonance, Param.Drive, Param.TouchDepth, Param.FilterEnv, Param.FilterDecay), 3,
            ) {
                FilterGraph(controller, GroupHue.filter, it)
            }
            GroupDivider()
            Group("Envelope", GroupHue.envelope, controller, listOf(Param.Attack, Param.Decay, Param.Sustain, Param.Release), 2) {
                EnvelopeGraph(controller, GroupHue.envelope, it)
            }
            GroupDivider()
            Group("Motion", GroupHue.motion, controller, listOf(Param.Glide, Param.VibratoDepth, Param.VibratoRate), 2) {
                MotionGraph(controller, GroupHue.motion, it)
            }
            GroupDivider()
            Group(
                "Space", GroupHue.space, controller,
                listOf(Param.Chorus, Param.DelayMix, Param.DelayTime, Param.DelayFeedback, Param.ReverbMix, Param.ReverbSize), 3,
            ) {
                SpaceGraph(controller, GroupHue.space, it)
            }
            GroupDivider()
            Group("Output", GroupHue.output, controller, listOf(Param.Volume), 1) {
                VolumeGraph(controller, GroupHue.output, it)
            }
            LatencyNote(controller)
        }
    }
}

@Composable
private fun PresetRow(controller: SynthController, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Presets.all.forEachIndexed { index, preset ->
                PresetTab(
                    name = preset.name,
                    selected = index == controller.presetIndex,
                    edited = index == controller.presetIndex && controller.presetEdited,
                    onClick = { controller.loadPreset(index) },
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Pill(onClick = onClose, height = 40.dp, description = "Close sound panel") {
            Label("Done")
        }
    }
}

@Composable
private fun PresetTab(name: String, selected: Boolean, edited: Boolean, onClick: () -> Unit) {
    val spectrum = remember { PrismColors.spectrumBrush() }
    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) PrismColors.Paper.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .drawBehind {
                if (selected) {
                    val h = 2.dp.toPx()
                    drawRect(spectrum, topLeft = Offset(12.dp.toPx(), size.height - h), size = androidx.compose.ui.geometry.Size(size.width - 24.dp.toPx(), h))
                }
            }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Label(
                name,
                style = PrismType.presetName.copy(fontSize = PrismType.presetName.fontSize * 0.86f),
                color = if (selected) PrismColors.Paper else PrismColors.Mist,
            )
            if (edited) Dot(PrismColors.Paper.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun Group(
    title: String,
    accent: Color,
    controller: SynthController,
    params: List<Param>,
    columns: Int,
    graph: @Composable (Modifier) -> Unit,
) {
    val width = KnobColumn * columns
    Column(modifier = Modifier.width(width + 16.dp).padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Dot(accent, size = 7.dp)
            Label(title, style = PrismType.groupTitle)
        }
        Spacer(Modifier.height(8.dp))
        graph(Modifier.width(width).height(GraphHeight))
        Spacer(Modifier.height(8.dp))
        params.chunked(columns).forEach { row ->
            Row {
                row.forEach { param ->
                    Box(Modifier.width(KnobColumn), contentAlignment = Alignment.Center) {
                        Knob(
                            param = param,
                            value = controller[param],
                            accent = accent,
                            onChange = { controller.set(param, it) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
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
            .background(PrismColors.Paper.copy(alpha = 0.07f)),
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
