package dev.linkos.core

import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.Channel
import org.junit.Assert.*
import org.junit.Test

class RemoteNotificationsTest {
    private class Socket(override val peerNotificationsV1:Boolean=true):SecureConnection {
        override val androidPeerV1=true
        override val serverPublicKey=byteArrayOf()
        val sent=mutableListOf<NotificationControl>();var closed=false
        override suspend fun receive():String=error("unused")
        override fun send(text:String){sent+=NotificationProtocol.parse(text)}
        override fun close(){closed=true}
    }
    private class Port:NotificationPort {var actions=0;var synced=0;override fun reset(){};override fun sync(){synced++};override fun act(command:NotificationControl):String{actions++;return "submitted"}}
    private val target=PairingTarget("平板","a".repeat(64),"wss://127.0.0.2:53317/linkos")
    private val mode=NotificationControl(type="notification_mode",enabled="on")
    private fun row(revision:String="c".repeat(32))=NotificationControl(type="notification_upsert",id="b".repeat(32),revision=revision,app="测试应用",title="标题",text="正文",dismiss="yes",a0="d".repeat(32),l0="回复",k0="reply",a1="e".repeat(32),l1="标记已读",k1="button",a2="",l2="",k2="")
    private fun frame(c:NotificationControl)=SessionFrame.Text(NotificationProtocol.encode(c))
    @Test fun duplexConsentDoesNotRequireTheViewersLocalListenerAndOldPeersStaySilent()=runTest {
        val p=Port();val local=NotificationController(p);local.configure(true,false,requireExperience=true)
        val remote=RemoteNotifications(enabled={local.state.value.enabled});val session=PeerNotificationSession(local,remote)
        val old=Socket(false);session.connected(target,old);assertTrue(old.sent.isEmpty());assertFalse(remote.state.value.supported)
        val socket=Socket();session.connected(target,socket);assertEquals("on",socket.sent.single().enabled)
        session.frame(frame(mode));session.frame(frame(row()));assertTrue(remote.state.value.ready);assertEquals(1,remote.state.value.items.size)
        assertFalse(local.ready());assertEquals(0,p.synced)
        local.configure(true,true,requireExperience=true);assertTrue(local.ready());assertEquals(1,p.synced)
        socket.sent.clear();local.configure(true,false,requireExperience=true)
        assertEquals(listOf("notification_clear","notification_mode"),socket.sent.map {it.type});assertEquals("on",socket.sent.last().enabled)
        assertTrue(remote.state.value.ready)
    }
    @Test fun exactRevisionSingleUseTimeoutLateAckAndDisconnectAreIsolated() {
        var now=0L;var enabled=true
        val remote=RemoteNotifications(enabled={enabled},now={now});val socket=Socket()
        remote.connected(target,socket);remote.accept(mode);remote.accept(row())
        var s=remote.state.value
        val request=remote.action(s.deviceId!!,s.epoch,row().id!!,row().revision!!,row().a0!!,"明确回复")
        assertTrue(remote.state.value.items.single().used)
        assertTrue(runCatching {remote.action(s.deviceId!!,s.epoch,row().id!!,row().revision!!,row().a0!!,"第二次")}.isFailure)
        now=10_000;remote.expire();assertEquals("unknown",remote.state.value.items.single().result)
        remote.accept(NotificationControl(type="notification_result",request=request,status="submitted"));assertEquals("unknown",remote.state.value.items.single().result)
        remote.accept(row("f".repeat(32)));assertFalse(remote.state.value.items.single().used)
        assertTrue(runCatching {remote.action(s.deviceId!!,s.epoch,row().id!!,row().revision!!,row().a0!!,"旧草稿")}.isFailure)
        val replacement=Socket();remote.connected(target,replacement);remote.disconnected(socket);assertTrue(remote.state.value.supported)
        remote.accept(mode);remote.accept(row());assertTrue(runCatching {remote.action(s.deviceId!!,s.epoch,row().id!!,row().revision!!,row().a0!!,"旧会话")}.isFailure)
        s=remote.state.value;enabled=false
        assertTrue(runCatching {remote.action(s.deviceId!!,s.epoch,row().id!!,row().revision!!,row().a0!!,"关闭")}.isFailure)
        remote.refreshConsent();assertTrue(remote.state.value.items.isEmpty());assertFalse(remote.state.value.ready)
    }
    @Test fun lockedAllowsExplicitRetryAndRemovalCancelsPendingWithoutResurrecting() {
        val remote=RemoteNotifications();val socket=Socket();remote.connected(target,socket);remote.accept(mode);remote.accept(row())
        val s=remote.state.value
        fun act()=remote.action(s.deviceId!!,s.epoch,row().id!!,row().revision!!,row().a1!!,"")
        val first=act();remote.accept(NotificationControl(type="notification_result",request=first,status="locked"));assertFalse(remote.state.value.items.single().used)
        val retry=act();remote.accept(NotificationControl(type="notification_remove",id=row().id));remote.accept(NotificationControl(type="notification_result",request=retry,status="submitted"));assertTrue(remote.state.value.items.isEmpty())
        remote.accept(row());remote.accept(NotificationControl(type="notification_clear"));assertTrue(remote.state.value.items.isEmpty())
        remote.accept(NotificationControl(type="notification_mode",enabled="off"));assertTrue(runCatching {remote.accept(row())}.isFailure)
    }
    @Test fun actionsRequireOriginalShapeAndItemCountIsBounded() {
        val remote=RemoteNotifications();remote.connected(target,Socket());remote.accept(mode);remote.accept(row());val s=remote.state.value
        for((action,text) in listOf(row().a0!! to " ",row().a1!! to "unexpected","9".repeat(32) to "","dismiss" to "unexpected")) {
            assertTrue(runCatching {remote.action(s.deviceId!!,s.epoch,row().id!!,row().revision!!,action,text)}.isFailure)
        }
        repeat(99){remote.accept(row().copy(id=(it+1).toString(16).padStart(32,'0')))}
        assertEquals(100,remote.state.value.items.size)
        assertTrue(runCatching {remote.accept(row().copy(id="9".repeat(32)))}.isFailure)
    }
    @Test fun peerSessionRoutesActionsToOriginalPortAndReceiveFramesToItsOwnInbox()=runTest {
        val p=Port();val local=NotificationController(p);local.configure(true,true,requireExperience=true)
        val remote=RemoteNotifications(enabled={local.state.value.enabled});val session=PeerNotificationSession(local,remote);val socket=Socket();session.connected(target,socket)
        session.frame(frame(mode));session.frame(frame(row()))
        val command=NotificationControl(type="notification_action",request="1".repeat(32),id=row().id,revision=row().revision,action=row().a1,text="")
        session.frame(frame(command));session.frame(frame(command));assertEquals(1,p.actions)
        assertEquals(1,remote.state.value.items.size);assertEquals("notification_result",socket.sent.last().type)
        session.disconnected(socket);assertFalse(local.state.value.connected);assertTrue(remote.state.value.items.isEmpty())
    }
    @Test fun invalidReplyReportsLocallyWithoutSendingOrConsumingAndCannotOverwritePending() {
        val remote=RemoteNotifications();val socket=Socket();remote.connected(target,socket);remote.accept(mode);remote.accept(row())
        val s=remote.state.value
        fun act(text:String)=remote.action(s.deviceId!!,s.epoch,row().id!!,row().revision!!,row().a0!!,text)
        for(text in listOf(" ","汉".repeat(342),"bad\u0000reply")) {
            assertTrue(runCatching {act(text)}.isFailure)
            assertEquals("invalid",remote.state.value.items.single().result)
            assertFalse(remote.state.value.items.single().used);assertTrue(socket.sent.isEmpty())
        }
        act("修改后明确回复");assertEquals(1,socket.sent.size)
        assertTrue(runCatching {act("汉".repeat(342))}.isFailure)
        assertEquals("pending",remote.state.value.items.single().result)
    }
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun twoAndroidPeersExchangeBothSourceStreamsAndExplicitReplies()=runTest {
        val ports=listOf(Port(),Port());val locals=ports.map {NotificationController(it).apply {configure(true,true,requireExperience=true)}}
        val remotes=(0..1).map {i->RemoteNotifications(enabled={locals[i].state.value.enabled})}
        val routes=(0..1).map {PeerNotificationSession(locals[it],remotes[it])}
        val queues=listOf(Channel<SessionFrame>(32),Channel<SessionFrame>(32))
        val sockets=(0..1).map {i->object:SecureConnection {
            override val androidPeerV1=true;override val peerNotificationsV1=true;override val serverPublicKey=byteArrayOf()
            override suspend fun receive():String=error("unused")
            override fun send(text:String){check(queues[1-i].trySend(SessionFrame.Text(text)).isSuccess)}
            override fun close(){}
        }}
        repeat(2){i->backgroundScope.launch {for(f in queues[i])routes[i].frame(f)};routes[i].connected(target.copy(serverId=(i+1).toString().repeat(64)),sockets[i])}
        runCurrent();assertTrue(locals.all {it.ready()})
        assertTrue(locals[0].publish(row()));assertTrue(locals[1].publish(row().copy(id="7".repeat(32))));runCurrent()
        repeat(2){i->val s=remotes[i].state.value;val c=s.items.single().notice;remotes[i].action(s.deviceId!!,s.epoch,c.id!!,c.revision!!,c.a0!!,"用户明确回复 $i")}
        runCurrent();assertEquals(listOf(1,1),ports.map {it.actions});assertTrue(remotes.all {it.state.value.items.single().result=="submitted"})
        locals[0].configure(false,true,requireExperience=true);remotes[0].refreshConsent();runCurrent()
        assertTrue(remotes.all {it.state.value.items.isEmpty()});assertFalse(locals[1].ready())
    }
}
