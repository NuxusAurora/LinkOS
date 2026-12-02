package dev.linkos.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.linkos.core.PairingKeyProtocol
import dev.linkos.core.PairingState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PairingScreen(
    state: PairingState,
    onScan: () -> Unit,
    hasPermissions: Boolean,
    onKey: (String) -> Unit,
    onShowPairing: () -> Unit,
    onHidePairing: () -> Unit,
    onCancelBinding: () -> Unit
) {
    val canPair = !state.busy && state.loaded && (state.policy.wifi || state.policy.bluetooth)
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
    // Credentials stay out of saved state, preferences and trusted records.
    var keyDialog by remember { mutableStateOf(false) }
    var keyGeneration by remember { mutableIntStateOf(0) }
    // Reopening also replaces the draft: late IME/accessibility edits belong to the closed instance.
    var key by remember(keyGeneration) { mutableStateOf("") }
    var submitted by remember(keyGeneration) { mutableStateOf(false) }
    fun dismissKey() {
        if(submitted && state.busy) onCancelBinding()
        keyDialog = false; key = ""; submitted = false
    }
    LaunchedEffect(state.pairingRevision) {
        if(submitted && state.pairingRevision != 0) { keyDialog = false; key = ""; submitted = false }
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
                enabled = canPair && runCatching { PairingKeyProtocol.normalize(key) }.isSuccess) {
                Text(if(state.busy) "正在绑定…" else "绑定")
            }
        },
        dismissButton = { TextButton(onClick = ::dismissKey) { Text(if(submitted && state.busy) "取消绑定" else "取消") } }
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!state.loaded || state.message != "等待设备连接") {
            Text(state.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onScan, enabled = canPair, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("扫码绑定")
            }
            OutlinedButton(onClick = { keyGeneration++; keyDialog = true }, enabled = canPair,
                modifier = Modifier.heightIn(min = 48.dp)) { Text("输入配对码") }
            OutlinedButton(onClick = onShowPairing, enabled = canPair, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("显示二维码")
            }
        }
    }
}
