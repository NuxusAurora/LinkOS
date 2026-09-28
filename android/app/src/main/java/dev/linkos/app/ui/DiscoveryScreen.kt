package dev.linkos.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.linkos.core.*

private val Ink = Color(0xff1d1d1f)
private val Muted = Color(0xff62666e)
private val Blue = Color(0xff0066cc)
private val Canvas = Color(0xfff5f5f7)

@Composable
fun DiscoveryScreen(state: DiscoveryState, onScan: () -> Unit, onStop: () -> Unit, onSettings: () -> Unit, hasPermissions: Boolean) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Blue, surface = Color.White, background = Color.White, onSurface = Ink)) {
        Surface(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize().safeDrawingPadding(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("L", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.background(Ink, RoundedCornerShape(9.dp)).padding(horizontal = 13.dp, vertical = 7.dp))
                        Text("LinkOS", fontSize = 23.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
                        Spacer(Modifier.weight(1f))
                        Text("本地优先", fontSize = 11.sp, color = Muted)
                    }
                }
                item {
                    Spacer(Modifier.height(15.dp))
                    Text("你的电脑，就在附近。", fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    Text("在电脑上开启 LinkOS 广播，然后在这里查看它。", fontSize = 14.sp, lineHeight = 23.sp, color = Muted)
                }
                item {
                    Column(Modifier.fillMaxWidth().background(Canvas, RoundedCornerShape(12.dp)).padding(18.dp)) {
                        Text(if (state.scanning) "正在发现设备" else "附近设备", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(9.dp))
                        Text(state.message, fontSize = 13.sp, color = if (state.phase == ScanPhase.Error) Color(0xffa33126) else Muted, lineHeight = 21.sp)
                        Spacer(Modifier.height(15.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = if (state.scanning) onStop else onScan, shape = RoundedCornerShape(8.dp)) {
                                Text(if (state.scanning) "停止扫描" else if (hasPermissions) "重新扫描" else "授权并扫描")
                            }
                            TextButton(onClick = onSettings) { Text("蓝牙设置") }
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("发现的电脑", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Spacer(Modifier.weight(1f))
                        Text("${state.devices.size} 台", color = Muted, fontSize = 12.sp)
                    }
                }
                if (state.devices.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("还没有发现电脑", color = Muted, fontSize = 16.sp)
                            Spacer(Modifier.height(9.dp))
                            Text("确认电脑正在广播，并保持手机与电脑蓝牙开启。", color = Muted, fontSize = 12.sp, lineHeight = 21.sp)
                        }
                    }
                }
                items(state.devices, key = { it.id }) { device -> DeviceRow(device, state) }
                item {
                    HorizontalDivider(color = Color(0xffe8e8eb))
                    Spacer(Modifier.height(16.dp))
                    Text("发现 ≠ 已连接", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(7.dp))
                    Text("设备名称来自公开广播，尚未验证身份。信号强弱仅供参考，不代表物理距离。", fontSize = 12.sp, color = Muted, lineHeight = 21.sp)
                    Spacer(Modifier.height(18.dp))
                    Text("开发预览 · Sprint 1", fontSize = 11.sp, color = Muted)
                }
            }
        }
    }
}

@Composable
private fun DeviceRow(device: DiscoveredDevice, state: DiscoveryState) {
    val fresh = state.recentlySeen(device)
    OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = CardDefaults.outlinedCardColors(containerColor = Color.White)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(device.name, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(if (device.windowsVersion == 0) "Windows · 版本未知" else "Windows ${device.windowsVersion}", color = Muted, fontSize = 12.sp)
                }
                Text(if (!state.scanning) "上次扫描结果" else if (fresh) "最近发现" else "暂未发现", fontSize = 11.sp, color = if (fresh) Color(0xff267046) else Muted)
            }
            Spacer(Modifier.height(17.dp))
            Row(Modifier.fillMaxWidth()) {
                val signal = when (device.signal) { Signal.Strong -> "强"; Signal.Medium -> "中"; Signal.Weak -> "弱"; Signal.Unknown -> "未知" }
                Text("信号：$signal${device.rssi?.let { " · $it dBm" } ?: ""}", fontSize = 12.sp, color = Muted)
                Spacer(Modifier.weight(1f))
                Text(if (state.scanning) "${((state.nowMs - device.lastSeenMs).coerceAtLeast(0)) / 1000} 秒前" else "扫描已停止", fontSize = 11.sp, color = Muted)
            }
        }
    }
}
