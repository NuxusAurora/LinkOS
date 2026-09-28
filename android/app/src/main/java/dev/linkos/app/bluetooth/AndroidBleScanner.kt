package dev.linkos.app.bluetooth

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import dev.linkos.core.DiscoveryPacket
import dev.linkos.core.ScanSource

/** The only module that knows Android BLE. Each start owns its callback and receiver. */
class AndroidBleScanner(private val context: Context) : ScanSource {
    private var scanner: BluetoothLeScanner? = null
    private var callback: ScanCallback? = null
    private var receiver: BroadcastReceiver? = null

    override fun start(onPacket: (ByteArray, Int) -> Unit, onError: (String) -> Unit) {
        stop()
        check(ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) { "需要附近设备权限，请授权后重试" }
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            ?: error("此设备没有可用的蓝牙适配器")
        check(adapter.isEnabled) { "蓝牙已关闭，请打开蓝牙后重新扫描" }
        val platformScanner = adapter.bluetoothLeScanner ?: error("无法使用 BLE 扫描，请检查蓝牙状态")
        scanner = platformScanner
        val scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                result.scanRecord?.getManufacturerSpecificData(DiscoveryPacket.COMPANY_ID)?.let { onPacket(it, result.rssi) }
            }
            override fun onBatchScanResults(results: MutableList<ScanResult>) { results.forEach { onScanResult(0, it) } }
            override fun onScanFailed(errorCode: Int) {
                onError(when (errorCode) {
                    SCAN_FAILED_ALREADY_STARTED -> "系统报告扫描已在运行，请停止后重试"
                    SCAN_FAILED_APPLICATION_REGISTRATION_FAILED -> "蓝牙扫描注册失败，请重新打开蓝牙"
                    SCAN_FAILED_FEATURE_UNSUPPORTED -> "此设备不支持请求的 BLE 扫描模式"
                    6 -> "系统限制了频繁扫描，请等待 30 秒后重试"
                    else -> "蓝牙扫描失败（代码 $errorCode），请检查蓝牙设置"
                })
            }
        }
        callback = scanCallback
        val radioReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED &&
                    intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR) != BluetoothAdapter.STATE_ON) {
                    onError("蓝牙已关闭或正在切换，请打开蓝牙后重新扫描")
                }
            }
        }
        ContextCompat.registerReceiver(context, radioReceiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED), ContextCompat.RECEIVER_EXPORTED)
        receiver = radioReceiver
        val filter = ScanFilter.Builder().setManufacturerData(DiscoveryPacket.COMPANY_ID, DiscoveryPacket.PREFIX).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).setReportDelay(0).build()
        platformScanner.startScan(listOf(filter), settings, scanCallback)
    }

    override fun stop() {
        val previous = callback
        val previousScanner = scanner
        callback = null
        scanner = null
        receiver?.let { context.unregisterReceiver(it) }
        receiver = null
        // If permission was revoked, Android denies stopScan. Do not crash cleanup.
        if (previous != null && ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED) {
            previousScanner?.stopScan(previous)
        }
    }
}
