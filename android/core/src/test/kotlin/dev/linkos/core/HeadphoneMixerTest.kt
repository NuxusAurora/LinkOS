package dev.linkos.core

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class HeadphoneMixerTest {
    private fun pcm(vararg samples:Int)=ByteBuffer.allocate(samples.size*2).order(ByteOrder.LITTLE_ENDIAN)
        .apply{samples.forEach{putShort(it.toShort())}}.array()
    private fun block(m:HeadphoneMixer,n:Int)=ShortArray(n).also{m.render(it,IntArray(n))}.map{it.toInt()}

    @Test fun independentlyArrivingSourcesMixWithSeparateGainAndSilenceUnderflow(){
        val m=HeadphoneMixer();m.attach("laptop",100);m.attach("tablet",50)
        assertTrue(m.offer("laptop",pcm(12000,-12000,7000,-7000)))
        assertEquals(listOf(12000,-12000),block(m,2))
        m.offer("tablet",pcm(8000,-8000,6000,-6000))
        assertEquals(listOf(11000,-11000),block(m,2))
        m.volume("tablet",25)
        assertEquals(listOf(1500,-1500),block(m,2))
        assertEquals(listOf(0,0),block(m,2))
    }
    @Test fun saturationMuteAndLeavingAreLocalToEachSource(){
        val m=HeadphoneMixer();m.attach("one",100);m.attach("two",100)
        for(peer in listOf("one","two"))m.offer(peer,pcm(30000,-30000,100,-100))
        assertEquals(listOf(32767,-32768),block(m,2))
        m.volume("one",0)
        assertEquals(listOf(100,-100),block(m,2))
        m.offer("one",pcm(450,-450));m.remove("one")
        assertFalse(m.offer("one",pcm(500,-500)))
        m.attach("one",100);assertEquals(listOf(0,0),block(m,2))
    }
    @Test fun overflowingSourceDropsOnlyItsOldestStereoFrames(){
        val m=HeadphoneMixer();m.attach("busy",100);m.attach("other",100)
        m.offer("other",pcm(100,-100))
        for(value in 1..5){
            val bytes=ByteBuffer.allocate(AudioShareProtocol.MAX_PAYLOAD).order(ByteOrder.LITTLE_ENDIAN)
            while(bytes.hasRemaining())bytes.putShort(value.toShort())
            m.offer("busy",bytes.array())
        }
        assertEquals(listOf(102,-98),block(m,2))
        m.clear();assertEquals(listOf(0,0),block(m,2))
    }
}
