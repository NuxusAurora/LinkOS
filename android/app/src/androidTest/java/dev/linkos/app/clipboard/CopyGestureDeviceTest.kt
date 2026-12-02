package dev.linkos.app.clipboard

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.UiAutomation
import android.content.ComponentName
import android.content.Intent
import android.graphics.Rect
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import dev.linkos.app.chat.ChatService
import dev.linkos.core.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
class CopyGestureDeviceTest {
    private val i=InstrumentationRegistry.getInstrumentation()
    @Test fun explicitCopyOnlyAndNoReplay() {
        val detector=ClipboardCopyGesture()
        fun event(label:String,type:Int=AccessibilityEvent.TYPE_VIEW_CLICKED,pkg:String="fixture")=
            AccessibilityEvent.obtain(type).apply {
                packageName=pkg;className="android.widget.Button";text.add(label);eventTime=SystemClock.uptimeMillis()
            }
        assertNull(detector.recognize(event("粘贴"),"dev.linkos.app"))
        assertNull(detector.recognize(event("已复制"),"dev.linkos.app"))
        assertNull(detector.recognize(event("复制",AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED),"dev.linkos.app"))
        assertNull(detector.recognize(event("复制",pkg="dev.linkos.app"),"dev.linkos.app"))
        assertNull(detector.recognize(event("复制").apply {isPassword=true},"dev.linkos.app"))
        assertNull(detector.recognize(event("复制").apply {eventTime-=2000},"dev.linkos.app"))
        assertNull(detector.recognize(event("分享").apply {
            className="android.widget.LinearLayout";contentDescription="复制"
        },"dev.linkos.app"))
        assertNotNull(ClipboardCopyGesture().recognize(event("Copy").apply {
            className="android.widget.ImageButton";text.clear();contentDescription="Copy"
        },"dev.linkos.app"))
        val copy=event("复制")
        assertNotNull(detector.recognize(copy,"dev.linkos.app"))
        assertNull(detector.recognize(copy,"dev.linkos.app"))
    }

    @Test fun nativeMenuNeedsFreshSystemConfirmationInTheSameSession() {
        val detector=ClipboardCopyGesture()
        var time=SystemClock.uptimeMillis()-700
        fun signal(type:Int,pkg:String,label:String?,epoch:Long):Long? {
            val e=AccessibilityEvent.obtain(type).apply {
                packageName=pkg
                className=if(type==AccessibilityEvent.TYPE_ANNOUNCEMENT)"android.view.ViewGroup" else "android.widget.FrameLayout"
                eventTime=time++
                if(label!=null)text.add(label)
            }
            return detector.recognize(e,"dev.linkos.app",epoch){"Text copied"}
        }
        fun menu(label:String?,pkg:String="fixture",epoch:Long=1L) =
            signal(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,pkg,label,epoch)
        fun notice(pkg:String=ClipboardCopyGesture.SYSTEM_UI,epoch:Long=1L,label:String="Text copied") =
            signal(AccessibilityEvent.TYPE_ANNOUNCEMENT,pkg,label,epoch)
        assertNull(notice())
        assertNull(menu("Copy"));assertNull(notice())
        assertNull(menu(null));assertNull(notice("fixture"));assertNull(notice(label="Clipboard"))
        assertNull(notice(epoch=2))
        assertNull(menu("Copy"));assertNull(menu(null));assertNull(menu("Other",pkg="other"))
        assertNull(notice())
        assertNull(menu("Copy"));assertNull(menu(null));assertNotNull(notice());assertNull(notice())
    }

    /** Real cross-UID events/focus/native clipboard, with an explicit protocol adapter.
     * This socket is not a paired computer or an end-to-end authentication test. */
    @Test fun externalCopyUsesOnlyCompactFocusAndReleasesIt() {
        val ui=i.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        fun shell(cmd:String):String=ui.executeShellCommand(cmd).use {fd->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().use {it.readText().trim()}
        }
        val previousServices=shell("settings get secure enabled_accessibility_services")
        val previousEnabled=shell("settings get secure accessibility_enabled")
        val service="dev.linkos.app/dev.linkos.app.mirror.MirrorAccessibilityService"
        val context=i.targetContext
        val runtime=(context.applicationContext as LinkApplication).runtime
        val messages=CopyOnWriteArrayList<ClipboardControl>()
        val socket=object:SecureConnection {
            override val serverPublicKey=byteArrayOf()
            override suspend fun receive():String=error("unused")
            override fun send(text:String){messages.add(ClipboardProtocol.parse(text))}
            override fun close(){}
        }
        var oldBackground=false;var oldClipboard=false
        fun nodes(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList() else
            listOf(n)+(0 until n.childCount).flatMap {nodes(n.getChild(it))}
        fun allNodes():List<AccessibilityNodeInfo>{
            if(android.os.Build.VERSION.SDK_INT>=34)ui.clearCache()
            return ui.windows.mapNotNull {it.root}.flatMap(::nodes)
        }
        fun waitFor(message:String,test:()->Boolean){
            val until=SystemClock.uptimeMillis()+10000
            while(SystemClock.uptimeMillis()<until){if(test())return;Thread.sleep(60)}
            fail(message)
        }
        fun source(value:String,stale:Boolean=false,automatic:Boolean=true,toolbar:Boolean=false){
            context.startActivity(Intent().setComponent(ComponentName(i.context.packageName,ClipboardSourceActivity::class.java.name))
                .putExtra("text",value).putExtra("automatic",automatic).putExtra("stale",stale).putExtra("toolbar",toolbar)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            waitFor("external source did not focus"){ui.rootInActiveWindow?.packageName?.toString()==i.context.packageName}
            waitFor("copy button missing"){allNodes().any {it.text?.toString()==if(automatic)"复制" else "复制测试文本"}}
        }
        fun tapLabel(label:String){
            val button=allNodes().first {it.text?.toString()==label || it.contentDescription?.toString()?.startsWith(label)==true}
            val r=Rect().also(button::getBoundsInScreen);val start=SystemClock.uptimeMillis()
            for(action in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP)){
                val e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,r.exactCenterX(),r.exactCenterY(),0)
                try {assertTrue(ui.injectInputEvent(e,true))} finally {e.recycle()}
            }
        }
        fun tapCopy()=tapLabel("复制")
        fun assertReleased(){
            waitFor("source focus was not restored"){ui.rootInActiveWindow?.packageName?.toString()==i.context.packageName}
            waitFor("capsule editor did not close"){allNodes().none {it.packageName?.toString()==context.packageName && it.className?.toString()=="android.widget.EditText"}}
            i.runOnMainSync {assertNull("LinkOS retained clipboard access",runtime.clipboardAccess.read())}
        }
        try {
            assertNotEquals(context.applicationInfo.uid,i.context.applicationInfo.uid)
            ui.serviceInfo=ui.serviceInfo.apply {flags=flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS}
            val services=previousServices.takeUnless {it=="null" || it.isBlank()}?.split(':').orEmpty()
            shell("settings put secure enabled_accessibility_services ${(services+service).distinct().joinToString(":")}")
            shell("settings put secure accessibility_enabled 1")
            context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            waitFor("LinkOS not started"){ui.rootInActiveWindow?.packageName?.toString()==context.packageName}
            i.runOnMainSync {
                oldBackground=runtime.backgroundEnabled.value;oldClipboard=runtime.clipboard.state.value.enabled
                runtime.setBackgroundEnabled(true)
                runtime.clipboard.setEnabled(true)
                runtime.clipboard.connected(PairingTarget("test adapter","a".repeat(64),"wss://127.0.0.1:53317/linkos"),socket)
                runBlocking {runtime.clipboard.frame(SessionFrame.Text(ClipboardProtocol.encode(ClipboardControl(type="clipboard_mode",enabled="on"))))}
            }
            context.startForegroundService(Intent(context,ChatService::class.java))
            waitFor("capsule missing"){allNodes().any {it.contentDescription?.startsWith("LinkOS 灵动岛")==true}}
            waitFor("accessibility not bound"){runtime.mirrorInput.service!=null}
            source("automatic copy fixture")
            Thread.sleep(800);messages.clear();tapCopy()
            waitFor("copy was not synchronized"){messages.any {it.type=="clipboard" && it.text=="automatic copy fixture"}}
            assertReleased()
            i.runOnMainSync {
                val sent=messages.last {it.type=="clipboard"}
                runBlocking {runtime.clipboard.frame(SessionFrame.Text(ClipboardProtocol.encode(ClipboardControl(type="clipboard_ack",id=sent.id,status="applied"))))}
            }
            waitFor("applied ACK did not show paste success"){allNodes().any {it.stateDescription?.toString()=="粘贴成功"}}
            ui.takeScreenshot()?.let {bitmap->
                java.io.File(context.getExternalFilesDir(null),"copy-gesture-review.png").outputStream().use {
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
                };bitmap.recycle()
            }
            Thread.sleep(600);tapCopy();Thread.sleep(700)
            assertEquals("duplicate text resent",1,messages.count {it.type=="clipboard"});assertReleased()
            // A no-op manual tap must leave chat reachable while sharing stays on.
            fun assertChatOpen(){
                waitFor("no-op clipboard tap did not expand chat"){allNodes().any {
                    it.packageName?.toString()==context.packageName && it.className?.toString()=="android.widget.EditText"
                }}
                assertTrue("sharing was disabled to reach chat",runtime.clipboard.ready())
            }
            tapLabel("LinkOS 灵动岛");assertChatOpen()
            assertEquals("fallback resent duplicate",1,messages.count {it.type=="clipboard"})
            val input=allNodes().first {it.packageName?.toString()==context.packageName && it.className?.toString()=="android.widget.EditText"}
            assertTrue(input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,android.os.Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,"clipboard fallback draft")
            }))
            tapLabel("LinkOS 灵动岛");assertReleased()
            tapLabel("LinkOS 灵动岛");assertChatOpen()
            assertTrue("fallback lost draft",allNodes().any {it.text?.toString()=="clipboard fallback draft"})
            ui.takeScreenshot()?.let {bitmap->
                java.io.File(context.getExternalFilesDir(null),"clipboard-fallback-review.png").outputStream().use {
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
                };bitmap.recycle()
            }
            tapLabel("LinkOS 灵动岛");assertReleased()
            source("",automatic=false);tapLabel("复制测试文本");Thread.sleep(250)
            tapLabel("LinkOS 灵动岛");assertChatOpen()
            assertEquals("empty clipboard sent data",1,messages.count {it.type=="clipboard"})
            tapLabel("LinkOS 灵动岛");assertReleased()
            source("old unsynchronized fixture",automatic=false);tapLabel("复制测试文本");Thread.sleep(800)
            source("unchanged",stale=true);Thread.sleep(800);tapCopy();Thread.sleep(700)
            assertEquals("stale clipboard resent",1,messages.count {it.type=="clipboard"});assertReleased()
            source("manual paste fixture",automatic=false);tapLabel("复制测试文本");Thread.sleep(250)
            tapLabel("LinkOS 灵动岛")
            waitFor("manual capsule paste not sent"){messages.any {it.type=="clipboard" && it.text=="manual paste fixture"}}
            assertReleased()
            assertFalse("unacknowledged send showed success",allNodes().any {it.stateDescription?.toString()=="粘贴成功"})
            i.runOnMainSync {
                val sent=messages.last {it.type=="clipboard"}
                runBlocking {runtime.clipboard.frame(SessionFrame.Text(ClipboardProtocol.encode(ClipboardControl(type="clipboard_ack",id=sent.id,status="applied"))))}
            }
            waitFor("manual applied ACK did not show paste success"){allNodes().any {it.stateDescription?.toString()=="粘贴成功"}}
            // Exercise the platform selection toolbar in the other UID. Its Copy action
            // is hosted by a layout, unlike the fixture's stand-alone Button above.
            source("unused",automatic=false,toolbar=true)
            val selectedText="NativeToolbarCopyFixture"
            waitFor("selectable text missing"){allNodes().any {it.text?.toString()==selectedText}}
            ui.waitForIdle(250,3000)
            val target=allNodes().first {it.text?.toString()==selectedText}
            val bounds=Rect().also(target::getBoundsInScreen)
            val point="${bounds.left+12} ${bounds.centerY()}"
            shell("input touchscreen swipe $point $point ${android.view.ViewConfiguration.getLongPressTimeout()+450}")
            fun nativeButton()=allNodes().firstNotNullOfOrNull {
                it.contentDescription?.toString()?.takeIf {label->label.startsWith("native-copy ")}
            }
            waitFor("native selection menu missing"){nativeButton()!=null}
            val (_,x,y)=nativeButton()!!.split(' ')
            shell("input tap ${x.toInt()} ${y.toInt()}")
            waitFor("native toolbar copy was not synchronized"){messages.any {
                it.type=="clipboard" && it.text==selectedText
            }}
            assertReleased()
            i.runOnMainSync {runtime.clipboard.setEnabled(false)}
            source("disabled copy");Thread.sleep(600);tapCopy();Thread.sleep(700)
            assertEquals("disabled sharing sent data",3,messages.count {it.type=="clipboard"});assertReleased()
            tapLabel("LinkOS 灵动岛")
            waitFor("manual fallback lost chat"){allNodes().any {it.text?.toString()=="隐藏"}}
            tapLabel("LinkOS 灵动岛")
            waitFor("expanded capsule tap did not collapse"){allNodes().none {it.className?.toString()=="android.widget.EditText" && it.packageName?.toString()==context.packageName}}
            tapLabel("LinkOS 灵动岛")
            waitFor("chat reopen missing"){allNodes().any {it.text?.toString()=="隐藏"}}
            assertTrue("open app action missing",allNodes().any {it.text?.toString()=="打开" && it.contentDescription?.toString()=="打开 LinkOS"})
            assertFalse("old collapse action remains",allNodes().any {it.text?.toString()=="收起"})
            tapLabel("打开 LinkOS")
            waitFor("open did not enter LinkOS"){
                allNodes().firstOrNull {it.text?.toString()=="稍后"}?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                ui.rootInActiveWindow?.packageName?.toString()==context.packageName && allNodes().any {it.text?.toString()=="设置"}
            }
            source("return from LinkOS",automatic=false)
            tapLabel("LinkOS 灵动岛")
            waitFor("capsule did not reopen after app handoff"){allNodes().any {it.text?.toString()=="隐藏"}}
            tapLabel("隐藏")
            i.runOnMainSync {
                runtime.clipboard.setEnabled(true)
                runBlocking {runtime.clipboard.frame(SessionFrame.Text(ClipboardProtocol.encode(ClipboardControl(type="clipboard_mode",enabled="on"))))}
            }
            source("hidden copy");Thread.sleep(600);tapCopy();Thread.sleep(700)
            assertEquals("hidden capsule sent data",3,messages.count {it.type=="clipboard"})
            assertFalse("copy restored hidden capsule",allNodes().any {it.contentDescription?.startsWith("LinkOS 灵动岛")==true})
            assertReleased()
        } finally {
            i.runOnMainSync {
                runtime.clipboard.disconnected(socket)
                runtime.clipboard.setEnabled(oldClipboard)
                runtime.stopBackground();runtime.setBackgroundEnabled(oldBackground)
            }
            if(previousServices=="null")shell("settings delete secure enabled_accessibility_services")
            else shell("settings put secure enabled_accessibility_services $previousServices")
            if(previousEnabled=="null")shell("settings delete secure accessibility_enabled")
            else shell("settings put secure accessibility_enabled $previousEnabled")
        }
    }
}
