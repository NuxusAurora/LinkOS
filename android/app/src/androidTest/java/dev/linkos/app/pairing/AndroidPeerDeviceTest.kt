package dev.linkos.app.pairing

import android.content.ContentUris
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.transfer.AndroidFileAccess
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.net.*
import java.security.KeyStore
import java.util.UUID

/** Two real Keystore identities, Room stores and production client/listener over Android TLS. */
@RunWith(AndroidJUnit4::class)
class AndroidPeerDeviceTest {
    @Test fun unreadableTrustMustNotCreateReplacementIdentity()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val alias="android-peer-unreadable-${UUID.randomUUID()}"
        val key=PhoneKey(alias)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val store=object:ComputerStore {
            override suspend fun list():List<TrustedComputer> = error("unreadable trust")
            override suspend fun save(device:TrustedComputer)=error("no trust writes allowed")
            override suspend fun remove(id:String)=error("no trust writes allowed")
        }
        val owner=PairingController(store,key,PairingClient(context),scope)
        val listener=AndroidPeerListener(context,owner,key,scope,routes={listOf("127.0.0.3")},discoveryEnabled=false)
        val ks=KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
        try {
            withContext(Dispatchers.Main){listener.active(true)}
            delay(1000)
            assertFalse(owner.state.value.loaded)
            assertEquals("",owner.state.value.localEndpoint)
            assertFalse("Unknown trust must not create a new identity",ks.containsAlias(alias))
        } finally {withContext(Dispatchers.Main){listener.active(false)};scope.cancel();if(ks.containsAlias(alias))ks.deleteEntry(alias)}
    }
    private class BoundSockets(private val host:String):javax.net.SocketFactory() {
        override fun createSocket()=Socket().apply {bind(InetSocketAddress(host,0))}
        override fun createSocket(host:String,port:Int)=createSocket().apply {connect(InetSocketAddress(host,port))}
        override fun createSocket(host:InetAddress,port:Int)=createSocket(host.hostAddress!!,port)
        override fun createSocket(host:String,port:Int,local:InetAddress,localPort:Int)=Socket(host,port,local,localPort)
        override fun createSocket(host:InetAddress,port:Int,local:InetAddress,localPort:Int)=Socket(host,port,local,localPort)
    }
    @Test fun trustedAndroidPeersTransferBothWaysReconnectAndRevoke()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val prefix="android-peer-${UUID.randomUUID()}"
        var phase="setup"
        val failures=java.util.Collections.synchronizedList(mutableListOf<String>())
        fun failed(label:String,error:Throwable){failures.add(label+": "+error.stackTraceToString())}
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val aliases=(0..1).map {"$prefix-$it"}
        val identities=aliases.map {PhoneKey(it)}
        val databases=(0..1).map {Room.inMemoryDatabaseBuilder(context,TrustDatabase::class.java).openHelperFactory(PreserveTrustOnCorruption()).build()}
        val chats=(0..1).map {ChatController()}
        val writes=listOf(mutableListOf<String>(),mutableListOf<String>())
        val clips=(0..1).map {index->ClipboardController(ClipboardPort {text,_->writes[index].add(text)})}
        val fileAccess=AndroidFileAccess(context)
        val destination=object:ReceiveDestination {
            override fun create(name:String)=fileAccess.create(name)
            override fun create(offer:FileControl)=if(offer.content?.purpose=="save")fileAccess.createSaved(offer) else fileAccess.create(offer.name)
        }
        val transfers=(0..1).map {TransferController(destination,scope,autoReceive={true})}
        val owners=(0..1).map {index->PairingController(RoomComputerStore(databases[index].computers()),identities[index],PairingClient(context,onFailure={e,_->failed("client $index",e)},socketFactory=BoundSockets("127.0.0.${index+1}")),scope,
            extension=SessionRouter(listOf(ChatProtocol::handles to chats[index],ClipboardProtocol::handles to clips[index],TransferProtocol::handles to transfers[index])),deviceName={if(index==0)"测试手机" else "测试平板"},onIncomingFailure={failed("auth $index",it)},keyResolver=PairingKeyClient(context,listOf(InetSocketAddress("127.0.0.1",PairingKeyProtocol.PORT))))}
        val listeners=(0..1).map {index->AndroidPeerListener(context,owners[index],identities[index],scope,routes={listOf("127.0.0.${index+1}")},discoveryEnabled=index==0,onFailure={failed("listener $index",it)})}
        val names=mutableListOf<String>()
        suspend fun await(predicate:()->Boolean){withTimeout(30_000){while(!predicate())delay(40)}}
        suspend fun send(index:Int,name:String,bytes:ByteArray,content:FileContent?=null) {
            phase="transfer $index $name"
            names.add(name)
            withContext(Dispatchers.Main){transfers[index].send(object:SelectedFile {
                override val name=name
                override val content=content
                override fun open()=bytes.inputStream()
            })}
            await {transfers[index].state.value.name==name && transfers[index].state.value.phase in setOf("completed","failed","rejected")}
            assertEquals(transfers[index].state.value.detail,"completed",transfers[index].state.value.phase)
            await {transfers[1-index].state.value.name==name && transfers[1-index].state.value.phase=="completed"}
            val saved=withContext(Dispatchers.IO){fileAccess.received().single {it.name==name}}
            assertArrayEquals(bytes,context.contentResolver.openInputStream(saved.uri)!!.use {it.readBytes()})
        }
        try {
            owners.forEach {withTimeout(5_000){it.state.first {s->s.loaded}}}
            withContext(Dispatchers.Main){owners.forEach {it.setAutomaticActive(true)};listeners.forEach {it.active(true)}}
            owners.forEach {withTimeout(20_000){it.state.first {s->s.localEndpoint.isNotEmpty()}}}
            withContext(Dispatchers.Main){owners[0].showPairing()}
            val qr=withTimeout(10_000){owners[0].state.first {it.pairingQr.isNotEmpty()}}.pairingQr
            val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
            phase="wrong pin"
            assertTrue(runCatching {withTimeout(10_000){PairingClient(socketFactory=BoundSockets("127.0.0.2")).open(target.copy(serverId="f".repeat(64))).close()}}.isFailure)
            assertTrue(databases[0].computers().list().isEmpty())
            phase="TLS/WebSocket challenge"
            val probe=withTimeout(15_000){PairingClient(socketFactory=BoundSockets("127.0.0.2")).open(target)}
            try {assertTrue(probe.androidPeerV1);assertEquals("challenge",PairingProtocol.fields(withTimeout(5_000){probe.receive()})["type"])} finally {probe.close()}
            delay(100);failures.clear()
            phase="pair"
            withContext(Dispatchers.Main){owners[1].pairKey(owners[0].state.value.peerCode)}
            await {owners.all {it.state.value.connectedId!=null}}
            assertTrue(owners.all {it.state.value.androidPeer})
            assertTrue(owners.all {it.state.value.devices.size==1})
            withContext(Dispatchers.Main){chats[0].send("手机 → 平板");chats[1].send("平板 → 手机")}
            await {chats.all {it.state.value.messages.any {m->m.outgoing && m.status=="delivered"} && it.state.value.messages.any {m->!m.outgoing}}}
            send(0,"$prefix-a.bin",ByteArray(180_000){(it*17).toByte()})
            send(1,"$prefix-b.txt","双向文件实收".toByteArray())
            val bitmap=Bitmap.createBitmap(12,8,Bitmap.Config.ARGB_8888)
            val png=ByteArrayOutputStream().also {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}.toByteArray();bitmap.recycle()
            val video=java.io.File(context.filesDir,"album-test.mp4").readBytes()
            send(0,"$prefix-a.png",png,FileContent("save","image/png"))
            send(1,"$prefix-b.mp4",video,FileContent("save","video/mp4"))
            send(1,"$prefix-b.png",png,FileContent("save","image/png"))
            send(0,"$prefix-a.mp4",video,FileContent("save","video/mp4"))
            phase="clipboard enable"
            withContext(Dispatchers.Main){clips[0].setEnabled(true)}
            await {clips.all {it.ready()}}
            withContext(Dispatchers.Main){assertTrue(clips[0].capture("安卓互连文本A"))}
            await {writes[1].contains("安卓互连文本A")}
            withContext(Dispatchers.Main){assertTrue(clips[1].capture("安卓互连文本B"))}
            await {writes[0].contains("安卓互连文本B")}
            withContext(Dispatchers.Main){clips[1].setEnabled(false)};await {clips.none {it.ready()}}
            phase="disconnect"
            withContext(Dispatchers.Main){owners.forEach {it.disconnect()}}
            await {owners.all {it.state.value.connectedId==null}}
            phase="rotate TLS context"
            withContext(Dispatchers.Main){listeners.forEach {it.active(false)};listeners.forEach {it.active(true)}}
            owners.forEach {withTimeout(20_000){it.state.first {s->s.localEndpoint.isNotEmpty()}}}
            // Original records survive disconnect; resume verifies the saved key without QR/token.
            phase="resume"
            withContext(Dispatchers.Main){owners[0].allowAutomatic();owners[1].resume(owners[1].state.value.devices.single())}
            await {owners.all {it.state.value.connectedId!=null}}
            phase="revoke"
            withContext(Dispatchers.Main){owners[1].remove(owners[1].state.value.connectedId!!)}
            await {owners.all {it.state.value.devices.isEmpty() && it.state.value.connectedId==null}}
            assertTrue(databases.all {it.computers().list().isEmpty()})
            assertEquals("双方已解除绑定",owners[1].state.value.message)
            // Re-pair in a fixed direction, then revoke from the listener side as well.
            phase="re-pair for listener revoke"
            withContext(Dispatchers.Main){owners[0].showPairing()}
            val secondQr=withTimeout(10_000){owners[0].state.first {it.pairingQr.isNotEmpty()}}.pairingQr
            withContext(Dispatchers.Main){owners[1].pair(secondQr)}
            await {owners.all {it.state.value.connectedId!=null}}
            phase="listener revoke"
            withContext(Dispatchers.Main){owners[0].remove(owners[0].state.value.connectedId!!)}
            await {owners.all {it.state.value.devices.isEmpty() && it.state.value.connectedId==null}}
            assertEquals("双方已解除绑定",owners[0].state.value.message)
        } catch(error:Throwable) {
            val status=owners.map {"${it.state.value.message};busy=${it.state.value.busy};connected=${it.state.value.connectedId!=null}"}
            val details=synchronized(failures){failures.joinToString("\n").take(16000)}
            throw AssertionError("phase=$phase; states=$status; failures=$details",error)
        } finally {
            withContext(Dispatchers.Main){listeners.forEach {it.active(false)};owners.forEach {it.setAutomaticActive(false)}}
            scope.cancel();delay(300)
            databases.forEach {it.close()}
            val ks=KeyStore.getInstance("AndroidKeyStore").apply {load(null)};aliases.forEach {ks.deleteEntry(it)}
            for(collection in listOf(MediaStore.Downloads.EXTERNAL_CONTENT_URI,MediaStore.Images.Media.EXTERNAL_CONTENT_URI,MediaStore.Video.Media.EXTERNAL_CONTENT_URI))for(name in names) {
                val uris=mutableListOf<android.net.Uri>()
                context.contentResolver.query(collection,arrayOf("_id"),"_display_name=? AND owner_package_name=?",arrayOf(name,context.packageName),null)?.use {cursor->while(cursor.moveToNext())uris.add(ContentUris.withAppendedId(collection,cursor.getLong(0)))}
                uris.forEach {context.contentResolver.delete(it,null,null)}
            }
        }
    }
}
