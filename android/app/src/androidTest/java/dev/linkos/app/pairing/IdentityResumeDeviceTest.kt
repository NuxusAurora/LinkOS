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

/** Explicit synthetic DB/alias only; never touches the app's real trust database. */
@RunWith(AndroidJUnit4::class)
class IdentityResumeDeviceTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    private val metadata get()=java.io.File(context.filesDir,"identity-resume-owned.json")
    private val bridge get()=java.io.File(context.filesDir,"identity-resume-bridge.json")
    private val database="linkos-identity-resume-instrumentation.db"
    private fun db()=Room.databaseBuilder(context,TrustDatabase::class.java,database).openHelperFactory(PreserveTrustOnCorruption()).build()

    @Test fun pairOriginalIdentityOnce()=runBlocking {
        check(!metadata.exists()) {"Previous identity test needs cleanup first"}
        val info=JSONObject(bridge.readText());bridge.delete()
        val alias="linkos.identity-resume.instrumentation.${System.nanoTime()}"
        val identity=PhoneKey(alias);val key=identity.publicKey(false)
        metadata.writeText(JSONObject().put("alias",alias).put("server_id",info.getString("server_id")).put("phone_key",PairingProtocol.b64(key)).toString())
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main);val db=db()
        try {
            val controller=PairingController(RoomComputerStore(db.computers()),identity,PairingClient(context),scope)
            withTimeout(5_000){controller.state.first{it.loaded}}
            withContext(Dispatchers.Main){controller.pair(info.getString("qr"))}
            val ready=withTimeout(25_000){controller.state.first{it.connectedId==info.getString("server_id")}}
            assertEquals(1,ready.devices.size)
            withContext(Dispatchers.Main){controller.setAutomaticActive(false)}
        }finally{scope.cancel();db.close()}
    }

    @Test fun manuallyResumeOriginalAfterProcessRestartOrCoverInstall()=runBlocking {
        val info=JSONObject(bridge.readText());bridge.delete()
        assertTrue("Restarted host must not offer a new QR",info.isNull("qr"))
        val owned=JSONObject(metadata.readText());assertEquals(owned.getString("server_id"),info.getString("server_id"))
        val identity=PhoneKey(owned.getString("alias"));assertEquals(owned.getString("phone_key"),PairingProtocol.b64(identity.publicKey(true)))
        val db=db();val original=RoomComputerStore(db.computers()).list().single()
        assertEquals(info.getString("server_id"),original.deviceId)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
        try {
            val resolver=TrustedDeviceClient(context,listOf(InetSocketAddress("10.0.2.2",info.getInt("discovery_port"))))
            val controller=PairingController(RoomComputerStore(db.computers()),identity,PairingClient(context),scope,initialPolicy=TransportPolicy(true,false),trustedResolver=resolver,now={System.currentTimeMillis()/1000+3*24*60*60})
            withTimeout(5_000){controller.state.first{it.loaded}}
            withContext(Dispatchers.Main){controller.setAutomaticActive(true);assertNull(controller.state.value.connectedId);controller.resume(original)}
            val ready=withTimeout(30_000){controller.state.first{it.connectedId==original.deviceId}}
            assertEquals(1,ready.devices.size);assertEquals(original.publicKey,ready.devices.single().publicKey)
            assertEquals(info.getString("endpoint"),ready.activeEndpoint)
            try {
                withTimeout(10_000){PairingClient(context).open(PairingTarget("wrong", "a".repeat(64),info.getString("endpoint"))).close()}
                fail("Wrong pin accepted")
            }catch(_:SessionAuthenticationException){}
            withContext(Dispatchers.Main){controller.setAutomaticActive(false)}
        }finally{scope.cancel();db.close()}
    }

    @Test fun cleanupOwnedState() {
        if(metadata.exists()) {
            val alias=JSONObject(metadata.readText()).getString("alias")
            check(alias.startsWith("linkos.identity-resume.instrumentation."))
            KeyStore.getInstance("AndroidKeyStore").apply{load(null);deleteEntry(alias)}
            metadata.delete()
        }
        context.deleteDatabase(database);bridge.delete()
    }
}
