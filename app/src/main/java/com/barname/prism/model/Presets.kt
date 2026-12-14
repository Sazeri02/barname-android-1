package com.barname.prism.model

class Preset(val name: String, private val overrides: Map<Param, Float>) {
    fun values(): FloatArray {
        val v = Param.defaults()
        overrides.forEach { (param, value) -> v[param.ordinal] = value }
        return v
    }
}

object Presets {
    val all = listOf(
        Preset(
            "Glass choir",
            mapOf(
                Param.Shape to 0.45f, Param.Spread to 0.35f, Param.Sub to 0.15f, Param.Noise to 0.04f,
                Param.Cutoff to 3_600f, Param.Resonance to 0.22f, Param.FilterEnv to 0.2f,
                Param.FilterDecay to 0.9f, Param.TouchDepth to 0.55f, Param.Drive to 0.05f,
                Param.Attack to 0.22f, Param.Decay to 1.2f, Param.Sustain to 0.75f, Param.Release to 1.8f,
                Param.Glide to 0.08f, Param.VibratoRate to 5f, Param.VibratoDepth to 0.3f,
                Param.Chorus to 0.55f, Param.DelayTime to 0.42f, Param.DelayFeedback to 0.35f,
                Param.DelayMix to 0.2f, Param.ReverbSize to 0.82f, Param.ReverbMix to 0.45f,
            ),
        ),
        Preset(
            "Neon lead",
            mapOf(
                Param.Shape to 2f, Param.Spread to 0.22f, Param.Sub to 0.3f,
                Param.Cutoff to 1_900f, Param.Resonance to 0.45f, Param.FilterEnv to 0.45f,
                Param.FilterDecay to 0.35f, Param.TouchDepth to 0.7f, Param.Drive to 0.35f,
                Param.Attack to 0.004f, Param.Decay to 0.4f, Param.Sustain to 0.8f, Param.Release to 0.35f,
                Param.Glide to 0.12f, Param.VibratoRate to 5.6f, Param.VibratoDepth to 0.25f,
                Param.Chorus to 0.2f, Param.DelayTime to 0.32f, Param.DelayFeedback to 0.4f,
                Param.DelayMix to 0.25f, Param.ReverbSize to 0.5f, Param.ReverbMix to 0.2f,
            ),
        ),
        Preset(
            "Velvet pad",
            mapOf(
                Param.Shape to 1.7f, Param.Spread to 0.7f, Param.Sub to 0.25f, Param.Noise to 0.03f,
                Param.Cutoff to 1_300f, Param.Resonance to 0.15f, Param.FilterEnv to 0.25f,
                Param.FilterDecay to 1.6f, Param.TouchDepth to 0.65f, Param.Drive to 0.1f,
                Param.Attack to 0.9f, Param.Decay to 2f, Param.Sustain to 0.85f, Param.Release to 3f,
                Param.Glide to 0.15f, Param.VibratoRate to 4.2f, Param.VibratoDepth to 0.12f,
                Param.Chorus to 0.6f, Param.DelayTime to 0.5f, Param.DelayFeedback to 0.3f,
                Param.DelayMix to 0.18f, Param.ReverbSize to 0.88f, Param.ReverbMix to 0.5f,
            ),
        ),
        Preset(
            "Night bass",
            mapOf(
                Param.Shape to 2.6f, Param.Spread to 0.08f, Param.Sub to 0.7f,
                Param.Cutoff to 480f, Param.Resonance to 0.5f, Param.FilterEnv to 0.55f,
                Param.FilterDecay to 0.25f, Param.TouchDepth to 0.6f, Param.Drive to 0.5f,
                Param.Attack to 0.003f, Param.Decay to 0.5f, Param.Sustain to 0.6f, Param.Release to 0.18f,
                Param.Glide to 0.06f, Param.VibratoDepth to 0f,
                Param.Chorus to 0f, Param.DelayMix to 0.05f, Param.ReverbSize to 0.3f, Param.ReverbMix to 0.08f,
            ),
        ),
        Preset(
            "Rain pluck",
            mapOf(
                Param.Shape to 2.3f, Param.Spread to 0.12f, Param.Sub to 0.1f,
                Param.Cutoff to 900f, Param.Resonance to 0.35f, Param.FilterEnv to 0.7f,
                Param.FilterDecay to 0.22f, Param.TouchDepth to 0.5f, Param.Drive to 0.2f,
                Param.Attack to 0.002f, Param.Decay to 0.45f, Param.Sustain to 0f, Param.Release to 0.5f,
                Param.Glide to 0.02f, Param.VibratoDepth to 0f,
                Param.Chorus to 0.25f, Param.DelayTime to 0.28f, Param.DelayFeedback to 0.5f,
                Param.DelayMix to 0.35f, Param.ReverbSize to 0.72f, Param.ReverbMix to 0.35f,
            ),
        ),
        Preset(
            "Aurora",
            mapOf(
                Param.Shape to 2f, Param.Spread to 0.9f, Param.Sub to 0.2f,
                Param.Cutoff to 5_200f, Param.Resonance to 0.1f, Param.FilterEnv to 0.15f,
                Param.FilterDecay to 1.2f, Param.TouchDepth to 0.75f, Param.Drive to 0.1f,
                Param.Attack to 0.4f, Param.Decay to 1.5f, Param.Sustain to 0.8f, Param.Release to 2.5f,
                Param.Glide to 0.1f, Param.VibratoRate to 4.5f, Param.VibratoDepth to 0.15f,
                Param.Chorus to 0.4f, Param.DelayTime to 0.45f, Param.DelayFeedback to 0.55f,
                Param.DelayMix to 0.3f, Param.ReverbSize to 0.95f, Param.ReverbMix to 0.55f,
            ),
        ),
        Preset(
            "Hollow square",
            mapOf(
                Param.Shape to 3f, Param.Spread to 0.15f, Param.Sub to 0.2f,
                Param.Cutoff to 2_600f, Param.Resonance to 0.2f, Param.FilterEnv to 0.3f,
                Param.FilterDecay to 0.4f, Param.TouchDepth to 0.5f, Param.Drive to 0.15f,
                Param.Attack to 0.002f, Param.Decay to 0.3f, Param.Sustain to 0.6f, Param.Release to 0.2f,
                Param.Glide to 0.04f, Param.VibratoRate to 6f, Param.VibratoDepth to 0.15f,
                Param.Chorus to 0.15f, Param.DelayTime to 0.24f, Param.DelayFeedback to 0.35f,
                Param.DelayMix to 0.2f, Param.ReverbSize to 0.5f, Param.ReverbMix to 0.18f,
            ),
        ),
        Preset(
            "Moon sine",
            mapOf(
                Param.Shape to 0f, Param.Spread to 0f, Param.Sub to 0f,
                Param.Cutoff to 12_000f, Param.Resonance to 0f, Param.FilterEnv to 0f,
                Param.TouchDepth to 0.3f, Param.Drive to 0f,
                Param.Attack to 0.02f, Param.Decay to 0.6f, Param.Sustain to 0.9f, Param.Release to 0.9f,
                Param.Glide to 0.1f, Param.VibratoRate to 5f, Param.VibratoDepth to 0.35f,
                Param.Chorus to 0.1f, Param.DelayTime to 0.36f, Param.DelayFeedback to 0.3f,
                Param.DelayMix to 0.15f, Param.ReverbSize to 0.75f, Param.ReverbMix to 0.35f,
            ),
        ),
    )
}
