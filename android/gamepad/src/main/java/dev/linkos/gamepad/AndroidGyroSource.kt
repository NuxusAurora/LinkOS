package dev.linkos.gamepad

import android.content.Context
import android.hardware.*
import android.os.Handler
import android.os.Looper

/** Calibrated gyroscope only; no background service or high-rate permission. */
internal class AndroidGyroSource(context:Context):GyroSource {
    private val manager=runCatching{context.getSystemService(SensorManager::class.java)}.getOrNull()
    private val sensor=runCatching{manager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)}.getOrNull()
    private var listener:SensorEventListener?=null
    override val available get()=sensor!=null
    override fun start(sample:(Long,Float,Float)->Unit):Boolean {
        stop();val sensor=sensor?:return false;val manager=manager?:return false
        val candidate=object:SensorEventListener {
            override fun onSensorChanged(event:SensorEvent){if(listener===this && event.values.size>=2)sample(event.timestamp,event.values[0],event.values[1])}
            override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
        }
        listener=candidate
        return try{
            manager.registerListener(candidate,sensor,20_000,Handler(Looper.getMainLooper())).also{if(!it)stop()}
        }catch(e:Exception){stop();throw e}
    }
    override fun stop(){val previous=listener;listener=null;if(previous!=null)manager?.unregisterListener(previous)}
}
