package dev.linkos.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.linkos.app.pairing.PairingViewModel
import dev.linkos.app.ui.PairingScreen
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.discovery.DiscoveryViewModel
import dev.linkos.app.ui.DiscoveryScreen
import dev.linkos.app.ui.TransferScreen
import dev.linkos.app.ui.TransferIsland
import dev.linkos.app.ui.ReceiveFileSheet
import androidx.compose.foundation.isSystemInDarkTheme

class MainActivity : ComponentActivity() {
    private val model: DiscoveryViewModel by viewModels()
    private val pairing: PairingViewModel by viewModels()
    private var pickingFile=false
    private val filePicker=registerForActivityResult(ActivityResultContracts.OpenDocument()) {uri ->
        pickingFile=false
        if(uri!=null) try {pairing.files.send(pairing.fileAccess.selected(uri))} catch(_:Exception) {pairing.files.message("无法读取所选文件，请重新选择")}
    }
    private val qrScan = registerForActivityResult(ScanContract()) { result ->
        result.contents?.let { pairing.controller.pair(it) }
    }
    private val permissions = arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    private var requested = false
    private var foreground = false
    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasPermissions()) { if (foreground) model.start() }
        else model.fail("未获得附近设备权限。点击“授权并扫描”重新授权；永久拒绝时可在应用设置中开启")
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requested = savedInstanceState?.getBoolean("permissionRequested") ?: false
        enableEdgeToEdge()
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            val pairingState by pairing.state.collectAsStateWithLifecycle()
            val transferState by pairing.files.state.collectAsStateWithLifecycle()
            var tab by rememberSaveable { mutableStateOf(2) }
            val dark=isSystemInDarkTheme()
            MaterialTheme(colorScheme = if(dark) darkColorScheme(primary=Color(0xff8bc2ff)) else lightColorScheme(primary = Color(0xff0066cc), background = Color.White, surface = Color.White,surfaceContainerLow=Color(0xfff5f5f7))) {
                Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background,contentColor=MaterialTheme.colorScheme.onBackground) {
                Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                    TransferIsland(transferState,onCancel=pairing.files::cancel)
                    Box(Modifier.weight(1f)) {
                        if (tab == 0) DiscoveryScreen(state, onScan = ::requestScan, onStop = model::stop,
                            onSettings = { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }, hasPermissions = hasPermissions())
                        else if(tab==1) PairingScreen(pairingState, onScan = {
                            qrScan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("扫描电脑 LinkOS 的绑定二维码").setBeepEnabled(false).setOrientationLocked(false))
                        }, onConnect = pairing.controller::resume, onDisconnect = pairing.controller::disconnect, onRemove = pairing.controller::remove)
                        else TransferScreen(pairingState,transferState,onPick={pickingFile=true;filePicker.launch(arrayOf("*/*"))},onConnect={pairing.controller.resume(it)},onPair={tab=1})
                    }
                    NavigationBar(containerColor=MaterialTheme.colorScheme.surface) {
                        listOf("附近","连接","互传").forEachIndexed {index,label -> NavigationBarItem(selected=tab==index,onClick={tab=index},icon={Text(listOf("◎","L","⇄")[index],style=MaterialTheme.typography.titleLarge)},label={Text(label)})}
                    }
                }
                }
                ReceiveFileSheet(transferState,onAccept=pairing.files::accept,onReject=pairing.files::reject)
            }
        }
    }
    override fun onStart() {
        super.onStart()
        foreground = true
        if (hasPermissions()) model.start()
        else if (!requested) requestScan()
    }
    override fun onStop() { foreground = false; model.stop(); if(!pickingFile) pairing.controller.disconnect(); super.onStop() }
    override fun onSaveInstanceState(outState: Bundle) { outState.putBoolean("permissionRequested", requested); super.onSaveInstanceState(outState) }

    private fun hasPermissions() = permissions.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
    private fun requestScan() {
        if (hasPermissions()) { model.start(); return }
        if (requested && permissions.any { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED && !shouldShowRequestPermissionRationale(it) }) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            return
        }
        requested = true
        permissionRequest.launch(permissions)
    }
}
