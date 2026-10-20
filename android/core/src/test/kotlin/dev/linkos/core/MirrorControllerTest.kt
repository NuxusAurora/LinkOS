package dev.linkos.core

import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class MirrorControllerTest {
    private val id="000102030405060708090a0b0c0d0e0f";private val binding="101112131415161718191a1b1c1d1e1f"
    private class Socket(override val mirrorV1:Boolean=true):SecureConnection {override val serverPublicKey=byteArrayOf();val sent=mutableListOf<String>();override suspend fun receive()="";override fun send(text:String){sent+=text};override fun close(){}}
    private class Input:MirrorInputAccess {var releases=0;var executions=0;var pending:(()->Boolean)?=null;var editor=7
        override fun capabilities()=MirrorCapabilities(true,true,true,editor)
        override fun release(){releases++}
        override fun execute(message:MirrorMessage,live:()->Boolean,done:(Boolean,String)->Unit){executions++;pending=live;done(true,"")}
    }
    @Test fun sharedVectors(){val v=JsonParser.parseString(javaClass.getResource("/mirror-control-v1.json")!!.readText()).asJsonObject["vectors"].asJsonArray;v.forEach {val c=it.asJsonObject;val result=runCatching {MirrorProtocol.parse(c["text"].asString)};assertEquals(c["text"].asString,c["valid"].asBoolean,result.isSuccess)}}
    private fun setup(input:Input,socket:Socket=Socket()):MirrorController {val c=MirrorController(input);c.connected(PairingTarget("PC","a".repeat(64),"wss://127.0.0.1:53317/linkos","",0),socket);c.prepare(id,binding,true,false);c.offer();return c}
    @Test fun unnegotiatedPeerReceivesNothing(){val s=Socket(false);val c=setup(Input(),s);assertFalse(c.state.value.active);assertTrue(s.sent.isEmpty())}
    @Test fun controlCannotRunBeforeConsentOrOnOldGeometry()=runBlocking {
        val input=Input();val c=setup(input)
        c.frame(SessionFrame.Text(MirrorProtocol.encode(MirrorMessage("mirror_accept",id,binding))))
        c.geometry(id,1,1080,2400)
        fun event(seq:Int,g:Int)=SessionFrame.Text(MirrorProtocol.encode(MirrorMessage("mirror_input",id,binding,generation=g,sequence=seq,op="down",x=100,y=100)))
        c.frame(event(1,2));assertEquals(0,input.executions)
        c.frame(event(2,1));assertEquals(1,input.executions);assertTrue(input.pending!!.invoke())
        c.geometry(id,2,2400,1080);assertFalse(input.pending!!.invoke());assertTrue(input.releases>=2)
        assertTrue(runCatching {c.frame(event(2,2))}.isFailure)
        c.stop(id);assertFalse(c.current(id));assertFalse(input.pending!!.invoke())
    }
    @Test fun wrongBindingAndDisabledControlAreRejected()=runBlocking {
        val input=Input();val c=setup(input)
        assertTrue(runCatching {c.frame(SessionFrame.Text(MirrorProtocol.encode(MirrorMessage("mirror_accept",id,"f".repeat(32)))))}.isFailure)
        assertFalse(c.state.value.accepted)
    }
    @Test fun changedEditorAndUnknownCaptureRetirePendingEditing()=runBlocking {
        val input=Input();val c=setup(input);c.frame(SessionFrame.Text(MirrorProtocol.encode(MirrorMessage("mirror_accept",id,binding))));c.geometry(id,1,1080,2400)
        val text=MirrorMessage("mirror_input",id,binding,generation=1,sequence=1,op="text",text="中文",editor=7)
        c.frame(SessionFrame.Text(MirrorProtocol.encode(text)));assertEquals(1,input.executions);assertTrue(input.pending!!());input.editor=8;assertFalse(input.pending!!());assertFalse(c.canEdit(id,7));assertTrue(c.canEdit(id,8));c.pause(id);assertFalse(c.canEdit(id,8));c.geometry(id,2,500,900,false);assertFalse(c.canEdit(id,8));c.frame(SessionFrame.Text(MirrorProtocol.encode(text.copy(sequence=2,generation=2,editor=8))));assertEquals(1,input.executions)
    }
    @Test fun cancelledBatchRetiresLateDeliveryCallback()=runBlocking {
        val socket=Socket();var delivered:MirrorMessage?=null;var cancelled=""
        val c=MirrorController(Input(),delivery={delivered=it},cancelDelivery={cancelled=it});c.connected(PairingTarget("PC","a".repeat(64),"wss://127.0.0.1:53317/linkos","",0),socket);c.prepare(id,binding,true,false)
        suspend fun frame(m:MirrorMessage)=c.frame(SessionFrame.Text(MirrorProtocol.encode(m)))
        frame(MirrorMessage("mirror_accept",id,binding));val message=MirrorMessage("mirror_deliver",id,binding,transferId="c".repeat(32),mode="save",batch="d".repeat(32));frame(message);assertEquals(message,delivered);frame(MirrorMessage("mirror_cancel_batch",id,binding,batch=message.batch));assertEquals(message.batch,cancelled);val before=socket.sent.size;c.deliveryResult(message,true,"late");assertEquals(before,socket.sent.size)
    }
}
