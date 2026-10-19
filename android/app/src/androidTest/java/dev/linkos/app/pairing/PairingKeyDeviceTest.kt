package dev.linkos.app.pairing

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.net.InetSocketAddress
import java.security.KeyStore

@RunWith(AndroidJUnit4::class)
class PairingKeyDeviceTest {
    @Test fun fiveDigitsUdpSpakeKeystoreRoomPinnedTlsAndRevoke() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = java.io.File(context.filesDir, "bridge-key.json")
        val info = JSONObject(file.readText()); file.delete()
        val key = info.getString("key")
        assertTrue(key.matches(Regex("[0-9]{5}")))
        val resolver = PairingKeyClient(context, listOf(InetSocketAddress("10.0.2.2", info.getInt("discovery_port"))))
        val policy = TransportPolicy(true, false)
        val alias = "linkos.key.instrumentation.${System.nanoTime()}"
        val name = "linkos-key-instrumentation.db"
        val scope = CoroutineScope(SupervisorJob()+Dispatchers.Main)
        var db = Room.databaseBuilder(context,TrustDatabase::class.java,name).openHelperFactory(PreserveTrustOnCorruption()).build()
        var controller: PairingController? = null
        try {
            val wrong = if(key == "00000") "00001" else "00000"
            try { withTimeout(8_000) { resolver.resolve(wrong, policy) }; fail("wrong password accepted") }
            catch(_: IllegalStateException) {}
            // Actual cancelled UDP read must finish promptly and never authenticate.
            val lookup = launch { resolver.resolve(key, policy) }
            delay(25); withTimeout(1_000) { lookup.cancelAndJoin() }
            val target = withTimeout(10_000) { resolver.resolve(key, policy) }
            assertEquals(info.getString("server_id"), target.serverId)
            val identity = PhoneKey(alias)
            val pairingController = PairingController(RoomComputerStore(db.computers()),identity,PairingClient(context),scope,initialPolicy=policy,keyResolver=resolver)
            controller = pairingController
            withTimeout(5_000) { pairingController.state.first { it.loaded } }
            withContext(Dispatchers.Main) { pairingController.pairKey(key) }
            val paired = withTimeout(25_000) { pairingController.state.first { it.connectedId == target.serverId } }
            assertEquals(1,paired.devices.size)
            withContext(Dispatchers.Main) { pairingController.disconnect() }
            db.close()
            db = Room.databaseBuilder(context,TrustDatabase::class.java,name).openHelperFactory(PreserveTrustOnCorruption()).build()
            val saved = RoomComputerStore(db.computers()).list().single()
            assertEquals(target.serverId,saved.deviceId)
            assertEquals(64, saved.deviceId.length)
            try { withTimeout(15_000) { PairingClient(context).open(target.copy(serverId="a".repeat(64))).close() }; fail("wrong pin accepted") }
            catch(_: SessionAuthenticationException) {}
            try { withTimeout(8_000) { resolver.resolve(key,policy) }; fail("consumed code accepted") }
            catch(_: IllegalStateException) {}
            // Consumed pairing code is no longer needed: recover a stale route by the original ID.
            val discovery=TrustedDeviceClient(context,listOf(InetSocketAddress("10.0.2.2",info.getInt("discovery_port"))))
            assertTrue(discovery.resolve("b".repeat(64)).isEmpty())
            val pending=launch {discovery.resolve(saved.deviceId)};delay(25);withTimeout(1_000){pending.cancelAndJoin()}
            val hints=discovery.resolve(saved.deviceId);assertTrue(hints.any {it.startsWith("wss://10.0.2.2:")})
            val store=RoomComputerStore(db.computers())
            store.rename(saved.deviceId,"工作电脑")
            assertEquals(saved.copy(deviceName="工作电脑"),store.list().single())
            try {store.rename(saved.deviceId," ");fail("blank name accepted")}catch(_:IllegalArgumentException){}
            assertEquals("工作电脑",store.list().single().deviceName)
            val stale=store.list().single().copy(endpoint="wss://192.0.2.9:53317/linkos")
            store.save(stale)
            val resumed = PairingController(RoomComputerStore(db.computers()),PhoneKey(alias),PairingClient(context),scope,initialPolicy=policy,trustedResolver=discovery,deviceName={"自定义手机"})
            controller = resumed
            withTimeout(5_000) { resumed.state.first { it.loaded } }
            withContext(Dispatchers.Main) { resumed.resume(stale) }
            val recovered=withTimeout(25_000) { resumed.state.first { it.connectedId == target.serverId && it.devices.single().deviceName==target.name } }
            assertTrue(recovered.activeEndpoint.startsWith("wss://10.0.2.2:"))
            val updated=RoomComputerStore(db.computers()).list().single()
            assertEquals(saved.publicKey,updated.publicKey);assertEquals(saved.deviceId,updated.deviceId);assertEquals(target.name,updated.deviceName);assertEquals(recovered.activeEndpoint,updated.endpoint)
            withContext(Dispatchers.Main) { resumed.remove(target.serverId) }
            assertNull(withTimeout(10_000) { resumed.state.first { it.devices.isEmpty() } }.connectedId)
        } finally {
            withContext(Dispatchers.Main) { controller?.disconnect() }
            scope.cancel(); db.close(); context.deleteDatabase(name)
            KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) }
        }
    }
}
