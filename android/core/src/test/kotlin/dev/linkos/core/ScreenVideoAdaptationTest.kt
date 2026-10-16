package dev.linkos.core
import org.junit.Assert.*
import org.junit.Test

class ScreenVideoAdaptationTest {
    @Test fun sustainedCongestionReducesBitrateBeforeSizeAndNeverLeavesLimits() {
        val p=ScreenVideoAdaptation();assertNull(p.sample(0,600000,0))
        assertEquals(2_000_000,p.sample(1000,600000,0)!!.bitrate)
        for(n in 2..5)assertNull(p.sample(n*1000L,600000,0))
        assertEquals(1_000_000,p.sample(6000,0,200)!!.bitrate)
        for(n in 7..10)assertNull(p.sample(n*1000L,0,200))
        val small=p.sample(11000,0,200)!!;assertEquals(960,small.longEdge);assertEquals(24,small.fps)
        for(n in 12..15)assertNull(p.sample(n*1000L,600000,0))
        assertEquals(640,p.sample(16000,600000,0)!!.longEdge)
        assertNull(p.sample(21000,600000,0));assertEquals(600_000,p.quality.bitrate)
    }
    @Test fun recoveryRequiresTwelveHealthySecondsAndDimensionsRespectNegotiation() {
        val p=ScreenVideoAdaptation();p.sample(0,600000,0);p.sample(1000,600000,0)
        for(n in 2..12)assertNull(p.sample(n*1000L,0,0))
        assertEquals(4_000_000,p.sample(13000,0,0)!!.bitrate)
        val selected=ScreenMediaControl("video_accept","a".repeat(32),"b".repeat(32),maxAu=2097152,maxChunk=60000,longEdge=640,shortEdge=360,maxFps=30)
        val (w,h)=p.dimensions(1080,2400,selected);assertTrue(w<=360&&h<=640);assertEquals(0,w%16);assertEquals(0,h%16)
        assertEquals(h to w,p.dimensions(2400,1080,selected))
    }
}
