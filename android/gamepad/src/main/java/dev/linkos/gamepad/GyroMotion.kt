package dev.linkos.gamepad

import kotlin.math.*

internal data class GyroConfig(val sensitivity:Float=1f,val invertX:Boolean=false,val invertY:Boolean=false){
    init{require(sensitivity.isFinite() && sensitivity in .25f..4f)}
}

/** Angular velocity to stick deflection, without integrating orientation or retaining drift. */
internal class GyroMotion {
    data class Stick(val x:Int=0,val y:Int=0)
    private var timestamp=0L
    private var rotation=-1
    private var x=0f
    private var y=0f
    fun reset(){timestamp=0;rotation=-1;x=0f;y=0f}
    fun sample(time:Long,wx:Float,wy:Float,displayRotation:Int,now:Long){
        if(!wx.isFinite() || !wy.isFinite() || time<=0 || now-time !in 0..150_000_000L){reset();return}
        if(time<=timestamp)return
        // Display rotation describes graphics, opposite to physical rotation (90 => device CCW).
        val(sx,sy)=when(displayRotation){0->wx to wy;1->-wy to wx;2->-wx to -wy;3->wy to -wx;else->{reset();return}}
        val alpha=if(timestamp==0L || rotation!=displayRotation || time-timestamp>150_000_000L)1f else (1-exp(-(time-timestamp)/35_000_000.0)).toFloat()
        fun filter(previous:Float,value:Float)=if(abs(value)<.015f)0f else previous+(value-previous)*alpha
        x=filter(x,-sy);y=filter(y,sx);timestamp=time;rotation=displayRotation
    }
    fun read(now:Long,settings:GyroConfig,displayRotation:Int):Stick {
        if(timestamp==0L || rotation!=displayRotation || now-timestamp !in 0..150_000_000L)return Stick()
        val horizontal=x*settings.sensitivity*(if(settings.invertX)-1f else 1f)
        val vertical=y*settings.sensitivity*(if(settings.invertY)-1f else 1f)
        return limit(horizontal*32767,vertical*32767)
    }
    companion object {
        fun limit(x:Float,y:Float):Stick {
            if(!x.isFinite() || !y.isFinite())return Stick()
            val length=hypot(x.toDouble(),y.toDouble());val scale=if(length>32767)32767/length else 1.0
            return Stick((x*scale).roundToInt().coerceIn(-32767,32767),(y*scale).roundToInt().coerceIn(-32767,32767))
        }
    }
}
