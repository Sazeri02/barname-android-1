package com.barname.prism.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * A silent stand-in for the native engine, used by previews and screenshot tests.
 * It models envelopes and produces a plausible waveform for the scope so the
 * visuals behave as they do on a device.
 */
class PreviewSynth(override val sampleRate: Int = 48_000) : SynthEngine {
    private val notes = FloatArray(SynthEngine.SLOTS) { 60f }
    private val gates = BooleanArray(SynthEngine.SLOTS)
    private val levels = FloatArray(SynthEngine.SLOTS)
    private var lastNanos = 0L
    private var time = 0.0

    override fun start() = true
    override fun stop() = allNotesOff()
    override fun setParam(id: Int, value: Float) = Unit

    override fun noteOn(slot: Int, note: Float, timbre: Float, delay: Float, gain: Float) {
        notes[slot] = note
        gates[slot] = true
        levels[slot] = maxOf(levels[slot], 0.6f * gain)
    }

    override fun noteMove(slot: Int, note: Float, timbre: Float) {
        notes[slot] = note
    }

    override fun noteOff(slot: Int) {
        gates[slot] = false
    }

    override fun allNotesOff() = gates.fill(false)

    /** Advances the fake envelopes; called by readLevels so tests need no clock. */
    private fun advance() {
        val now = System.nanoTime()
        val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1e9f).coerceIn(0f, 0.1f)
        lastNanos = now
        time += dt
        for (i in levels.indices) {
            levels[i] = if (gates[i]) {
                levels[i] + (1f - levels[i]) * (1f - exp(-dt / 0.05f))
            } else {
                levels[i] * exp(-dt / 0.35f)
            }
        }
    }

    override fun readLevels(dest: FloatArray) {
        advance()
        levels.copyInto(dest, endIndex = minOf(dest.size, levels.size))
    }

    override fun readScope(dest: FloatArray): Int {
        val rate = sampleRate.toDouble()
        val start = time * rate - dest.size
        for (n in dest.indices) {
            val t = (start + n) / rate
            var sum = 0.0
            for (i in notes.indices) {
                val level = levels[i]
                if (level < 0.002f) continue
                val hz = 440.0 * 2.0.pow((notes[i] - 69.0) / 12.0)
                val phase = (t * hz) % 1.0
                // A softened saw: a few harmonics read well on the scope.
                var v = 0.0
                for (h in 1..4) v += sin(2 * PI * h * phase) / h
                sum += v * 0.25 * level
            }
            dest[n] = sum.toFloat()
        }
        return dest.size
    }

    override fun latencyMillis(): Double = 12.0
}
