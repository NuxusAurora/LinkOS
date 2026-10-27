package dev.linkos.skyisland

import kotlin.math.abs

/** Display-relative yaw/pitch deltas. Screen-normal twist is deliberately ignored. */
internal class SkyGyroMotion {
    var sensitivity = 100
        set(value) { require(value in 25..400); field = value; zero() }
    private var previous = 0L
    private var display = -1
    fun zero() { previous = 0L }
    fun reset() { zero(); display = -1 }
    fun sample(time: Long, x: Float, y: Float, z: Float, now: Long, rotation: Int): Pair<Float,Float> {
        val none=0f to 0f
        if(time<=0 || now-time !in 0..150_000_000L || !x.isFinite() || !y.isFinite() || !z.isFinite() || rotation !in 0..3){zero();return none}
        if(display!=rotation){display=rotation;zero()}
        if(time<=previous)return none
        val old=previous;previous=time
        if(old==0L || time-old>100_000_000L)return none
        val(sx,sy)=when(rotation){1->-y to x;2->-x to -y;3->y to -x;else->x to y}
        val gain=(time-old)/1_000_000_000f*(sensitivity/100f)
        fun delta(rate:Float)=if(abs(rate)<.01f)0f else rate.coerceIn(-20f,20f)*gain
        return delta(-sy) to delta(-sx)
    }
}
