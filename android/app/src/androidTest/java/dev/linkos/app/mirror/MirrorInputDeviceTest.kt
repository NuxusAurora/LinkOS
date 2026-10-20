package dev.linkos.app.mirror

import android.app.UiAutomation
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.core.MirrorMessage
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class MirrorInputDeviceTest {
    private val i=InstrumentationRegistry.getInstrumentation();private val context=i.targetContext
    private fun waitFor(test:()->Boolean){val end=System.currentTimeMillis()+15000;while(System.currentTimeMillis()<end){if(test())return;Thread.sleep(100)};error("Mirror platform condition timed out")}
    @Test fun gestureContinuationUnicodeAndEditorCapabilities() {
        check(Build.HARDWARE in setOf("ranchu","goldfish")){"Emulator-only settings fixture"}
        val ui=i.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        val keys=listOf(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,Settings.Secure.ACCESSIBILITY_ENABLED,Settings.Secure.ENABLED_INPUT_METHODS,Settings.Secure.DEFAULT_INPUT_METHOD)
        fun shell(s:String):String=ui.executeShellCommand(s).use {android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use {r->r.readBytes().toString(Charsets.UTF_8).trim()}}
        // targetSdk34+ intentionally cannot read these settings through the app API.
        // Only this emulator fixture reads/saves them through its test shell identity.
        val original=keys.associateWith {shell("settings get secure $it").takeUnless {v->v=="null"}}
        val input=(context.applicationContext as LinkApplication).runtime.mirrorInput
        var activity:MirrorProbeActivity?=null
        try {
            ui.adoptShellPermissionIdentity("android.permission.WRITE_SECURE_SETTINGS")
            val service="dev.linkos.app/dev.linkos.app.mirror.MirrorAccessibilityService"
            Settings.Secure.putString(context.contentResolver,Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,listOfNotNull(original[keys[0]]?.takeIf {it.isNotEmpty()},service).joinToString(":"))
            Settings.Secure.putString(context.contentResolver,Settings.Secure.ACCESSIBILITY_ENABLED,"1")
            ui.dropShellPermissionIdentity()
            shell("ime enable dev.linkos.app/.mirror.MirrorImeService");shell("ime set dev.linkos.app/.mirror.MirrorImeService")
            val probe=i.startActivitySync(Intent(context,MirrorProbeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MirrorProbeActivity
            activity=probe
            waitFor {input.capabilities().pointer && input.capabilities().keyboard && input.capabilities().content}
            fun execute(op:String,x:Int=0,y:Int=0,text:String="") {
                val done=CountDownLatch(1);var ok=false
                input.execute(MirrorMessage("mirror_input","a".repeat(32),"b".repeat(32),generation=1,sequence=1,op=op,x=x,y=y,text=text),{true}){success,_->ok=success;done.countDown()}
                assertTrue(done.await(5,TimeUnit.SECONDS));assertTrue("Adapter rejected $op; downs=${probe.downs}, moves=${probe.moves}, ups=${probe.ups}, cancellations=${input.cancelledGestures}",ok)
            }
            execute("text",text="中文🧑‍💻abc");waitFor {probe.editor.text.toString()=="中文🧑‍💻abc"}
            val access=dev.linkos.app.transfer.AndroidFileAccess(context)
            val receipt=access.create("mirror-probe.png");receipt.stream.write(byteArrayOf(1,2,3,4));val location=receipt.commit()
            val saved=access.completed(location)!!
            try {
                val uri=MirrorContentProvider.stage(context,saved)
                var committed=false;i.runOnMainSync {committed=input.ime!!.commit(uri,"image/png","probe")}
                assertTrue(committed);waitFor {probe.contentRead==4}
                context.grantUriPermission("com.android.shell",uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                try {
                    val actual=ui.executeShellCommand("content read --uri $uri").use {android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use {stream->stream.readBytes()}}
                    assertArrayEquals(byteArrayOf(1,2,3,4),actual)
                    assertTrue(runCatching {context.contentResolver.openFileDescriptor(uri,"w")?.close()}.isFailure)
                    assertArrayEquals(byteArrayOf(1,2,3,4),context.contentResolver.openInputStream(uri)!!.use {it.readBytes()})
                }finally {context.revokeUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)}
            }finally {context.contentResolver.delete(saved.uri,null,null);MirrorContentProvider.clean(context)}
            val point=IntArray(2);i.runOnMainSync {probe.target.getLocationOnScreen(point)}
            val bounds=context.getSystemService(android.view.WindowManager::class.java).maximumWindowMetrics.bounds
            val x=((point[0]+80)*1_000_000L/(bounds.width()-1)).toInt();val y=((point[1]+100)*1_000_000L/(bounds.height()-1)).toInt()
            execute("down",x,y);Thread.sleep(180);execute("move",x+100000,y+50000);Thread.sleep(180);execute("up",x+100000,y+50000)
            waitFor {probe.ups>0};assertEquals(1,probe.downs);assertTrue(probe.moves>0)
            val done=CountDownLatch(1);var staleAccepted=true
            input.execute(MirrorMessage("mirror_input","a".repeat(32),"b".repeat(32),generation=1,sequence=2,op="text",text="stale"),{false}){ok,_->staleAccepted=ok;done.countDown()}
            assertTrue(done.await(5,TimeUnit.SECONDS));assertFalse(staleAccepted)
        } finally {
            input.release();activity?.let {a->i.runOnMainSync {a.finish()}}
            original[Settings.Secure.DEFAULT_INPUT_METHOD]?.takeIf {it.isNotBlank()}?.let {shell("ime set $it")}
            ui.adoptShellPermissionIdentity("android.permission.WRITE_SECURE_SETTINGS")
            keys.forEach {Settings.Secure.putString(context.contentResolver,it,original[it])};ui.dropShellPermissionIdentity()
        }
    }
}
