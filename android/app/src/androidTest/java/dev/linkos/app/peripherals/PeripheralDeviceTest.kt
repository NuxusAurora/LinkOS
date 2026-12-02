package dev.linkos.app.peripherals

import android.content.Intent
import android.net.Uri
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Uses Android framework and actual disconnected runtime. No online-device fixtures. */
@RunWith(AndroidJUnit4::class)
class PeripheralDeviceTest {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val context get()=instrumentation.targetContext
    private val automation get()=instrumentation.uiAutomation
    @Test fun disconnectedScreenDoesNotStartSensorsAndCannotGrantFolders() {
        val runtime=(context.applicationContext as LinkApplication).runtime
        assertNull("Test requires isolated, unpaired emulator",runtime.peripherals.state.value.connectedId)
        context.startActivity(Intent(context,PeripheralActivity::class.java).putExtra("section","folders").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val until=System.currentTimeMillis()+15000
        var nodes=emptyList<AccessibilityNodeInfo>()
        do {
            automation.waitForIdle(100,1000)
            nodes=tree(automation.rootInActiveWindow)
            if(nodes.any {it.text?.toString()=="选择共享文件夹"})break
            Thread.sleep(100)
        }while(System.currentTimeMillis()<until)
        assertTrue(nodes.any {it.text?.toString()=="共享文件夹"})
        assertTrue(nodes.any {it.text?.toString()=="仅供电脑读取"})
        val label=nodes.firstOrNull {it.text?.toString()=="选择共享文件夹"}
        assertNotNull(label)
        var button=label!!
        while(button.parent!=null && !button.isClickable)button=button.parent
        assertFalse("Disconnected phone must not grant a folder to an absent peer",button.isEnabled)
        assertFalse(CaptureService.preview.value.camera)
        assertFalse(CaptureService.preview.value.microphone)
        assertNull(CaptureService.preview.value.bitmap)
        assertTrue(runtime.peripherals.state.value.requests.isEmpty())
        automation.waitForIdle(500,3000);Thread.sleep(500)
        automation.takeScreenshot()?.let {bitmap->
            java.io.File(context.getExternalFilesDir(null),"phone-peripherals-disconnected.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
            bitmap.recycle()
        }
    }
    @Test fun unknownCapabilitiesAndUnissuedTreePermissionsAreRejected() {
        val folders=PhoneFolders(context)
        val peer="c".repeat(64)
        folders.setAll(peer,false)
        assertTrue(folders.roots(peer).isEmpty())
        assertFails {folders.list(peer,"a".repeat(32),0)}
        assertFails {folders.file(peer,"a".repeat(32))}
        assertFails {folders.share(peer,Uri.parse("file:///sdcard/Documents"))}
        assertFails {folders.share(peer,Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADocuments"))}
        assertTrue(folders.roots(peer).isEmpty())
        folders.setAll(peer,true)
        folders.pause(peer,true)
        assertTrue(folders.paused(peer))
        assertFalse(folders.allEnabled(peer))
        assertTrue(folders.roots(peer).isEmpty())
        folders.pause(peer,false)
        assertTrue(folders.allEnabled(peer))
        folders.remove(peer)
        folders.clearSession()
    }
    private fun assertFails(block:()->Unit){try{block();fail("Unauthorized operation succeeded")}catch(e:Exception){assertTrue(e is FolderFailure || e is IllegalArgumentException || e is IllegalStateException || e is SecurityException)}}
    private fun tree(node:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(node==null)emptyList()else listOf(node)+(0 until node.childCount).flatMap {tree(node.getChild(it))}
}
