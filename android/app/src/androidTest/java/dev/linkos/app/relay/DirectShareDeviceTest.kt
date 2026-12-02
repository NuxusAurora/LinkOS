package dev.linkos.app.relay

import android.content.Intent
import android.net.Uri
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DirectShareDeviceTest {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val context get()=instrumentation.targetContext
    @Test fun sharesRequireExplicitSafeContent(){
        fun read(intent:Intent)=ShareInput.read(intent,context.packageName)
        assertEquals("https://example.com/a",read(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"网页标题\nhttps://example.com/a")).text)
        assertTrue(read(Intent().putExtra(Intent.EXTRA_TEXT,"ignored")).error.isNotEmpty())
        assertEquals("普通消息",read(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT,"普通消息")).text)
        assertTrue(read(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT,"a".repeat(2049))).error.isNotEmpty())
        for(uri in listOf("file:///data/local/a.pdf","content://${context.packageName}.photo/private.jpg"))assertTrue(read(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM,Uri.parse(uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)).error.isNotEmpty())
        val uri=Uri.parse("content://test.share/report.pdf")
        assertTrue(read(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM,uri)).error.isNotEmpty())
        assertEquals(listOf(uri),read(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)).uris)
        assertTrue(read(Intent(Intent.ACTION_SEND_MULTIPLE).setType("*/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM,ArrayList(List(21){uri})).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)).error.isNotEmpty())
    }
    @Test fun normalFilesResolveToDeviceShareWithoutMirroring() {
        for (action in listOf(Intent.ACTION_SEND,Intent.ACTION_SEND_MULTIPLE)) {
            for (mime in listOf("video/mp4","application/zip","image/png","application/pdf","*/*")) {
                val targets=context.packageManager.queryIntentActivities(Intent(action).setType(mime).setPackage(context.packageName),0)
                    .map {it.activityInfo.name}
                assertTrue(targets.contains(TaskRelayActivity::class.java.name))
                assertFalse(targets.contains(dev.linkos.app.mirror.MirrorShareActivity::class.java.name))
            }
        }
        val uri=Uri.parse("content://test.share/video.mp4")
        val clipped=Intent(Intent.ACTION_SEND).setType("video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        clipped.clipData=android.content.ClipData.newRawUri("video",uri)
        assertEquals(listOf(uri),ShareInput.read(clipped,context.packageName).uris)
        clipped.clipData=android.content.ClipData.newRawUri("private",Uri.parse("content://0@${context.packageName}.photo/private.jpg"))
        assertTrue(ShareInput.read(clipped,context.packageName).error.isNotEmpty())
    }
    private fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList()else listOf(n)+(0 until n.childCount).flatMap{tree(n.getChild(it))}
    private fun nodes():List<AccessibilityNodeInfo>{if(android.os.Build.VERSION.SDK_INT>=34)instrumentation.uiAutomation.clearCache();return tree(instrumentation.uiAutomation.rootInActiveWindow)}
    @Test fun shareOpensReviewAndRotationNeverSendsAutomatically(){
        val app=context.applicationContext as dev.linkos.app.LinkApplication
        val before=app.runtime.chat.state.value.messages.size
        val intent=Intent(context,TaskRelayActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"https://example.com/review").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val activity=instrumentation.startActivitySync(intent)
        try{
            repeat(30){if(nodes().any{it.text?.toString()=="发送"})return@repeat;Thread.sleep(100)}
            assertTrue(nodes().any{it.text?.toString()=="发送"});assertTrue(nodes().any{it.text?.toString()?.contains("https://example.com/review")==true})
            assertEquals(before,app.runtime.chat.state.value.messages.size)
            instrumentation.runOnMainSync{activity.recreate()};Thread.sleep(600)
            assertTrue(nodes().any{it.text?.toString()=="发送"});assertEquals(before,app.runtime.chat.state.value.messages.size)
        }finally{instrumentation.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);instrumentation.waitForIdleSync()}
    }
}
