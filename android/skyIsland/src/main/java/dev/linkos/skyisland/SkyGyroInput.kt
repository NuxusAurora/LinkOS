package dev.linkos.skyisland

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock

/** Owns only foreground sensor leases. Old callbacks cannot affect a new lease. */
internal class SkyGyroInput(context: Context, private val rotation: () -> Int, private val output: (Float,Float) -> Unit) {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val gyro = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val motion = SkyGyroMotion()
    private var listener: SensorEventListener? = null
    var problem = ""
        private set
    val available get() = gyro != null
    val running get() = listener != null
    var sensitivity: Int
        get() = motion.sensitivity
        set(value) { motion.sensitivity = value }

    fun zero() = motion.zero()
    fun start(): Boolean {
        if (running) return true
        if (!available) { problem = "体感不可用"; return false }
        val next = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (listener !== this || event.values.size < 3) return
                val now = SystemClock.elapsedRealtimeNanos()
                if (event.sensor === gyro) {
                    val (dx,dy) = motion.sample(event.timestamp,event.values[0],event.values[1],event.values[2],now,rotation())
                    if (dx != 0f || dy != 0f) output(dx,dy)
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        listener = next
        val success = runCatching {
            sensors.registerListener(next,gyro,SensorManager.SENSOR_DELAY_GAME)
        }.getOrDefault(false)
        if (!success) { stop(); problem = "体感未就绪"; return false }
        problem = ""; return true
    }

    fun stop() {
        val old = listener; listener = null
        if (old != null) sensors.unregisterListener(old)
        motion.reset()
    }
}
