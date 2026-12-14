package com.barname.prism.model

import kotlin.math.roundToInt

/**
 * The sound sources of the engine. [ordinal] is the value of [Param.Engine] and
 * must match the Engine enum in app/src/main/cpp/dsp/Params.h.
 */
enum class Engine(
    val label: String,
    /** What the engine does, in a few words. */
    val blurb: String,
    /** Name of the Color knob for this engine; Analog uses Shape instead. */
    val colorLabel: String,
    /** Names along the Color knob's travel, or empty to show a percentage. */
    private val colorStops: List<String> = emptyList(),
) {
    Analog("Analog", "Morphing unison oscillators", "Shape"),
    Keys("Keys", "FM electric piano", "Bark"),
    Pluck("Pluck", "Plucked string", "Bright"),
    Organ("Organ", "Drawbars and percussion", "Drawbars", listOf("Flute", "Jazz", "Gospel", "Bright", "Full")),
    Mallet("Mallet", "Struck bars and bells", "Material", listOf("Marimba", "Vibes", "Bell")),
    Choir("Choir", "Voices through vowel formants", "Vowel", listOf("Oo", "Oh", "Ah", "Eh", "Ee"));

    /** How many named positions the Color knob has; 0 when it shows a percentage. */
    val stopCount: Int get() = colorStops.size

    /** True when the first oscillator knob is Shape rather than Color. */
    val usesShape: Boolean get() = this == Analog

    fun formatColor(value: Float): String {
        if (colorStops.isEmpty()) return "${(value.coerceIn(0f, 1f) * 100f).roundToInt()}%"
        val pos = value.coerceIn(0f, 1f) * (colorStops.size - 1)
        val lower = pos.toInt().coerceAtMost(colorStops.size - 2)
        val frac = pos - lower
        return when {
            frac < 0.2f -> colorStops[lower]
            frac > 0.8f -> colorStops[lower + 1]
            else -> "${colorStops[lower]}/${colorStops[lower + 1]}"
        }
    }

    companion object {
        fun of(value: Float): Engine = entries[value.roundToInt().coerceIn(0, entries.lastIndex)]
    }
}
