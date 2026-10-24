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
class TaskRelayDeviceTest {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val context get()=instrumentation.targetContext
    @Test fun sharesRequireExplicitSafeContent(){
        fun read(intent:Intent)=ShareInput.read(intent,context.packageName)
        assertEquals("https://example.com/a",read(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"网页标题\nhttps://example.com/a")).url)
        assertTrue(read(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT,"javascript:alert(1)")).error.isNotEmpty())
        for(uri in listOf("file:///data/local/a.pdf","content://${context.packageName}.photo/private.jpg"))assertTrue(read(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM,Uri.parse(uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)).error.isNotEmpty())
        val uri=Uri.parse("content://test.relay/report.pdf")
        assertTrue(read(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM,uri)).error.isNotEmpty())
        assertEquals(listOf(uri),read(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)).uris)
        assertTrue(read(Intent(Intent.ACTION_SEND_MULTIPLE).setType("*/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM,ArrayList(List(21){uri})).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)).error.isNotEmpty())
    }
    private fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList()else listOf(n)+(0 until n.childCount).flatMap{tree(n.getChild(it))}
    private fun nodes():List<AccessibilityNodeInfo>{if(android.os.Build.VERSION.SDK_INT>=34)instrumentation.uiAutomation.clearCache();return tree(instrumentation.uiAutomation.rootInActiveWindow)}
    @Test fun shareOpensReviewAndRotationNeverSendsAutomatically(){
        val app=context.applicationContext as dev.linkos.app.LinkApplication
        val before=app.runtime.chat.state.value.messages.size
        val intent=Intent(context,TaskRelayActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"https://example.com/review").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val activity=instrumentation.startActivitySync(intent)
        try{
            repeat(30){if(nodes().any{it.text?.toString()=="发送到电脑"})return@repeat;Thread.sleep(100)}
            assertTrue(nodes().any{it.text?.toString()=="发送到电脑"});assertTrue(nodes().any{it.text?.toString()?.contains("https://example.com/review")==true})
            assertEquals(before,app.runtime.chat.state.value.messages.size)
            instrumentation.runOnMainSync{activity.recreate()};Thread.sleep(600)
            assertTrue(nodes().any{it.text?.toString()=="发送到电脑"});assertEquals(before,app.runtime.chat.state.value.messages.size)
        }finally{instrumentation.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);instrumentation.waitForIdleSync()}
    }
}
