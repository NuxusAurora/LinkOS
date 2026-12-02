package dev.linkos.app.pairing

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.core.ChatController
import dev.linkos.core.ComputerStore
import dev.linkos.core.PairingController
import dev.linkos.core.PairingProtocol
import dev.linkos.core.PairingTarget
import dev.linkos.core.PairingTransport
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
        val groups = keys.map { SharedChat(scope) }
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
                deviceName = { "Phone $index" }, meshEnabled = true, sharedChat = groups[index])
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

            withContext(Dispatchers.Main) {
                chats[0].send("原会话继续收发")
                groups[0].select(setOf(ids[1], ids[2], ids[3]))
                (1..3).forEach { groups[it].select(setOf(ids[0])) }
            }
            await("ordinary chat receipt") {
                chats[0].state.value.messages.singleOrNull { it.outgoing }?.status == "delivered"
            }
            await("shared chat member connections") { groups[0].state.value.online.size == 3 }
            withContext(Dispatchers.Main) { groups[0].send("三台设备同时在线") }
            await("three delivery receipts") {
                groups[0].state.value.messages.singleOrNull()?.delivery?.values?.count { it == "delivered" } == 3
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
                controllers.forEach { it.setAutomaticActive(false) }
                listeners.forEach { it.active(false) }
            }
            scope.cancel()
            databases.forEach { it.close() }
            KeyStore.getInstance("AndroidKeyStore").apply {
                load(null)
                aliases.forEach(::deleteEntry)
            }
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
