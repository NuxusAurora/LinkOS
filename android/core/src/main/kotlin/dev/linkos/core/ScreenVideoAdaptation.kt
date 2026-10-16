package dev.linkos.core

/** Per-capture policy; all durations use the sender's injected monotonic clock. */
data class ScreenVideoQuality(val bitrate:Int,val longEdge:Int,val shortEdge:Int,val fps:Int)
class ScreenVideoAdaptation {
    private val levels=listOf(
        ScreenVideoQuality(4_000_000,1280,720,30), ScreenVideoQuality(2_000_000,1280,720,30),
        ScreenVideoQuality(1_000_000,1280,720,30), ScreenVideoQuality(1_000_000,960,540,24),
        ScreenVideoQuality(600_000,640,360,15))
    private var level=0
    private var lastSample=-1000L
    private var changed=-5000L
    private var bad=0;private var good=0
    val quality get()=levels[level]
    fun sample(now:Long,queuedBytes:Long,receiverAgeMs:Int):ScreenVideoQuality? {
        require(now>=0 && queuedBytes>=0 && receiverAgeMs in 0..15000)
        if(now-lastSample<1000)return null
        lastSample=now
        val congested=queuedBytes>=524_288 || receiverAgeMs>=180
        if(congested){bad++;good=0}else if(queuedBytes<65_536 && receiverAgeMs<60){good++;bad=0}else{bad=0;good=0}
        if(now-changed<5000)return null
        val next=when{bad>=2 && level<levels.lastIndex->level+1;good>=12 && level>0->level-1;else->level}
        if(next==level)return null
        level=next;changed=now;bad=0;good=0;return quality
    }
    fun dimensions(width:Int,height:Int,selected:ScreenMediaControl):Pair<Int,Int> {
        require(width>0 && height>0)
        val q=quality
        val scale=minOf(1.0,minOf(q.longEdge,selected.longEdge).toDouble()/maxOf(width,height),minOf(q.shortEdge,selected.shortEdge).toDouble()/minOf(width,height))
        return maxOf(16,(width*scale).toInt()/16*16) to maxOf(16,(height*scale).toInt()/16*16)
    }
}
