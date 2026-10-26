package dev.linkos.app.modules
import android.content.*
import android.os.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class OptionalModuleDeviceTest {
    @Test fun no_companion_required_and_unconnected_start_refused(){
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val latch=CountDownLatch(1);var remote:IBinder?=null
        val c=object:ServiceConnection{override fun onServiceConnected(n:ComponentName,b:IBinder){remote=b;latch.countDown()};override fun onServiceDisconnected(n:ComponentName){}}
        assertTrue(ctx.bindService(Intent(ctx,ModuleBridgeService::class.java),c,Context.BIND_AUTO_CREATE))
        try{assertTrue(latch.await(5,TimeUnit.SECONDS));fun call(code:Int):Parcel{val p=Parcel.obtain();val r=Parcel.obtain();try{p.writeInterfaceToken("dev.linkos.module.v1");if(code==2)p.writeStrongBinder(Binder());assertTrue(remote!!.transact(code,p,r,0));return r}finally{p.recycle()}}
            call(1).let{try{it.readException();assertNotNull(org.json.JSONObject(it.readString()!!).getString("phase"))}finally{it.recycle()}}
            call(2).let{try{assertTrue(runCatching{it.readException()}.isFailure)}finally{it.recycle()}}
        }finally{ctx.unbindService(c)}
    }
}
