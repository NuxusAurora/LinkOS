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
import java.security.KeyStore

@RunWith(AndroidJUnit4::class)
class PairingDeviceTest {
    @Test fun realKeystoreRoomAndPinnedTls() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val qrFile = java.io.File(context.filesDir,"bridge-qr.json")
        check(qrFile.exists()) { "Run scripts/sprint2-device-test.ps1 first" }
        val qr = qrFile.readText(); qrFile.delete()
        val target = PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        val alias = "linkos.instrumentation.${System.nanoTime()}"
        val name = "linkos-instrumentation.db"
        val scope = CoroutineScope(SupervisorJob()+Dispatchers.Main)
        var db = Room.databaseBuilder(context,TrustDatabase::class.java,name).openHelperFactory(PreserveTrustOnCorruption()).build()
        val identity = PhoneKey(alias)
        try {
            val key = identity.publicKey(false)
            assertArrayEquals(key,PhoneKey(alias).publicKey(true))
            // Isolate TLS/hostname validation from the controller's user-facing error mapping.
            withTimeout(15000) { PairingClient().open(target).close() }
            val controller = PairingController(RoomComputerStore(db.computers()),identity,PairingClient(),scope)
            withTimeout(5000) { controller.state.first { it.loaded } }
            withContext(Dispatchers.Main) { controller.pair(qr) }
            val paired = withTimeout(25000) { controller.state.first { it.connectedId == target.serverId } }
            assertEquals(1,paired.devices.size)
            withContext(Dispatchers.Main) { controller.disconnect() }
            db.close()
            db = Room.databaseBuilder(context,TrustDatabase::class.java,name).openHelperFactory(PreserveTrustOnCorruption()).build()
            val stored = RoomComputerStore(db.computers()).list().single()
            assertEquals(target.serverId,stored.deviceId)
            // The same actual transport must reject a changed SPKI pin before authentication.
            try { withTimeout(15000) { PairingClient().open(target.copy(serverId="a".repeat(64))).close() }; fail("wrong pin accepted") } catch (_: SessionAuthenticationException) { }
            val resumed = PairingController(RoomComputerStore(db.computers()),PhoneKey(alias),PairingClient(),scope)
            withTimeout(5000) { resumed.state.first { it.loaded } }
            withContext(Dispatchers.Main) { resumed.resume(stored) }
            withTimeout(25000) { resumed.state.first { it.connectedId == target.serverId } }
            withContext(Dispatchers.Main) { resumed.remove(target.serverId) }
            val removed = withTimeout(10000) { resumed.state.first { it.devices.isEmpty() } }
            assertNull(removed.connectedId)
            assertEquals("双方已解除绑定",removed.message)
        } finally {
            scope.cancel(); db.close(); context.deleteDatabase(name)
            KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) }
        }
    }
}
