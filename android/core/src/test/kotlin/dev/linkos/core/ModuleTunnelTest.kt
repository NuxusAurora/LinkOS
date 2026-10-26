package dev.linkos.core
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ModuleTunnelTest {
    @Test fun sharedProtocolVectors(){
        val v=com.google.gson.JsonParser.parseString(javaClass.classLoader!!.getResource("optional-module-v1.json")!!.readText()).asJsonObject
        for(row in v.getAsJsonArray("vectors")){val r=row.asJsonObject;assertEquals(r.get("valid").asBoolean,runCatching{ModuleProtocol.validateOutbound(r.get("text").asString)}.isSuccess)}
    }
    private class Socket(override val optionalModulesV1:Boolean=true):SecureConnection{override val serverPublicKey=ByteArray(32);val sent=mutableListOf<String>();override suspend fun receive()="";override fun send(text:String){sent+=text};override fun close(){}}
    private val target=PairingTarget("电脑","a".repeat(64),"wss://localhost/linkos")
    private fun reply(id:String,phase:String)="""{"v":1,"type":"module_state","module":"gamepad","id":"$id","phase":"$phase","detail":"测试"}"""
    private val hello="""{"v":1,"type":"module_hello","module":"gamepad","available":"true"}"""
    @Test fun optional_and_old_peer_never_send() {val c=ModuleTunnel();val s=Socket(false);c.connected(target,s);assertTrue(runCatching{c.open()}.isFailure);assertTrue(s.sent.isEmpty())}
    @Test fun lifecycle_ignores_old_reply_and_disconnect()=runBlocking{
        val c=ModuleTunnel();val s=Socket();c.connected(target,s);c.frame(SessionFrame.Text(hello));val id=c.open()
        assertTrue(runCatching{c.input(id,"{}")} .isFailure);c.frame(SessionFrame.Text(reply(id,"ready")));c.input(id,"{}")
        c.close();val next=c.open();c.frame(SessionFrame.Text(reply(id,"ready")));assertEquals("starting",c.state.value.phase)
        c.frame(SessionFrame.Text(reply(next,"ready")));c.disconnected(Socket());assertEquals("ready",c.state.value.phase)
        c.disconnected(s);assertFalse(c.state.value.connected);assertTrue(runCatching{c.input(next,"{}")} .isFailure)
    }
    @Test fun rejects_payload_escape_duplicates_and_wrong_module()=runBlocking{
        val c=ModuleTunnel();val s=Socket();c.connected(target,s);c.frame(SessionFrame.Text(hello));val id=c.open();c.frame(SessionFrame.Text(reply(id,"ready")))
        for(text in listOf("x\ny","x".repeat(1025),"\u0000"))assertTrue(runCatching{c.input(id,text)}.isFailure)
        assertTrue(runCatching{c.frame(SessionFrame.Text(hello.replace("gamepad","other")))}.isFailure)
        assertTrue(runCatching{c.frame(SessionFrame.Text(hello.replace("\"v\":1","\"v\":1,\"v\":1")))}.isFailure)
    }
}
