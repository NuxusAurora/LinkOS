package dev.linkos.app.dynamicisland

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.core.app.NotificationCompat
import dev.linkos.app.R
import org.json.JSONObject

/** Local Xiaomi HyperOS 3 client integration using the documented focus-notification contract. */
internal object XiaomiTransferIsland {
    private const val PROTOCOL_SETTING = "notification_focus_protocol"
    private const val ICON_KEY = "miui.focus.pic_linkos"
    private const val FOCUS_AUTHORITY = "miui.statusbar.notification.public"
    private val focusProvider = Uri.parse("content://$FOCUS_AUTHORITY")

    fun configuredForDevice(context: Context): Boolean =
        context.getString(R.string.xiaomi_island_app_id).isNotBlank() &&
            context.getString(R.string.xiaomi_island_business).isNotBlank() &&
            runCatching { Settings.System.getInt(context.contentResolver, PROTOCOL_SETTING, 0) >= 3 }.getOrDefault(false)

    fun available(context: Context): Boolean {
        if (!configuredForDevice(context)) return false
        return runCatching {
            val provider = context.packageManager.resolveContentProvider(FOCUS_AUTHORITY, 0) ?: return false
            if (provider.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0) return false
            val extras = Bundle().apply { putString("package", context.packageName) }
            context.contentResolver.call(focusProvider, "canShowFocus", null, extras)
                ?.getBoolean("canShowFocus", false) == true
        }.getOrDefault(false)
    }

    fun decorate(context: Context, builder: NotificationCompat.Builder, progress: TransferIslandProgress) {
        val icon = Icon.createWithResource(context, R.drawable.ic_linkos)
        builder.addExtras(Bundle().apply {
            putBundle("miui.focus.pics", Bundle().apply { putParcelable(ICON_KEY, icon) })
            putString("miui.focus.param", parameters(context.getString(R.string.xiaomi_island_business), progress))
        })
    }

    internal fun parameters(business: String, progress: TransferIslandProgress): String {
        val picture = JSONObject().put("type", 1).put("pic", ICON_KEY)
        val title = JSONObject().put("title", progress.amount ?: progress.title)
        if (progress.amount != null) title.put("frontTitle", progress.title)
        val largeIsland = JSONObject().put("imageTextInfoLeft", JSONObject()
            .put("type", 1).put("picInfo", picture).put("textInfo", title))
        val island = JSONObject()
            .put("bigIslandArea", largeIsland)
            .put("smallIslandArea", JSONObject().put("picInfo", picture))
        val base = JSONObject().put("type", 2).put("title", progress.title)
            .put("content", progress.amount ?: "LinkOS 文件传输")
        return JSONObject().put("param_v2", JSONObject()
            .put("protocol", 1)
            .put("business", business)
            .put("updatable", true)
            .put("islandFirstFloat", false)
            .put("reopen", "reopen")
            .put("filterWhenNoPermission", true)
            .put("param_island", island)
            .put("baseInfo", base)).toString()
    }
}
