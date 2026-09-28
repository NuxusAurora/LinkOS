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
import androidx.activity.SystemBarStyle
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

class MainActivity : ComponentActivity() {
    private val model: DiscoveryViewModel by viewModels()
    private val pairing: PairingViewModel by viewModels()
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
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            val pairingState by pairing.state.collectAsStateWithLifecycle()
            var tab by rememberSaveable { mutableStateOf(0) }
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xff0066cc), background = Color.White, surface = Color.White)) {
                Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                    PrimaryTabRow(selectedTabIndex = tab) {
                        Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("附近发现") })
                        Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("安全连接") })
                    }
                    Box(Modifier.weight(1f)) {
                        if (tab == 0) DiscoveryScreen(state, onScan = ::requestScan, onStop = model::stop,
                            onSettings = { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }, hasPermissions = hasPermissions())
                        else PairingScreen(pairingState, onScan = {
                            qrScan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("扫描电脑 LinkOS 的绑定二维码").setBeepEnabled(false).setOrientationLocked(false))
                        }, onConnect = pairing.controller::resume, onDisconnect = pairing.controller::disconnect, onRemove = pairing.controller::remove)
                    }
                }
            }
        }
    }
    override fun onStart() {
        super.onStart()
        foreground = true
        if (hasPermissions()) model.start()
        else if (!requested) requestScan()
    }
    override fun onStop() { foreground = false; model.stop(); pairing.controller.disconnect(); super.onStop() }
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
