package dev.linkos.app.screen

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.edit
import dev.linkos.app.ui.phoneActionSwitchColors

internal class ScreenPreferences(context:Context) {
    private val preferences = context.getSharedPreferences("screen-options", Context.MODE_PRIVATE)

    var control: Boolean
        get() = preferences.getBoolean("allow-control", true)
        set(value) = preferences.edit { putBoolean("allow-control", value) }

    var sound: Boolean
        get() = preferences.getBoolean("share-sound", true)
        set(value) = preferences.edit { putBoolean("share-sound", value) }
}

@Composable internal fun ScreenOptions(active:Boolean, onDismiss:()->Unit) {
    val context = LocalContext.current
    val preferences = remember(context) { ScreenPreferences(context) }
    var control by remember { mutableStateOf(preferences.control) }
    var sound by remember { mutableStateOf(preferences.sound) }

    Dialog(onDismissRequest=onDismiss) {
        Surface(shape=RoundedCornerShape(26.dp), color=MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text("屏幕投屏", style=MaterialTheme.typography.titleLarge)
                if (active) {
                    Text("设置将在下次投屏时生效", style=MaterialTheme.typography.bodySmall,
                        color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ScreenOption("允许电脑控制", control) { control = it; preferences.control = it }
                ScreenOption("共享声音", sound) { sound = it; preferences.sound = it }
                TextButton(onClick={
                    onDismiss()
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text("控制权限") }
            }
        }
    }
}

@Composable private fun ScreenOption(label:String, checked:Boolean, onChange:(Boolean)->Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min=48.dp).toggleable(checked, role=Role.Switch, onValueChange=onChange),
        verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(12.dp)
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onCheckedChange=null, colors=phoneActionSwitchColors())
    }
}
