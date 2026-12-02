package dev.linkos.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.linkos.core.PairingProtocol
import dev.linkos.core.PairingState
import dev.linkos.core.TrustedComputer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun DeviceManagementScreen(
    state: PairingState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onPause: () -> Unit,
    onContinue: () -> Unit,
    onJoin: (TrustedComputer) -> Unit,
    onConnect: (TrustedComputer, String) -> Unit,
    onTransport: (TrustedComputer, Boolean) -> Unit,
    onUsb: (TrustedComputer) -> Unit,
    onBluetooth: (TrustedComputer) -> Unit,
    onRename: (String, String) -> Unit,
    onRemove: (String) -> Unit,
    onConnectionSettings: () -> Unit,
    disconnectTimes: Map<String,Long> = emptyMap(),
    transferPanel: @Composable ColumnScope.() -> Unit
) {
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    var help by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        PhoneHeader("设备管理", back = onBack, prominent = true, action = {
            Button(onClick = onAdd, shape = RoundedCornerShape(14.dp), modifier = Modifier.heightIn(min = 48.dp),
                colors = phoneActionButtonColors()) {
                Text("＋ 添加设备")
            }
        })
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                val wifiReady = state.policy.wifi && state.localEndpoint.isNotEmpty()
                val bluetoothReady = state.policy.bluetooth && state.localBluetoothReady
                val localOnline = !state.automaticPaused && (wifiReady || bluetoothReady)
                val local = when {
                    state.automaticPaused -> "本机 · 连接已暂停"
                    wifiReady -> "本机 · Wi-Fi 已连接"
                    bluetoothReady -> "本机 · 蓝牙已就绪"
                    else -> "本机 · 通道未就绪"
                }
                ManagementStatus(local,localOnline,Modifier.padding(start=4.dp,top=4.dp))
                if (state.message != "等待设备连接" && (state.busy || (state.onlineIds.isEmpty() && state.devices.isNotEmpty()))) {
                    Text(state.message, Modifier.padding(start = 4.dp, top = 8.dp), style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant)
                }
            }
            item { PhoneSection("我的设备 · ${state.devices.size}") }
            if (state.devices.isEmpty()) item { Text("未绑定设备", Modifier.padding(horizontal = 4.dp), color = colors.onSurfaceVariant) }
            if(state.devices.isNotEmpty())item {
                val ordered=state.devices.sortedBy { it.deviceId !in state.onlineIds }
                Surface(shape=DeviceListShape,color=colors.surface) {
                    Column(Modifier.fillMaxWidth().padding(horizontal=14.dp)) {
                        ordered.forEachIndexed { index,device ->
                            key(device.deviceId) {
                                if(index>0)HorizontalDivider(color=colors.outlineVariant.copy(alpha=0.5f))
                                val endpoint=if(state.connectedId==device.deviceId)state.activeEndpoint else state.meshEndpoints[device.deviceId]
                                val online=device.deviceId in state.onlineIds
                                val status=if(online) {
                                    endpoint?.takeIf {it.isNotBlank()}?.let {"已连接 · " + dev.linkos.core.UsbTransport.label(it)} ?: "已连接"
                                }else disconnectTimes[device.deviceId]?.let(::deviceDisconnectTime)?.let {"$it 断开"} ?: "已断开"
                                Row(Modifier.fillMaxWidth().heightIn(min=74.dp),
                                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                                    Row(Modifier.weight(1f).clickable {detailId=device.deviceId}
                                        .semantics {contentDescription="${device.deviceName} 设备详情"}
                                        .heightIn(min=74.dp).padding(vertical=9.dp),
                                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                                        Surface(Modifier.size(40.dp), shape=RoundedCornerShape(10.dp),
                                            color=colors.surfaceContainerLow,contentColor=if(online) colors.onSurface else colors.onSurfaceVariant){
                                            Box(contentAlignment=Alignment.Center){PhoneSymbol(if(state.isMobile(device.deviceId)) "phone" else "device")}
                                        }
                                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                                            Text(device.deviceName,style=MaterialTheme.typography.titleMedium)
                                            ManagementStatus(status,online,tintText=online)
                                        }
                                        if(online)PhoneSymbol("next",Modifier.size(18.dp))
                                    }
                                    if(!online){
                                        OutlinedButton(onClick={onJoin(device)},enabled=!state.busy && state.loaded && (state.policy.wifi || state.policy.bluetooth),
                                            shape=RoundedCornerShape(50),border=BorderStroke(1.dp,if(state.busy)colors.outlineVariant else phoneActionBlue()),
                                            colors=ButtonDefaults.outlinedButtonColors(contentColor=phoneActionBlue()),
                                            contentPadding=PaddingValues(horizontal=12.dp)) {Text("重新连接")}
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                TextButton(onClick=if(state.automaticPaused)onContinue else onPause,modifier=Modifier.heightIn(min=48.dp)){
                    Text(if(state.automaticPaused)"恢复连接" else "暂停连接")
                }
            }
            item {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    Text("没有找到设备？", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { help = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("查看连接帮助") }
                }
            }
            item {
                PhoneSection("传输")
                PhoneGroup(transferPanel)
            }
        }
    }
    if (help) AlertDialog(onDismissRequest = { help = false }, title = { Text("连接帮助") },
        text = { Text("Wi-Fi 连接需要两端网络可达。使用蓝牙时，请先在系统设置中配对并允许附近设备权限。未绑定的设备可以扫码或输入配对码。") },
        confirmButton = { TextButton(onClick = { help = false; onConnectionSettings() }) { Text("连接方式") } },
        dismissButton = { TextButton(onClick = { help = false }) { Text("关闭") } })

    val selected = state.devices.firstOrNull { it.deviceId == detailId }
    if (selected != null) key(selected.deviceId) {
        var name by rememberSaveable(selected.deviceName) { mutableStateOf(selected.deviceName) }
        var address by rememberSaveable(selected.endpoint) { mutableStateOf(selected.endpoint) }
        var troubleshooting by rememberSaveable { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { detailId = null }, title = { Text(selected.deviceName) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DeviceStatus(deviceConnectionLabel(state, selected.deviceId), selected.deviceId in state.onlineIds)
                if(selected.deviceId==state.connectedId)ConnectionTransportPicker(state,selected,onTransport,onUsb=onUsb)
                if (selected.deviceId != state.connectedId) {
                    TextButton(enabled = !state.busy, onClick = {
                        detailId = null
                        onConnect(selected, selected.endpoint)
                    }) { Text("设为当前设备") }
                }
                OutlinedTextField(name, { name = it }, label = { Text("设备名称") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    isError = !PairingProtocol.validName(name))
                TextButton(enabled = !state.busy && name != selected.deviceName && PairingProtocol.validName(name),
                    onClick = { onRename(selected.deviceId, name) }) { Text("保存名称") }
                TextButton(onClick = { troubleshooting = !troubleshooting }) {
                    Text(if (troubleshooting) "收起故障排查" else "连接故障排查")
                }
                if (troubleshooting) {
                    Text("身份 ${selected.deviceId.take(16)}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(address, { address = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        label = { Text("连接地址") })
                    if (selected.alternateEndpoint.isNotEmpty()) Text(selected.alternateEndpoint, style = MaterialTheme.typography.bodySmall)
                    TextButton(enabled = !state.busy, onClick = { onConnect(selected, address) }) { Text("使用此地址连接") }
                    if (selected.deviceId != state.connectedId) {
                        ConnectionTransportPicker(state, selected, onTransport, onUsb = onUsb)
                    }
                    TextButton(enabled = !state.busy && state.policy.bluetooth, onClick = { onBluetooth(selected) }) {
                        Text("选择已配对的蓝牙设备")
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { detailId = null }) { Text("关闭") } },
            dismissButton = { TextButton(onClick = { detailId = null; removing = selected.deviceId }, enabled = !state.busy) {
                Text("解除绑定", color = colors.error)
            } })
    }
    state.devices.firstOrNull { it.deviceId == removing }?.let { device ->
        AlertDialog(onDismissRequest = { removing = null }, title = { Text("解除绑定") }, text = { Text(device.deviceName) },
            confirmButton = { TextButton(onClick = { removing = null; onRemove(device.deviceId) }, enabled = !state.busy) {
                Text("解除绑定", color = colors.error)
            } }, dismissButton = { TextButton(onClick = { removing = null }) { Text("取消") } })
    }
}

internal fun deviceDisconnectTime(seconds: Long): String? {
    if (seconds !in 1..253_402_300_799L) return null
    val time = Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault())
    val today = LocalDate.now()
    return when (time.toLocalDate()) {
        today -> time.format(DateTimeFormatter.ofPattern("HH:mm"))
        today.minusDays(1) -> "昨天 " + time.format(DateTimeFormatter.ofPattern("HH:mm"))
        else -> time.format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))
    }
}

@Composable private fun ManagementStatus(text:String,online:Boolean,modifier:Modifier=Modifier,tintText:Boolean=false){
    val subdued=MaterialTheme.colorScheme.onSurfaceVariant
    val dot=if(online) {if(isSystemInDarkTheme()) Color(0xff83c8a2) else Color(0xff387553)} else subdued
    Row(modifier,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
        Canvas(Modifier.size(8.dp)){
            if(online)drawCircle(dot) else drawCircle(dot,radius=size.minDimension/2-0.6.dp.toPx(),style=Stroke(1.2.dp.toPx()))
        }
        Text(text,style=MaterialTheme.typography.bodyMedium,color=if(tintText)dot else subdued)
    }
}

/** Each half-corner starts or ends tangent to the flat side with zero curvature. */
private object DeviceListShape:Shape {
    override fun createOutline(size:Size,layoutDirection:LayoutDirection,density:Density):Outline {
        val r=minOf(with(density){21.dp.toPx()},size.minDimension/2)
        val w=size.width
        val h=size.height
        val path=Path().apply {
            fun corner(x:Float,y:Float,tx:Float,ty:Float,nx:Float,ny:Float) {
                fun px(t:Float,n:Float)=x+r*(tx*t+nx*n)
                fun py(t:Float,n:Float)=y+r*(ty*t+ny*n)
                cubicTo(px(.42f,0f),py(.42f,0f),px(.68f,0f),py(.68f,0f),px(.84f,.16f),py(.84f,.16f))
                cubicTo(px(1f,.32f),py(1f,.32f),px(1f,.58f),py(1f,.58f),px(1f,1f),py(1f,1f))
            }
            moveTo(r,0f);lineTo(w-r,0f);corner(w-r,0f,1f,0f,0f,1f)
            lineTo(w,h-r);corner(w,h-r,0f,1f,-1f,0f)
            lineTo(r,h);corner(r,h,-1f,0f,0f,-1f)
            lineTo(0f,r);corner(0f,r,0f,-1f,1f,0f);close()
        }
        return Outline.Generic(path)
    }
}
