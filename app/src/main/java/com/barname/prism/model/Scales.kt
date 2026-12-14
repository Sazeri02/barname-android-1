package com.barname.prism.model

class Scale(val name: String, val steps: IntArray, val shortName: String = name)

object Scales {
    val all = listOf(
        Scale("Major", intArrayOf(0, 2, 4, 5, 7, 9, 11)),
        Scale("Minor", intArrayOf(0, 2, 3, 5, 7, 8, 10)),
        Scale("Dorian", intArrayOf(0, 2, 3, 5, 7, 9, 10)),
        Scale("Lydian", intArrayOf(0, 2, 4, 6, 7, 9, 11)),
        Scale("Mixolydian", intArrayOf(0, 2, 4, 5, 7, 9, 10), "mixolyd."),
        Scale("Harmonic minor", intArrayOf(0, 2, 3, 5, 7, 8, 11), "harm. minor"),
        Scale("Major pentatonic", intArrayOf(0, 2, 4, 7, 9), "maj. pent."),
        Scale("Minor pentatonic", intArrayOf(0, 3, 5, 7, 10), "min. pent."),
        Scale("Blues", intArrayOf(0, 3, 5, 6, 7, 10)),
        Scale("Hirajoshi", intArrayOf(0, 2, 3, 7, 8)),
        Scale("Whole tone", intArrayOf(0, 2, 4, 6, 8, 10), "whole tone"),
        Scale("Chromatic", IntArray(12) { it }, "chrom."),
    )

    val defaultIndex = all.indexOfFirst { it.name == "Minor pentatonic" }
}

object Notes {
    val names = listOf("C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "A♭", "A", "B♭", "B")

    fun pitchClass(midi: Int): Int = ((midi % 12) + 12) % 12

    fun name(midi: Int): String = names[pitchClass(midi)]

    /** Scientific pitch name, e.g. 60 -> "C4". */
    fun fullName(midi: Int): String = "${name(midi)}${Math.floorDiv(midi, 12) - 1}"

    /**
     * The notes laid out across the play surface, ascending from the root of
     * [octave], one per lane.
     */
    fun laneNotes(root: Int, scale: Scale, octave: Int, count: Int): IntArray {
        val base = (octave + 1) * 12 + root
        val steps = scale.steps
        return IntArray(count) { i ->
            base + (i / steps.size) * 12 + steps[i % steps.size]
        }
    }
}
