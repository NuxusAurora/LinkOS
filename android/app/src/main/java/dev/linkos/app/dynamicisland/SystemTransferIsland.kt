package dev.linkos.app.dynamicisland

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import dev.linkos.app.R
import dev.linkos.core.TransferState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

/** System surfaces are limited to locally started or explicitly accepted file transfers. */
internal data class TransferIslandProgress(val id: String, val title: String, val percent: Int?) {
    val amount get() = percent?.let { "$it%" }
    val compactLabel get() = amount?.let { "$title $it" } ?: title
}

internal fun TransferState.islandProgress(): TransferIslandProgress? {
    if (!userInitiated || id.isBlank() || connectedId == null || purpose == "clipboard") return null
    val title = when (phase) {
        "preparing" -> "准备发送"
        "waiting" -> "等待接收"
        "transferring" -> if (direction == "send") "正在发送" else "正在接收"
        "verifying" -> "正在校验"
        else -> return null
    }
    val percent = when {
        phase == "verifying" -> 100
        phase == "transferring" && size > 0 -> (bytes.coerceIn(0, size) * 100 / size).toInt()
        else -> null
    }
    return TransferIslandProgress(id, title, percent)
}

internal class SystemTransferIsland(private val context: Context, private val open: PendingIntent) {
    private val notifications = context.getSystemService(NotificationManager::class.java)

    suspend fun follow(
        transfers: StateFlow<TransferState>,
        requested: StateFlow<Boolean>,
        onVisible: (Boolean) -> Unit,
    ) {
        combine(transfers, requested) { state, show -> if (show) state.islandProgress()?.id else null }
            .distinctUntilChanged()
            .collectLatest { id ->
                if (id == null) return@collectLatest
                var visible = false
                try {
                    if (!createChannel()) return@collectLatest
                    val xiaomi = withContext(Dispatchers.IO) { XiaomiTransferIsland.available(context) }
                    var progress = transfers.value.islandProgress()?.takeIf { it.id == id } ?: return@collectLatest
                    val useXiaomi = xiaomi && post(progress, xiaomi = true) && awaitSystemNotification(xiaomi = true)
                    if (!useXiaomi) {
                        if (!allowsPromotion(notifications) || !post(progress, xiaomi = false) || !awaitSystemNotification(xiaomi = false)) {
                            return@collectLatest
                        }
                    }
                    if (!requested.value || transfers.value.islandProgress()?.id != id) return@collectLatest
                    visible = true
                    onVisible(true)
                    var lastFocusCheck = SystemClock.elapsedRealtime()
                    while (true) {
                        delay(UPDATE_INTERVAL_MS)
                        val next = transfers.value.islandProgress()?.takeIf { it.id == id } ?: break
                        // Respect the system settings, dismissal and demotion for this transfer.
                        if (!isPosted(useXiaomi)) break
                        if (useXiaomi && SystemClock.elapsedRealtime() - lastFocusCheck >= FOCUS_CHECK_INTERVAL_MS) {
                            if (!withContext(Dispatchers.IO) { XiaomiTransferIsland.available(context) }) break
                            lastFocusCheck = SystemClock.elapsedRealtime()
                        }
                        if (next != progress) {
                            if (!post(next, useXiaomi)) break
                            progress = next
                        }
                    }
                } finally {
                    dismiss()
                    if (visible) onVisible(false)
                }
            }
    }

    fun dismiss() {
        runCatching { notifications.cancel(NOTIFICATION_ID) }
    }

    private fun createChannel(): Boolean = runCatching {
        if (!notifications.areNotificationsEnabled()) return false
        notifications.createNotificationChannel(NotificationChannel(CHANNEL, "文件传输进度", NotificationManager.IMPORTANCE_LOW))
        notifications.getNotificationChannel(CHANNEL).importance >= NotificationManager.IMPORTANCE_LOW
    }.getOrDefault(false)

    private fun post(progress: TransferIslandProgress, xiaomi: Boolean): Boolean = runCatching {
        notifications.notify(NOTIFICATION_ID, buildNotification(progress, xiaomi))
        true
    }.getOrDefault(false)

    internal fun buildNotification(progress: TransferIslandProgress, xiaomi: Boolean): Notification {
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_linkos)
            .setContentTitle(progress.title)
            .setContentText(progress.amount ?: "LinkOS 文件传输")
            .setContentIntent(open)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setTimeoutAfter(NOTIFICATION_TIMEOUT_MS)
        if (xiaomi) {
            XiaomiTransferIsland.decorate(context, builder, progress)
        } else {
            builder.setRequestPromotedOngoing(true)
            progress.amount?.let(builder::setShortCriticalText)
            val style = NotificationCompat.ProgressStyle()
            if (progress.percent == null) style.setProgressIndeterminate(true) else style.setProgress(progress.percent)
            builder.setStyle(style)
        }
        return builder.build()
    }

    private suspend fun awaitSystemNotification(xiaomi: Boolean): Boolean {
        repeat(5) {
            if (isPosted(xiaomi)) return true
            delay(100)
        }
        return isPosted(xiaomi)
    }

    private fun isPosted(xiaomi: Boolean): Boolean = runCatching {
        if (!notifications.areNotificationsEnabled() || !xiaomi && !allowsPromotion(notifications)) return false
        notifications.activeNotifications.any {
            it.id == NOTIFICATION_ID && it.tag == null &&
                (xiaomi || it.notification.flags and Notification.FLAG_PROMOTED_ONGOING != 0)
        }
    }.getOrDefault(false)

    companion object {
        private const val CHANNEL = "linkos-transfer-live"
        private const val NOTIFICATION_ID = 31
        private const val UPDATE_INTERVAL_MS = 750L
        private const val FOCUS_CHECK_INTERVAL_MS = 5_000L
        private const val NOTIFICATION_TIMEOUT_MS = 180_000L

        fun canUseWithoutOverlay(context: Context): Boolean = XiaomiTransferIsland.configuredForDevice(context) ||
            allowsPromotion(context.getSystemService(NotificationManager::class.java))

        private fun allowsPromotion(notifications: NotificationManager): Boolean = Build.VERSION.SDK_INT >= 36 &&
            runCatching { notifications.canPostPromotedNotifications() }.getOrDefault(false)
    }
}
