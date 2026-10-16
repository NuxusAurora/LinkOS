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
import java.io.File
import java.security.KeyStore

/** Dedicated emulator identity/database; desktop reply is sent through the real HTTP API. */
@RunWith(AndroidJUnit4::class)
class DesktopApiDeviceTest {
    @Test fun actualTlsPairAndApiChatWithSingleTrustRecord() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val fixture = File(context.filesDir,"desktop-api-qr.json")
        val qr = fixture.readText().also { fixture.delete() }
        val target = PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        val alias = "linkos.desktop.api.test.${System.nanoTime()}"
        val dbName = "desktop-api-test.db"
        val db = Room.databaseBuilder(context,TrustDatabase::class.java,dbName).openHelperFactory(PreserveTrustOnCorruption()).build()
        val scope = CoroutineScope(SupervisorJob()+Dispatchers.Main)
        val chat = ChatController()
        val controller = PairingController(RoomComputerStore(db.computers()),PhoneKey(alias),PairingClient(context),scope,extension=chat,initialPolicy=TransportPolicy(true,false))
        try {
            withTimeout(5000) { controller.state.first { it.loaded } }
            withContext(Dispatchers.Main) { controller.pair(qr) }
            val connected = withTimeout(25000) { controller.state.first { it.connectedId == target.serverId } }
            assertEquals(1,connected.devices.size)
            withContext(Dispatchers.Main) { chat.send("phone-api") }
            withTimeout(15000) { chat.state.first { it.messages.any { m -> m.text=="phone-api" && m.status=="delivered" } } }
            withTimeout(25000) { chat.state.first { it.messages.any { m -> !m.outgoing && m.text=="api-reply" } } }
            assertEquals(1,RoomComputerStore(db.computers()).list().size)
            File(context.filesDir,"desktop-api-report.json").writeText("""{"tls_authenticated":true,"phone_message_delivered":true,"api_reply_received":true,"trust_count":1}""")
            delay(500) // Keep the real socket alive while desktop observes the received acknowledgement.
        } finally {
            withContext(Dispatchers.Main) { controller.disconnect() }
            scope.cancel(); db.close(); context.deleteDatabase(dbName)
            KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) }
        }
    }
}
