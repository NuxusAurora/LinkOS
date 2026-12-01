package dev.linkos.app.relay

import android.content.Intent
import android.net.Uri
import android.view.accessibility.AccessibilityNodeInfo
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.pairing.*
import dev.linkos.app.transfer.AndroidFileAccess
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DirectSharePeerDeviceTest {
    // The peer initiates a real TLS session to the app on the dedicated Wi-Fi AVD.
    @Test fun systemShareSendsTheReviewedFileToAnAndroidPeer() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val runtime = (context.applicationContext as LinkApplication).runtime
        val keyAlias = "direct-share-" + UUID.randomUUID()
        val key = PhoneKey(keyAlias)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val store = Room.inMemoryDatabaseBuilder(context, TrustDatabase::class.java).build()
        val source = AndroidFileAccess(context, "Download/LinkOS/DirectShareSource/")
        val inbox = AndroidFileAccess(context, "Download/LinkOS/DirectSharePeer/")
        val files = TransferController(inbox, scope, autoReceive={true})
        val clipboard = ClipboardController(ClipboardPort { _,_ -> })
        val notices = NotificationController(object:NotificationPort {
            override fun reset() {}
            override fun sync() {}
            override fun act(command:NotificationControl):String = error("No local notifications")
        })
        val sessions = SessionRouter(listOf(
            NotificationProtocol::handles to PeerNotificationSession(notices, RemoteNotifications()),
            ClipboardProtocol::handles to clipboard, ChatProtocol::handles to ChatController(),
            TransferProtocol::handles to files
        ))
        val peer = PairingController(RoomComputerStore(store.computers()), key, PairingClient(context), scope,
            extension=sessions, deviceName={"接收平板"})
        val uris = mutableListOf<Uri>()
        var activity:android.app.Activity? = null
        var peerId:String? = null
        fun findSend(node:AccessibilityNodeInfo?):AccessibilityNodeInfo? {
            if (node == null) return null
            if (node.text?.toString() == "发送") return node
            for (i in 0 until node.childCount) findSend(node.getChild(i))?.let {return it}
            return null
        }
        try {
            val bytes = ByteArray(40000) { (it * 29).toByte() }
            val name = "$keyAlias.bin"
            val pending = source.create(name)
            pending.stream.write(bytes)
            val file = requireNotNull(source.completed(pending.commit()))
            uris += file.uri
            val intent = Intent(Intent.ACTION_SEND).setType("application/octet-stream").setPackage(context.packageName)
                .putExtra(Intent.EXTRA_STREAM,file.uri)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            activity = instrumentation.startActivitySync(intent)
            assertTrue(activity is TaskRelayActivity)
            val state = withTimeout(20000) { runtime.controller.state.first { it.loaded && it.localEndpoint.isNotEmpty() } }
            check(state.connectedId == null) { "Dedicated AVD must have an idle session" }
            withTimeout(5000) { peer.state.first { it.loaded } }
            peerId = PairingProtocol.fingerprint(key.publicKey(false))
            withContext(Dispatchers.Main) {
                peer.listening(state.localEndpoint)
                runtime.controller.showPairing()
            }
            val qr = withTimeout(10000) { runtime.controller.state.first { it.pairingQr.isNotEmpty() }.pairingQr }
            withContext(Dispatchers.Main) { peer.pair(qr) }
            withTimeout(30000) { runtime.controller.state.first { it.androidPeer && it.connectedId == peerId } }
            assertFalse(runtime.mirror.state.value.active)
            assertFalse(files.state.value.active)
            withTimeout(10000) {
                while (true) {
                    if (android.os.Build.VERSION.SDK_INT >= 34) instrumentation.uiAutomation.clearCache()
                    var button = findSend(instrumentation.uiAutomation.rootInActiveWindow)
                    while (button != null && !button.isClickable) button = button.parent
                    if (button?.isEnabled == true && button.performAction(AccessibilityNodeInfo.ACTION_CLICK)) break
                    delay(100)
                }
            }
            val received = withTimeout(30000) { files.state.first { it.name == name && it.phase == "completed" } }
            val saved = requireNotNull(inbox.completed(received.location))
            uris += saved.uri
            assertArrayEquals(bytes,context.contentResolver.openInputStream(saved.uri)!!.use { it.readBytes() })
            withTimeout(10000) { runtime.files.state.first { it.name == name && it.phase == "completed" } }
            // The same plain file channel must also deliver in the opposite direction.
            val replyName="reply-$name"
            val reply=source.create(replyName)
            reply.stream.write(bytes)
            val replyFile=requireNotNull(source.completed(reply.commit()))
            uris+=replyFile.uri
            val sender=requireNotNull(peer.state.value.connectedId)
            files.sendTo(sender, source.selected(replyFile.uri))
            val returned=withTimeout(30000) {runtime.files.state.first {it.name==replyName && it.phase=="completed"}}
            val returnedFile=requireNotNull(runtime.fileAccess.completed(returned.location))
            uris+=returnedFile.uri
            assertArrayEquals(bytes,context.contentResolver.openInputStream(returnedFile.uri)!!.use {it.readBytes()})
            assertFalse(runtime.mirror.state.value.active)
        } finally {
            val id = peerId
            if (id != null && runtime.controller.state.value.devices.any { it.deviceId == id }) {
                withContext(Dispatchers.Main) { runtime.controller.remove(id) }
                withTimeoutOrNull(5000) { runtime.controller.state.first { s -> s.devices.none { it.deviceId == id } } }
            }
            withContext(Dispatchers.Main) { activity?.finish(); peer.disconnect() }
            scope.cancel()
            uris.forEach { context.contentResolver.delete(it,null,null) }
            store.close()
            KeyStore.getInstance("AndroidKeyStore").apply {load(null); deleteEntry(keyAlias)}
        }
    }
}
