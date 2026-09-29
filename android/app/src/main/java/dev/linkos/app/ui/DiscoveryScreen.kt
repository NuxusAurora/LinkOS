package dev.linkos.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.linkos.core.*

// Part of the connection page's single scrolling list; discovery never grants trust.
fun LazyListScope.discoveryItems(state: DiscoveryState, onScan: () -> Unit, onStop: () -> Unit,
    onSettings: () -> Unit, hasPermissions: Boolean) {
    item {
        HorizontalDivider()
        Text("附近的电脑", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 18.dp))
        Text("在电脑开启附近广播，查看可发现的设备。绑定仍需扫描二维码。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp))
    }
    item {
        Text(state.message, style = MaterialTheme.typography.bodyMedium,
            color = if (state.phase == ScanPhase.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = if (state.scanning) onStop else onScan) {
                Text(if (state.scanning) "停止扫描" else if (hasPermissions) "重新扫描" else "授权并扫描")
            }
            TextButton(onClick = onSettings) { Text("蓝牙设置") }
        }
    }
    if (state.devices.isEmpty()) item {
        Text("还没有发现电脑，请确认电脑正在广播且两端蓝牙已开启。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    items(state.devices, key = { "nearby-${it.id}" }) { device -> DeviceRow(device, state) }
    item {
        Text("附近名称尚未验证身份。扫描结果不会自动成为可信设备；信号强弱不代表物理距离。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DeviceRow(device: DiscoveredDevice, state: DiscoveryState) {
    val fresh = state.recentlySeen(device)
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(device.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(if (!state.scanning) "上次扫描结果" else if (fresh) "最近发现" else "暂未发现",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(if (device.windowsVersion == 0) "Windows · 版本未知" else "Windows ${device.windowsVersion}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val signal = when (device.signal) { Signal.Strong -> "强"; Signal.Medium -> "中"; Signal.Weak -> "弱"; Signal.Unknown -> "未知" }
            Text("信号：$signal${device.rssi?.let { " · $it dBm" } ?: ""} · " +
                if (state.scanning) "${((state.nowMs - device.lastSeenMs).coerceAtLeast(0)) / 1000} 秒前" else "扫描已停止",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
