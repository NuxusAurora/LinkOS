package dev.linkos.skyisland

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock

/** Owns a separate foreground accelerometer lease; disabling aim never disables jumping. */
internal class SkyShakeInput(context: Context, private val jump: () -> Unit) {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val sensor = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val motion = SkyShakeMotion()
    private var listener: SensorEventListener? = null
    val available get() = sensor != null
    val running get() = listener != null

    fun start(): Boolean {
        if (running) return true
        if (!available) return false
        motion.reset()
        val next = object: SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (listener !== this || event.sensor !== sensor || event.values.size < 3) return
                if (motion.sample(event.timestamp,event.values[0],event.values[1],event.values[2],SystemClock.elapsedRealtimeNanos())) jump()
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        listener = next
        val success = runCatching { sensors.registerListener(next,sensor,SensorManager.SENSOR_DELAY_GAME) }.getOrDefault(false)
        if (!success) stop()
        return success
    }

    fun stop() {
        val old = listener; listener = null
        if (old != null) sensors.unregisterListener(old)
        motion.reset()
    }
}
