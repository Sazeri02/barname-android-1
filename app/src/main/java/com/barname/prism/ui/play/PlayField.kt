package com.barname.prism.ui.play

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.barname.prism.audio.SynthEngine
import com.barname.prism.model.ChordMode
import com.barname.prism.model.ChordNames
import com.barname.prism.model.Notes
import com.barname.prism.model.Strum
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Geometry of the play surface: one vertical lane per note, pitch rising left to
 * right, tone brightening bottom to top. [steps] is the scale the lanes walk
 * through, so chords can reach notes beyond the last lane.
 */
class PlayLayout(
    val width: Float,
    val height: Float,
    val notes: IntArray,
    val steps: IntArray = inferSteps(notes),
) {
    val laneWidth: Float = width / notes.size

    /** Continuous lane coordinate: 0 at the centre of the first lane. */
    fun lanePosition(x: Float): Float = x / laneWidth - 0.5f

    fun laneCenter(lane: Int): Float = (lane + 0.5f) * laneWidth

    fun nearestLane(position: Float): Int = position.roundToInt().coerceIn(0, notes.lastIndex)

    /** Pitch at a continuous lane coordinate, gliding through the scale between lane centres. */
    fun noteAt(position: Float): Float {
        if (notes.size == 1) return notes[0].toFloat()
        val last = notes.lastIndex
        return when {
            position <= 0f -> notes[0] + position * (notes[1] - notes[0])
            position >= last -> notes[last] + (position - last) * (notes[last] - notes[last - 1])
            else -> {
                val i = position.toInt()
                val t = position - i
                notes[i] + t * (notes[i + 1] - notes[i])
            }
        }
    }

    /** Inverse of [noteAt]: the continuous lane coordinate where [note] sounds. */
    fun positionOf(note: Float): Float {
        if (notes.size == 1) return 0f
        val last = notes.lastIndex
        return when {
            note <= notes[0] -> (note - notes[0]) / (notes[1] - notes[0])
            note >= notes[last] -> last + (note - notes[last]) / (notes[last] - notes[last - 1])
            else -> {
                var i = 0
                while (i < last - 1 && notes[i + 1] <= note) i++
                i + (note - notes[i]) / (notes[i + 1] - notes[i])
            }
        }
    }

    /** MIDI note of scale degree [degree], counted from the first lane; may lie off the surface. */
    fun degreeNote(degree: Int): Int {
        val size = steps.size
        return notes[0] + 12 * Math.floorDiv(degree, size) + steps[Math.floorMod(degree, size)]
    }

    /** 0 at the bottom edge (dark), 1 at the top (bright). */
    fun timbreAt(y: Float): Float = (1f - y / height).coerceIn(0f, 1f)

    companion object {
        /** The scale's steps, read off the lanes up to the first octave. */
        fun inferSteps(notes: IntArray): IntArray {
            val octave = notes.indexOfFirst { it - notes[0] >= 12 }
            if (octave <= 0) return IntArray(12) { it }
            return IntArray(octave) { notes[it] - notes[0] }
        }
    }
}

/** One finger on the glass, or the fading light it leaves behind. */
class Touch(val pointerId: Long, val voices: IntArray) {
    /** The engine slot of the finger's own (lowest) note. */
    val slot: Int get() = voices[0]
    var x = 0f
    var y = 0f
    /** Pitch of the finger's own note; chord voices sit [intervals] above it. */
    var note = 60f
    var timbre = 0.5f
    var lane = 0
    /** Semitones above [note] for each voice; a single note is just [0]. */
    var intervals: IntArray = intArrayOf(0)
    /** What the finger is playing, e.g. "C4" or "Dm9". */
    var label = ""
    /** Fretless pitch rounding: lanes added so the first contact lands in tune. */
    var offset = 0f
    /** Finger is on the glass. */
    var down = true
    /** Finger has lifted but Hold keeps the note sounding. */
    var held = false
    var downNanos = 0L
    var upNanos = 0L
    /** Envelope level reported by the engine. */
    var level = 0f
    /** Smoothed copy of [level] for drawing. */
    var glow = 0f
    /** A flash that starts at 1 when the note is struck (or changes lane) and fades. */
    var strike = 1f
    /** Time between the chord's notes when it was struck. */
    var strumSeconds = 0f
    /** Seconds of animation since the finger landed, advanced by [PlayField.update]. */
    var age = 0f
    /** Position at the previous frame, for measuring how fast the finger moves. */
    var frameX = Float.NaN
    var frameY = Float.NaN

    val trailX = FloatArray(TRAIL)
    val trailY = FloatArray(TRAIL)
    var trailSize = 0
        private set
    private var trailHead = 0

    val sounding: Boolean get() = down || held
    val isChord: Boolean get() = voices.size > 1

    fun pushTrail(px: Float, py: Float) {
        trailHead = (trailHead + 1) % TRAIL
        trailX[trailHead] = px
        trailY[trailHead] = py
        if (trailSize < TRAIL) trailSize++
    }

    /** Trail point [age] steps back from the newest (0 = newest). */
    fun trailIndex(age: Int): Int = ((trailHead - age) % TRAIL + TRAIL) % TRAIL

    companion object {
        const val TRAIL = 24
    }
}

interface PlayListener {
    fun onTouchDown(touch: Touch)
    fun onLaneChanged(touch: Touch)
}

/**
 * Turns pointers into voices. Each finger gets its own engine slots (one per
 * chord note), so every note bends, brightens and releases independently.
 */
class PlayField(val engine: SynthEngine) {
    var layout: PlayLayout? = null
        private set
    var fretless = false
    var chordMode = ChordMode.Off
    var strum = Strum.Off
    var hold = false
        private set
    var listener: PlayListener? = null

    /** False until the first touch, so the surface can show a hint. */
    var hasPlayed by mutableStateOf(false)
        private set

    /** Active, held and fading touches, oldest first. */
    val touches = ArrayList<Touch>()

    private val releasedAt = LongArray(SynthEngine.SLOTS)
    private val levels = FloatArray(SynthEngine.SLOTS)

    fun setLayout(newLayout: PlayLayout) {
        val old = layout
        layout = newLayout
        if (old == null) return
        // Fingers still on the glass follow the new scale; held notes keep their pitch.
        for (t in touches) {
            if (!t.down) continue
            t.x = t.x / old.width * newLayout.width
            t.y = t.y / old.height * newLayout.height
            val pos = newLayout.lanePosition(t.x)
            t.lane = newLayout.nearestLane(pos)
            t.offset = if (fretless) t.lane - pos else 0f
            t.note = pitchFor(newLayout, pos + t.offset, t.lane)
            t.timbre = newLayout.timbreAt(t.y)
            val shape = chordIntervals(newLayout, t.lane)
            if (shape.size == t.voices.size) t.intervals = shape
            t.label = labelFor(t)
            moveVoices(t)
        }
    }

    fun setHold(enabled: Boolean, now: Long) {
        hold = enabled
        if (!enabled) releaseHeld(now)
    }

    fun down(pointerId: Long, x: Float, y: Float, now: Long) {
        val l = layout ?: return
        hasPlayed = true
        // With Hold on, a fresh hand on the glass replaces what was held.
        if (hold && touches.none { it.down }) releaseHeld(now)

        val pos = l.lanePosition(x)
        val lane = l.nearestLane(pos)
        val intervals = chordIntervals(l, lane)
        val slots = allocateSlots(intervals.size)
        touches.removeAll { old -> !old.sounding && old.voices.any { it in slots } }

        val t = Touch(pointerId, slots)
        t.x = x
        t.y = y
        t.downNanos = now
        t.lane = lane
        t.offset = if (fretless) lane - pos else 0f
        t.note = pitchFor(l, pos + t.offset, lane)
        t.timbre = l.timbreAt(y)
        t.intervals = intervals
        t.strumSeconds = if (intervals.size > 1) strum.secondsPerNote else 0f
        t.label = labelFor(t)
        t.pushTrail(x, y)
        touches.add(t)

        // Voices of a chord are balanced so the chord sits at the level of a single note.
        val gain = if (slots.size > 1) (1.15f / sqrt(slots.size.toFloat())).coerceAtMost(1f) else 1f
        for (i in slots.indices) {
            engine.noteOn(slots[i], t.note + intervals[i], t.timbre, strum.secondsPerNote * i, gain)
        }
        listener?.onTouchDown(t)
    }

    fun move(pointerId: Long, x: Float, y: Float) {
        val l = layout ?: return
        val t = touches.firstOrNull { it.down && it.pointerId == pointerId } ?: return
        if (x == t.x && y == t.y) return
        t.x = x
        t.y = y
        val pos = l.lanePosition(x) + t.offset
        val lane = l.nearestLane(pos)
        val laneChanged = lane != t.lane
        t.lane = lane
        t.note = pitchFor(l, pos, lane)
        t.timbre = l.timbreAt(y)
        if (laneChanged) {
            // Snapped chords re-voice for the new degree of the scale; free ones slide in parallel.
            if (!fretless) {
                val shape = chordIntervals(l, lane)
                if (shape.size == t.voices.size) t.intervals = shape
            }
            t.label = labelFor(t)
            t.strike = maxOf(t.strike, 0.6f)
        }
        moveVoices(t)
        if (laneChanged) listener?.onLaneChanged(t)
    }

    fun up(pointerId: Long, now: Long) {
        val t = touches.firstOrNull { it.down && it.pointerId == pointerId } ?: return
        t.down = false
        t.upNanos = now
        if (hold) {
            t.held = true
        } else {
            release(t, now)
        }
    }

    fun releaseHeld(now: Long) {
        for (t in touches) {
            if (!t.held) continue
            t.held = false
            t.upNanos = now
            release(t, now)
        }
    }

    fun releaseAll(now: Long) {
        for (t in touches) {
            if (!t.sounding) continue
            t.down = false
            t.held = false
            t.upNanos = now
            release(t, now)
        }
    }

    /** Pulls envelope levels from the engine and retires touches whose sound has faded. */
    fun update(now: Long, dt: Float = 1f / 60f) {
        engine.readLevels(levels)
        val it = touches.iterator()
        while (it.hasNext()) {
            val t = it.next()
            var level = 0f
            for (v in t.voices) level = maxOf(level, levels[v])
            t.level = level
            val target = if (t.sounding) maxOf(t.level, 0.35f) else t.level
            t.glow += (target - t.glow) * 0.35f
            t.strike *= kotlin.math.exp(-dt / 0.22f)
            t.age += dt
            if (!t.sounding && t.glow < 0.004f && now - t.upNanos > 150_000_000L) it.remove()
        }
    }

    /** The lowest pitch currently sounding, used to frame the oscilloscope. */
    fun lowestSoundingNote(): Float? {
        var lowest = Float.MAX_VALUE
        for (t in touches) if (t.level > 0.02f || t.sounding) lowest = minOf(lowest, t.note + t.intervals.min())
        return if (lowest == Float.MAX_VALUE) null else lowest
    }

    /** Notes of the chord on [lane] in the current mode, as semitones above the lane's note. */
    fun chordIntervals(l: PlayLayout, lane: Int): IntArray {
        val count = minOf(MAX_CHORD, SynthEngine.SLOTS)
        val shape = chordMode.intervals(lane, l.steps.size) { l.degreeNote(it) }
        return if (shape.size > count) shape.copyOf(count) else shape
    }

    private fun labelFor(t: Touch): String {
        val l = layout
        val root = if (fretless || l == null) t.note.roundToInt() else l.notes[t.lane]
        return if (t.isChord) ChordNames.name(root, t.intervals) else Notes.fullName(root)
    }

    private fun moveVoices(t: Touch) {
        for (i in t.voices.indices) engine.noteMove(t.voices[i], t.note + t.intervals[i], t.timbre)
    }

    private fun release(t: Touch, now: Long) {
        for (v in t.voices) {
            engine.noteOff(v)
            releasedAt[v] = now
        }
    }

    private fun pitchFor(l: PlayLayout, position: Float, lane: Int): Float =
        if (fretless) l.noteAt(position) else l.notes[lane].toFloat()

    /**
     * Picks [count] free slots whose last notes ended longest ago, stealing the
     * oldest held (then oldest pressed) touches only when every slot is busy.
     */
    private fun allocateSlots(count: Int): IntArray {
        val busy = BooleanArray(SynthEngine.SLOTS)
        for (t in touches) if (t.sounding) for (v in t.voices) busy[v] = true
        val result = IntArray(count)
        for (n in 0 until count) {
            var best = -1
            var bestTime = Long.MAX_VALUE
            for (s in 0 until SynthEngine.SLOTS) {
                if (!busy[s] && releasedAt[s] < bestTime) {
                    best = s
                    bestTime = releasedAt[s]
                }
            }
            if (best < 0) {
                val victim = touches.filter { it.held }.minByOrNull { it.downNanos }
                    ?: touches.filter { it.down }.minByOrNull { it.downNanos }
                    ?: return result.copyOf(n).takeIf { n > 0 } ?: intArrayOf(0)
                for (v in victim.voices) {
                    engine.noteOff(v)
                    busy[v] = false
                }
                victim.down = false
                victim.held = false
                touches.remove(victim)
                // Mark the result so far as busy again and retry this position.
                for (i in 0 until n) busy[result[i]] = true
                for (s in 0 until SynthEngine.SLOTS) if (!busy[s] && releasedAt[s] < bestTime) {
                    best = s
                    bestTime = releasedAt[s]
                }
                if (best < 0) return intArrayOf(0)
            }
            result[n] = best
            busy[best] = true
        }
        return result
    }

    companion object {
        const val MAX_CHORD = 4
    }
}
