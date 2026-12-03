package dev.linkos.app.pairing

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Intent
import android.provider.MediaStore
import androidx.room.Room
import dev.linkos.app.MainActivity
import dev.linkos.app.clipboard.AndroidClipboard
import dev.linkos.app.clipboard.AndroidMediaClipboard
import dev.linkos.app.clipboard.ClipboardPasteActivity
import dev.linkos.app.transfer.AndroidFileAccess
import dev.linkos.core.HeadphoneMixer
import dev.linkos.core.MeshAudioChannel
import dev.linkos.core.MeshAudioPresence
import dev.linkos.core.FileControl
import java.io.File
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.core.ChatController
import dev.linkos.core.ComputerStore
import dev.linkos.core.PairingController
import dev.linkos.core.PairingProtocol
import dev.linkos.core.PairingTarget
import dev.linkos.core.PairingTransport
import dev.linkos.core.ClipboardController
import dev.linkos.core.ClipboardPort
import dev.linkos.core.PendingFile
import dev.linkos.core.ReceiveDestination
import dev.linkos.core.SelectedFile
import dev.linkos.core.SharedPeerServices
import dev.linkos.core.TransferController
import dev.linkos.core.SharedChat
import dev.linkos.core.TransportPolicy
import dev.linkos.core.TrustedComputer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.SocketFactory

@RunWith(AndroidJUnit4::class)
class AndroidMultiDeviceTest {
    @Test fun addingDevicesBothWaysKeepsTheCurrentChatAndOnlineNeighbours() = kotlinx.coroutines.runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val aliases = List(4) { "multi-device-${UUID.randomUUID()}" }
        val keys = aliases.map(::PhoneKey)
        val ids = keys.map { PairingProtocol.fingerprint(it.publicKey(false)) }
        val ips = keys.indices.map { "127.0.0.${20 + it}" }
        val databases = keys.map { Room.inMemoryDatabaseBuilder(app, TrustDatabase::class.java).build() }
        val refreshingName = CompletableDeferred<Unit>()
        val finishNameRefresh = CompletableDeferred<Unit>()
        val chats = keys.map { ChatController() }
        val receipts=keys.map { java.util.concurrent.ConcurrentHashMap<String,ByteArray>() }
        val clipboardWrites=keys.map { CopyOnWriteArrayList<String>() }
        val clips=keys.indices.map { index ->
            ClipboardController(ClipboardPort { text,_->clipboardWrites[index].add(text) }).apply {
                // Index 0 is the transit device. Its local clipboard stays off.
                restore(index!=0)
            }
        }
        val mediaRoot=File(app.filesDir,"clipboard/incoming/group-star-${UUID.randomUUID()}")
        val natives=keys.map { AndroidClipboard(app) }
        val media=keys.indices.map { i -> AndroidMediaClipboard(app,AndroidFileAccess(app),natives[i],clips[i],scope,File(mediaRoot,"node-$i")) }
        val directUnused=TransferController(ReceiveDestination { error("No direct media route") },scope)
        var videoSource:android.net.Uri?=null
        val groups = keys.indices.map { index ->
            SharedChat(scope, services={ peer ->
                val destination=ReceiveDestination { name ->
                    object:PendingFile {
                        override val stream=java.io.ByteArrayOutputStream()
                        override fun commit():String {
                            check(receipts[index].putIfAbsent(name,stream.toByteArray())==null)
                            return name
                        }
                        override fun abort(){stream.close()}
                    }
                }
                val nativeDestination=media[index].groupDestination(peer)
                val routed=object:ReceiveDestination {
                    override fun create(name:String)=destination.create(name)
                    override fun create(offer:FileControl)=
                        if(offer.content==null)destination.create(offer.name) else nativeDestination.create(offer)
                }
                val files=TransferController(routed,scope,autoReceive={index!=3})
                SharedPeerServices(files,clips[index].groupSession(peer,files))
            },mediaProgress=media[index]::progress)
        }
        val audioNodes = keys.indices.map { AudioNode(scope,ids[it],"Phone $it") }
        val controllers = keys.indices.map { index ->
            val client = PairingClient(app, socketFactory = LocalAddressSockets(ips[index]))
            val transport = object : PairingTransport {
                override suspend fun open(target: PairingTarget) = client.open(target).also {
                    assertTrue("pinned Wi-Fi negotiates per-transfer resume", it.resumeOfferV1)
                }
            }
            val store = RoomComputerStore(databases[index].computers())
            val connectionStore = if (index == 0) delayFirstNameRefresh(store, refreshingName, finishNameRefresh) else store
            PairingController(connectionStore, keys[index], transport, scope,
                extension = chats[index], initialPolicy = TransportPolicy(wifi = true, bluetooth = false),
                deviceName = { "Phone $index" }, meshEnabled = true, sharedChat = groups[index],
                meshAudio = audioNodes[index].channel::accept)
        }
        val listeners = keys.indices.map { i ->
            AndroidPeerListener(app, controllers[i], keys[i], scope, routes = { listOf(ips[i]) },
                discoveryEnabled = false)
        }

        suspend fun await(label: String, condition: () -> Boolean) {
            try {
                withTimeout(35_000) { while (!condition()) delay(50) }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                error("$label: ${controllers.map { c -> c.state.value.let { it.message to it.onlineIds.size } }}")
            }
        }

        suspend fun scan(showing: Int, scanning: Int) {
            withContext(Dispatchers.Main) { controllers[showing].showPairing() }
            val qr = withTimeout(5_000) { controllers[showing].state.first { it.pairingQr.isNotEmpty() } }.pairingQr
            withContext(Dispatchers.Main) { controllers[scanning].pair(qr) }
        }

        try {
            withContext(Dispatchers.Main) {
                controllers.forEach { it.setAutomaticActive(true) }
                listeners.forEach { it.active(true) }
            }
            await("all listener routes") { controllers.all { it.state.value.localEndpoint.isNotEmpty() } }
            scan(showing = 0, scanning = 1)
            await("first ordinary session") {
                controllers[0].state.value.connectedId == ids[1] && controllers[1].state.value.connectedId == ids[0]
            }
            val currentDevices = CopyOnWriteArrayList<String?>()
            val observed = scope.launch { controllers[0].state.collect { currentDevices.add(it.connectedId) } }

            withTimeout(10_000) { refreshingName.await() }
            withContext(Dispatchers.Main) { controllers[0].showPairing() }
            await("invitation without disconnecting") { controllers[0].state.value.pairingQr.isNotEmpty() }
            assertEquals(ids[1], controllers[0].state.value.connectedId)
            withContext(Dispatchers.Main) { chats[1].send("名称同步期间创建的二维码") }
            finishNameRefresh.complete(Unit)
            await("primary work continues after refreshing the name") {
                chats[0].state.value.messages.any { it.text == "名称同步期间创建的二维码" }
            }
            assertTrue("Renaming must preserve the active invitation", controllers[0].state.value.pairingQr.isNotEmpty())
            withContext(Dispatchers.Main) { controllers[0].cancelPairing() }
            assertEquals(ids[1], controllers[0].state.value.connectedId)

            scan(showing = 0, scanning = 2)
            await("joining via displayed invitation") {
                ids[2] in controllers[0].state.value.meshEndpoints &&
                    ids[0] in controllers[2].state.value.meshEndpoints
            }
            await("added phone has a mesh link without a primary session") { controllers[2].state.value.connectedId == null }
            withContext(Dispatchers.Main) { controllers[2].showPairing() }
            await("mesh-only phone can also generate another QR") { controllers[2].state.value.pairingQr.isNotEmpty() }
            assertTrue(ids[0] in controllers[2].state.value.meshEndpoints)
            withContext(Dispatchers.Main) { controllers[2].cancelPairing() }
            assertTrue(ids[2] in controllers[0].state.value.meshEndpoints)

            scan(showing = 3, scanning = 0)
            await("joining via scanned invitation") {
                controllers[0].state.value.onlineIds == setOf(ids[1], ids[2], ids[3]) &&
                    ids[0] in controllers[3].state.value.meshEndpoints
            }
            assertEquals(ids[1], controllers[0].state.value.connectedId)
            assertEquals(setOf(ids[1], ids[2], ids[3]), controllers[0].state.value.devices.map { it.deviceId }.toSet())
            assertTrue(currentDevices.isNotEmpty() && currentDevices.all { it == ids[1] })

            assertTrue(controllers[1].state.value.devices.none {it.deviceId==ids[2]})
            assertTrue(controllers[3].state.value.devices.none {it.deviceId==ids[2]})
            try {
                withContext(Dispatchers.Main) { checkAudioAcrossStar(audioNodes) }
            } catch (e: IllegalStateException) {
                error("${e.message}, neighbours=${controllers.map { c -> c.state.value.meshEndpoints.keys.map(ids::indexOf) }}, group=${groups.map { g -> g.state.value.online.map(ids::indexOf) }}")
            }

            withContext(Dispatchers.Main) {
                chats[0].send("原会话继续收发")
            }
            await("ordinary chat receipt") {
                chats[0].state.value.messages.singleOrNull { it.outgoing }?.status == "delivered"
            }
            await("shared chat member connections") { groups[0].state.value.online.size == 3 }
            withContext(Dispatchers.Main) { groups[0].send("三台设备同时在线") }
            await("three delivery receipts") {
                groups[0].state.value.messages.singleOrNull()?.delivery?.values?.count { it == "delivered" } == 3
            }

            // Phones 1 and 3 share only the binding to phone 0.
            assertTrue(controllers[1].state.value.devices.none { it.deviceId==ids[3] })
            await("automatic group reaches unbound leaves") { groups[1].state.value.online.size==3 }
            await("both independent leaf subscriptions are ready") {
                clips[1].groupMediaLease(ids[2])!=null && clips[1].groupMediaLease(ids[3])!=null
            }
            withContext(Dispatchers.Main) { assertTrue(clips[1].capture("跨未绑定设备复制")) }
            await("both leaves can paste through a nonparticipating transit phone") {
                listOf(2,3).all { clipboardWrites[it].toList()==listOf("跨未绑定设备复制") }
            }
            assertTrue(clipboardWrites[0].isEmpty() && clipboardWrites[1].isEmpty())
            withContext(Dispatchers.Main) { clips[3].setEnabled(false) }
            await("leaf opt-out propagates") { clips[1].groupMediaLease(ids[3])==null }
            withContext(Dispatchers.Main) { assertTrue(clips[1].capture("仅已开启设备")) }
            await("remaining leaf receives the next copy") { clipboardWrites[2].lastOrNull()=="仅已开启设备" }
            assertEquals(listOf("跨未绑定设备复制"),clipboardWrites[3].toList())
            // An AVD has one OS clipboard. Only leaf 1 captures; only leaf 2 is subscribed.
            // Each simulated node owns its own authenticated session and native media cache.
            assertTrue(controllers[1].state.value.devices.none { it.deviceId==ids[2] })
            val instrumentation=InstrumentationRegistry.getInstrumentation()
            app.startActivity(Intent(app,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
            await("clipboard owner has focus"){instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString()==app.packageName}
            val base=instrumentation.context.assets.open("clipboard-star.mp4").use { it.readBytes() }
            // Valid MP4 padding makes the transfer span several encrypted binary frames.
            val padding=java.nio.ByteBuffer.allocate(150_008).putInt(150_008).put("free".toByteArray(Charsets.US_ASCII)).array()
            val video=base+padding
            val catalogue=MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val uri=requireNotNull(app.contentResolver.insert(catalogue,ContentValues().apply{
                put(MediaStore.MediaColumns.DISPLAY_NAME,"group-clipboard-${UUID.randomUUID()}.mp4")
                put(MediaStore.MediaColumns.MIME_TYPE,"video/mp4")
                put(MediaStore.MediaColumns.IS_PENDING,1)
            }))
            videoSource=uri
            app.contentResolver.openOutputStream(uri)!!.use { it.write(video) }
            app.contentResolver.update(uri,ContentValues().apply{put(MediaStore.MediaColumns.IS_PENDING,0)},null,null)
            val manager=app.getSystemService(ClipboardManager::class.java)
            withContext(Dispatchers.Main){
                natives[1].connect(clips[1])
                natives[1].onMedia={source,mime,time->media[1].capture(source,mime,directUnused,time)}
                manager.setPrimaryClip(ClipData("Local movie",arrayOf("video/mp4"),ClipData.Item(uri)))
                assertTrue(natives[1].captureFromFocusedWindow(true))
            }
            await("leaf acknowledged native MP4 commit"){clips[1].state.value.detail=="已同步到对端，可以粘贴"}
            val pasted=withContext(Dispatchers.Main){requireNotNull(manager.primaryClip).getItemAt(0).uri!!}
            assertEquals("${app.packageName}.clipboard",pasted.authority)
            assertTrue(pasted.pathSegments.contains("node-2"))
            org.junit.Assert.assertArrayEquals(video,app.contentResolver.openInputStream(pasted)!!.use{it.readBytes()})
            val resultHash=java.security.MessageDigest.getInstance("SHA-256").digest(video).joinToString(""){"%02x".format(it)}
            app.startActivity(Intent().setClassName(instrumentation.context.packageName,ClipboardPasteActivity::class.java.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            await("independent paste app reads video MIME and SHA-256"){
                instrumentation.uiAutomation.rootInActiveWindow?.findAccessibilityNodeInfosByText("media-paste:video/mp4:$resultHash")
                    ?.any{it.text?.toString()=="media-paste:video/mp4:$resultHash"}==true
            }
            app.startActivity(Intent(app,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
            val bytes=ByteArray(150_007){ ((it*31+7)%251).toByte() }
            for(name in listOf("LICENSE","资料.custom-format")) {
                withContext(Dispatchers.Main) {
                    groups[1].sendFile { object:SelectedFile {
                        override val name=name
                        override fun open()=bytes.inputStream()
                    } }
                }
                await("group file requests acceptance on leaf") {
                    groups[3].state.value.offers.any { it.name==name && it.connectedId==ids[1] }
                }
                await("other recipients finish while one waits for confirmation") {
                    val delivery = groups[1].state.value.messages.singleOrNull { it.text=="文件 · $name" }?.delivery
                    delivery?.get(ids[0])=="delivered" && delivery[ids[2]]=="delivered"
                }
                assertTrue(name !in receipts[3].keys)
                withContext(Dispatchers.Main) {
                    groups[3].receiveDecision(groups[3].state.value.offers.single { it.name==name },true)
                }
                await("all recipients acknowledge same attachment") {
                    groups[1].state.value.messages.singleOrNull { it.text=="文件 · $name" }
                        ?.delivery?.values?.count { it=="delivered" }==3
                }
                for(index in listOf(0,2,3))org.junit.Assert.assertArrayEquals(bytes,receipts[index][name])
                assertTrue(name !in receipts[1].keys)
            }

            withContext(Dispatchers.Main) {
                listeners[2].active(false)
                controllers[2].setAutomaticActive(false)
            }
            await("only the disconnected neighbour goes offline") {
                controllers[0].state.value.onlineIds == setOf(ids[1], ids[3])
            }
            withContext(Dispatchers.Main) { chats[0].send("掉线未影响原会话") }
            await("ordinary chat after another peer leaves") {
                chats[0].state.value.messages.lastOrNull()?.status == "delivered"
            }
            assertTrue(currentDevices.all { it == ids[1] })
            observed.cancel()
        } finally {
            finishNameRefresh.complete(Unit)
            withContext(Dispatchers.Main) {
                natives.forEach { it.close() }
                if(videoSource!=null)app.getSystemService(ClipboardManager::class.java).clearPrimaryClip()
                controllers.forEach { it.setAutomaticActive(false) }
                listeners.forEach { it.active(false) }
            }
            scope.cancel()
            videoSource?.let { app.contentResolver.delete(it,null,null) }
            mediaRoot.deleteRecursively()
            databases.forEach { it.close() }
            KeyStore.getInstance("AndroidKeyStore").apply {
                load(null)
                aliases.forEach(::deleteEntry)
            }
        }
    }

    /** The controllers supply authenticated sockets. Their test endpoints exchange real PCM blocks. */
    private class AudioNode(scope:CoroutineScope,val id:String,name:String) {
        private var presence=MeshAudioPresence("off","",name,"phone")
        val peers=mutableMapOf<String,MeshAudioPresence>()
        val delivered=mutableMapOf<String,Int>()
        val stalled=mutableListOf<String>()
        val mixer=HeadphoneMixer()

        val channel=MeshAudioChannel(scope,{id},{presence},{peer,state->
            if(state==null)peers.remove(peer) else peers[peer]=state
            if(presence.mode=="sink" && state?.mode=="source" && state.sink==id) mixer.attach(peer,100)
            else mixer.remove(peer)
        },{peer,pcm->
            check(mixer.offer(peer,pcm)) { "Unexpected audio source $peer" }
            delivered[peer]=(delivered[peer] ?: 0)+1
        },{peer->stalled.add(peer)})

        fun role(mode:String,sink:String=""){
            presence=presence.copy(mode=mode,sink=sink)
            if(mode!="sink")mixer.clear()
            channel.announce()
        }
    }

    private suspend fun checkAudioAcrossStar(nodes:List<AudioNode>) {
        // The middle phone forwards authenticated traffic without joining the audio session.
        val (transit,first,sink,second)=nodes
        suspend fun until(label:String,ready:()->Boolean){
            try { withTimeout(35_000){while(!ready())delay(25)} }
            catch(e:kotlinx.coroutines.TimeoutCancellationException){
                error("$label: peers=${nodes.map {it.peers.values.map {p->p.name to p.mode}}}, blocks=${sink.delivered}")
            }
        }
        fun pcm(left:Int,right:Int):ByteArray {
            val bytes=java.nio.ByteBuffer.allocate(480*4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            repeat(480){bytes.putShort(left.toShort());bytes.putShort(right.toShort())}
            return bytes.array()
        }
        fun render(left:Int,right:Int){
            val samples=ShortArray(480*2)
            sink.mixer.render(samples,IntArray(samples.size))
            assertTrue("All interleaved stereo frames must reflect both authenticated source gains",
                samples.indices.all {samples[it].toInt()==if(it%2==0)left else right})
        }
        val a=pcm(6000,-3000)
        val b=pcm(2200,1400)
        try {
            sink.role("sink",sink.id)
            first.role("source",sink.id)
            second.role("source",sink.id)
            until("both independent group audio paths are ready"){
                listOf(first,second).all {node->
                    node.peers[sink.id]?.mode=="sink" && sink.peers[node.id]?.let {it.mode=="source" && it.sink==sink.id}==true
                }
            }
            first.channel.sendPcm(sink.id,a)
            second.channel.sendPcm(sink.id,b)
            until("both PCM sources arrived"){sink.delivered[first.id]==1 && sink.delivered[second.id]==1}
            render(8200,-1600)

            sink.mixer.volume(first.id,25)
            second.channel.sendPcm(sink.id,b)
            first.channel.sendPcm(sink.id,a)
            until("new independent gains applied"){sink.delivered[first.id]==2 && sink.delivered[second.id]==2}
            render(3700,650)

            first.role("off")
            until("one source left"){sink.peers[first.id]?.mode=="off"}
            second.channel.sendPcm(sink.id,b)
            until("other source still streams"){sink.delivered[second.id]==3}
            render(2200,1400)
            assertEquals(2,sink.delivered[first.id])
            assertTrue(transit.delivered.isEmpty() && first.delivered.isEmpty() && second.delivered.isEmpty())
            assertTrue(nodes.all {it.stalled.isEmpty()})
        } finally {
            first.role("off");second.role("off");sink.role("off")
        }
    }

    private fun delayFirstNameRefresh(
        store: ComputerStore,
        entered: CompletableDeferred<Unit>,
        release: CompletableDeferred<Unit>,
    ): ComputerStore = object : ComputerStore by store {
        private val firstRename = AtomicBoolean(true)
        private val delayNextRead = AtomicBoolean()

        override suspend fun rename(id: String, name: String) {
            store.rename(id, name)
            if (firstRename.getAndSet(false)) delayNextRead.set(true)
        }

        override suspend fun list(): List<TrustedComputer> {
            val delay = delayNextRead.getAndSet(false)
            val devices = store.list()
            if (delay) {
                entered.complete(Unit)
                release.await()
            }
            return devices
        }
    }

    private class LocalAddressSockets(ip: String) : SocketFactory() {
        private val local = InetAddress.getByName(ip)
        override fun createSocket(): Socket = Socket().apply { bind(InetSocketAddress(local, 0)) }
        override fun createSocket(host: String, port: Int): Socket =
            createSocket().apply { connect(InetSocketAddress(host, port)) }
        override fun createSocket(host: InetAddress, port: Int): Socket =
            createSocket().apply { connect(InetSocketAddress(host, port)) }
        override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket =
            createSocket(host, port)
        override fun createSocket(host: InetAddress, port: Int, localHost: InetAddress, localPort: Int): Socket =
            createSocket(host, port)
    }
}
