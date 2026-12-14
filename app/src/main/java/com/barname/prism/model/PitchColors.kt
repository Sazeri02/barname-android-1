package com.barname.prism.model

import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/**
 * Pitch is colour: each octave is one trip around the spectrum, starting at red
 * on C, the way Newton divided his spectrum by the intervals of a scale.
 * Hues are spaced evenly in OKLCH so every note reads with the same weight.
 */
object PitchColors {
    private const val STEPS_PER_SEMITONE = 8
    private const val TABLE_SIZE = 12 * STEPS_PER_SEMITONE

    private val lane = buildTable(lightness = 0.74f, chroma = 0.16f)
    private val glow = buildTable(lightness = 0.82f, chroma = 0.17f)
    private val pale = buildTable(lightness = 0.92f, chroma = 0.07f)

    /** Saturated mid-tone for lanes, labels and arcs. */
    fun lane(note: Float): Color = lookup(lane, note)

    /** Brighter tone for light drawn on top of the surface. */
    fun glow(note: Float): Color = lookup(glow, note)

    /** Nearly white tint for the hot core of a touch. */
    fun pale(note: Float): Color = lookup(pale, note)

    fun hueDegrees(note: Float): Float {
        val pc = ((note % 12f) + 12f) % 12f
        return 25f + pc * 30f
    }

    private fun lookup(table: Array<Color>, note: Float): Color {
        val pc = ((note % 12f) + 12f) % 12f
        val pos = pc * STEPS_PER_SEMITONE
        val i = floor(pos).toInt() % TABLE_SIZE
        val j = (i + 1) % TABLE_SIZE
        val t = pos - floor(pos)
        val a = table[i]
        val b = table[j]
        return Color(
            red = a.red + (b.red - a.red) * t,
            green = a.green + (b.green - a.green) * t,
            blue = a.blue + (b.blue - a.blue) * t,
            alpha = 1f,
        )
    }

    private fun buildTable(lightness: Float, chroma: Float): Array<Color> =
        Array(TABLE_SIZE) { i ->
            val note = i.toFloat() / STEPS_PER_SEMITONE
            oklch(lightness, chroma, hueDegrees(note))
        }

    /** OKLCH to sRGB, reducing chroma until the colour fits the gamut. */
    fun oklch(l: Float, c: Float, hDegrees: Float): Color {
        var lo = 0f
        var hi = c
        var rgb = oklchToLinear(l, hi, hDegrees)
        if (!inGamut(rgb)) {
            repeat(18) {
                val mid = (lo + hi) / 2f
                if (inGamut(oklchToLinear(l, mid, hDegrees))) lo = mid else hi = mid
            }
            rgb = oklchToLinear(l, lo, hDegrees)
        }
        return Color(encode(rgb[0]), encode(rgb[1]), encode(rgb[2]))
    }

    private fun inGamut(rgb: FloatArray) = rgb.all { it in -0.0005f..1.0005f }

    private fun oklchToLinear(l: Float, c: Float, hDegrees: Float): FloatArray {
        val h = Math.toRadians(hDegrees.toDouble())
        val a = (c * cos(h)).toFloat()
        val b = (c * sin(h)).toFloat()
        val l1 = l + 0.3963377774f * a + 0.2158037573f * b
        val m1 = l - 0.1055613458f * a - 0.0638541728f * b
        val s1 = l - 0.0894841775f * a - 1.2914855480f * b
        val ll = l1 * l1 * l1
        val mm = m1 * m1 * m1
        val ss = s1 * s1 * s1
        return floatArrayOf(
            4.0767416621f * ll - 3.3077115913f * mm + 0.2309699292f * ss,
            -1.2684380046f * ll + 2.6097574011f * mm - 0.3413193965f * ss,
            -0.0041960863f * ll - 0.7034186147f * mm + 1.7076147010f * ss,
        )
    }

    private fun encode(x: Float): Float {
        val v = x.coerceIn(0f, 1f)
        return if (v <= 0.0031308f) 12.92f * v else (1.055f * v.toDouble().pow(1.0 / 2.4) - 0.055).toFloat()
    }
}
