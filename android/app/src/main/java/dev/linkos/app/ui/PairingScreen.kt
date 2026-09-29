package dev.linkos.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.linkos.core.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PairingScreen(state: PairingState, onScan: () -> Unit, onConnect: (TrustedComputer, String) -> Unit, onDisconnect: () -> Unit, onRemove: (String) -> Unit, onTransports: (Boolean, Boolean) -> Unit, onBluetooth: (TrustedComputer) -> Unit,
    discovery: DiscoveryState, onDiscover: () -> Unit, onStopDiscovery: () -> Unit, onSettings: () -> Unit, hasPermissions: Boolean) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Text("连接", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Text("在两端开启 Wi-Fi 或蓝牙，然后扫描电脑的绑定二维码。使用蓝牙前，先在系统蓝牙设置中配对。", lineHeight = 23.sp)
        }
        item {
            Column {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("Wi-Fi", Modifier.weight(1f))
                    Switch(checked = state.policy.wifi, onCheckedChange = { onTransports(it, state.policy.bluetooth) }, modifier = Modifier.semantics { contentDescription = "Wi-Fi 连接通道" })
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("蓝牙", Modifier.weight(1f))
                    Switch(checked = state.policy.bluetooth, onCheckedChange = { onTransports(state.policy.wifi, it) }, modifier = Modifier.semantics { contentDescription = "蓝牙连接通道" })
                }
                Text("双开时优先连接 Wi-Fi，不可用时尝试蓝牙。开关只控制 LinkOS；切换中断的文件需重新发送。", style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            Text(state.message, lineHeight = 22.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onScan, enabled = state.loaded && !state.busy && (state.policy.wifi || state.policy.bluetooth)) { Text("扫码绑定") }
                if (state.connectedId != null || state.busy) TextButton(onClick = onDisconnect) { Text("断开连接") }
            }
        }
        item { Text("已绑定的电脑", fontWeight = FontWeight.SemiBold) }
        if (state.devices.isEmpty()) item { Text("还没有绑定电脑。附近发现的名称不会自动成为可信设备。", lineHeight = 22.sp) }
        items(state.devices, key = { it.deviceId }) { device ->
            var edit by rememberSaveable(device.deviceId) { mutableStateOf(false) }
            var address by rememberSaveable(device.endpoint) { mutableStateOf(device.endpoint) }
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(device.deviceName, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (state.connectedId == device.deviceId) "安全会话已连接 · " + if(state.activeEndpoint.startsWith("bt://")) "蓝牙" else "Wi-Fi" else "已绑定 · 未连接")
                    Text("身份 ${device.deviceId.take(16)}", fontSize = 12.sp)
                    Text(device.endpoint, fontSize = 12.sp)
                    if(device.alternateEndpoint.isNotEmpty()) Text(device.alternateEndpoint, fontSize = 12.sp)
                    if (edit) OutlinedTextField(address, { address = it }, label = { Text("电脑当前的连接地址") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onConnect(device, address) }, enabled = !state.busy && state.connectedId != device.deviceId && (state.policy.wifi || state.policy.bluetooth)) { Text("自动连接") }
                        TextButton(onClick = { onBluetooth(device) }, enabled = !state.busy && state.policy.bluetooth) { Text("设置蓝牙地址") }
                        TextButton(onClick = { edit = !edit }, enabled = !state.busy) { Text("更新地址") }
                        TextButton(onClick = { onRemove(device.deviceId) }, enabled = !state.busy) { Text("解除绑定") }
                    }
                }
            }
        }
        item {
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            Text("连接后在“聊天”中发送消息、图片和文件。灵动岛后台服务运行时，离开 LinkOS 可保持连接；关闭服务后离开会断开，已绑定记录会保留。", fontSize = 12.sp, lineHeight = 21.sp)
        }
        discoveryItems(discovery, onDiscover, onStopDiscovery, onSettings, hasPermissions)
    }
}
