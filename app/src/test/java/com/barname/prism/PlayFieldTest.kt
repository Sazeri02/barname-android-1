package com.barname.prism

import com.barname.prism.audio.SynthEngine
import com.barname.prism.model.ChordMode
import com.barname.prism.model.ChordNames
import com.barname.prism.model.Notes
import com.barname.prism.model.Strum
import com.barname.prism.model.Scales
import com.barname.prism.ui.play.PlayField
import com.barname.prism.ui.play.PlayLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Records what the play surface asks of the engine. */
private class RecordingEngine : SynthEngine {
    data class Event(
        val kind: String,
        val slot: Int,
        val note: Float = 0f,
        val timbre: Float = 0f,
        val delay: Float = 0f,
        val gain: Float = 1f,
    )

    val events = mutableListOf<Event>()
    val gates = BooleanArray(SynthEngine.SLOTS)

    override fun start() = true
    override fun stop() = Unit
    override fun setParam(id: Int, value: Float) = Unit
    override fun noteOn(slot: Int, note: Float, timbre: Float, delay: Float, gain: Float) {
        events += Event("on", slot, note, timbre, delay, gain)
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

    @Test
    fun layoutKnowsScaleDegreesBeyondItsLanes() {
        assertEquals(listOf(0, 2, 4, 5, 7, 9, 11), layout.steps.toList())
        assertEquals(48, layout.degreeNote(0))
        assertEquals(62, layout.degreeNote(8))   // D4, past the last lane
        assertEquals(47, layout.degreeNote(-1))  // B2, below the first lane
    }

    @Test
    fun triadsAreBuiltFromTheScale() {
        field.chordMode = ChordMode.Triad
        field.down(1, x = 50f, y = 200f, now = 0)     // C
        assertEquals(listOf(48f, 52f, 55f), engine.events.filter { it.kind == "on" }.map { it.note })
        assertEquals("C", field.touches.single().label)
        field.down(2, x = 150f, y = 200f, now = 0)    // D: D F A
        assertEquals(listOf(50f, 53f, 57f), engine.events.filter { it.kind == "on" }.drop(3).map { it.note })
        assertEquals("Dm", field.touches.last().label)
    }

    @Test
    fun chordVoicesHaveTheirOwnSlotsAndBalancedGain() {
        field.chordMode = ChordMode.Seventh
        field.down(1, x = 450f, y = 200f, now = 0)    // G7: G B D F
        val ons = engine.events.filter { it.kind == "on" }
        assertEquals(listOf(55f, 59f, 62f, 65f), ons.map { it.note })
        assertEquals(4, ons.map { it.slot }.toSet().size)
        assertTrue(ons.all { it.gain < 1f })
        assertEquals("G7", field.touches.single().label)
        field.up(1, now = 10)
        assertEquals(ons.map { it.slot }.toSet(), engine.events.filter { it.kind == "off" }.map { it.slot }.toSet())
    }

    @Test
    fun strumDelaysEachVoiceInTurn() {
        field.chordMode = ChordMode.Triad
        field.strum = Strum.Slow
        field.down(1, x = 50f, y = 200f, now = 0)
        val delays = engine.events.filter { it.kind == "on" }.map { it.delay }
        assertEquals(0f, delays[0], 1e-6f)
        assertEquals(Strum.Slow.secondsPerNote, delays[1], 1e-6f)
        assertEquals(Strum.Slow.secondsPerNote * 2, delays[2], 1e-6f)
    }

    @Test
    fun slidingASnappedChordReVoicesItForTheNewDegree() {
        field.chordMode = ChordMode.Triad
        field.down(1, x = 50f, y = 200f, now = 0)
        field.move(1, x = 350f, y = 200f)             // F: F A C
        val moves = engine.events.takeLast(3).map { it.note }
        assertEquals(listOf(53f, 57f, 60f), moves)
        assertEquals("F", field.touches.single().label)
    }

    @Test
    fun ninthsUseJazzShellVoicings() {
        field.chordMode = ChordMode.Ninth
        field.down(1, x = 150f, y = 200f, now = 0)    // D F C E
        assertEquals(listOf(50f, 53f, 60f, 64f), engine.events.filter { it.kind == "on" }.map { it.note })
        assertEquals("Dm9", field.touches.single().label)
    }

    @Test
    fun chordNamesReadNaturally() {
        assertEquals("Cmaj7", ChordNames.name(60, intArrayOf(0, 4, 7, 11)))
        assertEquals("Bm7♭5", ChordNames.name(59, intArrayOf(0, 3, 6, 10)))
        assertEquals("Fmaj9", ChordNames.name(53, intArrayOf(0, 4, 11, 14)))
        assertEquals("G7♭9", ChordNames.name(55, intArrayOf(0, 4, 10, 13)))
        assertEquals("E5", ChordNames.name(52, intArrayOf(0, 7, 12)))
        assertEquals("C7sus4", ChordNames.name(48, intArrayOf(0, 5, 10)))
        assertEquals("Caug", ChordNames.name(48, intArrayOf(0, 4, 8)))
        assertEquals("C4", ChordNames.name(60, intArrayOf(0)))
    }

    @Test
    fun aFullChordLoadStealsWholeTouches() {
        field.chordMode = ChordMode.Seventh
        // Six four-note chords fill all 24 slots; the seventh steals the oldest.
        for (i in 0 until 7) field.down(i.toLong(), x = 50f + i * 100f, y = 200f, now = i.toLong())
        assertEquals(4, engine.events.count { it.kind == "off" })
        assertEquals(6, field.touches.count { it.sounding })
    }

    @Test
    fun positionOfInvertsNoteAt() {
        // Lane centres, points between them and beyond both edges map back exactly.
        for (p in listOf(-0.75f, 0f, 0.5f, 2f, 3.4f, 6.9f, 7f, 8.25f)) {
            assertEquals(p, layout.positionOf(layout.noteAt(p)), 1e-4f)
        }
        // Chord voices above the surface land past its right edge.
        assertTrue(layout.positionOf(notes.last() + 4f) > notes.lastIndex)
    }

    @Test
    fun strummedChordsRememberTheirSpacingAndAge() {
        field.chordMode = ChordMode.Triad
        field.strum = Strum.Harp
        field.down(1, x = 50f, y = 200f, now = 0)
        val t = field.touches.single()
        assertEquals(Strum.Harp.secondsPerNote, t.strumSeconds, 0f)
        repeat(6) { field.update(now = 0, dt = 0.05f) }
        assertEquals(0.3f, t.age, 1e-4f)
        // A single note never strums.
        field.chordMode = ChordMode.Off
        field.down(2, x = 450f, y = 200f, now = 1)
        assertEquals(0f, field.touches.last().strumSeconds, 0f)
    }
}
