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
import java.net.Socket
import java.security.KeyStore
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager

@RunWith(AndroidJUnit4::class)
class DeviceNameSyncDeviceTest {
    @Test fun namesSyncOverPinnedTlsWithoutReconnectAndPersistAcrossOfflineResume()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val file=java.io.File(context.filesDir,"bridge-name.json");val info=JSONObject(file.readText());file.delete()
        val target=PairingProtocol.parseQr(info.getJSONObject("qr").toString(),System.currentTimeMillis()/1000)
        // Exercise the real Android Bluetooth TLS adapter/ALPN over TCP; physical RFCOMM remains phase two.
        Socket("10.0.2.2",info.getInt("raw_port")).use {raw->
            val ssl=SSLContext.getInstance("TLSv1.3").apply {init(null,arrayOf<TrustManager>(PinnedTrust(target.serverId,"")),null)}
            val engine=ssl.createSSLEngine().apply {
                useClientMode=true;enabledProtocols=arrayOf("TLSv1.3");enabledCipherSuites=arrayOf("TLS_AES_256_GCM_SHA384")
                sslParameters=sslParameters.apply {applicationProtocols=arrayOf(PairingProtocol.NAME_SYNC_ALPN)}
            }
            BluetoothTlsStream(engine,raw.getInputStream(),raw.getOutputStream()).handshake()
            assertEquals(PairingProtocol.NAME_SYNC_ALPN,engine.applicationProtocol)
        }
        val alias="linkos.name-sync.${System.nanoTime()}";val database="name-sync-instrumentation.db"
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
        val db=Room.databaseBuilder(context,TrustDatabase::class.java,database).openHelperFactory(PreserveTrustOnCorruption()).build()
        var own="原手机"
        val controller=PairingController(RoomComputerStore(db.computers()),PhoneKey(alias),PairingClient(context),scope,deviceName={own})
        try {
            withTimeout(5000){controller.state.first {it.loaded}}
            withContext(Dispatchers.Main){controller.pair(info.getJSONObject("qr").toString())}
            val initial=withTimeout(20000){controller.state.first {it.connectedId==target.serverId && it.devices.single().deviceName=="原电脑"}}
            val stable=initial.devices.single()
            withContext(Dispatchers.Main){own="在线手机";controller.ownNameChanged()}
            withTimeout(10000){controller.state.first {it.connectedId==target.serverId && it.devices.single().deviceName=="在线电脑"}}
            val online=RoomComputerStore(db.computers()).list().single()
            assertEquals(stable.copy(deviceName="在线电脑"),online)
            withContext(Dispatchers.Main){controller.disconnect();own="离线手机";controller.ownNameChanged()}
            delay(700)
            withContext(Dispatchers.Main){controller.resume(online)}
            val resumed=withTimeout(15000){controller.state.first {it.connectedId==target.serverId && it.devices.single().deviceName=="离线电脑"}}
            assertEquals(stable.deviceId,resumed.devices.single().deviceId);assertEquals(stable.publicKey,resumed.devices.single().publicKey)
            withContext(Dispatchers.Main){own="恢复确认手机";controller.ownNameChanged()}
            withTimeout(10000){controller.state.first {it.connectedId==target.serverId && it.devices.single().deviceName=="离线同步完成"}}
            withContext(Dispatchers.Main){controller.disconnect()}
            assertEquals("离线同步完成",RoomComputerStore(db.computers()).list().single().deviceName)
        } finally {
            withContext(Dispatchers.Main){controller.disconnect()};scope.cancel();db.close();context.deleteDatabase(database)
            KeyStore.getInstance("AndroidKeyStore").apply {load(null);deleteEntry(alias)}
        }
    }
}
