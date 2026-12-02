package dev.linkos.app.relay

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.pairing.*
import dev.linkos.app.transfer.AndroidFileAccess
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest

/** Real TLS with a disposable trust store; no fixture peer is exposed in the production UI. */
@RunWith(AndroidJUnit4::class)
class DirectShareBridgeDeviceTest {
    @Test fun linksAndSelectedFilesUseOriginalAuthenticatedTransports()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val qrFile=File(context.filesDir,"direct-share-qr.json");val qr=qrFile.readText();qrFile.delete()
        val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        val alias="linkos.direct-share.test.${System.nanoTime()}";val dbName="direct-share-test.db"
        val db=Room.databaseBuilder(context,TrustDatabase::class.java,dbName).openHelperFactory(PreserveTrustOnCorruption()).build()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main);val chat=ChatController()
        val access=AndroidFileAccess(context,"Download/LinkOS/DirectShareTest/");val created=mutableListOf<android.net.Uri>()
        val files=TransferController(ReceiveDestination{error("unexpected incoming file")},scope)
        val controller=PairingController(RoomComputerStore(db.computers()),PhoneKey(alias),PairingClient(context),scope,extension=SessionRouter(listOf(ChatProtocol::handles to chat,{_:SessionFrame->true} to files)),initialPolicy=TransportPolicy(true,false))
        try{
            withTimeout(5000){controller.state.first{it.loaded}};withContext(Dispatchers.Main){controller.pair(qr)}
            withTimeout(25000){controller.state.first{it.connectedId==target.serverId}}
            val link="https://example.com/phone-share"
            val message=chat.sendTo(target.serverId,link)
            withTimeout(15000){chat.state.first{it.messages.any{m->m.id==message&&m.status=="delivered"}}}
            val payloads=listOf("share.pdf" to "%PDF-1.4\nLinkOS direct share fixture\n%%EOF".toByteArray(),"share.png" to java.io.ByteArrayOutputStream().also {out->android.graphics.Bitmap.createBitmap(8,8,android.graphics.Bitmap.Config.ARGB_8888).also {bitmap->bitmap.eraseColor(android.graphics.Color.BLUE);bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);bitmap.recycle()}}.toByteArray())
            val reports=mutableListOf<String>()
            for((name,bytes) in payloads){
                val pending=access.create(name);pending.stream.write(bytes);val receipt=access.completed(pending.commit())?:error("missing receipt");created+=receipt.uri
                val selected=ShareInput.read(android.content.Intent(android.content.Intent.ACTION_SEND).setType(receipt.mime).putExtra(android.content.Intent.EXTRA_STREAM,receipt.uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),context.packageName)
                assertTrue(selected.error.isEmpty());assertEquals(receipt.uri,selected.uris.single())
                val started=CompletableDeferred<String>();files.sendTo(target.serverId,access.selected(selected.uris.single())){started.complete(it)}
                val id=withTimeout(5000){started.await()};val end=withTimeout(30000){files.state.first{it.id==id&&!it.active}};assertEquals(end.detail,"completed",end.phase)
                val sha=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)};reports+="""{"name":"$name","sha256":"$sha"}"""
            }
            withTimeout(30000){chat.state.first{it.messages.any{m->!m.outgoing&&m.text=="https://example.com/desktop-share"}}}
            File(context.filesDir,"direct-share-report.json").writeText("""{"links":true,"files":[${reports.joinToString(",")}] }""")
            delay(2000)
        }finally{withContext(Dispatchers.Main){controller.disconnect()};scope.cancel();created.forEach {context.contentResolver.delete(it,null,null)};db.close();context.deleteDatabase(dbName);KeyStore.getInstance("AndroidKeyStore").apply{load(null);deleteEntry(alias)}}
    }
}
