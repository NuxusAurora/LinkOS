package dev.linkos.app.desktop

import android.content.Intent
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import dev.linkos.app.MainActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ReverseDesktopDeviceTest {
    private fun tree(node:android.view.accessibility.AccessibilityNodeInfo?):List<android.view.accessibility.AccessibilityNodeInfo> = if(node==null)emptyList() else listOf(node)+(0 until node.childCount).flatMap{tree(node.getChild(it))}
    private fun clickText(text:String){
        val ui=InstrumentationRegistry.getInstrumentation().uiAutomation;val end=android.os.SystemClock.uptimeMillis()+5000
        while(android.os.SystemClock.uptimeMillis()<end){
            ui.clearCache()
            val nodes=tree(ui.rootInActiveWindow).filter{it.text?.toString()==text || it.contentDescription?.toString()==text}
            for(node in nodes){var button:android.view.accessibility.AccessibilityNodeInfo?=node;while(button!=null && !button.isClickable)button=button.parent;if(button?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)==true)return}
            Thread.sleep(100)
        };error("Button not available: $text")
    }
    private fun toolbarLayout(expanded:Boolean):android.graphics.Rect {
        val ui=InstrumentationRegistry.getInstrumentation().uiAutomation
        val labels=setOf("键盘","Esc","复制","粘贴","显示所有应用","返回桌面","停止","收起")
        val end=android.os.SystemClock.uptimeMillis()+6_000
        do {
            ui.clearCache()
            val nodes=tree(ui.rootInActiveWindow)
            val visible=nodes.mapNotNull { it.text?.toString() }.toSet()
            val screen=nodes.firstOrNull { it.contentDescription?.startsWith("电脑画面")==true }
            if(screen!=null && (if(expanded) visible.containsAll(labels) && "展开" !in visible else "展开" in visible && labels.none { it in visible })){
                val bounds=android.graphics.Rect().also(screen::getBoundsInScreen)
                if(bounds.width()>bounds.height())return bounds
            }
            Thread.sleep(80)
        }while(android.os.SystemClock.uptimeMillis()<end)
        error("Landscape toolbar did not reach expanded=$expanded")
    }
    private var markerPosition:Pair<Float,Float>?=null
    private suspend fun marker(controller:ReverseDesktopController,color:IntArray):Pair<Float,Float> {
        // Match a solid color patch in the live JPEG, independent of Windows DPI or fixture position.
        return withTimeout(9000){
            var last=0L
            while(true){
                val state=controller.state.first{it.phase=="failed" || (it.frame?.sequence?:0)>last}
                check(state.mode=="traditional" && state.canInput){state.detail}
                val frame=checkNotNull(state.frame)
                last=frame.sequence
                val bitmap=checkNotNull(decodeDesktopFrame(frame))
                fun match(x:Int,y:Int):Boolean {
                    val rgb=bitmap.getPixel(x,y)
                    return kotlin.math.abs(android.graphics.Color.red(rgb)-color[0])<17 &&
                        kotlin.math.abs(android.graphics.Color.green(rgb)-color[1])<17 &&
                        kotlin.math.abs(android.graphics.Color.blue(rgb)-color[2])<17
                }
                try {
                    val saved=markerPosition
                    if(saved!=null){
                        if(match((saved.first*bitmap.width).toInt(),(saved.second*bitmap.height).toInt()))return@withTimeout saved
                    }else for(y in 6 until bitmap.height-8 step 5)for(x in 8 until bitmap.width-12 step 6){
                        if(match(x,y) && match(x+10,y+6) && match(x+10,y-5) && match(x-6,y+6))
                            return@withTimeout (x.toFloat()/bitmap.width to y.toFloat()/bitmap.height).also { markerPosition=it }
                    }
                }finally{bitmap.recycle()}
                delay(100)
            }
            error("Marker was not found")
        }
    }

    private suspend fun touchTraditionalFixture(controller:ReverseDesktopController) {
        val point=marker(controller,intArrayOf(240,20,185))
        val frame=checkNotNull(controller.state.value.frame)
        val bounds=toolbarLayout(false)
        val scale=minOf(bounds.width().toFloat()/frame.width,bounds.height().toFloat()/frame.height)
        val x=bounds.exactCenterX()+(point.first-.5f)*frame.width*scale
        val y=bounds.exactCenterY()+(point.second-.5f)*frame.height*scale
        val ui=InstrumentationRegistry.getInstrumentation().uiAutomation
        val time=android.os.SystemClock.uptimeMillis()
        val down=android.view.MotionEvent.obtain(time,time,android.view.MotionEvent.ACTION_DOWN,x,y,0)
        val up=android.view.MotionEvent.obtain(time,time+60,android.view.MotionEvent.ACTION_UP,x,y,0)
        try{assertTrue(ui.injectInputEvent(down,true));assertTrue(ui.injectInputEvent(up,true))}finally{down.recycle();up.recycle()}
        marker(controller,intArrayOf(20,225,150))
    }
    private fun tapViewport(){
        val ui=InstrumentationRegistry.getInstrumentation().uiAutomation
        fun find(node:android.view.accessibility.AccessibilityNodeInfo?):android.view.accessibility.AccessibilityNodeInfo?{if(node==null)return null;if(node.contentDescription?.startsWith("电脑画面")==true)return node;for(i in 0 until node.childCount)find(node.getChild(i))?.let{return it};return null}
        val node=checkNotNull(find(ui.rootInActiveWindow)){"Actual desktop viewport was not exposed"};val bounds=android.graphics.Rect();node.getBoundsInScreen(bounds)
        val time=android.os.SystemClock.uptimeMillis();val down=android.view.MotionEvent.obtain(time,time,android.view.MotionEvent.ACTION_DOWN,bounds.exactCenterX(),bounds.exactCenterY(),0);val up=android.view.MotionEvent.obtain(time,time+60,android.view.MotionEvent.ACTION_UP,bounds.exactCenterX(),bounds.exactCenterY(),0)
        try{assertTrue(ui.injectInputEvent(down,true));assertTrue(ui.injectInputEvent(up,true))}finally{down.recycle();up.recycle()}
    }
    private suspend fun resumed()=withContext(Dispatchers.Main){
        ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).firstOrNull()
    }
    private suspend fun awaitHome(){
        withTimeout(6000){while(resumed() !is MainActivity)delay(60)}
    }
    private suspend fun quickProjectionHonorsSavedOptions(runtime:dev.linkos.app.LinkRuntime) {
        val instrument=InstrumentationRegistry.getInstrumentation()
        val ui=instrument.uiAutomation
        val prefs=instrument.targetContext.getSharedPreferences("screen-options",android.content.Context.MODE_PRIVATE)
        val keys=listOf("allow-control","share-sound")
        val prior=keys.associateWith { key -> prefs.getBoolean(key,true).takeIf { prefs.contains(key) } }
        try {
            prefs.edit().apply { keys.forEach { putBoolean(it,false) } }.commit()
            clickText("屏幕投屏")
            val pending=withTimeout(6000){runtime.screenVideo.state.first{it.phase=="consent"}}
            assertTrue(pending.active)
            val mirror=withTimeout(6000){runtime.mirror.state.first{it.id==pending.id}}
            assertFalse(mirror.control)
            assertFalse(mirror.audio)
            val cancel=withTimeout(6000){
                var button:android.view.accessibility.AccessibilityNodeInfo?=null
                while(button==null){
                    ui.clearCache()
                    val root=ui.rootInActiveWindow
                    if(root?.packageName?.toString()=="com.android.systemui"){
                        button=root.findAccessibilityNodeInfosByViewId("android:id/button2").firstOrNull()
                            ?: tree(root).firstOrNull { it.isClickable && it.text?.toString() in listOf("Cancel","取消") }
                    }
                    if(button==null)delay(70)
                }
                button
            }
            assertTrue(cancel.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
            withTimeout(6000){runtime.screenVideo.state.first{!it.active}}
            val screen=withTimeout(6000){
                var activity:dev.linkos.app.screen.ScreenActivity?=null
                while(activity==null){
                    activity=resumed() as? dev.linkos.app.screen.ScreenActivity
                    if(activity==null)delay(70)
                }
                activity
            }
            withContext(Dispatchers.Main){screen.finish()}
            awaitHome()
        } finally {
            prefs.edit().apply { prior.forEach { (key,value) -> if(value==null)remove(key) else putBoolean(key,value) } }.commit()
        }
    }
    private suspend fun typeFromPhone(text:String){
        val instrument=InstrumentationRegistry.getInstrumentation()
        val normal=toolbarLayout(true)
        clickText("键盘");clickText("a");clickText("b");clickText("c")
        val compact=tree(instrument.uiAutomation.rootInActiveWindow)
        val viewport=checkNotNull(compact.firstOrNull{it.contentDescription?.startsWith("电脑画面")==true})
        val bounds=android.graphics.Rect().also(viewport::getBoundsInScreen)
        assertEquals("Compact input must preserve viewport height",normal.height(),bounds.height())
        assertTrue(bounds.width()>=normal.width()/2)
        assertFalse(compact.any{it.isEditable})
        fun capture(name:String){instrument.uiAutomation.takeScreenshot()?.let { image ->
            File(instrument.targetContext.filesDir,"reverse-desktop-$name.png").outputStream().use{image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
            image.recycle()
        }}
        clickText("系统输入法")
        val editor=withTimeout(5000){var field:EditText?=null
            while(field==null){field=withContext(Dispatchers.Main){resumed()?.currentFocus as? EditText};if(field==null)delay(80)}
            checkNotNull(field)}
        withTimeout(5000){while(!withContext(Dispatchers.Main){editor.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime())==true})delay(80)}
        withContext(Dispatchers.Main){
            val imeHeight=editor.rootWindowInsets.getInsets(android.view.WindowInsets.Type.ime()).bottom
            assertTrue("System IME leaves room above the single input row", editor.rootView.height-imeHeight>editor.height*2)
            assertEquals("abc",editor.text.toString())
            val info=EditorInfo()
            val connection=checkNotNull(editor.onCreateInputConnection(info))
            assertTrue(info.imeOptions and EditorInfo.IME_FLAG_NO_EXTRACT_UI != 0)
            assertTrue(info.imeOptions and EditorInfo.IME_FLAG_NO_FULLSCREEN != 0)
            connection.setSelection(0,editor.length())
            assertTrue(connection.setComposingText("zhong",1))
            assertTrue(connection.commitText(text,1))
            assertEquals(text,editor.text.toString())
        }
        delay(300);capture("system")
        clickText("紧凑键盘")
        val end=android.os.SystemClock.uptimeMillis()+5000
        while(android.os.SystemClock.uptimeMillis()<end){
            instrument.uiAutomation.clearCache()
            if(tree(instrument.uiAutomation.rootInActiveWindow).any{it.text?.toString()==text}){
                clickText("输入")
                clickText("中文")
                for(letter in "zhongwen")clickText(letter.toString())
                withTimeout(5000){
                    while(true){
                        instrument.uiAutomation.clearCache()
                        if(tree(instrument.uiAutomation.rootInActiveWindow).any {it.text?.toString()=="中文"})break
                        delay(70)
                    }
                }
                capture("compact")
                clickText("中文")
                clickText("q")
                clickText("退格")
                clickText("输入")
                clickText("退格")
                clickText("关闭键盘")
                return
            }
            delay(50)
        }
        error("Switching keyboards must preserve the composed draft")
    }
    @Test fun actualWindowsJpegTouchUnicodeModesAndPauseStop()=runBlocking {
        val instrument=InstrumentationRegistry.getInstrumentation();val context=instrument.targetContext
        val runtime=(context.applicationContext as LinkApplication).runtime;val c=runtime.reverseDesktop
        val fixture=File(context.filesDir,"reverse-desktop-qr.json");val qr=fixture.readText().also{fixture.delete()};val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        val owner=Any()
        try {
            withContext(Dispatchers.Main){runtime.foregroundStarted(owner,true)}
            withTimeout(8000){runtime.controller.state.first{it.loaded}}
            withContext(Dispatchers.Main){runtime.controller.disconnect();runtime.controller.pair(qr)}
            withTimeout(25000){runtime.controller.state.first{it.connectedId==target.serverId}}
            assertTrue(c.state.value.supported)
            fun openHome(){context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))}
            openHome();awaitHome()
            val mesh=runtime.meshAudio
            withTimeout(30000){mesh.state.first{target.serverId in it.sinks}}
            withContext(Dispatchers.Main){mesh.start(target.serverId)}
            val ui=instrument.uiAutomation
            withTimeout(14000){
                var confirmed=false
                while(!confirmed){
                    ui.clearCache()
                    val root=ui.rootInActiveWindow
                    val pkg=root?.packageName?.toString().orEmpty()
                    if(pkg=="com.android.systemui"){
                        val button=root?.findAccessibilityNodeInfosByViewId("android:id/button1")?.firstOrNull()
                        confirmed=button?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)==true
                    }else if(pkg.endsWith("permissioncontroller")){
                        root?.findAccessibilityNodeInfosByViewId("$pkg:id/permission_allow_one_time_button")?.firstOrNull()
                            ?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                    }
                    delay(90)
                }
            }
            // The Windows probe publishes off only after receiving more PCM than the four-packet window.
            withTimeout(15000){mesh.state.first{target.serverId !in it.sinks && !it.enabled && target.serverId in it.peers}}
            awaitHome()
            quickProjectionHonorsSavedOptions(runtime)
            val monitor=instrument.addMonitor(ReverseDesktopActivity::class.java.name,null,false)
            val otherId="0".repeat(64).takeUnless { it==target.serverId } ?: "1".repeat(64)
            try {
                context.startActivity(ReverseDesktopActivity.forDevice(context,otherId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                val stale=checkNotNull(monitor.waitForActivityWithTimeout(6000))
                withTimeout(6000){while(!withContext(Dispatchers.Main){stale.isDestroyed})delay(30)}
                assertFalse("A tap for a different device must not start the active desktop",c.state.value.active)
                awaitHome()
            }finally{instrument.removeMonitor(monitor)}
            clickText("使用我的电脑")
            val first=withTimeout(12000){c.state.first{it.frame!=null || it.phase=="failed"}};assertNotEquals(first.detail,"failed",first.phase)
            assertEquals("traditional",first.mode)
            assertNotNull(decodeDesktopFrame(checkNotNull(first.frame)))
            val firstBitmap=checkNotNull(android.graphics.BitmapFactory.decodeByteArray(checkNotNull(first.frame).jpeg,0,checkNotNull(first.frame).jpeg.size))
            try{var bright=0;var count=0;for(y in 0 until firstBitmap.height step 24)for(x in 0 until firstBitmap.width step 24){count++;val p=firstBitmap.getPixel(x,y);if(android.graphics.Color.red(p)>220 && android.graphics.Color.green(p)>220 && android.graphics.Color.blue(p)>220)bright++};assertTrue("First desktop must include the visible white fixture, not a pointer-only black surface",bright>count/100)}finally{firstBitmap.recycle()}
            assertTrue("Negotiated desktop must exceed the legacy1280 limit on this3200x2000 test host",checkNotNull(first.frame).width>1280 || checkNotNull(first.frame).height>1280)
            val received=mutableListOf<Long>();var sequence=checkNotNull(first.frame).sequence
            withTimeout(12000){repeat(30){val next=c.state.first{(it.frame?.sequence?:0)>sequence || it.phase=="failed"};assertNotEquals(next.detail,"failed",next.phase);sequence=checkNotNull(next.frame).sequence;received+=System.nanoTime()}}
            val gaps=received.zipWithNext{a,b->(b-a)/1_000_000.0}.sorted();val median=gaps[gaps.size/2];assertTrue("Actual TLS frame median should be below125ms, was $median",median<125)
            File(context.filesDir,"reverse-desktop-performance.json").writeText(org.json.JSONObject(mapOf("frames" to received.size,"median_interval_ms" to median,"p95_interval_ms" to gaps[(gaps.size*0.95).toInt().coerceAtMost(gaps.lastIndex)],"desktop_width" to checkNotNull(first.frame).width,"desktop_height" to checkNotNull(first.frame).height,"desktop_jpeg_bytes" to checkNotNull(first.frame).jpeg.size)).toString())
            val window=withTimeout(6000){c.state.first{it.windows.any{w->w.title=="LinkOS Reverse Fixture A"}}}.windows.first{it.title=="LinkOS Reverse Fixture A"}
            assertTrue(first.toolbar)
            val expanded=toolbarLayout(true)
            val lease=c.state.value.id
            repeat(3){
                val sequenceBefore=checkNotNull(c.state.value.frame).sequence
                clickText("收起")
                assertTrue(toolbarLayout(false).width()>expanded.width())
                withTimeout(5000){c.state.first{it.id==lease && (it.frame?.sequence?:0)>sequenceBefore}}
                if(it==0)touchTraditionalFixture(c)
                if(it==0)instrument.uiAutomation.takeScreenshot()?.let{image->File(context.filesDir,"reverse-desktop-collapsed.png").outputStream().use{image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};image.recycle()}
                clickText("展开")
                assertEquals(expanded,toolbarLayout(true))
            }
            instrument.uiAutomation.takeScreenshot()?.let{image->File(context.filesDir,"reverse-desktop-phone.png").outputStream().use{image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};image.recycle()}
            clickText("复制");marker(c,intArrayOf(235,150,20))
            clickText("粘贴");marker(c,intArrayOf(40,115,235))
            clickText("显示所有应用");marker(c,intArrayOf(165,55,230))
            clickText("返回桌面");marker(c,intArrayOf(240,75,35))
            // Legacy phone-mode compatibility is exercised through the original controller contract.
            withContext(Dispatchers.Main){c.select(window.token)}
            withTimeout(8000){c.state.first{it.selected==window.token && it.frame!=null}}
            withContext(Dispatchers.Main){c.mode("phone")}
            val phone=withTimeout(12000){c.state.first{(it.mode=="phone" && it.frame!=null && it.selected==window.token)||it.phase=="failed"}};assertNotEquals(phone.detail,"failed",phone.phase)
            val portrait=checkNotNull(phone.frame);assertTrue("portrait native window",portrait.height>portrait.width)
            clickText("收起");toolbarLayout(false)
            tapViewport();delay(400)
            clickText("展开");typeFromPhone("LinkOS reverse 中文 abc")
            delay(500)
            assertTrue(c.state.value.active)
            val second=c.state.value.windows.first{it.title=="LinkOS Reverse Fixture B"}
            withContext(Dispatchers.Main){c.select(second.token)}
            withTimeout(10000){c.state.first{it.selected==second.token && it.frame!=null || it.phase=="failed"}}.also{assertNotEquals(it.detail,"failed",it.phase)}
            withContext(Dispatchers.Main){c.select(window.token)}
            withTimeout(10000){c.state.first{it.selected==window.token && it.frame!=null || it.phase=="failed"}}.also{assertNotEquals(it.detail,"failed",it.phase)}
            // The real control page paints this actual TLS frame, no online fixture is injected.
            val shown=c.state.value;val source=checkNotNull(shown.frame)
            File(context.filesDir,"reverse-desktop-source.jpg").writeBytes(source.jpeg)
            File(context.filesDir,"reverse-desktop-source.json").writeText(org.json.JSONObject(mapOf("mode" to shown.mode,"selected" to shown.selected,"width" to source.width,"height" to source.height,"view" to source.view,"sequence" to source.sequence)).toString())
            withContext(Dispatchers.Main){c.mode("traditional")}
            withTimeout(12000){c.state.first{it.mode=="traditional" && it.frame!=null}}
            val old=c.state.value.id
            clickText("停止");awaitHome()
            withTimeout(5000){c.state.first{it.phase=="stopped"}}
            clickText("使用我的电脑")
            withTimeout(12000){c.state.first{it.id!=old && it.frame!=null || it.phase=="failed"}}.also{assertNotEquals(it.detail,"failed",it.phase)}
            instrument.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
            withTimeout(6000){c.state.first{it.phase=="stopped"}};assertNull(c.state.value.frame)
            openHome();awaitHome();clickText("使用我的电脑")
            withTimeout(10000){c.state.first{it.frame!=null}}
            withContext(Dispatchers.Main){runtime.controller.disconnect()}
            withTimeout(6000){c.state.first{!it.supported && !it.active}};awaitHome()
            File(context.filesDir,"reverse-desktop-passed.json").writeText("""{"actual_pinned_tls":true,"jpeg_decoded":true,"portrait_window":true,"toolbar_collapse_cycles":3,"collapsed_touch":true,"touch_and_unicode_sent":true,"traditional_switch":true,"new_lease":true,"home_stops":true,"stop_returns_home":true,"disconnect_returns_home":true,"compact_height_preserved":true,"android_composing_text":true,"mesh_audio_ack_window":true}""")
        }catch(error:Throwable){
            val state=c.state.value;File(context.filesDir,"reverse-desktop-failure.json").writeText(org.json.JSONObject(mapOf("phase" to state.phase,"detail" to state.detail,"supported" to state.supported,"mode" to state.mode,"frame" to (state.frame!=null),"connection" to runtime.controller.state.value.message)).toString())
            instrument.uiAutomation.takeScreenshot()?.let{image->File(context.filesDir,"reverse-desktop-failure.png").outputStream().use{image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};image.recycle()}
            File(context.filesDir,"reverse-desktop-tree.txt").writeText(tree(instrument.uiAutomation.rootInActiveWindow).joinToString("\n"){"${it.className}: ${it.text} / ${it.contentDescription} click=${it.isClickable} enabled=${it.isEnabled}"})
            throw error
        }finally{
            withContext(Dispatchers.Main){runtime.meshAudio.stop();c.stop();runtime.controller.remove(target.serverId);runtime.foregroundStarted(owner,false)}
        }
    }
    @Test fun decoderRejectsDimensionsBeforeBitmapAllocation(){
        val b=android.graphics.Bitmap.createBitmap(4,3,android.graphics.Bitmap.Config.ARGB_8888);val out=java.io.ByteArrayOutputStream();b.compress(android.graphics.Bitmap.CompressFormat.JPEG,80,out);b.recycle()
        assertNull(decodeDesktopFrame(DesktopFrame(1,1,1280,1280,out.toByteArray())))
        assertNotNull(decodeDesktopFrame(DesktopFrame(1,1,4,3,out.toByteArray())))
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view=DesktopView(InstrumentationRegistry.getInstrumentation().targetContext);view.layout(0,0,200,300)
            var scrolls=0;val image=android.graphics.Bitmap.createBitmap(4,3,android.graphics.Bitmap.Config.ARGB_8888)
            fun update(id:Long){view.update(image,id,true,{_,_,_->},{scrolls++})}
            val time=android.os.SystemClock.uptimeMillis()
            fun touch(action:Int,y:Float,offset:Long){val event=android.view.MotionEvent.obtain(time,time+offset,action,100f,y,0);try{view.onTouchEvent(event)}finally{event.recycle()}}
            try{
                update(1);touch(android.view.MotionEvent.ACTION_DOWN,50f,0);update(2);touch(android.view.MotionEvent.ACTION_MOVE,180f,50);touch(android.view.MotionEvent.ACTION_UP,180f,60)
                assertEquals("A gesture from a retired view cannot scroll a replacement",0,scrolls)
                touch(android.view.MotionEvent.ACTION_DOWN,50f,500);touch(android.view.MotionEvent.ACTION_MOVE,180f,550);touch(android.view.MotionEvent.ACTION_UP,180f,560)
                assertTrue("A current-view gesture still scrolls",scrolls>0)
            }finally{view.close();image.recycle()}
        }
    }
}
