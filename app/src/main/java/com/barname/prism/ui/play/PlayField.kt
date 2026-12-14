package com.barname.prism.ui.play

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.barname.prism.audio.SynthEngine
import kotlin.math.roundToInt

/**
 * Geometry of the play surface: one vertical lane per note, pitch rising left to
 * right, tone brightening bottom to top.
 */
class PlayLayout(val width: Float, val height: Float, val notes: IntArray) {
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

    /** 0 at the bottom edge (dark), 1 at the top (bright). */
    fun timbreAt(y: Float): Float = (1f - y / height).coerceIn(0f, 1f)
}

/** One finger on the glass, or the fading light it leaves behind. */
class Touch(val pointerId: Long, val slot: Int) {
    var x = 0f
    var y = 0f
    var note = 60f
    var timbre = 0.5f
    var lane = 0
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
    /** Position at the previous frame, for measuring how fast the finger moves. */
    var frameX = Float.NaN
    var frameY = Float.NaN

    val trailX = FloatArray(TRAIL)
    val trailY = FloatArray(TRAIL)
    var trailSize = 0
        private set
    private var trailHead = 0

    val sounding: Boolean get() = down || held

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
 * Turns pointers into voices. Each finger gets its own engine slot, so every
 * note bends, brightens and releases independently.
 */
class PlayField(val engine: SynthEngine) {
    var layout: PlayLayout? = null
        private set
    var fretless = false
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
            engine.noteMove(t.slot, t.note, t.timbre)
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

        val slot = allocateSlot()
        touches.removeAll { it.slot == slot && !it.sounding }

        val t = Touch(pointerId, slot)
        t.x = x
        t.y = y
        t.downNanos = now
        val pos = l.lanePosition(x)
        t.lane = l.nearestLane(pos)
        t.offset = if (fretless) t.lane - pos else 0f
        t.note = pitchFor(l, pos + t.offset, t.lane)
        t.timbre = l.timbreAt(y)
        t.pushTrail(x, y)
        touches.add(t)
        engine.noteOn(slot, t.note, t.timbre)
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
        engine.noteMove(t.slot, t.note, t.timbre)
        if (laneChanged) listener?.onLaneChanged(t)
    }

    fun up(pointerId: Long, now: Long) {
        val t = touches.firstOrNull { it.down && it.pointerId == pointerId } ?: return
        t.down = false
        t.upNanos = now
        if (hold) {
            t.held = true
        } else {
            engine.noteOff(t.slot)
            releasedAt[t.slot] = now
        }
    }

    fun releaseHeld(now: Long) {
        for (t in touches) {
            if (!t.held) continue
            t.held = false
            t.upNanos = now
            engine.noteOff(t.slot)
            releasedAt[t.slot] = now
        }
    }

    fun releaseAll(now: Long) {
        for (t in touches) {
            if (!t.sounding) continue
            t.down = false
            t.held = false
            t.upNanos = now
            engine.noteOff(t.slot)
            releasedAt[t.slot] = now
        }
    }

    /** Pulls envelope levels from the engine and retires touches whose sound has faded. */
    fun update(now: Long) {
        engine.readLevels(levels)
        val it = touches.iterator()
        while (it.hasNext()) {
            val t = it.next()
            t.level = levels[t.slot]
            val target = if (t.sounding) maxOf(t.level, 0.35f) else t.level
            t.glow += (target - t.glow) * 0.35f
            if (!t.sounding && t.glow < 0.004f && now - t.upNanos > 150_000_000L) it.remove()
        }
    }

    /** The lowest pitch currently sounding, used to frame the oscilloscope. */
    fun lowestSoundingNote(): Float? {
        var lowest = Float.MAX_VALUE
        for (t in touches) if (t.level > 0.02f || t.sounding) lowest = minOf(lowest, t.note)
        return if (lowest == Float.MAX_VALUE) null else lowest
    }

    private fun pitchFor(l: PlayLayout, position: Float, lane: Int): Float =
        if (fretless) l.noteAt(position) else l.notes[lane].toFloat()

    /** Picks the free slot whose last note ended longest ago, stealing only if all are busy. */
    private fun allocateSlot(): Int {
        val busy = BooleanArray(SynthEngine.SLOTS)
        for (t in touches) if (t.sounding) busy[t.slot] = true
        var best = -1
        var bestTime = Long.MAX_VALUE
        for (s in 0 until SynthEngine.SLOTS) {
            if (!busy[s] && releasedAt[s] < bestTime) {
                best = s
                bestTime = releasedAt[s]
            }
        }
        if (best >= 0) return best
        val victim = touches.filter { it.held }.minByOrNull { it.downNanos }
            ?: touches.filter { it.down }.minByOrNull { it.downNanos }
            ?: return 0
        engine.noteOff(victim.slot)
        victim.down = false
        victim.held = false
        touches.remove(victim)
        return victim.slot
    }
}
