package dev.linkos.core
import com.google.gson.JsonParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class NotificationControllerTest {
    private class Socket(override val callNotificationsV1:Boolean=false):SecureConnection {
        val sent=mutableListOf<String>();override val serverPublicKey=byteArrayOf()
        override suspend fun receive()=error("unused");override fun send(text:String){sent+=text};override fun close(){}
    }
    private class Port:NotificationPort {var actions=0;var resets=0;var syncs=0;override fun reset(){resets++};override fun sync(){syncs++};override fun act(command:NotificationControl):String{actions++;return "submitted"}}
    private val target=PairingTarget("PC","a".repeat(64),"wss://127.0.0.1:53317/linkos")
    private fun frame(c:NotificationControl)=SessionFrame.Text(NotificationProtocol.encode(c))
    private val mode=NotificationControl(type="notification_mode",enabled="on")
    private val command=NotificationControl(type="notification_action",request="a".repeat(32),id="b".repeat(32),revision="c".repeat(32),action="d".repeat(32),text="回复")
    @Test fun callMetadataOnlyLeavesOnANegotiatedConnection()=runTest {
        val call=NotificationControl(type="notification_upsert",id="b".repeat(32),revision="c".repeat(32),app="电话",title="来电",text="",dismiss="no",a0="d".repeat(32),l0="接听",k0="button",a1="",l1="",k1="",a2="",l2="",k2="",call="ringing")
        for(supported in listOf(false,true)){
            val c=NotificationController(Port());val socket=Socket(supported);c.configure(true,true);c.connected(target,socket);c.frame(frame(mode));assertTrue(c.publish(call));
            assertEquals(if(supported)"ringing" else null,NotificationProtocol.parse(socket.sent.last()).call)
        }
    }
    @Test fun automaticDefaultsWaitForNewCapabilityOrLegacyOptIn()=runTest{
        val p=Port();val c=NotificationController(p);val old=Socket();c.configure(true,true,requireExperience=true);c.connected(target,old);assertTrue(old.sent.isEmpty());assertFalse(c.ready())
        c.frame(frame(mode));assertTrue(c.ready());assertEquals("on",NotificationProtocol.parse(old.sent.last()).enabled)
        c.disconnected(old);val current=object:SecureConnection{override val experienceV1=true;override val serverPublicKey=byteArrayOf();val sent=mutableListOf<String>();override suspend fun receive()="";override fun send(text:String){sent+=text};override fun close(){}}
        c.connected(target,current);assertEquals("on",NotificationProtocol.parse(current.sent.single()).enabled)
    }
    @Test fun sharedVectors(){val vectors=JsonParser.parseString(javaClass.classLoader!!.getResource("notification-v1.json")!!.readText()).asJsonObject["vectors"].asJsonObject
        vectors["valid"].asJsonArray.forEach {NotificationProtocol.parse(it.asString)}
        vectors["invalid"].asJsonArray.forEach {assertTrue(it.asString,runCatching {NotificationProtocol.parse(it.asString)}.isFailure)}
    }
    @Test fun optInReplayConflictAndDisconnect()=runTest {
        val p=Port();val c=NotificationController(p);val s=Socket();c.connected(target,s);assertTrue(s.sent.isEmpty())
        c.frame(frame(mode));assertFalse(c.ready());assertEquals("off",NotificationProtocol.parse(s.sent.last()).enabled)
        c.configure(true,true);assertTrue(c.ready());assertEquals(1,p.syncs)
        c.frame(frame(command));c.frame(frame(command));assertEquals(1,p.actions)
        assertTrue(runCatching {c.frame(frame(command.copy(text="different")))}.isFailure)
        val replacement=Socket();c.connected(target,replacement);c.disconnected(s);assertTrue(c.state.value.connected)
        c.frame(frame(mode));assertEquals(2,p.syncs);c.disconnected(replacement);assertFalse(c.ready())
        assertFalse(c.publish(NotificationControl(type="notification_clear")))
    }
    @Test fun permissionAndDisabledOperations()=runTest {
        val p=Port();val c=NotificationController(p);val s=Socket();c.configure(true,true);c.connected(target,s);c.frame(frame(mode));assertTrue(c.ready())
        c.configure(true,false);assertFalse(c.ready());c.frame(frame(command));assertEquals(0,p.actions);assertEquals("disabled",NotificationProtocol.parse(s.sent.last()).status)
        assertTrue(runCatching {c.frame(frame(NotificationControl(type="notification_clear")))}.isFailure)
    }
    @Test fun inputRateBound()=runTest {val p=Port();val c=NotificationController(p,{0});c.connected(target,Socket());repeat(20){c.frame(frame(mode))};assertTrue(runCatching {c.frame(frame(mode))}.isFailure)}
    @Test fun peerIsOnlyExposedDuringTheCurrentConsentedSession()=runTest {
        val c=NotificationController(Port());val first=Socket();c.configure(true,true);c.connected(target,first)
        assertNull(c.peer());c.frame(frame(mode));assertEquals(target.serverId,c.peer())
        c.configure(true,false);assertNull(c.peer());c.configure(true,true);assertEquals(target.serverId,c.peer())
        val next=Socket();c.connected(target.copy(serverId="e".repeat(64)),next);assertNull(c.peer())
        c.disconnected(first);c.frame(frame(mode));assertEquals("e".repeat(64),c.peer())
        c.disconnected(next);assertNull(c.peer())
    }
}
