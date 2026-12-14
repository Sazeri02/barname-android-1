package com.barname.prism.ui.play

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Sparks and ripples thrown off by fingers. Purely visual; stepped once per frame.
 * Storage is flat arrays so a busy ten-finger chord allocates nothing per frame.
 */
class LightField(private val capacity: Int = 720) {
    val px = FloatArray(capacity)
    val py = FloatArray(capacity)
    private val vx = FloatArray(capacity)
    private val vy = FloatArray(capacity)
    val life = FloatArray(capacity)      // remaining, seconds
    val maxLife = FloatArray(capacity)
    val size = FloatArray(capacity)      // radius in px
    val note = FloatArray(capacity)
    private val sway = FloatArray(capacity)
    var count = 0
        private set

    val rippleX = FloatArray(MAX_RIPPLES)
    val rippleY = FloatArray(MAX_RIPPLES)
    val rippleNote = FloatArray(MAX_RIPPLES)
    val rippleAge = FloatArray(MAX_RIPPLES)
    var rippleCount = 0
        private set

    private val emitDebt = FloatArray(64)
    private val random = Random(7)
    private var time = 0f

    /** A ring of light and a burst of sparks where a finger lands. */
    fun touchDown(x: Float, y: Float, note: Float, density: Float, reducedMotion: Boolean) {
        if (rippleCount == MAX_RIPPLES) {
            // Drop the oldest ripple.
            for (i in 1 until rippleCount) copyRipple(i, i - 1)
            rippleCount--
        }
        rippleX[rippleCount] = x
        rippleY[rippleCount] = y
        rippleNote[rippleCount] = note
        rippleAge[rippleCount] = 0f
        rippleCount++
        if (reducedMotion) return
        repeat(16) {
            val angle = random.nextFloat() * 6.2831855f
            val speed = (60f + random.nextFloat() * 170f) * density
            spawn(
                x, y,
                cos(angle) * speed, sin(angle) * speed - 40f * density,
                0.5f + random.nextFloat() * 0.6f,
                (1.2f + random.nextFloat() * 1.8f) * density,
                note,
            )
        }
    }

    fun step(dt: Float, field: PlayField, density: Float, reducedMotion: Boolean) {
        time += dt
        // Age ripples.
        var w = 0
        for (i in 0 until rippleCount) {
            rippleAge[i] += dt
            if (rippleAge[i] < RIPPLE_LIFE) {
                if (w != i) copyRipple(i, w)
                w++
            }
        }
        rippleCount = w

        if (reducedMotion) {
            for (t in field.touches) t.pushTrail(t.x, t.y)
        }
        // Emit from fingers: more light for louder voices and faster movement.
        if (!reducedMotion) {
            for (t in field.touches) {
                val speed = if (t.frameX.isNaN()) 0f else hypot(t.x - t.frameX, t.y - t.frameY) / dt.coerceAtLeast(1e-3f)
                t.frameX = t.x
                t.frameY = t.y
                t.pushTrail(t.x, t.y)
                if (!t.sounding && t.glow < 0.05f) continue
                val energy = t.glow.coerceIn(0f, 1f)
                val rate = (14f + speed / density * 0.09f).coerceAtMost(110f) * energy
                val key = t.slot
                emitDebt[key] += rate * dt
                while (emitDebt[key] >= 1f) {
                    emitDebt[key] -= 1f
                    val jitter = 10f * density
                    spawn(
                        t.x + (random.nextFloat() - 0.5f) * jitter,
                        t.y + (random.nextFloat() - 0.5f) * jitter,
                        (random.nextFloat() - 0.5f) * 50f * density,
                        -(30f + random.nextFloat() * 70f) * density,
                        0.7f + random.nextFloat() * 0.9f,
                        (0.9f + random.nextFloat() * 1.6f) * density,
                        t.note,
                    )
                }
            }
        }

        // Integrate: sparks rise like embers, sway, slow down and fade.
        val drag = 1f - 1.6f * dt
        val lift = -26f * density * dt
        var j = 0
        for (i in 0 until count) {
            life[i] -= dt
            if (life[i] <= 0f) continue
            vx[i] = vx[i] * drag + sin(time * 2.3f + sway[i]) * 14f * density * dt
            vy[i] = vy[i] * drag + lift
            px[i] += vx[i] * dt
            py[i] += vy[i] * dt
            if (j != i) copyParticle(i, j)
            j++
        }
        count = j
    }

    private fun spawn(x: Float, y: Float, velX: Float, velY: Float, lifetime: Float, radius: Float, n: Float) {
        if (count >= capacity) return
        val i = count++
        px[i] = x
        py[i] = y
        vx[i] = velX
        vy[i] = velY
        life[i] = lifetime
        maxLife[i] = lifetime
        size[i] = radius
        note[i] = n
        sway[i] = random.nextFloat() * 6.28f
    }

    private fun copyParticle(from: Int, to: Int) {
        px[to] = px[from]; py[to] = py[from]
        vx[to] = vx[from]; vy[to] = vy[from]
        life[to] = life[from]; maxLife[to] = maxLife[from]
        size[to] = size[from]; note[to] = note[from]; sway[to] = sway[from]
    }

    private fun copyRipple(from: Int, to: Int) {
        rippleX[to] = rippleX[from]
        rippleY[to] = rippleY[from]
        rippleNote[to] = rippleNote[from]
        rippleAge[to] = rippleAge[from]
    }

    companion object {
        const val MAX_RIPPLES = 24
        const val RIPPLE_LIFE = 0.7f
    }
}
