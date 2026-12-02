package dev.linkos.app.ui

import android.content.Intent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import dev.linkos.app.audio.AudioShareConsentActivity
import dev.linkos.app.peripherals.PeripheralActivity
import dev.linkos.core.PairingTarget
import dev.linkos.core.SecureConnection
import dev.linkos.core.SessionFrame
import kotlinx.coroutines.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class QuickCaptureDeviceTest {
    private val instrument = InstrumentationRegistry.getInstrumentation()
    private val context = instrument.targetContext
    private val runtime = (context.applicationContext as LinkApplication).runtime
    private val ui = instrument.uiAutomation
    private val target = PairingTarget("Audio fixture", "c".repeat(64), "wss://127.0.0.1:53317/linkos")

    // Only the peer transport is substituted. Permission dialogs, foreground services,
    // Camera2, AudioRecord and the activities are the platform implementations.
    private class Peer : SecureConnection {
        override val serverPublicKey = byteArrayOf()
        val controls = CopyOnWriteArrayList<JSONObject>()
        val packets = AtomicInteger()
        override suspend fun receive(): String = error("unused")
        override fun send(text: String) { controls.add(JSONObject(text)) }
        override fun sendBinary(bytes: ByteArray) { packets.incrementAndGet() }
        override fun close() {}
    }

    private fun descendants(root:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> =
        if(root==null)emptyList() else listOf(root)+(0 until root.childCount).flatMap { descendants(root.getChild(it)) }

    private suspend fun node(label:String):AccessibilityNodeInfo {
        val until=android.os.SystemClock.elapsedRealtime()+10_000
        var nodes=emptyList<AccessibilityNodeInfo>()
        do {
            if(android.os.Build.VERSION.SDK_INT>=34)ui.clearCache()
            nodes=descendants(ui.rootInActiveWindow)
            nodes.firstOrNull { it.text?.toString()==label || it.contentDescription?.toString()==label }?.let {return it}
            if(label in setOf("开启摄像头","开启麦克风"))nodes.firstOrNull {it.isScrollable}
                ?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            delay(80)
        } while(android.os.SystemClock.elapsedRealtime()<until)
        error("找不到 $label，当前界面 "+nodes.mapNotNull {it.text ?: it.contentDescription}.take(40))
    }
    private suspend fun tap(label: String) {
        val target = generateSequence(node(label)) { it.parent }.first { it.isClickable }
        assertTrue(target.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    @Test fun cameraAndMicrophoneCaptureWithoutOpeningAnotherActivity() = runBlocking {
        val peer = Peer()
        val monitor = instrument.addMonitor(PeripheralActivity::class.java.name, null, false)
        try {
            context.startActivity(Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            node("扫码")
            withContext(Dispatchers.Main) { runtime.peripherals.connected(target, peer) }
            for ((op, label) in listOf("camera" to "开启摄像头", "microphone" to "开启麦克风")) {
                val tile = generateSequence(node(label)) { it.parent }.first { it.isClickable }
                assertEquals(op == "microphone", tile.isLongClickable)
                val before = peer.packets.get()
                tap(label)
                val request = withTimeout(5000) {
                    while (peer.controls.none { it.optString("type") == "peripheral_start" && it.optString("op") == op }) delay(30)
                    peer.controls.last { it.optString("type") == "peripheral_start" && it.optString("op") == op }
                }
                request.put("type", "peripheral_request").put("entry", "")
                withContext(Dispatchers.Main) { runtime.peripherals.frame(SessionFrame.Text(request.toString())) }
                withTimeout(15000) { while (peer.packets.get() == before) delay(60) }
                assertEquals(0, monitor.hits)
                tap(label)
                withTimeout(3000) { while (runtime.peripherals.state.value.requests.any { it.op == op }) delay(30) }
            }
        } finally {
            withContext(Dispatchers.Main) { runtime.peripherals.disconnected(peer) }
            instrument.removeMonitor(monitor)
        }
    }

    @Test fun computerHeadphonesStartAfterOneAndroidConsent() = runBlocking {
        val peer = Peer()
        try {
            withContext(Dispatchers.Main) { runtime.audio.connected(target, peer) }
            context.startActivity(AudioShareConsentActivity.intent(context, target.serverId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            val allow = withTimeout(10000) {
                var button: AccessibilityNodeInfo? = null
                while (button == null) {
                    if (android.os.Build.VERSION.SDK_INT >= 34) ui.clearCache()
                    val root = ui.rootInActiveWindow
                    if (root?.packageName == "com.android.systemui") {
                        button = root.findAccessibilityNodeInfosByViewId("android:id/button1").firstOrNull()
                    }
                    if (button == null) delay(60)
                }
                button
            }
            assertTrue(allow.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            // The generic single-app chooser needs another selection and would stall here.
            withTimeout(7000) { while (peer.controls.none { it.optString("type") == "audio_start" }) delay(50) }
            assertEquals("computer", runtime.audio.state.value.anchor)
        } finally {
            withContext(Dispatchers.Main) { runtime.audio.disconnected(peer) }
        }
    }
}
