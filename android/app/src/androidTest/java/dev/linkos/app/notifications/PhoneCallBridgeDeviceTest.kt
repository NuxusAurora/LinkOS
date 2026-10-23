package dev.linkos.app.notifications

import android.content.Intent
import android.os.Build
import android.telecom.TelecomManager
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.pairing.*
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore

@RunWith(AndroidJUnit4::class)
class PhoneCallBridgeDeviceTest {
    @Test fun realDialerNotificationsOverPinnedTls():Unit=runBlocking {
        assumeTrue("Emulator-only GSM validation",Build.HARDWARE in setOf("ranchu","goldfish") || Build.MODEL.contains("sdk",ignoreCase=true))
        val app=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as LinkApplication
        val runtime=app.runtime;val prefs=app.getSharedPreferences("linkos-notifications",0);val saved=prefs.all.toMap()
        val file=java.io.File(app.filesDir,"phone-call-bridge.json");val qr=file.readText();file.delete()
        val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        val db=Room.databaseBuilder(app,TrustDatabase::class.java,"phone-call-test.db").openHelperFactory(PreserveTrustOnCorruption()).build()
        val alias="linkos.phonecall.instrumentation.${System.nanoTime()}";val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
        val controller=PairingController(RoomComputerStore(db.computers()),PhoneKey(alias),PairingClient(app),scope,extension=runtime.notifications,initialPolicy=TransportPolicy(true,false))
        try {
            val dialer=app.getSystemService(TelecomManager::class.java).defaultDialerPackage
            val packages=app.packageManager.queryIntentActivities(Intent(Intent.ACTION_DIAL),0).map {it.activityInfo.packageName}.toSet()+setOfNotNull(dialer)+setOf("com.android.phone","com.android.server.telecom")
            withContext(Dispatchers.Main){runtime.notificationAccess.configure(true,packages)}
            withTimeout(10000){while(!runtime.notificationAccess.available())delay(100)}
            withTimeout(5000){controller.state.first {it.loaded}}
            withContext(Dispatchers.Main){controller.pair(qr)}
            withTimeout(20000){controller.state.first {it.connectedId==target.serverId}}
            withTimeout(8000){runtime.notifications.state.first {it.peerEnabled}}
            assertTrue(runtime.notifications.callNotifications())
            withTimeout(230000){controller.state.first {it.connectedId==null}}
        } finally {
            withContext(Dispatchers.Main){controller.disconnect();val edit=prefs.edit().clear();saved.forEach {(key,value)->when(value){is Boolean->edit.putBoolean(key,value);is Set<*>->edit.putStringSet(key,value.filterIsInstance<String>().toSet())}};check(edit.commit());runtime.notificationAccess.refresh()}
            scope.cancel();db.close();app.deleteDatabase("phone-call-test.db");KeyStore.getInstance("AndroidKeyStore").apply {load(null);deleteEntry(alias)}
        }
    }
}
