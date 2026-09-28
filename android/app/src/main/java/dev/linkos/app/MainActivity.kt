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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.discovery.DiscoveryViewModel
import dev.linkos.app.ui.DiscoveryScreen

class MainActivity : ComponentActivity() {
    private val model: DiscoveryViewModel by viewModels()
    private val permissions = arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    private var requested = false
    private var foreground = false
    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasPermissions()) { if (foreground) model.start() }
        else model.fail("未获得附近设备权限。点击“授权并扫描”重新授权；永久拒绝时可在应用设置中开启")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requested = savedInstanceState?.getBoolean("permissionRequested") ?: false
        enableEdgeToEdge()
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            DiscoveryScreen(state, onScan = ::requestScan, onStop = model::stop,
                onSettings = { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
                hasPermissions = hasPermissions())
        }
    }
    override fun onStart() {
        super.onStart()
        foreground = true
        if (hasPermissions()) model.start()
        else if (!requested) requestScan()
    }
    override fun onStop() { foreground = false; model.stop(); super.onStop() }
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
