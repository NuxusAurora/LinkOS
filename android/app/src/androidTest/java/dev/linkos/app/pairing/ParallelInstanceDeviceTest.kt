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
import java.security.MessageDigest

/** Actual EXE pairing via its UI QR; no test identity or authentication bypass. */
@RunWith(AndroidJUnit4::class)
class ParallelInstanceDeviceTest {
    @Test fun pairedExeChatsAndTransfersInBothDirections() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val lane = InstrumentationRegistry.getArguments().getString("lane")!!
        require(lane in listOf("a","b"))
        val qrFile = File(context.filesDir,"parallel-qr.json")
        val qr = qrFile.readText().also { qrFile.delete() }
        val target = PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        val alias = "linkos.parallel.test." + System.nanoTime()
        val dbName = "parallel-test.db"
        val db = Room.databaseBuilder(context,TrustDatabase::class.java,dbName).openHelperFactory(PreserveTrustOnCorruption()).build()
        val scope = CoroutineScope(SupervisorJob()+Dispatchers.Main)
        val bytes = ByteArray(1048576) { (it % 251 + if(lane=="a") 1 else 2).toByte() }
        val output = File(context.filesDir,"parallel-reply.bin")
        val files = TransferController(ReceiveDestination {
            object: PendingFile {
                override val stream = output.outputStream()
                override fun commit():String = output.absolutePath
                override fun abort() { output.delete() }
            }
        },scope)
        val chat = ChatController()
        val router = SessionRouter(listOf(ChatProtocol::handles to chat, { f:SessionFrame -> !ChatProtocol.handles(f) } to files))
        val controller = PairingController(RoomComputerStore(db.computers()),PhoneKey(alias),PairingClient(),scope,extension=router)
        val report = File(context.filesDir,"parallel-report.json")
        try {
            withTimeout(5000) {controller.state.first {it.loaded}}
            withContext(Dispatchers.Main) {controller.pair(qr)}
            try {withTimeout(25000) {controller.state.first {it.connectedId==target.serverId}}}
            catch(e:TimeoutCancellationException){throw AssertionError("Parallel pairing state: ${controller.state.value.message}; busy=${controller.state.value.busy}; connected=${controller.state.value.connectedId!=null}",e)}
            try {withTimeout(10000){PairingClient().open(target.copy(serverId="a".repeat(64))).close()};fail("wrong pin accepted")} catch (_:SessionAuthenticationException) {}
            withContext(Dispatchers.Main) {chat.send("phone-$lane")}
            withTimeout(15000) {chat.state.first {it.messages.any {m->m.text=="phone-$lane" && m.status=="delivered"}}}
            withContext(Dispatchers.Main) {files.send(object:SelectedFile {
                override val name="parallel-$lane.bin"
                override fun open()=bytes.inputStream()
            })}
            withTimeout(45000) {files.state.first {it.phase=="completed" && it.direction=="send"}}
            report.writeText("""{"phase":"awaiting_reply","lane":"$lane"}""")
            withTimeout(300000) {chat.state.first {it.messages.any {m->!m.outgoing && m.text=="reply-$lane"}}}
            withTimeout(300000) {files.state.first {it.phase=="offered" && it.direction=="receive"}}
            withContext(Dispatchers.Main) {files.accept()}
            withTimeout(45000) {files.state.first {it.phase=="completed" && it.direction=="receive"}}
            assertArrayEquals(bytes,output.readBytes())
            val hash=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {"%02x".format(it)}
            report.writeText("""{"phase":"passed","lane":"$lane","bytes":1048576,"sha256":"$hash"}""")
        } finally {
            withContext(Dispatchers.Main) {controller.disconnect()}
            scope.cancel();db.close();context.deleteDatabase(dbName);output.delete()
            KeyStore.getInstance("AndroidKeyStore").apply {load(null);deleteEntry(alias)}
        }
    }
}
