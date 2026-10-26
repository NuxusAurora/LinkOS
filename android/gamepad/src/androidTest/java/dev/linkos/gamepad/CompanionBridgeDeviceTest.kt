package dev.linkos.gamepad
import android.content.*
import android.os.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Cross-process bind from the real separately installed signed companion. */
@RunWith(AndroidJUnit4::class)class CompanionBridgeDeviceTest{
    @Test fun same_signed_companion_binds_but_cannot_start_without_trusted_wifi(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext;val latch=CountDownLatch(1);var remote:IBinder?=null
        val c=object:ServiceConnection{override fun onServiceConnected(n:ComponentName,b:IBinder){remote=b;latch.countDown()};override fun onServiceDisconnected(n:ComponentName){}}
        assertTrue(context.bindService(Intent().setComponent(ComponentName("dev.linkos.app","dev.linkos.app.modules.ModuleBridgeService")),c,Context.BIND_AUTO_CREATE))
        try{assertTrue(latch.await(5,TimeUnit.SECONDS));val core=CoreLink(remote!!);assertNotNull(core.status().getString("phase"));assertTrue(runCatching{core.start()}.isFailure);core.stop()}
        finally{context.unbindService(c)}
    }
}
