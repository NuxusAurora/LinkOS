package dev.linkos.app.pairing

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.KeyStore
import java.util.UUID

/** Exercises the production Bluetooth TLS/framing over a local byte stream, without RF or system bonding. */
@RunWith(AndroidJUnit4::class)
class AndroidPeerBluetoothDeviceTest {
    @Test fun scannedInvitationReachesProductionBluetoothPermissionCheck() = runBlocking {
        val app = object : android.content.ContextWrapper(InstrumentationRegistry.getInstrumentation().targetContext) {
            override fun checkSelfPermission(permission: String): Int = android.content.pm.PackageManager.PERMISSION_DENIED
        }
        val qr = PeerPairingTicket().create("Android", "a".repeat(64),
            PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE, 100)
        val target = PairingProtocol.parseQr(qr, 101)
        val failure = runCatching { PairingClient(app).open(target) }.exceptionOrNull()
        assertTrue("Bluetooth permission check was not reached: ${failure?.javaClass?.simpleName}",
            failure is TransportUnavailableException && failure.message == "请允许 LinkOS 使用附近设备")
    }

    @Test fun pinnedBluetoothPairingStoresObservedRoutesAndSupportsResumeAndRevoke() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val aliases = List(2) { "android-bt-peer-${UUID.randomUUID()}" }
        val keys = aliases.map(::PhoneKey)
        val addresses = listOf("bt://AA:01:02:03:04:05/linkos-peer", "bt://AA:01:02:03:04:06/linkos-peer")
        val databases = List(2) { Room.inMemoryDatabaseBuilder(app, TrustDatabase::class.java).build() }
        val chats = List(2) { ChatController() }
        val warnings = java.util.concurrent.ConcurrentLinkedQueue<Throwable>()
        val ownersScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val listener = ServerSocket(0, 2, InetAddress.getLoopbackAddress())
        val peerTls = keys[0].tls(emptyList(), false)
        val ids = keys.map { PairingProtocol.fingerprint(it.publicKey(false)) }
        fun dial(id: String): SecureConnection {
            val socket = Socket(listener.inetAddress, listener.localPort).apply { soTimeout = 7_000 }
            try {
                return AndroidPeerBluetoothSession.openClient(id, addresses[0], socket.getInputStream(), socket.getOutputStream(), socket).also {
                    assertTrue("pinned Android RFCOMM negotiates per-transfer resume", it.resumeOfferV1)
                }
            } catch (error: Exception) {
                socket.close()
                throw error
            }
        }
        val owners = List(2) { index ->
            PairingController(RoomComputerStore(databases[index].computers()), keys[index], object : PairingTransport {
                override suspend fun open(target: PairingTarget) = withContext(Dispatchers.IO) {
                    check(index == 1)
                    require(target.endpoint == PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE || target.endpoint == addresses[0])
                    dial(target.serverId)
                }
            }, ownersScope, initialPolicy = TransportPolicy(wifi = false), extension = chats[index],
                onIncomingFailure = { warnings.add(it) })
        }
        val accept = launch(Dispatchers.IO) {
            try {
                while (isActive) {
                    val socket = listener.accept()
                    launch {
                        socket.use {
                            try {
                                AndroidPeerBluetoothSession.serve(peerTls, addresses[1], it.getInputStream(),
                                    it.getOutputStream(), it, owners[0])
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                warnings.add(error)
                            }
                        }
                    }
                }
            } catch (error: java.net.SocketException) {
                if (!listener.isClosed) throw error
            }
        }
        suspend fun await(predicate: () -> Boolean) = withTimeout(12_000) {
            while (!predicate()) delay(25)
        }
        var phase = "startup"
        try {
            owners.forEach { withTimeout(5_000) { it.state.first { state -> state.loaded } } }
            withContext(Dispatchers.Main) {
                owners[0].setAutomaticActive(true)
                owners[0].bluetoothListening(true)
                owners[0].showBluetoothPairing()
            }
            val qr = withTimeout(5_000) { owners[0].state.first { it.pairingQr.isNotEmpty() } }.pairingQr
            phase = "wrong pin"
            withContext(Dispatchers.IO) {
                assertTrue(runCatching { dial(ids[1]).close() }.isFailure)
            }
            assertTrue(databases[0].computers().list().isEmpty())
            phase = "signed pairing"
            withContext(Dispatchers.Main) { owners[1].pair(qr) }
            await { owners.all { it.state.value.connectedId != null } }
            owners.forEachIndexed { index, owner ->
                val route = addresses[1 - index]
                assertEquals(ids[1 - index], owner.state.value.connectedId)
                assertEquals(route, owner.state.value.activeEndpoint)
                assertEquals(route, owner.state.value.devices.single().endpoint)
                assertTrue(owner.state.value.androidPeer)
            }
            assertEquals("", owners[0].state.value.pairingQr)
            phase = "chat"
            withContext(Dispatchers.Main) { chats[0].send("手机到平板"); chats[1].send("平板到手机") }
            await { chats.all { it.state.value.messages.any { message -> message.status == "delivered" } } }
            phase = "disconnect"
            withContext(Dispatchers.Main) { owners[1].disconnect() }
            await { owners.all { it.state.value.connectedId == null } }
            phase = "resume"
            withContext(Dispatchers.Main) { owners[1].resume(owners[1].state.value.devices.single()) }
            await { owners.all { it.state.value.connectedId != null } }
            phase = "revoke"
            withContext(Dispatchers.Main) { owners[1].remove(ids[0]) }
            await { owners.all { it.state.value.devices.isEmpty() && it.state.value.connectedId == null } }
        } catch (error: Throwable) {
            throw AssertionError("Bluetooth byte stream phase $phase, states=${owners.map { it.state.value.message }}", error).also {
                warnings.forEach(it::addSuppressed)
            }
        } finally {
            withContext(Dispatchers.Main) { owners.forEach { it.setAutomaticActive(false) } }
            listener.close()
            accept.cancelAndJoin()
            ownersScope.cancel()
            databases.forEach { it.close() }
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            aliases.forEach(store::deleteEntry)
        }
    }
}
