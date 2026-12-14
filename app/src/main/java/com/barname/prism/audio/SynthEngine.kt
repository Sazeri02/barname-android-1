package com.barname.prism.audio

/**
 * The sound engine as seen by the UI. Every call is cheap and safe to make
 * from the main thread while audio is running.
 */
interface SynthEngine {
    /** Opens the audio output. Returns false when no stream could be opened. */
    fun start(): Boolean
    fun stop()

    fun setParam(id: Int, value: Float)

    /**
     * [note] is a fractional MIDI note number; [timbre] is 0 (dark) to 1 (bright).
     * [delay] postpones the start in seconds (a strummed chord) and [gain]
     * scales the note so a chord's voices together match a single note.
     */
    fun noteOn(slot: Int, note: Float, timbre: Float, delay: Float = 0f, gain: Float = 1f)
    fun noteMove(slot: Int, note: Float, timbre: Float)
    fun noteOff(slot: Int)
    fun allNotesOff()

    /** Fills [dest] with the newest samples of the dry voice mix, oldest first. */
    fun readScope(dest: FloatArray): Int

    /** Fills [dest] with the envelope level of each slot's voice (0 when silent). */
    fun readLevels(dest: FloatArray)

    val sampleRate: Int
    fun latencyMillis(): Double

    companion object {
        const val SLOTS = 24
    }
}
