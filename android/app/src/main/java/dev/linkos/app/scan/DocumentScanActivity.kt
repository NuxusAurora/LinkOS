package dev.linkos.app.scan

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication
import dev.linkos.app.peripherals.CaptureService
import dev.linkos.app.ui.PhoneTheme

class DocumentScanActivity : ComponentActivity() {
    private val model: ScanViewModel by viewModels()
    private val runtime get() = (application as LinkApplication).runtime
    private val picture = registerForActivityResult(object : ActivityResultContracts.TakePicture() {
        override fun createIntent(context: Context, input: Uri) = super.createIntent(context, input).apply {
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri("scan", input)
        }
    }) { success -> revoke(); model.cameraResult(success) }
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) capture() else model.error("相机权限未开启，可在系统设置中允许后重试")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        runtime.foregroundStarted(this, true)
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            val transfer by runtime.files.state.collectAsStateWithLifecycle()
            androidx.compose.runtime.LaunchedEffect(Unit) {
                if (savedInstanceState == null && intent.getBooleanExtra("capture", false)) {
                    intent.removeExtra("capture")
                    if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) capture()
                    else permission.launch(Manifest.permission.CAMERA)
                }
            }
            PhoneTheme {
                DocumentScanScreen(state, transfer.deviceName.takeIf { transfer.connectedId != null }, transfer.active,
                    onBack = ::finish, onCapture = {
                        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) capture()
                        else permission.launch(Manifest.permission.CAMERA)
                    }, onOriginal = model::selectOriginal,
                    onEdit = model::edit, onMove = model::move, onReset = model::resetDraft,
                    onCancel = model::cancelEdit, onApply = model::applyDraft, onEnhance = model::toggleEnhance,
                    onSend = {
                        val peer = runtime.files.state.value.connectedId
                        model.send(deliver = { file ->
                            check(peer != null && runtime.files.state.value.connectedId == peer) { "电脑连接已变化，请重新确认后发送" }
                            runtime.files.send(file)
                        }, onQueued = ::finish)
                    })
            }
        }
    }

    private fun capture() {
        if (CaptureService.preview.value.camera) { model.error("请先停止共享摄像头，再扫描文件"); return }
        try {
            val file = model.prepareCamera()
            picture.launch(FileProvider.getUriForFile(this, "$packageName.photo", file))
        } catch (_: Exception) {
            revoke(); model.cameraResult(false); model.error("无法打开系统相机，请检查权限或相机应用")
        }
    }

    private fun revoke() {
        runCatching {
            revokeUriPermission(FileProvider.getUriForFile(this, "$packageName.photo", model.source),
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) revoke()
        runtime.foregroundStarted(this, false)
        super.onDestroy()
    }
}
