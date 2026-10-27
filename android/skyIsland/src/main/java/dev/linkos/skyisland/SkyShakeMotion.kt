package dev.linkos.skyisland

import kotlin.math.exp
import kotlin.math.sqrt

/** Raw accelerometer -> one jump edge per distinct shake, independent of screen rotation. */
internal class SkyShakeMotion {
    private var previous = 0L
    private var started = 0L
    private var quietSince = 0L
    private var lastJump = 0L
    private var armed = false
    private val gravity = FloatArray(3)

    fun reset() {
        previous = 0L; started = 0L; quietSince = 0L; lastJump = 0L; armed = false
        gravity.fill(0f)
    }

    fun sample(time: Long, x: Float, y: Float, z: Float, now: Long): Boolean {
        if (time <= 0 || now < time || now - time > 250_000_000L || time <= previous ||
            !x.isFinite() || !y.isFinite() || !z.isFinite()) return false
        val values = floatArrayOf(x,y,z)
        if (previous == 0L || time - previous > 250_000_000L) {
            reset(); previous = time; started = time
            values.copyInto(gravity)
            return false
        }
        val alpha = exp(-(time - previous).toDouble()/400_000_000.0).toFloat()
        previous = time
        var energy = 0f
        for (i in 0..2) {
            gravity[i] = alpha * gravity[i] + (1f-alpha) * values[i]
            val linear = values[i]-gravity[i]
            energy += linear*linear
        }
        val force = sqrt(energy)
        if (force < 4.5f) {
            if (quietSince == 0L) quietSince = time
            if (time-quietSince >= 80_000_000L && time-lastJump >= 280_000_000L) armed = true
        } else quietSince = 0L
        if (time-started < 120_000_000L || !armed || force < 12f || time-lastJump < 280_000_000L) return false
        armed = false; lastJump = time
        return true
    }
}
