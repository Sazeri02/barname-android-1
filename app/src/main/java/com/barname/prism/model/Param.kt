package com.barname.prism.model

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** How a knob's 0..1 travel maps onto the parameter's real range. */
enum class Curve { Linear, Exponential, Squared }

/**
 * Every sound parameter, with its range and how to show it.
 * [id] must match the enum in app/src/main/cpp/dsp/Params.h.
 */
enum class Param(
    val id: Int,
    val label: String,
    val min: Float,
    val max: Float,
    val default: Float,
    val curve: Curve = Curve.Linear,
    private val display: Display = Display.Percent,
) {
    Shape(0, "Shape", 0f, 3f, 2f, display = Display.Wave),
    Spread(1, "Spread", 0f, 1f, 0.25f),
    Sub(2, "Sub", 0f, 1f, 0.25f),
    Noise(3, "Noise", 0f, 1f, 0f),
    Cutoff(4, "Cutoff", 40f, 18_000f, 2_400f, Curve.Exponential, Display.Hertz),
    Resonance(5, "Resonance", 0f, 1f, 0.3f),
    FilterEnv(6, "Envelope", 0f, 1f, 0.35f),
    TouchDepth(7, "Height", 0f, 1f, 0.6f),
    Attack(8, "Attack", 0.001f, 4f, 0.01f, Curve.Exponential, Display.Seconds),
    Decay(9, "Decay", 0.02f, 4f, 0.6f, Curve.Exponential, Display.Seconds),
    Sustain(10, "Sustain", 0f, 1f, 0.75f),
    Release(11, "Release", 0.02f, 8f, 0.6f, Curve.Exponential, Display.Seconds),
    Glide(12, "Glide", 0f, 1f, 0.06f, Curve.Squared, Display.Seconds),
    VibratoRate(13, "Speed", 0.5f, 10f, 5.2f, Curve.Exponential, Display.Rate),
    VibratoDepth(14, "Vibrato", 0f, 1f, 0.2f),
    Chorus(15, "Chorus", 0f, 1f, 0.3f),
    DelayTime(16, "Time", 0.05f, 1.2f, 0.36f, Curve.Exponential, Display.Seconds),
    DelayFeedback(17, "Repeats", 0f, 0.9f, 0.35f),
    DelayMix(18, "Echo", 0f, 1f, 0.2f),
    ReverbSize(19, "Size", 0f, 1f, 0.7f),
    ReverbMix(20, "Reverb", 0f, 1f, 0.3f),
    Volume(21, "Volume", 0f, 1f, 0.8f),
    Drive(22, "Drive", 0f, 1f, 0.15f),
    FilterDecay(23, "Env decay", 0.02f, 3f, 0.5f, Curve.Exponential, Display.Seconds),
    Engine(24, "Engine", 0f, 5f, 0f),
    Color(25, "Color", 0f, 1f, 0.5f),
    Tremolo(26, "Tremolo", 0f, 1f, 0f),
    TremoloRate(27, "Rotor", 0.5f, 9f, 4.5f, Curve.Exponential, Display.Rate),
    Shimmer(28, "Shimmer", 0f, 1f, 0f),
    Tape(29, "Tape", 0f, 1f, 0f),
    ChorusRate(30, "Drift", 0.05f, 2f, 0.27f, Curve.Exponential, Display.Rate),
    DelayTone(31, "Tone", 450f, 14_000f, 3800f, Curve.Exponential, Display.Hertz),
    Air(32, "Air", 800f, 16_000f, 5200f, Curve.Exponential, Display.Hertz),
    Width(33, "Width", 0f, 1.5f, 1f, display = Display.Width),
    Fx(34, "FX blend", 0f, 1f, 1f);

    enum class Display { Percent, Hertz, Seconds, Rate, Wave, Width }

    /** Knob position (0..1) for a real value. */
    fun toNormalized(value: Float): Float {
        val v = value.coerceIn(min, max)
        return when (curve) {
            Curve.Linear -> (v - min) / (max - min)
            Curve.Exponential -> (ln(v / min) / ln(max / min))
            Curve.Squared -> sqrt((v - min) / (max - min))
        }.coerceIn(0f, 1f)
    }

    /** Real value for a knob position (0..1). */
    fun fromNormalized(position: Float): Float {
        val n = position.coerceIn(0f, 1f)
        return when (curve) {
            Curve.Linear -> min + (max - min) * n
            Curve.Exponential -> min * exp(ln(max / min) * n)
            Curve.Squared -> min + (max - min) * n * n
        }
    }

    fun format(value: Float): String = when (display) {
        Display.Width -> "${(value * 100f).roundToInt()}%"
        Display.Percent -> "${((value - min) / (max - min) * 100f).roundToInt()}%"
        Display.Hertz -> if (value >= 1000f) {
            val k = value / 1000f
            if (k >= 10f) "${k.roundToInt()} kHz" else "${(k * 10f).roundToInt() / 10f} kHz"
        } else {
            "${value.roundToInt()} Hz"
        }
        Display.Seconds -> when {
            value < 0.0015f && min == 0f -> "Off"
            value < 1f -> "${(value * 1000f).roundToInt()} ms"
            else -> "${(value * 10f).roundToInt() / 10f} s"
        }
        Display.Rate -> "${(value * 100f).roundToInt() / 100f} Hz"
        Display.Wave -> waveName(value)
    }

    companion object {
        private val waveNames = listOf("Sine", "Triangle", "Saw", "Square")
        private val shortWaveNames = listOf("Sine", "Tri", "Saw", "Square")

        fun waveName(shape: Float): String {
            val s = shape.coerceIn(0f, 3f)
            val lower = s.toInt().coerceAtMost(2)
            val frac = s - lower
            return when {
                frac < 0.1f -> waveNames[lower]
                frac > 0.9f -> waveNames[lower + 1]
                else -> "${shortWaveNames[lower]}/${shortWaveNames[lower + 1]}"
            }
        }

        fun defaults(): FloatArray = FloatArray(entries.size) { entries[it].default }
    }
}
