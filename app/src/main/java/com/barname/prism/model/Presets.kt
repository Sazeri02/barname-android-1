package com.barname.prism.model

enum class Category(val label: String) {
    Cinematic("Cinematic"),
    Jazz("Jazz"),
    Synth("Synth"),
    Nocturne("Nocturne"),
}

/**
 * A starting point for the sound. [hue] is a pitch class (0 = C, red) whose
 * colour tints the preset's card, so similar sounds share a colour family.
 */
class Preset(
    val name: String,
    val category: Category,
    val hue: Float,
    private val overrides: Map<Param, Float>,
) {
    val engine: Engine get() = Engine.of(overrides[Param.Engine] ?: Param.Engine.default)

    fun values(): FloatArray {
        val v = Param.defaults()
        overrides.forEach { (param, value) -> v[param.ordinal] = value }
        return v
    }
}

object Presets {
    private val E = Engine.entries.associateWith { it.ordinal.toFloat() }

    val all = listOf(
        // ---- Cinematic --------------------------------------------------------------
        Preset(
            "Horizon", Category.Cinematic, hue = 8.6f,
            mapOf(
                Param.Shape to 2f, Param.Spread to 0.52f, Param.Sub to 0.17f, Param.Noise to 0.02f,
                Param.Cutoff to 1_700f, Param.Resonance to 0.15f, Param.FilterEnv to 0.22f,
                Param.FilterDecay to 2f, Param.TouchDepth to 0.7f, Param.Drive to 0.1f,
                Param.Attack to 0.085f, Param.Decay to 2.5f, Param.Sustain to 0.9f, Param.Release to 4f,
                Param.Glide to 0.18f, Param.VibratoRate to 4f, Param.VibratoDepth to 0.08f,
                Param.Chorus to 0.5f, Param.DelayTime to 0.6f, Param.DelayFeedback to 0.45f,
                Param.DelayMix to 0.2f, Param.ReverbSize to 0.95f, Param.ReverbMix to 0.58f,
                Param.Shimmer to 0.34f,
                Param.ChorusRate to 0.16f, Param.DelayTone to 3200f, Param.Air to 6700f, Param.Width to 1.12f,
            ),
        ),
        Preset(
            "Starlight bells", Category.Cinematic, hue = 6.4f,
            mapOf(
                Param.Engine to E.getValue(Engine.Mallet), Param.Color to 1f, Param.Spread to 0.6f,
                Param.Sub to 0f, Param.Cutoff to 12_000f, Param.Resonance to 0f, Param.FilterEnv to 0f,
                Param.TouchDepth to 0.4f, Param.Drive to 0f,
                Param.Attack to 0.001f, Param.Decay to 3f, Param.Sustain to 1f, Param.Release to 3.5f,
                Param.Glide to 0.02f, Param.VibratoDepth to 0f,
                Param.Chorus to 0.2f, Param.DelayTime to 0.48f, Param.DelayFeedback to 0.5f,
                Param.DelayMix to 0.3f, Param.ReverbSize to 0.94f, Param.ReverbMix to 0.55f,
                Param.Shimmer to 0.4f,
                Param.ChorusRate to 0.11f, Param.DelayTone to 2800f, Param.Air to 4500f, Param.Width to 1.18f,
            ),
        ),
        Preset(
            "Titan brass", Category.Cinematic, hue = 0.8f,
            mapOf(
                Param.Shape to 2.2f, Param.Spread to 0.3f, Param.Sub to 0.6f, Param.Noise to 0.03f,
                Param.Cutoff to 380f, Param.Resonance to 0.25f, Param.FilterEnv to 0.6f,
                Param.FilterDecay to 1.6f, Param.TouchDepth to 0.8f, Param.Drive to 0.6f,
                Param.Attack to 0.18f, Param.Decay to 2f, Param.Sustain to 0.75f, Param.Release to 2.2f,
                Param.Glide to 0.1f, Param.VibratoRate to 4.6f, Param.VibratoDepth to 0.04f,
                Param.Chorus to 0.3f, Param.DelayTime to 0.5f, Param.DelayFeedback to 0.3f,
                Param.DelayMix to 0.12f, Param.ReverbSize to 0.9f, Param.ReverbMix to 0.45f,
                Param.Tape to 0.1f,
                Param.ChorusRate to 0.23f, Param.DelayTone to 1900f, Param.Air to 3300f, Param.Width to 0.96f,
            ),
        ),
        Preset(
            "Ether choir", Category.Cinematic, hue = 9.8f,
            mapOf(
                Param.Engine to E.getValue(Engine.Choir), Param.Color to 0.42f, Param.Spread to 0.55f,
                Param.Sub to 0.1f, Param.Noise to 0.08f, Param.Cutoff to 6_000f, Param.Resonance to 0.05f,
                Param.FilterEnv to 0f, Param.TouchDepth to 0.3f, Param.Drive to 0.05f,
                Param.Attack to 0.7f, Param.Decay to 2f, Param.Sustain to 0.95f, Param.Release to 3f,
                Param.Glide to 0.15f, Param.VibratoRate to 4.8f, Param.VibratoDepth to 0.2f,
                Param.Chorus to 0.45f, Param.DelayTime to 0.45f, Param.DelayFeedback to 0.35f,
                Param.DelayMix to 0.12f, Param.ReverbSize to 0.92f, Param.ReverbMix to 0.55f,
                Param.Shimmer to 0.35f,
                Param.ChorusRate to 0.13f, Param.DelayTone to 3400f, Param.Air to 7800f, Param.Width to 1.2f,
            ),
        ),
        Preset(
            "Glass harp", Category.Cinematic, hue = 5.6f,
            mapOf(
                Param.Engine to E.getValue(Engine.Pluck), Param.Color to 0.8f, Param.Spread to 0.25f,
                Param.Sub to 0f, Param.Cutoff to 9_000f, Param.Resonance to 0.1f, Param.FilterEnv to 0.1f,
                Param.TouchDepth to 0.4f, Param.Drive to 0f,
                Param.Attack to 0.002f, Param.Decay to 1.8f, Param.Sustain to 1f, Param.Release to 1.5f,
                Param.Glide to 0.03f, Param.VibratoDepth to 0.05f,
                Param.Chorus to 0.3f, Param.DelayTime to 0.38f, Param.DelayFeedback to 0.45f,
                Param.DelayMix to 0.28f, Param.ReverbSize to 0.9f, Param.ReverbMix to 0.5f,
                Param.Shimmer to 0.45f,
                Param.ChorusRate to 0.21f, Param.DelayTone to 3100f, Param.Air to 5600f, Param.Width to 1.1f,
            ),
        ),
        Preset(
            "Cathedral", Category.Cinematic, hue = 10.6f,
            mapOf(
                Param.Engine to E.getValue(Engine.Organ), Param.Color to 0.1f, Param.Spread to 0.4f,
                Param.Cutoff to 3_000f, Param.Resonance to 0f, Param.FilterEnv to 0f, Param.TouchDepth to 0.5f,
                Param.Drive to 0f, Param.Attack to 1.2f, Param.Decay to 2f, Param.Sustain to 1f,
                Param.Release to 4f, Param.Glide to 0.08f, Param.VibratoDepth to 0f,
                Param.Tremolo to 0.3f, Param.TremoloRate to 0.8f,
                Param.Chorus to 0.5f, Param.DelayMix to 0.1f, Param.DelayTime to 0.55f,
                Param.ReverbSize to 0.96f, Param.ReverbMix to 0.65f, Param.Shimmer to 0.6f, Param.Tape to 0.2f,
                Param.ChorusRate to 0.09f, Param.DelayTone to 2300f, Param.Air to 4100f, Param.Width to 1.08f,
            ),
        ),
        Preset(
            "Deep pulse", Category.Cinematic, hue = 7.4f,
            mapOf(
                Param.Shape to 2.6f, Param.Spread to 0.15f, Param.Sub to 0.8f,
                Param.Cutoff to 300f, Param.Resonance to 0.45f, Param.FilterEnv to 0.55f,
                Param.FilterDecay to 0.3f, Param.TouchDepth to 0.7f, Param.Drive to 0.45f,
                Param.Attack to 0.003f, Param.Decay to 0.6f, Param.Sustain to 0.5f, Param.Release to 0.6f,
                Param.Glide to 0.05f, Param.VibratoDepth to 0f, Param.Chorus to 0f,
                Param.DelayTime to 0.3f, Param.DelayFeedback to 0.45f, Param.DelayMix to 0.25f,
                Param.ReverbSize to 0.8f, Param.ReverbMix to 0.25f, Param.Tape to 0.15f,
                Param.ChorusRate to 0.35f, Param.DelayTone to 1650f, Param.Air to 2800f, Param.Width to 0.68f,
            ),
        ),

        // ---- Jazz -------------------------------------------------------------------
        Preset(
            "Suitcase keys", Category.Jazz, hue = 2.2f,
            mapOf(
                Param.Engine to E.getValue(Engine.Keys), Param.Color to 0.45f, Param.Spread to 0.15f,
                Param.Sub to 0f, Param.Cutoff to 9_000f, Param.Resonance to 0.05f, Param.FilterEnv to 0f,
                Param.TouchDepth to 0.35f, Param.Drive to 0.12f,
                Param.Attack to 0.002f, Param.Decay to 3f, Param.Sustain to 1f, Param.Release to 0.45f,
                Param.Glide to 0f, Param.VibratoDepth to 0f, Param.Tremolo to 0.45f, Param.TremoloRate to 4.2f,
                Param.Chorus to 0.15f, Param.DelayMix to 0.05f, Param.ReverbSize to 0.55f,
                Param.ReverbMix to 0.2f, Param.Tape to 0.12f,
                Param.ChorusRate to 0.32f, Param.DelayTone to 2900f, Param.Air to 4700f, Param.Width to 0.94f,
            ),
        ),
        Preset(
            "Smoky vibes", Category.Jazz, hue = 7.8f,
            mapOf(
                Param.Engine to E.getValue(Engine.Mallet), Param.Color to 0.5f, Param.Spread to 0.3f,
                Param.Sub to 0f, Param.Cutoff to 10_000f, Param.Resonance to 0f, Param.FilterEnv to 0f,
                Param.TouchDepth to 0.3f, Param.Drive to 0f,
                Param.Attack to 0.001f, Param.Decay to 3f, Param.Sustain to 1f, Param.Release to 1.6f,
                Param.Glide to 0f, Param.VibratoDepth to 0f, Param.Tremolo to 0.55f, Param.TremoloRate to 5.5f,
                Param.Chorus to 0.1f, Param.DelayMix to 0.08f, Param.ReverbSize to 0.65f,
                Param.ReverbMix to 0.3f, Param.Tape to 0.08f,
                Param.ChorusRate to 0.17f, Param.DelayTone to 2400f, Param.Air to 3900f, Param.Width to 1.05f,
            ),
        ),
        Preset(
            "Club organ", Category.Jazz, hue = 1.2f,
            mapOf(
                Param.Engine to E.getValue(Engine.Organ), Param.Color to 0.25f, Param.Spread to 0f,
                Param.Sub to 0f, Param.Cutoff to 12_000f, Param.Resonance to 0f, Param.FilterEnv to 0f,
                Param.TouchDepth to 0.3f, Param.Drive to 0.25f,
                Param.Attack to 0.004f, Param.Decay to 1f, Param.Sustain to 1f, Param.Release to 0.08f,
                Param.Glide to 0f, Param.VibratoDepth to 0f, Param.Tremolo to 0.65f, Param.TremoloRate to 6.4f,
                Param.Chorus to 0.35f, Param.DelayMix to 0f, Param.ReverbSize to 0.45f,
                Param.ReverbMix to 0.18f, Param.Tape to 0.1f,
                Param.ChorusRate to 0.42f, Param.DelayTone to 3500f, Param.Air to 5000f, Param.Width to 1.1f,
            ),
        ),
        Preset(
            "Hollow-body", Category.Jazz, hue = 3f,
            mapOf(
                Param.Engine to E.getValue(Engine.Pluck), Param.Color to 0.3f, Param.Spread to 0.08f,
                Param.Sub to 0f, Param.Cutoff to 3_200f, Param.Resonance to 0.1f, Param.FilterEnv to 0.2f,
                Param.FilterDecay to 0.4f, Param.TouchDepth to 0.5f, Param.Drive to 0.15f,
                Param.Attack to 0.002f, Param.Decay to 1.2f, Param.Sustain to 1f, Param.Release to 0.4f,
                Param.Glide to 0.02f, Param.VibratoRate to 5f, Param.VibratoDepth to 0.05f,
                Param.Chorus to 0.15f, Param.DelayMix to 0.06f, Param.ReverbSize to 0.55f,
                Param.ReverbMix to 0.2f, Param.Tape to 0.1f,
                Param.ChorusRate to 0.18f, Param.DelayTone to 2900f, Param.Air to 3700f, Param.Width to 0.86f,
            ),
        ),
        Preset(
            "Muted horn", Category.Jazz, hue = 4f,
            mapOf(
                Param.Shape to 2.4f, Param.Spread to 0.08f, Param.Sub to 0.05f, Param.Noise to 0.04f,
                Param.Cutoff to 700f, Param.Resonance to 0.35f, Param.FilterEnv to 0.55f,
                Param.FilterDecay to 0.35f, Param.TouchDepth to 0.9f, Param.Drive to 0.3f,
                Param.Attack to 0.035f, Param.Decay to 0.6f, Param.Sustain to 0.7f, Param.Release to 0.25f,
                Param.Glide to 0.09f, Param.VibratoRate to 5.4f, Param.VibratoDepth to 0.28f,
                Param.Chorus to 0.1f, Param.DelayTime to 0.3f, Param.DelayFeedback to 0.3f,
                Param.DelayMix to 0.1f, Param.ReverbSize to 0.6f, Param.ReverbMix to 0.25f, Param.Tape to 0.1f,
                Param.ChorusRate to 0.37f, Param.DelayTone to 2300f, Param.Air to 3500f, Param.Width to 0.97f,
            ),
        ),
        Preset(
            "Lo-fi keys", Category.Jazz, hue = 9f,
            mapOf(
                Param.Engine to E.getValue(Engine.Keys), Param.Color to 0.25f, Param.Spread to 0.2f,
                Param.Cutoff to 2_600f, Param.Resonance to 0.1f, Param.FilterEnv to 0f,
                Param.TouchDepth to 0.5f, Param.Drive to 0.2f,
                Param.Attack to 0.003f, Param.Decay to 2.5f, Param.Sustain to 1f, Param.Release to 0.6f,
                Param.Glide to 0f, Param.VibratoDepth to 0f, Param.Tremolo to 0.2f, Param.TremoloRate to 3f,
                Param.Chorus to 0.35f, Param.DelayTime to 0.42f, Param.DelayFeedback to 0.35f,
                Param.DelayMix to 0.15f, Param.ReverbSize to 0.6f, Param.ReverbMix to 0.28f, Param.Tape to 0.46f,
                Param.ChorusRate to 0.24f, Param.DelayTone to 1350f, Param.Air to 2100f, Param.Width to 0.92f,
            ),
        ),
        Preset(
            "Velvet voices", Category.Jazz, hue = 11f,
            mapOf(
                Param.Engine to E.getValue(Engine.Choir), Param.Color to 0.1f, Param.Spread to 0.35f,
                Param.Noise to 0.05f, Param.Cutoff to 3_500f, Param.Resonance to 0f, Param.FilterEnv to 0f,
                Param.TouchDepth to 0.4f, Param.Drive to 0f,
                Param.Attack to 0.35f, Param.Decay to 1.5f, Param.Sustain to 0.9f, Param.Release to 1.4f,
                Param.Glide to 0.1f, Param.VibratoRate to 5f, Param.VibratoDepth to 0.18f,
                Param.Chorus to 0.35f, Param.DelayMix to 0.08f, Param.ReverbSize to 0.72f,
                Param.ReverbMix to 0.38f, Param.Tape to 0.25f,
                Param.ChorusRate to 0.14f, Param.DelayTone to 3200f, Param.Air to 6200f, Param.Width to 1.12f,
            ),
        ),
        Preset(
            "Upright bass", Category.Jazz, hue = 0f,
            mapOf(
                Param.Engine to E.getValue(Engine.Pluck), Param.Color to 0.08f, Param.Spread to 0f,
                Param.Sub to 0.35f, Param.Cutoff to 1_200f, Param.Resonance to 0.05f, Param.FilterEnv to 0.25f,
                Param.FilterDecay to 0.25f, Param.TouchDepth to 0.5f, Param.Drive to 0.2f,
                Param.Attack to 0.004f, Param.Decay to 0.9f, Param.Sustain to 1f, Param.Release to 0.25f,
                Param.Glide to 0.04f, Param.VibratoDepth to 0f, Param.Chorus to 0f, Param.DelayMix to 0f,
                Param.ReverbSize to 0.4f, Param.ReverbMix to 0.1f,
                Param.ChorusRate to 0.21f, Param.DelayTone to 1500f, Param.Air to 2200f, Param.Width to 0.45f,
            ),
        ),
        Preset(
            "Rosewood marimba", Category.Jazz, hue = 1.8f,
            mapOf(
                Param.Engine to E.getValue(Engine.Mallet), Param.Color to 0f, Param.Spread to 0.2f,
                Param.Sub to 0f, Param.Cutoff to 8_000f, Param.Resonance to 0f, Param.FilterEnv to 0f,
                Param.TouchDepth to 0.3f, Param.Drive to 0f,
                Param.Attack to 0.001f, Param.Decay to 2f, Param.Sustain to 1f, Param.Release to 0.6f,
                Param.Glide to 0f, Param.VibratoDepth to 0f, Param.Chorus to 0.1f, Param.DelayMix to 0.06f,
                Param.ReverbSize to 0.5f, Param.ReverbMix to 0.2f,
                Param.ChorusRate to 0.29f, Param.DelayTone to 2700f, Param.Air to 4400f, Param.Width to 1.04f,
            ),
        ),

        // ---- Synth ------------------------------------------------------------------
        Preset(
            "Glass choir", Category.Synth, hue = 6f,
            mapOf(
                Param.Shape to 0.45f, Param.Spread to 0.35f, Param.Sub to 0.15f, Param.Noise to 0.04f,
                Param.Cutoff to 3_600f, Param.Resonance to 0.22f, Param.FilterEnv to 0.2f,
                Param.FilterDecay to 0.9f, Param.TouchDepth to 0.55f, Param.Drive to 0.05f,
                Param.Attack to 0.22f, Param.Decay to 1.2f, Param.Sustain to 0.75f, Param.Release to 1.8f,
                Param.Glide to 0.08f, Param.VibratoRate to 5f, Param.VibratoDepth to 0.3f,
                Param.Chorus to 0.55f, Param.DelayTime to 0.42f, Param.DelayFeedback to 0.35f,
                Param.DelayMix to 0.2f, Param.ReverbSize to 0.82f, Param.ReverbMix to 0.45f,
                Param.ChorusRate to 0.18f, Param.DelayTone to 4000f, Param.Air to 6600f, Param.Width to 1.15f,
            ),
        ),
        Preset(
            "Neon lead", Category.Synth, hue = 10.2f,
            mapOf(
                Param.Shape to 2f, Param.Spread to 0.22f, Param.Sub to 0.3f,
                Param.Cutoff to 1_900f, Param.Resonance to 0.45f, Param.FilterEnv to 0.45f,
                Param.FilterDecay to 0.35f, Param.TouchDepth to 0.7f, Param.Drive to 0.35f,
                Param.Attack to 0.004f, Param.Decay to 0.4f, Param.Sustain to 0.8f, Param.Release to 0.35f,
                Param.Glide to 0.12f, Param.VibratoRate to 5.6f, Param.VibratoDepth to 0.25f,
                Param.Chorus to 0.2f, Param.DelayTime to 0.32f, Param.DelayFeedback to 0.4f,
                Param.DelayMix to 0.25f, Param.ReverbSize to 0.5f, Param.ReverbMix to 0.2f,
                Param.ChorusRate to 0.4f, Param.DelayTone to 3400f, Param.Air to 5100f, Param.Width to 1.06f,
            ),
        ),
        Preset(
            "Velvet pad", Category.Synth, hue = 8f,
            mapOf(
                Param.Shape to 1.7f, Param.Spread to 0.7f, Param.Sub to 0.25f, Param.Noise to 0.03f,
                Param.Cutoff to 1_300f, Param.Resonance to 0.15f, Param.FilterEnv to 0.25f,
                Param.FilterDecay to 1.6f, Param.TouchDepth to 0.65f, Param.Drive to 0.1f,
                Param.Attack to 0.9f, Param.Decay to 2f, Param.Sustain to 0.85f, Param.Release to 3f,
                Param.Glide to 0.15f, Param.VibratoRate to 4.2f, Param.VibratoDepth to 0.12f,
                Param.Chorus to 0.6f, Param.DelayTime to 0.5f, Param.DelayFeedback to 0.3f,
                Param.DelayMix to 0.18f, Param.ReverbSize to 0.88f, Param.ReverbMix to 0.5f,
                Param.ChorusRate to 0.14f, Param.DelayTone to 2800f, Param.Air to 4300f, Param.Width to 1.16f,
            ),
        ),
        Preset(
            "Night bass", Category.Synth, hue = 0.4f,
            mapOf(
                Param.Shape to 2.6f, Param.Spread to 0.08f, Param.Sub to 0.7f,
                Param.Cutoff to 480f, Param.Resonance to 0.5f, Param.FilterEnv to 0.55f,
                Param.FilterDecay to 0.25f, Param.TouchDepth to 0.6f, Param.Drive to 0.5f,
                Param.Attack to 0.003f, Param.Decay to 0.5f, Param.Sustain to 0.6f, Param.Release to 0.18f,
                Param.Glide to 0.06f, Param.VibratoDepth to 0f,
                Param.Chorus to 0f, Param.DelayMix to 0.05f, Param.ReverbSize to 0.3f, Param.ReverbMix to 0.08f,
                Param.ChorusRate to 0.23f, Param.DelayTone to 1700f, Param.Air to 2600f, Param.Width to 0.55f,
            ),
        ),
        Preset(
            "Rain pluck", Category.Synth, hue = 5f,
            mapOf(
                Param.Shape to 2.3f, Param.Spread to 0.12f, Param.Sub to 0.1f,
                Param.Cutoff to 900f, Param.Resonance to 0.35f, Param.FilterEnv to 0.7f,
                Param.FilterDecay to 0.22f, Param.TouchDepth to 0.5f, Param.Drive to 0.2f,
                Param.Attack to 0.002f, Param.Decay to 0.45f, Param.Sustain to 0f, Param.Release to 0.5f,
                Param.Glide to 0.02f, Param.VibratoDepth to 0f,
                Param.Chorus to 0.25f, Param.DelayTime to 0.28f, Param.DelayFeedback to 0.5f,
                Param.DelayMix to 0.35f, Param.ReverbSize to 0.72f, Param.ReverbMix to 0.35f,
                Param.ChorusRate to 0.32f, Param.DelayTone to 4700f, Param.Air to 6100f, Param.Width to 1.1f,
            ),
        ),
        Preset(
            "Aurora", Category.Synth, hue = 4.6f,
            mapOf(
                Param.Shape to 2f, Param.Spread to 0.64f, Param.Sub to 0.2f,
                Param.Cutoff to 5_200f, Param.Resonance to 0.1f, Param.FilterEnv to 0.15f,
                Param.FilterDecay to 1.2f, Param.TouchDepth to 0.75f, Param.Drive to 0.1f,
                Param.Attack to 0.4f, Param.Decay to 1.5f, Param.Sustain to 0.8f, Param.Release to 2.5f,
                Param.Glide to 0.1f, Param.VibratoRate to 4.5f, Param.VibratoDepth to 0.15f,
                Param.Chorus to 0.4f, Param.DelayTime to 0.45f, Param.DelayFeedback to 0.55f,
                Param.DelayMix to 0.3f, Param.ReverbSize to 0.95f, Param.ReverbMix to 0.55f,
                Param.ChorusRate to 0.12f, Param.DelayTone to 3300f, Param.Air to 6300f, Param.Width to 1.22f,
            ),
        ),
        Preset(
            "Hollow square", Category.Synth, hue = 2.8f,
            mapOf(
                Param.Shape to 3f, Param.Spread to 0.15f, Param.Sub to 0.2f,
                Param.Cutoff to 2_600f, Param.Resonance to 0.2f, Param.FilterEnv to 0.3f,
                Param.FilterDecay to 0.4f, Param.TouchDepth to 0.5f, Param.Drive to 0.15f,
                Param.Attack to 0.002f, Param.Decay to 0.3f, Param.Sustain to 0.6f, Param.Release to 0.2f,
                Param.Glide to 0.04f, Param.VibratoRate to 6f, Param.VibratoDepth to 0.15f,
                Param.Chorus to 0.15f, Param.DelayTime to 0.24f, Param.DelayFeedback to 0.35f,
                Param.DelayMix to 0.2f, Param.ReverbSize to 0.5f, Param.ReverbMix to 0.18f,
                Param.ChorusRate to 0.24f, Param.DelayTone to 2950f, Param.Air to 5300f, Param.Width to 0.98f,
            ),
        ),
        Preset(
            "Moon sine", Category.Synth, hue = 7f,
            mapOf(
                Param.Shape to 0f, Param.Spread to 0f, Param.Sub to 0f,
                Param.Cutoff to 12_000f, Param.Resonance to 0f, Param.FilterEnv to 0f,
                Param.TouchDepth to 0.3f, Param.Drive to 0f,
                Param.Attack to 0.02f, Param.Decay to 0.6f, Param.Sustain to 0.9f, Param.Release to 0.9f,
                Param.Glide to 0.1f, Param.VibratoRate to 5f, Param.VibratoDepth to 0.35f,
                Param.Chorus to 0.1f, Param.DelayTime to 0.36f, Param.DelayFeedback to 0.3f,
                Param.DelayMix to 0.15f, Param.ReverbSize to 0.75f, Param.ReverbMix to 0.35f,
                Param.ChorusRate to 0.19f, Param.DelayTone to 2400f, Param.Air to 4700f, Param.Width to 1.04f,
            ),
        ),
        // Nocturne — one expressive patch per engine, with room for fast runs.
        Preset(
            "Silk tide", Category.Nocturne, 9.2f,
            mapOf(
                Param.Shape to 1.38f, Param.Spread to 0.43f, Param.Sub to 0.12f, Param.Noise to 0.013f,
                Param.Cutoff to 1450f, Param.FilterEnv to 0.31f, Param.FilterDecay to 1.25f,
                Param.Attack to 0.065f, Param.Release to 2.3f, Param.VibratoDepth to 0.06f,
                Param.Chorus to 0.42f, Param.ChorusRate to 0.12f, Param.DelayTime to 0.375f,
                Param.DelayTone to 2100f, Param.ReverbMix to 0.42f, Param.Shimmer to 0.29f, Param.Width to 1.16f,
            ),
        ),
        Preset(
            "Amber felt", Category.Nocturne, 1.4f,
            mapOf(
                Param.Engine to E.getValue(Engine.Keys), Param.Color to 0.14f, Param.Spread to 0.09f,
                Param.Sub to 0f, Param.FilterEnv to 0.09f, Param.Cutoff to 3900f, Param.TouchDepth to 0.85f,
                Param.Attack to 0.008f, Param.Decay to 1.6f, Param.Sustain to 0.57f, Param.Release to 0.73f,
                Param.Glide to 0f, Param.VibratoDepth to 0f, Param.Chorus to 0.08f, Param.Tremolo to 0.12f,
                Param.TremoloRate to 2.2f, Param.DelayMix to 0.08f, Param.Air to 3200f, Param.Tape to 0.17f,
            ),
        ),
        Preset(
            "Silver rain", Category.Nocturne, 6.8f,
            mapOf(
                Param.Engine to E.getValue(Engine.Pluck), Param.Color to 0.65f, Param.Spread to 0.33f,
                Param.Attack to 0.001f, Param.Decay to 0.83f, Param.Sustain to 1f, Param.Release to 0.78f,
                Param.Cutoff to 6400f, Param.FilterEnv to 0f, Param.Sub to 0f, Param.VibratoDepth to 0.02f,
                Param.DelayTime to 0.3125f, Param.DelayFeedback to 0.47f, Param.DelayMix to 0.35f,
                Param.DelayTone to 2400f, Param.ReverbSize to 0.59f, Param.Air to 6100f, Param.Shimmer to 0.18f,
            ),
        ),
        Preset(
            "Lanterns", Category.Nocturne, 0.3f,
            mapOf(
                Param.Engine to E.getValue(Engine.Organ), Param.Color to 0.39f, Param.Spread to 0.14f,
                Param.Sub to 0f, Param.Attack to 0.045f, Param.Sustain to 0.88f, Param.Release to 0.34f,
                Param.Cutoff to 4800f, Param.FilterEnv to 0f, Param.Drive to 0.23f, Param.VibratoDepth to 0f,
                Param.Tremolo to 0.53f, Param.TremoloRate to 1.18f, Param.Tape to 0.18f,
                Param.Chorus to 0.14f, Param.DelayMix to 0.04f, Param.Air to 3700f, Param.ReverbMix to 0.24f,
            ),
        ),
        Preset(
            "Porcelain", Category.Nocturne, 5.2f,
            mapOf(
                Param.Engine to E.getValue(Engine.Mallet), Param.Color to 0.72f, Param.Spread to 0.57f,
                Param.Attack to 0.001f, Param.Decay to 0.94f, Param.Sustain to 0.24f, Param.Release to 1.1f,
                Param.Sub to 0f, Param.VibratoDepth to 0f, Param.Cutoff to 7200f, Param.Resonance to 0.06f,
                Param.Drive to 0f, Param.Chorus to 0.09f, Param.DelayTime to 0.42f, Param.DelayTone to 2900f,
                Param.Air to 4600f, Param.ReverbMix to 0.38f, Param.Width to 1.18f,
            ),
        ),
        Preset(
            "Night garden", Category.Nocturne, 10.7f,
            mapOf(
                Param.Engine to E.getValue(Engine.Choir), Param.Color to 0.68f, Param.Spread to 0.42f,
                Param.Noise to 0.03f, Param.Sub to 0.06f, Param.Cutoff to 4200f, Param.FilterEnv to 0.09f,
                Param.Attack to 0.23f, Param.Sustain to 0.76f, Param.Release to 2.7f, Param.Glide to 0.11f,
                Param.VibratoDepth to 0.13f, Param.ChorusRate to 0.15f, Param.DelayTime to 0.55f,
                Param.DelayTone to 2100f, Param.ReverbSize to 0.85f, Param.Shimmer to 0.31f, Param.Width to 1.2f,
            ),
        ),
    )

    fun indexOf(name: String?): Int = all.indexOfFirst { it.name == name }
}
