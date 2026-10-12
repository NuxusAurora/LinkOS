package dev.linkos.core

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ScreenVideoControllerTest {
    @Test fun diagnosticFailureCannotBlockCleanupOrReportAnOldRequest():Unit=runBlocking {
        var reports=0;val captures=mutableListOf<String>()
        val c=ScreenVideoController({captures+=it},onEnded={phase,detail->
            reports++;assertEquals("failed",phase);assertEquals("diagnostic test",detail);error("storage unavailable")
        })
        val control=Socket();c.connected(PairingTarget("PC","server","wss://127.0.0.1:5/linkos"),control)
        val id=c.prepare("server");c.activate(id)
        val selected=ScreenMediaProtocol.parse(control.text.single()).copy(type="video_accept")
        c.frame(SessionFrame.Text(ScreenVideoController.encode(selected)));val media=Socket();c.bind(id,media)
        c.fail("0".repeat(32),"old callback");assertEquals(0,reports)
        c.fail(id,"diagnostic test");assertEquals(1,reports);assertTrue(media.closed)
        assertEquals(listOf(id),captures);assertFalse(c.current(id));assertEquals("failed",c.state.value.phase)
        c.disconnected(control);assertEquals(1,reports)
    }
    @Test fun newConfigWithoutFirstKeyframeStillExpires():Unit=runBlocking {
        var time=0L;val c=ScreenVideoController({}, {time});val control=Socket()
        c.connected(PairingTarget("PC","server","wss://127.0.0.1:5/linkos"),control);val id=c.prepare("server");c.activate(id)
        val selected=ScreenMediaProtocol.parse(control.text.single()).copy(type="video_accept")
        c.frame(SessionFrame.Text(ScreenVideoController.encode(selected)));val media=Socket();c.bind(id,media)
        val sps=ScreenMediaProtocol.hex("000000016742001f");val pps=ScreenMediaProtocol.hex("0000000168aa")
        c.configure(id,576,1280,sps,pps);assertTrue(c.unit(id,ScreenMediaProtocol.hex("0000000165aa"),1,true))
        c.frame(SessionFrame.Text(ScreenVideoController.encode(selected.copy(type="video_keyframe",generation=1))))
        assertTrue(c.takeAction(id)!!.restart);c.configure(id,576,1280,sps,pps)
        time=4999;c.expire();assertTrue(c.current(id));time=5000;c.expire();assertFalse(c.current(id));assertTrue(media.closed)
    }
    private class Socket:ScreenVideoConnection {
        override val serverPublicKey=byteArrayOf();override var queuedBytes=0L
        val text=mutableListOf<String>();val bytes=mutableListOf<ByteArray>();var closed=false
        override suspend fun receive()="";override fun send(text:String){this.text+=text};override fun close(){closed=true};override fun sendBinary(bytes:ByteArray){this.bytes+=bytes}
    }
    @Test fun continuousFramesAreNotAckGatedAndStopDestroysMedia():Unit=runBlocking {
        val closed=mutableListOf<String>();val c=ScreenVideoController({closed+=it});val control=Socket()
        c.connected(PairingTarget("PC","server","wss://127.0.0.1:5/linkos"),control);val id=c.prepare("server");assertTrue(control.text.isEmpty());c.activate(id)
        val o=ScreenMediaProtocol.parse(control.text.single());val selected=o.copy(type="video_accept")
        c.frame(SessionFrame.Text(ScreenVideoController.encode(selected)));assertEquals(selected,c.awaitSelection(id));val media=Socket();c.bind(id,media)
        c.configure(id,576,1280,ScreenMediaProtocol.hex("000000016742001f"),ScreenMediaProtocol.hex("0000000168aa"))
        c.unit(id,ScreenMediaProtocol.hex("0000000165aa"),1,true);c.unit(id,ScreenMediaProtocol.hex("0000000141aa"),2,false);assertEquals(2,media.bytes.size)
        c.stop("0".repeat(32));assertFalse(media.closed);c.disconnected(control);assertTrue(media.closed);assertEquals(listOf(id),closed);assertFalse(c.current(id))
    }
    @Test fun queueBudgetAndConnectionReplacementCannotReuseSelection():Unit=runBlocking {
        val c=ScreenVideoController({});val control=Socket();val target=PairingTarget("PC","server","wss://127.0.0.1:5/linkos")
        c.connected(target,control);val id=c.prepare("server");c.activate(id);val selected=ScreenMediaProtocol.parse(control.text.single()).copy(type="video_accept")
        c.frame(SessionFrame.Text(ScreenVideoController.encode(selected)));val media=Socket();c.bind(id,media);c.configure(id,576,1280,ScreenMediaProtocol.hex("000000016742001f"),ScreenMediaProtocol.hex("0000000168aa"))
        media.queuedBytes=4_194_304;assertFalse(c.unit(id,ScreenMediaProtocol.hex("0000000165aa"),1,true));assertTrue(media.bytes.isEmpty());assertNull(c.takeAction(id))
        media.queuedBytes=0;assertTrue(c.takeAction(id)!!.restart)
        c.configure(id,1280,576,ScreenMediaProtocol.hex("000000016742001f"),ScreenMediaProtocol.hex("0000000168aa"),90)
        assertFalse(c.unit(id,ScreenMediaProtocol.hex("0000000141aa"),1,false));assertTrue(c.unit(id,ScreenMediaProtocol.hex("0000000165aa"),2,true))
        val config=ScreenMediaProtocol.parse(media.text.last());assertEquals(2,config.generation);assertEquals(90,config.rotation)
        c.frame(SessionFrame.Text(ScreenVideoController.encode(selected.copy(type="video_keyframe",generation=1))))
        assertNull(c.takeAction(id));assertEquals(2,ScreenMediaProtocol.packet(media.bytes.single(),selected).generation)
        c.connected(target,Socket());assertTrue(media.closed);assertThrows(IllegalStateException::class.java){c.bind(id,Socket())}
    }
}
