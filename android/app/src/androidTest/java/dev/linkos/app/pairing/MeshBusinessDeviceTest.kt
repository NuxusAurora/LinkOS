package dev.linkos.app.pairing

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.core.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
class MeshBusinessDeviceTest {
    @Test fun fourKeystoreNodesCarryBusinessAndSharedChatOverOneRelay() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val aliases = (0..3).map { "mesh-business-${UUID.randomUUID()}-$it" }
        val phones = aliases.map(::PhoneKey)
        val keys = phones.map { it.publicKey(false) }
        val ids = keys.map(PairingProtocol::fingerprint)
        val relayRoute = "wss://127.0.0.4:53317/linkos"
        val blocked = "bt://02:12:34:56:78:9A/linkos-peer"

        fun trusted(index: Int) = TrustedComputer(ids[index], "Phone $index",
            PairingProtocol.b64(keys[index]), if (index == 0) relayRoute else blocked, 0)
        fun store(self: Int): ComputerStore = object : ComputerStore {
            private val data = ConcurrentHashMap((0..3).filter { it != self }.associate { ids[it] to trusted(it) })
            override suspend fun list() = data.values.toList()
            override suspend fun save(device: TrustedComputer) { data[device.deviceId] = device }
            override suspend fun remove(id: String) { data.remove(id) }
        }

        val groups = phones.map { SharedChat(scope) }
        val chat = phones.map { ChatController() }
        val copies = phones.map { CopyOnWriteArrayList<String>() }
        val clips = copies.map { list -> ClipboardController(ClipboardPort { text, _ -> list.add(text) }) }
        val notifications = phones.map {
            NotificationController(object : NotificationPort {
                override fun reset() {}
                override fun sync() {}
                override fun act(command: NotificationControl) = "disabled"
            })
        }
        val inbox = phones.map { RemoteNotifications() }
        val controllers = phones.indices.map { index ->
            val endpoint = SessionRouter(listOf(
                ChatProtocol::handles to chat[index],
                ClipboardProtocol::handles to clips[index],
                NotificationProtocol::handles to PeerNotificationSession(notifications[index], inbox[index])
            ))
            PairingController(store(index), phones[index], PairingClient(context), scope,
                initialPolicy = TransportPolicy(wifi = true, bluetooth = false),
                meshEnabled = true, meshBusiness = if (index == 0) null else endpoint,
                sharedChat = if (index == 0) null else groups[index])
        }
        val listener = AndroidPeerListener(context, controllers[0], phones[0], scope,
            routes = { listOf("127.0.0.4") }, discoveryEnabled = false)

        suspend fun waitFor(label: String, condition: () -> Boolean) {
            check(withTimeoutOrNull(40_000) {
                while (!condition()) delay(60)
                true
            } == true) {
                "$label: ${controllers.map { it.state.value.message }} groups=${groups.map { it.state.value.online.size }}"
            }
        }

        try {
            withContext(Dispatchers.Main) {
                listener.active(true)
                controllers.forEach { it.setAutomaticActive(true) }
                for (index in 1..3) {
                    clips[index].restore(true)
                    notifications[index].configure(enabled = true, available = true)
                }
            }
            waitFor("Relay listener and trusted identities") { controllers[0].state.value.localEndpoint.isNotEmpty() && controllers.all { it.state.value.loaded } }
            withContext(Dispatchers.Main) { for(index in 1..3) controllers[index].joinNeighbour(ids[0]) }
            waitFor("Shared subscriptions") { (1..3).all { groups[it].state.value.online.size == 2 } }
            waitFor("Authenticated group route") { controllers[1].state.value.connectedTransport(ids[2]) == "中继" }
            assertTrue(controllers[1].state.value.connectedTransport(ids[0]) == "Wi-Fi")
            assertFalse(ids[2] in controllers[1].state.value.primaryAndNeighbourIds)
            // Phone 2 is reachable only through the relay. Its forwarded beacon cannot rename a trusted record.
            assertEquals("Phone 2", controllers[1].state.value.devices.single { it.deviceId == ids[2] }.deviceName)
            withContext(Dispatchers.Main) { groups[1].send("共享会话一条消息") }
            waitFor("Two authenticated receipts") {
                groups[1].state.value.messages.singleOrNull()?.delivery?.values?.count { it == "delivered" } == 2
            }
            assertEquals(ids[1], groups[2].state.value.messages.single().sender)
            assertEquals(ids[1], groups[3].state.value.messages.single().sender)
            assertTrue(groups[0].state.value.messages.isEmpty())

            withContext(Dispatchers.Main) {
                controllers[1].resume(trusted(2))
                controllers[2].resume(trusted(1))
            }
            waitFor("Business fallback") {
                controllers[1].state.value.connectedId == ids[2] && controllers[2].state.value.connectedId == ids[1] &&
                    controllers[1].state.value.message == "已连接 · 中继" && controllers[2].state.value.message == "已连接 · 中继"
            }
            withContext(Dispatchers.Main) { controllers[1].message("独立界面提示") }
            assertEquals("中继", controllers[1].state.value.connectedTransport(ids[2]))
            waitFor("Feature opt-ins") { clips[1].ready() && clips[2].ready() && notifications[1].ready() && inbox[2].state.value.ready }
            withContext(Dispatchers.Main) {
                chat[1].send("中继单设备消息")
                assertTrue(clips[1].capture("中继剪贴板"))
                assertTrue(notifications[1].publish(NotificationControl(type = "notification_upsert",
                    id = "1".repeat(32), revision = "2".repeat(32), app = "Fixture",
                    title = "中继通知", text = "API 36", dismiss = "no",
                    a0 = "", l0 = "", k0 = "", a1 = "", l1 = "", k1 = "", a2 = "", l2 = "", k2 = "")))
            }
            waitFor("Application delivery") {
                chat[1].state.value.messages.any { it.status == "delivered" } && copies[2].contains("中继剪贴板") &&
                    inbox[2].state.value.items.any { it.notice.title == "中继通知" }
            }
            assertEquals(1, groups[2].state.value.messages.size)
            assertFalse(copies[3].contains("中继剪贴板"))
            withContext(Dispatchers.Main) { controllers.forEach { it.setAutomaticActive(false) } }
            waitFor("Authenticated routes removed") { ids[2] !in controllers[1].state.value.onlineIds }
        } finally {
            withContext(Dispatchers.Main) {
                controllers.forEach { it.setAutomaticActive(false) }
                listener.active(false)
            }
            scope.cancel()
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            aliases.forEach(keyStore::deleteEntry)
        }
    }
}
