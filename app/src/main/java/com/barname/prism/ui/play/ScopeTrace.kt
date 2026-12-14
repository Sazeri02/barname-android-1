package com.barname.prism.ui.play

import com.barname.prism.audio.SynthEngine
import kotlin.math.abs
import kotlin.math.pow

/**
 * A triggered oscilloscope view of the live voice mix, resampled to a fixed
 * number of points so the beam across the surface is cheap to draw.
 */
class ScopeTrace(val points: Int = 192) {
    private val raw = FloatArray(2048)
    /** Normalised waveform, roughly -1..1. */
    val values = FloatArray(points)
    /** 0 when silent, approaching 1 when loud. */
    var energy = 0f
        private set
    private var peak = 0.1f

    /** True once the beam has settled flat and there is nothing left to animate. */
    val quiet: Boolean
        get() = energy < 0.004f && values.all { abs(it) < 0.004f }

    fun update(engine: SynthEngine, lowestNote: Float?) {
        val read = engine.readScope(raw)
        if (read < raw.size) return
        val rate = engine.sampleRate.coerceAtLeast(8_000).toFloat()
        val lowestHz = lowestNote?.let { 440f * 2f.pow((it - 69f) / 12f) } ?: 110f

        // Show about three cycles of the lowest note so the beam reads as a wave.
        val window = (3f * rate / lowestHz).toInt().coerceIn(256, 1536)
        val latest = raw.size - window - 1
        val period = (rate / lowestHz).toInt().coerceIn(8, latest - 1)
        var start = latest
        for (i in latest downTo (latest - period).coerceAtLeast(1)) {
            if (raw[i - 1] < 0f && raw[i] >= 0f) {
                start = i
                break
            }
        }

        var max = 0f
        for (i in start until start + window) max = maxOf(max, abs(raw[i]))
        peak = if (max > peak) max else peak + (max - peak) * 0.06f
        val norm = 1f / maxOf(peak, 0.06f)
        val loudness = (max * 3.2f).coerceAtMost(1f)
        energy += (loudness - energy) * if (loudness > energy) 0.5f else 0.08f

        val step = (window - 1).toFloat() / (points - 1)
        for (p in 0 until points) {
            val f = start + p * step
            val i0 = f.toInt()
            val i1 = (i0 + 1).coerceAtMost(raw.lastIndex)
            val v = raw[i0] + (raw[i1] - raw[i0]) * (f - i0)
            val target = (v * norm).coerceIn(-1.4f, 1.4f)
            values[p] += (target - values[p]) * 0.55f
        }
    }
}
