package com.barname.prism

import com.barname.prism.audio.SynthEngine
import com.barname.prism.model.Notes
import com.barname.prism.model.Scales
import com.barname.prism.ui.play.PlayField
import com.barname.prism.ui.play.PlayLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Records what the play surface asks of the engine. */
private class RecordingEngine : SynthEngine {
    data class Event(val kind: String, val slot: Int, val note: Float = 0f, val timbre: Float = 0f)

    val events = mutableListOf<Event>()
    val gates = BooleanArray(SynthEngine.SLOTS)

    override fun start() = true
    override fun stop() = Unit
    override fun setParam(id: Int, value: Float) = Unit
    override fun noteOn(slot: Int, note: Float, timbre: Float) {
        events += Event("on", slot, note, timbre)
        gates[slot] = true
    }
    override fun noteMove(slot: Int, note: Float, timbre: Float) {
        events += Event("move", slot, note, timbre)
    }
    override fun noteOff(slot: Int) {
        events += Event("off", slot)
        gates[slot] = false
    }
    override fun allNotesOff() = gates.fill(false)
    override fun readScope(dest: FloatArray) = 0
    override fun readLevels(dest: FloatArray) {
        for (i in dest.indices) dest[i] = if (gates[i]) 1f else 0f
    }
    override val sampleRate = 48_000
    override fun latencyMillis() = 10.0

    fun last(kind: String) = events.last { it.kind == kind }
}

class PlayFieldTest {
    private lateinit var engine: RecordingEngine
    private lateinit var field: PlayField
    private lateinit var layout: PlayLayout

    // C major, 8 lanes, 100 px each: lane centres at 50, 150, 250...
    private val notes = Notes.laneNotes(root = 0, scale = Scales.all.first { it.name == "Major" }, octave = 3, count = 8)

    @Before
    fun setUp() {
        engine = RecordingEngine()
        field = PlayField(engine)
        layout = PlayLayout(width = 800f, height = 400f, notes = notes)
        field.setLayout(layout)
    }

    @Test
    fun lanesStartAtTheRootOfTheChosenOctave() {
        assertEquals(listOf(48, 50, 52, 53, 55, 57, 59, 60), notes.toList())
        assertEquals("C3", Notes.fullName(notes[0]))
    }

    @Test
    fun snapModePlaysTheLaneUnderTheFinger() {
        field.down(1, x = 230f, y = 100f, now = 0)
        val on = engine.last("on")
        assertEquals(52f, on.note)
        assertEquals(0.75f, on.timbre, 1e-4f)
    }

    @Test
    fun snapModeStepsBetweenLanesWhenSliding() {
        field.down(1, x = 50f, y = 200f, now = 0)
        field.move(1, x = 160f, y = 200f)
        assertEquals(50f, engine.last("move").note)
        field.move(1, x = 340f, y = 200f)
        assertEquals(53f, engine.last("move").note)
    }

    @Test
    fun fretlessTouchLandsInTuneAndBendsRelatively() {
        field.fretless = true
        // 30 px right of the D lane centre: the first contact is still exactly D.
        field.down(1, x = 180f, y = 200f, now = 0)
        assertEquals(50f, engine.last("on").note, 1e-4f)
        // Sliding exactly one lane to the right lands exactly on E.
        field.move(1, x = 280f, y = 200f)
        assertEquals(52f, engine.last("move").note, 1e-4f)
        // Half a lane further sits halfway between E and F.
        field.move(1, x = 330f, y = 200f)
        assertEquals(52.5f, engine.last("move").note, 1e-4f)
    }

    @Test
    fun verticalPositionControlsTimbre() {
        field.down(1, x = 50f, y = 0f, now = 0)
        assertEquals(1f, engine.last("on").timbre, 1e-4f)
        field.move(1, x = 50f, y = 400f)
        assertEquals(0f, engine.last("move").timbre, 1e-4f)
    }

    @Test
    fun liftingAFingerReleasesItsNote() {
        field.down(1, x = 50f, y = 200f, now = 0)
        val slot = engine.last("on").slot
        field.up(1, now = 10)
        assertEquals(slot, engine.last("off").slot)
    }

    @Test
    fun everyFingerGetsItsOwnVoice() {
        for (i in 0 until 10) field.down(i.toLong(), x = 50f + i * 70f, y = 200f, now = i.toLong())
        val slots = engine.events.filter { it.kind == "on" }.map { it.slot }
        assertEquals(10, slots.toSet().size)
    }

    @Test
    fun allVoicesBusyStealsTheOldestHeldNote() {
        field.setHold(true, now = 0)
        for (i in 0 until SynthEngine.SLOTS) field.down(i.toLong(), x = 50f + (i % 8) * 100f, y = 200f, now = i.toLong())
        // Lift everything except finger 15 so the others become held.
        for (i in 0 until SynthEngine.SLOTS - 1) field.up(i.toLong(), now = 100)
        // A finger is still down, so a new touch joins rather than clears the held chord.
        field.down(99, x = 50f, y = 200f, now = 200)
        val stolen = engine.events.filter { it.kind == "off" }
        assertEquals(1, stolen.size)
        assertEquals(engine.events.first { it.kind == "on" }.slot, stolen.single().slot)
    }

    @Test
    fun holdKeepsNotesUntilTheNextFreshTouch() {
        field.setHold(true, now = 0)
        field.down(1, x = 50f, y = 200f, now = 0)
        field.down(2, x = 250f, y = 200f, now = 0)
        field.up(1, now = 10)
        field.up(2, now = 10)
        assertTrue(engine.events.none { it.kind == "off" })

        field.down(3, x = 450f, y = 200f, now = 20)
        assertEquals(2, engine.events.count { it.kind == "off" })
        assertEquals(55f, engine.last("on").note)
    }

    @Test
    fun turningHoldOffReleasesHeldNotes() {
        field.setHold(true, now = 0)
        field.down(1, x = 50f, y = 200f, now = 0)
        field.up(1, now = 10)
        field.setHold(false, now = 20)
        assertEquals(1, engine.events.count { it.kind == "off" })
    }

    @Test
    fun aNewScaleRetunesFingersThatAreDown() {
        field.down(1, x = 150f, y = 200f, now = 0)
        val minor = Notes.laneNotes(0, Scales.all.first { it.name == "Minor pentatonic" }, 3, 8)
        field.setLayout(PlayLayout(800f, 400f, minor))
        assertEquals(51f, engine.last("move").note)
    }

    @Test
    fun releasedTouchesFadeOutOfTheField() {
        field.down(1, x = 50f, y = 200f, now = 0)
        field.up(1, now = 0)
        repeat(60) { field.update(now = 1_000_000_000L) }
        assertTrue(field.touches.isEmpty())
    }
}
