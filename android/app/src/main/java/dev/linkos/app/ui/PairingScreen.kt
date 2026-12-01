package dev.linkos.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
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
    onSettings: () -> Unit, hasPermissions: Boolean, onKey: (String) -> Unit,
    ownName:String="我的手机",onOwnName:(String)->Unit={},onRename:(String,String)->Unit={_,_->},showConfiguration:Boolean=true,
    onTransport:(TrustedComputer,Boolean)->Unit={_,_->},onUsb:(TrustedComputer)->Unit={},onShowPairing:()->Unit={},onHidePairing:()->Unit={},onShowBluetoothPairing:()->Unit={},speedPanel:@Composable ()->Unit={}) {
    if (state.pairingQr.isNotEmpty()) {
        val hint = if (!state.bluetoothPairingQr) "同一 Wi-Fi 下也可输入配对码 ${state.peerCode}" else when {
            !state.policy.bluetooth -> "连接前请开启 LinkOS 蓝牙通道"
            !hasPermissions -> "连接前请允许 LinkOS 使用附近设备"
            !state.localBluetoothReady -> "请开启系统蓝牙，并在系统设置中配对两台设备"
            else -> "两台设备在系统蓝牙中配对后，用另一台设备扫码"
        }
        PeerPairingDialog(state.pairingQr, onHidePairing, hint, state.bluetoothPairingQr)
    }
    DisposableEffect(Unit){onDispose(onHidePairing)}
    var settings by rememberSaveable { mutableStateOf(false) }
    var removing by remember {mutableStateOf<String?>(null)}
    state.devices.firstOrNull{it.deviceId==removing}?.let {device->
        AlertDialog(onDismissRequest={removing=null},title={Text("解除绑定")},text={Text(device.deviceName)},
            confirmButton={TextButton(enabled=!state.busy,onClick={removing=null;onRemove(device.deviceId)}){Text("解除绑定",color=MaterialTheme.colorScheme.error)}},
            dismissButton={TextButton(onClick={removing=null}){Text("取消")}})
    }
    // Credentials stay out of saved state, preferences and trusted records.
    var keyDialog by remember { mutableStateOf(false) }
    var keyGeneration by remember { mutableIntStateOf(0) }
    // Reopening also replaces the draft: late IME/accessibility edits belong to the closed instance.
    var key by remember(keyGeneration) { mutableStateOf("") }
    var submitted by remember(keyGeneration) { mutableStateOf(false) }
    fun dismissKey() {
        if(submitted && state.busy) onDisconnect()
        keyDialog = false; key = ""; submitted = false
    }
    LaunchedEffect(state.connectedId) {
        if(submitted && state.connectedId != null) { keyDialog = false; key = ""; submitted = false }
    }
    if(keyDialog) AlertDialog(
        onDismissRequest = ::dismissKey,
        title = { Text("输入配对码") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("输入对方电脑或安卓设备显示的配对码。两端需在同一 Wi-Fi；使用蓝牙需先在系统中配对。")
                OutlinedTextField(key, { if(it.length <= 5 && it.all { c -> c in '0'..'9' }) key = it }, label = { Text("5 位配对码") },
                    supportingText = { Text("120 秒内有效，包含开头的 0") },
                    singleLine = true, enabled = !state.busy,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "电脑配对码" })
                if(submitted) Text(state.message, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(onClick = { submitted = true; onKey(key) },
                enabled = !state.busy && runCatching { PairingKeyProtocol.normalize(key) }.isSuccess && state.loaded && (state.policy.wifi || state.policy.bluetooth)) {
                Text(if(state.busy) "正在绑定…" else "绑定")
            }
        },
        dismissButton = { TextButton(onClick = ::dismissKey) { Text(if(submitted && state.busy) "取消绑定" else "取消") } }
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if(showConfiguration)item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("连接", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { settings = !settings }) { Text(if(settings) "收起设置" else "连接设置") }
            }
        }
        item {
            if(state.devices.isNotEmpty() || !state.loaded || state.message != "等待设备连接")
                Text(state.message, style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onScan, enabled = !state.busy && state.loaded && (state.policy.wifi || state.policy.bluetooth)) { Text("扫码绑定") }
                OutlinedButton(onClick = { keyGeneration++; keyDialog = true }, enabled = !state.busy && state.loaded && (state.policy.wifi || state.policy.bluetooth)) { Text("输入配对码") }
                OutlinedButton(onClick=onShowPairing,enabled=!state.busy && state.loaded && state.policy.wifi){Text("显示二维码")}
                OutlinedButton(onClick=onShowBluetoothPairing, enabled=state.loaded) { Text("蓝牙二维码") }
                if(state.devices.isNotEmpty()) TextButton(onClick = if(state.automaticPaused) onAutomatic else onDisconnect) {
                    Text(if(state.automaticPaused) "恢复自动连接" else "暂停连接")
                }
            }
        }
        if(state.devices.isEmpty()) item { Text("未绑定设备", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(state.devices, key = { it.deviceId }) { device ->
            var details by rememberSaveable(device.deviceId) { mutableStateOf(false) }
            var troubleshooting by rememberSaveable(device.deviceId) { mutableStateOf(false) }
            var address by rememberSaveable(device.endpoint) { mutableStateOf(device.endpoint) }
            var name by rememberSaveable(device.deviceId,device.deviceName) {mutableStateOf(device.deviceName)}
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(device.deviceName, style = MaterialTheme.typography.titleMedium)
                        Text(if(state.connectedId == device.deviceId) "已连接 · " + if(state.activeEndpoint.startsWith("bt://")) "蓝牙" else "Wi-Fi" else "未连接",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { details = !details }, modifier = Modifier.semantics { contentDescription = "${device.deviceName} 设备详情" }) { Text(if(details) "收起" else "详情") }
                }
                ConnectionTransportRow(state,device,{onConnect(device,device.endpoint)},onTransport,onUsb=onUsb,
                    reconnectEnabled=!state.busy && (state.policy.wifi || state.policy.bluetooth))
                if(state.connectedId==device.deviceId) speedPanel()
                if(details) {
                    OutlinedTextField(name,{name=it},label={Text("设备名称")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!state.busy,
                        isError=!PairingProtocol.validName(name),supportingText={Text(if(PairingProtocol.validName(name))"仅更改本机显示名称" else "请输入较短的单行名称")})
                    TextButton(onClick={onRename(device.deviceId,name)},enabled=!state.busy && name!=device.deviceName && PairingProtocol.validName(name)){Text("保存名称")}
                    TextButton(onClick={troubleshooting=!troubleshooting}){Text(if(troubleshooting)"收起故障排查" else "连接故障排查")}
                    if(troubleshooting) {
                        Text("身份 ${device.deviceId.take(16)}",style=MaterialTheme.typography.bodySmall)
                        OutlinedTextField(address,{address=it},label={Text("连接地址")},singleLine=true,modifier=Modifier.fillMaxWidth())
                        if(device.alternateEndpoint.isNotEmpty())Text(device.alternateEndpoint,style=MaterialTheme.typography.bodySmall)
                        FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick={onConnect(device,address)},enabled=!state.busy && (state.policy.wifi || state.policy.bluetooth)){Text("使用此地址连接")}
                            TextButton(onClick={onBluetooth(device)},enabled=!state.busy && state.policy.bluetooth){Text("选择已配对的蓝牙电脑")}
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { removing=device.deviceId }, enabled = !state.busy) { Text("解除绑定",color=MaterialTheme.colorScheme.error) }
                    }
                }
                HorizontalDivider(Modifier.padding(top = 12.dp))
            }
        }
        if(settings && showConfiguration) item {
            var name by rememberSaveable(ownName){mutableStateOf(ownName)}
            Column {
                OutlinedTextField(name,{name=it},label={Text("手机名称")},singleLine=true,modifier=Modifier.fillMaxWidth().semantics {contentDescription="手机名称输入"},enabled=!state.busy,
                    isError=!PairingProtocol.validName(name),supportingText={Text(if(PairingProtocol.validName(name))"用于对端显示，下次连接时同步" else "请输入较短的单行名称")})
                TextButton(onClick={onOwnName(name)},enabled=!state.busy && name!=ownName && PairingProtocol.validName(name)){Text("保存手机名称")}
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
