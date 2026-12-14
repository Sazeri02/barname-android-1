package com.barname.prism

import com.barname.prism.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelTest {
    @Test
    fun paramIdsMatchTheNativeEnum() {
        // app/src/main/cpp/dsp/Params.h numbers parameters 0..34 in declaration order.
        assertEquals((0 until 35).toList(), Param.entries.map { it.id }.sorted())
        assertEquals(Param.entries.map { it.ordinal }, Param.entries.map { it.id })
        assertEquals(Param.entries.size, Param.entries.map { it.id }.toSet().size)
    }

    @Test
    fun knobCurvesRoundTrip() {
        for (p in Param.entries) {
            for (i in 0..20) {
                val pos = i / 20f
                val back = p.toNormalized(p.fromNormalized(pos))
                assertEquals("${p.name} at $pos", pos, back, 1e-4f)
            }
            assertEquals(p.min, p.fromNormalized(0f), 1e-4f * (1f + p.max))
            assertEquals(p.max, p.fromNormalized(1f), 1e-3f * (1f + p.max))
        }
    }

    @Test
    fun defaultsAreInRange() {
        for (p in Param.entries) assertTrue(p.name, p.default in p.min..p.max)
        for (preset in Presets.all) {
            val v = preset.values()
            for (p in Param.entries) assertTrue("${preset.name} ${p.name}", v[p.ordinal] in p.min..p.max)
        }
    }

    @Test
    fun valuesReadNaturally() {
        assertEquals("2.4 kHz", Param.Cutoff.format(2400f))
        assertEquals("480 Hz", Param.Cutoff.format(480f))
        assertEquals("12 kHz", Param.Cutoff.format(12_000f))
        assertEquals("250 ms", Param.Attack.format(0.25f))
        assertEquals("1.8 s", Param.Release.format(1.8f))
        assertEquals("Off", Param.Glide.format(0f))
        assertEquals("75%", Param.Sustain.format(0.75f))
        assertEquals("Saw", Param.Shape.format(2f))
        assertEquals("Tri/Saw", Param.Shape.format(1.5f))
    }

    @Test
    fun everyEngineHasSoundsInTheLibrary() {
        for (engine in Engine.entries) {
            assertTrue(engine.label, Presets.all.any { it.engine == engine })
        }
        for (category in Category.entries) {
            assertTrue(category.label, Presets.all.count { it.category == category } >= 6)
        }
        assertEquals(Presets.all.size, Presets.all.map { it.name }.toSet().size)
    }

    @Test
    fun engineColourKnobsReadAsMaterials() {
        assertEquals("Vibes", Engine.Mallet.formatColor(0.5f))
        assertEquals("Bell", Engine.Mallet.formatColor(1f))
        assertEquals("Oo", Engine.Choir.formatColor(0f))
        assertEquals("Ah", Engine.Choir.formatColor(0.5f))
        assertEquals("Jazz", Engine.Organ.formatColor(0.25f))
        assertEquals("45%", Engine.Keys.formatColor(0.45f))
    }

    @Test
    fun scalesStayInsideTheOctave() {
        for (s in Scales.all) {
            assertEquals(s.name, 0, s.steps.first())
            assertTrue(s.name, s.steps.all { it in 0..11 })
            assertTrue(s.name, s.steps.toList().zipWithNext().all { (a, b) -> b > a })
        }
        assertEquals("Minor pentatonic", Scales.all[Scales.defaultIndex].name)
    }

    @Test
    fun noteNamesUseScientificPitch() {
        assertEquals("C4", Notes.fullName(60))
        assertEquals("A4", Notes.fullName(69))
        assertEquals("B♭2", Notes.fullName(46))
        assertEquals("C-1", Notes.fullName(0))
    }

    @Test
    fun everyPitchClassHasItsOwnColour() {
        val colours = (0 until 12).map { PitchColors.lane(it.toFloat()) }
        assertEquals(12, colours.toSet().size)
        for (c in colours) {
            assertTrue(c.red in 0f..1f && c.green in 0f..1f && c.blue in 0f..1f)
        }
        // Octaves share a colour.
        assertEquals(PitchColors.lane(2f), PitchColors.lane(14f))
        assertNotEquals(PitchColors.lane(0f), PitchColors.lane(6f))
    }

    @Test
    fun localizedReadingsAndChordNames() {
        val forbidden = if (persian) Regex("[A-Za-z0-9]") else Regex("[\u0600-\u06ff]")
        fun verify(value: String) {
            assertTrue(value, value.isNotBlank() && !forbidden.containsMatchIn(value))
        }
        for (p in Presets.all) verify(p.title)
        for (engine in Engine.entries) {
            verify(engine.title)
            verify(engine.description)
            verify(engine.timbre)
            for (i in 0..100) verify(reading(engine.formatColor(i / 100f)))
        }
        for (param in Param.entries) {
            verify(param.title)
            for (i in 0..100) verify(reading(param.format(param.fromNormalized(i / 100f))))
        }
        for (root in 0..11) for (scale in Scales.all) {
            verify(scale.title())
            verify(scale.title(true))
            val notes = Notes.laneNotes(root, scale, 3, 24)
            for (lane in scale.steps.indices) for (mode in ChordMode.entries) {
                val intervals = mode.intervals(lane, scale.steps.size) { notes[it] }
                verify(harmony(ChordNames.name(notes[lane], intervals)))
                verify(pitch(notes[lane], true))
            }
        }
    }
}
