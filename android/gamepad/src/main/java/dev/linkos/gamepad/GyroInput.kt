package dev.linkos.gamepad

import org.json.JSONObject

internal interface GyroSource {
    val available:Boolean
    fun start(sample:(Long,Float,Float)->Unit):Boolean
    fun stop()
}

/** Owns sampling and invalidates callbacks before releasing the source. All calls are on main. */
internal class GyroInput(private val source:GyroSource,private val now:()->Long,private val rotation:()->Int) {
    var settings=GyroConfig()
        private set
    var enabled=false
        private set
    val available get()=source.available
    var sampling=false
        private set
    var problem=""
        private set
    private var requested=false
    private var generation=0L
    private val motion=GyroMotion()
    fun configure(value:GyroConfig){stop();settings=value}
    private fun release(){generation++;requested=false;sampling=false;motion.reset();runCatching{source.stop()};problem=""}
    fun stop(){release();enabled=false}
    fun enable(value:Boolean){if(value!=enabled){release();enabled=value}}
    private fun start(){
        if(requested)return
        requested=true;val owner=++generation;motion.reset()
        if(!available){problem="手机未提供陀螺仪";return}
        sampling=runCatching{source.start{time,x,y->if(requested && owner==generation)motion.sample(time,x,y,rotation(),now())}}.getOrDefault(false)
        if(!sampling){motion.reset();runCatching{source.stop()};problem="陀螺仪不可用"}
    }
    fun apply(report:JSONObject,permitted:Boolean):JSONObject {
        val active=permitted && enabled
        if(active)start()else if(requested)release()
        if(!sampling)return report
        val stick=motion.read(now(),settings,rotation())
        val combined=GyroMotion.limit(report.getInt("rx").toFloat()+stick.x,report.getInt("ry").toFloat()+stick.y)
        return report.put("rx",combined.x).put("ry",combined.y)
    }
}
