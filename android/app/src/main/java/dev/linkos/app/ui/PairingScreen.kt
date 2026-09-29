package dev.linkos.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.linkos.core.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PairingScreen(state: PairingState, onScan: () -> Unit, onConnect: (TrustedComputer, String) -> Unit,
    onDisconnect: () -> Unit, onRemove: (String) -> Unit, onTransports: (Boolean, Boolean) -> Unit,
    onBluetooth: (TrustedComputer) -> Unit, onAutomatic: () -> Unit, onPermission: () -> Unit,
    onSettings: () -> Unit, hasPermissions: Boolean) {
    var settings by rememberSaveable { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("连接", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { settings = !settings }) { Text(if(settings) "收起设置" else "连接设置") }
            }
        }
        item {
            if(state.devices.isNotEmpty() || !state.loaded || state.message != "等待设备连接")
                Text(state.message, style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onScan, enabled = state.loaded && (state.policy.wifi || state.policy.bluetooth)) { Text("扫码绑定") }
                if(state.devices.isNotEmpty()) TextButton(onClick = if(state.automaticPaused) onAutomatic else onDisconnect) {
                    Text(if(state.automaticPaused) "恢复自动连接" else "暂停连接")
                }
            }
        }
        if(state.devices.isEmpty()) item { Text("未绑定电脑", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(state.devices, key = { it.deviceId }) { device ->
            var details by rememberSaveable(device.deviceId) { mutableStateOf(false) }
            var address by rememberSaveable(device.endpoint) { mutableStateOf(device.endpoint) }
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(device.deviceName, style = MaterialTheme.typography.titleMedium)
                        Text(if(state.connectedId == device.deviceId) "已连接 · " + if(state.activeEndpoint.startsWith("bt://")) "蓝牙" else "Wi-Fi" else "未连接",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { details = !details }, modifier = Modifier.semantics { contentDescription = "${device.deviceName} 设备详情" }) { Text(if(details) "收起" else "详情") }
                }
                if(details) {
                    Text("身份 ${device.deviceId.take(16)}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(address, { address = it }, label = { Text("连接地址") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if(device.alternateEndpoint.isNotEmpty()) Text(device.alternateEndpoint, style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onConnect(device, address) }, enabled = !state.busy && (state.policy.wifi || state.policy.bluetooth)) { Text("重试连接") }
                        TextButton(onClick = { onBluetooth(device) }, enabled = !state.busy && state.policy.bluetooth) { Text("设置蓝牙地址") }
                        TextButton(onClick = { onRemove(device.deviceId) }, enabled = !state.busy) { Text("解除绑定") }
                    }
                }
                HorizontalDivider(Modifier.padding(top = 12.dp))
            }
        }
        if(settings) item {
            Column {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Wi-Fi", Modifier.weight(1f))
                    Switch(state.policy.wifi, { onTransports(it, state.policy.bluetooth) }, modifier = Modifier.semantics { contentDescription = "Wi-Fi 连接通道" })
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("蓝牙", Modifier.weight(1f))
                    Switch(state.policy.bluetooth, { onTransports(state.policy.wifi, it) }, modifier = Modifier.semantics { contentDescription = "蓝牙连接通道" })
                }
                if(!hasPermissions) TextButton(onClick = onPermission) { Text("授权蓝牙") }
                TextButton(onClick = onSettings) { Text("系统蓝牙设置") }
            }
        }
    }
}
