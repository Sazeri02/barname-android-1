package com.barname.prism.audio

/** [SynthEngine] backed by the C++ engine and an Oboe (AAudio / OpenSL ES) stream. */
class NativeSynth : SynthEngine {
    private val handle: Long = nativeCreate()

    override fun start(): Boolean = nativeStart(handle)
    override fun stop() = nativeStop(handle)
    override fun setParam(id: Int, value: Float) = nativeSetParam(handle, id, value)
    override fun noteOn(slot: Int, note: Float, timbre: Float, delay: Float, gain: Float) =
        nativeNoteOn(handle, slot, note, timbre, delay, gain)
    override fun noteMove(slot: Int, note: Float, timbre: Float) = nativeNoteMove(handle, slot, note, timbre)
    override fun noteOff(slot: Int) = nativeNoteOff(handle, slot)
    override fun allNotesOff() = nativeAllNotesOff(handle)
    override fun readScope(dest: FloatArray): Int = nativeReadScope(handle, dest)
    override fun readLevels(dest: FloatArray) = nativeReadLevels(handle, dest)
    override val sampleRate: Int get() = nativeSampleRate(handle)
    override fun latencyMillis(): Double = nativeLatencyMillis(handle)

    private companion object {
        init {
            System.loadLibrary("prism")
        }

        @JvmStatic external fun nativeCreate(): Long
        @JvmStatic external fun nativeDestroy(handle: Long)
        @JvmStatic external fun nativeStart(handle: Long): Boolean
        @JvmStatic external fun nativeStop(handle: Long)
        @JvmStatic external fun nativeSetParam(handle: Long, id: Int, value: Float)
        @JvmStatic external fun nativeNoteOn(handle: Long, slot: Int, note: Float, timbre: Float, delay: Float, gain: Float)
        @JvmStatic external fun nativeNoteMove(handle: Long, slot: Int, note: Float, timbre: Float)
        @JvmStatic external fun nativeNoteOff(handle: Long, slot: Int)
        @JvmStatic external fun nativeAllNotesOff(handle: Long)
        @JvmStatic external fun nativeReadScope(handle: Long, dest: FloatArray): Int
        @JvmStatic external fun nativeReadLevels(handle: Long, dest: FloatArray)
        @JvmStatic external fun nativeOutputPeak(handle: Long): Float
        @JvmStatic external fun nativeSampleRate(handle: Long): Int
        @JvmStatic external fun nativeLatencyMillis(handle: Long): Double
    }
}
