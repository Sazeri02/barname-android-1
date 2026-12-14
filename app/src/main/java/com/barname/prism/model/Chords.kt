package com.barname.prism.model

/**
 * What one finger plays. Chords are built from the current scale, so sliding
 * across the lanes walks through the key's own harmony.
 */
enum class ChordMode(
    val label: String,
    /** Short form for the toolbar. */
    val short: String,
    /** Scale degrees stacked above the lane's note; null for fixed intervals. */
    private val degrees: IntArray?,
    private val fixed: IntArray? = null,
) {
    Off("Single notes", "Notes", intArrayOf(0)),
    Triad("Triads", "Triads", intArrayOf(0, 2, 4)),
    Seventh("Sevenths", "7ths", intArrayOf(0, 2, 4, 6)),
    /** Jazz shell voicing: root, third, seventh and the ninth above. */
    Ninth("Ninths", "9ths", intArrayOf(0, 2, 6, 8)),
    /** Stacked fourths, the open modal sound of 1960s jazz piano. */
    Quartal("Fourths", "4ths", intArrayOf(0, 3, 6, 9)),
    /** Root, fifth and octave: the wide, bare cinematic chord. */
    Power("Power", "Power", null, intArrayOf(0, 7, 12));

    val isChord: Boolean get() = this != Off

    /**
     * Semitones above the lane's note for each voice, ascending. [degreeNote]
     * gives the MIDI note of any scale degree counted from the lowest lane.
     */
    fun intervals(lane: Int, scaleSize: Int, degreeNote: (Int) -> Int): IntArray {
        fixed?.let { return it }
        val d = degrees ?: return intArrayOf(0)
        // In a 12-note scale every degree is a semitone; borrow the major scale's shapes.
        if (scaleSize >= 12) {
            val major = intArrayOf(0, 2, 4, 5, 7, 9, 11)
            return IntArray(d.size) { 12 * (d[it] / 7) + major[d[it] % 7] }
        }
        val base = degreeNote(lane)
        return IntArray(d.size) { degreeNote(lane + d[it]) - base }
    }
}

/** How a chord's notes are spread in time, lowest first. */
enum class Strum(val label: String, val secondsPerNote: Float) {
    Off("Together", 0f),
    Quick("Quick", 0.018f),
    Slow("Slow", 0.045f),
    Harp("Harp", 0.09f),
}

object ChordNames {
    /**
     * A readable name such as "Cmaj7", "Dm9" or "G7" for a root and its
     * intervals, or just the root's name when the shape has no common name.
     */
    fun name(root: Int, intervals: IntArray): String {
        val rootName = Notes.name(root)
        if (intervals.size <= 1) return Notes.fullName(root)
        val pcs = intervals.map { ((it % 12) + 12) % 12 }.toSet()
        if (pcs == setOf(0, 7)) return "${rootName}5"

        val third = when {
            4 in pcs -> 4
            3 in pcs -> 3
            else -> null
        }
        val seventh = when {
            11 in pcs -> 11
            10 in pcs -> 10
            9 in pcs && third == 3 && 6 in pcs -> 9 // diminished seventh
            else -> null
        }
        val fifth = when {
            7 in pcs -> 7
            6 in pcs && third == 3 -> 6
            8 in pcs && third == 4 -> 8
            else -> null
        }
        val ninth = when {
            2 in pcs && third != null -> 2
            1 in pcs -> 1
            else -> null
        }

        // Stacked fourths with no third: name them as suspended sounds.
        if (third == null) {
            return when {
                5 in pcs && 10 in pcs -> "$rootName${if (ninth == 2 || 3 in pcs) "9sus4" else "7sus4"}"
                5 in pcs -> "${rootName}sus4"
                2 in pcs -> "${rootName}sus2"
                else -> rootName
            }
        }

        val quality = StringBuilder()
        when {
            third == 3 && fifth == 6 && seventh == 9 -> quality.append("dim7")
            third == 3 && fifth == 6 && seventh == 10 -> quality.append("m7♭5")
            third == 3 && fifth == 6 -> quality.append("dim")
            third == 4 && fifth == 8 && seventh == null -> quality.append("aug")
            else -> {
                if (third == 3) quality.append("m")
                val extension = when {
                    ninth == 2 -> "9"
                    5 in pcs -> "11"
                    else -> "7"
                }
                when (seventh) {
                    11 -> quality.append(if (third == 3) "(maj$extension)" else "maj$extension")
                    10 -> quality.append(extension)
                    else -> if (ninth == 2) quality.append("add9")
                }
                if (ninth == 1) quality.append("♭9")
                if (fifth == 8 && third == 4) quality.append("♯5")
                if (fifth == 6 && third == 4) quality.append("♭5")
            }
        }
        return rootName + quality
    }
}
