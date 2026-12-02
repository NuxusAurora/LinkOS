package dev.linkos.app.dynamicisland

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.MainActivity
import dev.linkos.core.TransferState
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SystemTransferIslandDeviceTest {
    private val active = TransferState(connectedId = "peer", id = "transfer", direction = "send",
        phase = "transferring", size = 100, bytes = 42, userInitiated = true,
        name = "private-file.txt", deviceName = "private-device", location = "private-path")

    @Test fun snapshotKeepsOnlySafeActiveUserInitiatedProgress() {
        val snapshot = requireNotNull(active.islandProgress())
        assertEquals("正在发送 42%", snapshot.compactLabel)
        assertEquals(29, active.copy(bytes = 29).islandProgress()?.percent)
        assertNull(active.copy(userInitiated = false).islandProgress())
        assertNull(active.copy(purpose = "clipboard").islandProgress())
        assertNull(active.copy(connectedId = null).islandProgress())
        for (phase in listOf("offered", "completed", "cancelled", "rejected", "failed")) {
            assertNull(active.copy(phase = phase).islandProgress())
        }
        assertNull(active.copy(phase = "waiting").islandProgress()?.percent)
        assertEquals(100, active.copy(phase = "verifying").islandProgress()?.percent)
        assertEquals("正在接收", active.copy(direction = "receive").islandProgress()?.title)
    }

    @Test fun xiaomiPayloadHasCompactAndExpandedDataWithoutPersonalDetails() {
        val payload = XiaomiTransferIsland.parameters("test-approved-scenario", requireNotNull(active.islandProgress()))
        val params = JSONObject(payload).getJSONObject("param_v2")
        val island = params.getJSONObject("param_island")
        assertEquals("test-approved-scenario", params.getString("business"))
        assertFalse(params.getBoolean("islandFirstFloat"))
        assertEquals("42%", island.getJSONObject("bigIslandArea").getJSONObject("imageTextInfoLeft")
            .getJSONObject("textInfo").getString("title"))
        assertTrue(island.getJSONObject("smallIslandArea").has("picInfo"))
        assertEquals("正在发送", params.getJSONObject("baseInfo").getString("title"))
        assertFalse(payload.contains("private-"))
    }

    @Test @SdkSuppress(minSdkVersion = 36)
    fun androidPayloadRequestsSystemProgressWithoutExposingFileDetails() {
        val notification = publisher().buildNotification(requireNotNull(active.islandProgress()), xiaomi = false)
        assertTrue(NotificationCompat.isRequestPromotedOngoing(notification))
        assertEquals(Notification.ProgressStyle::class.java.name, notification.extras.getString(NotificationCompat.EXTRA_TEMPLATE))
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertEquals("正在发送", notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals("42%", notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertEquals("42%", notification.extras.getString(NotificationCompat.EXTRA_SHORT_CRITICAL_TEXT))
        assertFalse(notification.extras.toString().contains("private-"))
    }

    @Test @SdkSuppress(minSdkVersion = 36)
    fun androidNegotiatesLiveUpdateOrLeavesTheFallbackAvailable() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val manager = context.getSystemService(NotificationManager::class.java)
        assertTrue("Run with LinkOS notifications granted", manager.areNotificationsEnabled())
        val promoted = manager.canPostPromotedNotifications()
        if (!XiaomiTransferIsland.configuredForDevice(context)) {
            assertEquals(promoted, SystemTransferIsland.canUseWithoutOverlay(context))
        }
        if (InstrumentationRegistry.getArguments().getString("requireLiveUpdate") == "true") {
            assertTrue("Run with Android Live Updates enabled", promoted)
        }
        val publisher = publisher()
        val states = MutableStateFlow(active.copy(userInitiated = false))
        val requested = MutableStateFlow(true)
        val visible = MutableStateFlow(false)
        fun notification() = manager.activeNotifications.singleOrNull { it.notification.channelId == "linkos-transfer-live" }?.notification
        suspend fun await(check: () -> Boolean) = withTimeout(5_000) { while (!check()) delay(50) }
        val job = launch { publisher.follow(states, requested) { visible.value = it } }
        try {
            delay(800)
            assertNull(notification())
            states.value = active
            if (!promoted) {
                await { manager.getNotificationChannel("linkos-transfer-live") != null }
                delay(750)
                assertFalse(visible.value)
                assertNull(notification())
                return@runBlocking
            }
            await { visible.value }
            val posted = requireNotNull(notification())
            assertTrue(posted.flags and Notification.FLAG_PROMOTED_ONGOING != 0)
            assertEquals("42%", posted.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
            states.value = active.copy(bytes = 67)
            await { notification()?.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() == "67%" }
            states.value = active.copy(phase = "completed")
            await { !visible.value && notification() == null }
            states.value = active.copy(id = "next-transfer", phase = "preparing", bytes = 0)
            await { visible.value }
            requested.value = false
            await { !visible.value && notification() == null }
        } finally {
            job.cancelAndJoin()
            publisher.dismiss()
        }
    }

    private fun publisher(): SystemTransferIsland {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val open = PendingIntent.getActivity(context, 77, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return SystemTransferIsland(context, open)
    }
}
