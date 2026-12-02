package dev.linkos.app.audio

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import dev.linkos.app.LinkApplication
import dev.linkos.app.LinkRuntime

/** No LinkOS page. Only the Android permission and playback-capture confirmation appear. */
class AudioShareConsentActivity : ComponentActivity() {
    private val runtime get() = (application as LinkApplication).runtime
    private var pending = ""
    private var consumed = false
    private val meshSession get() = intent.getStringExtra("meshSession")
    private val meshSink get() = intent.getStringExtra("meshSink").orEmpty()

    private fun currentRequest(): Boolean {
        val mesh = meshSession
        return if(mesh != null) runtime.meshAudio.capturePending(mesh, meshSink)
        else runtime.audio.current(pending)
    }

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) requestProjection() else fail("请允许音频权限后重试")
    }
    private val projection = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = pending
        pending = ""
        val mesh = meshSession
        if(mesh != null) {
            if(runtime.meshAudio.capturePending(mesh, meshSink)) {
                runtime.meshAudio.captureResult(mesh, meshSink, result.resultCode, result.data)
            }
            finish()
            return@registerForActivityResult
        }
        if (result.resultCode != Activity.RESULT_OK || result.data == null) {
            runtime.audio.stop(id)
        } else if (runtime.audio.current(id)) {
            val service = Intent(this, AudioShareService::class.java).putExtra("id", id)
                .putExtra("result", result.resultCode).putExtra("consent", result.data)
            runCatching { ContextCompat.startForegroundService(this, service) }
                .onFailure { runtime.audio.fail(id, "系统未允许开始共享，请重试") }
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pending = savedInstanceState?.getString("audioRequest").orEmpty()
        consumed = savedInstanceState?.getBoolean("consumed") == true
    }

    override fun onStart() {
        super.onStart()
        runtime.foregroundStarted(this, true)
    }

    override fun onResume() {
        super.onResume()
        if (consumed) return
        consumed = true
        val mesh = meshSession
        if(mesh != null) {
            if(!runtime.meshAudio.capturePending(mesh,meshSink)) {finish();return}
            pending = mesh
            if(checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) requestProjection()
            else permission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if(runtime.meshAudio.state.value.enabled){finish();return}
        val row = runtime.audio.state.value
        val peer = row.peer
        if (peer == null || peer != intent.getStringExtra("peer") || !row.wifi || row.active) {
            finish()
            return
        }
        val automatic = intent.hasExtra("autoRoute")
        if (automatic && (!runtime.automaticAudio.enabled.value || runtime.meshAudio.supports(runtime.meshAudio.localId()) || row.route != intent.getStringExtra("autoRoute"))) {
            finish()
            return
        }
        runCatching {
            if (automatic && intent.getStringExtra("autoAnchor") == "phone") {
                check(row.computerCapture)
                startPhoneHeadphones(this, runtime, peer, intent.getIntExtra("autoHeadphone", -1))
                finish()
            } else {
                check(!automatic || row.computerHeadphones)
                check(!runtime.screenVideo.state.value.active && !runtime.screen.state.value.active) { "请先结束投屏" }
                pending = runtime.audio.prepare("computer")
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) requestProjection()
                else permission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }.onFailure { fail(it.message ?: "无法开始声音共享") }
    }

    private fun requestProjection() {
        if (!currentRequest()) { finish(); return }
        val manager = getSystemService(MediaProjectionManager::class.java)
        runCatching {
            val request = if (Build.VERSION.SDK_INT >= 34) {
                manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
            } else manager.createScreenCaptureIntent()
            projection.launch(request)
        }.onFailure { fail("无法申请系统声音共享") }
    }

    private fun fail(detail: String) {
        val mesh = meshSession
        if(mesh != null) {
            if(runtime.meshAudio.capturePending(mesh,meshSink))runtime.meshAudio.captureResult(mesh,meshSink,Activity.RESULT_CANCELED,null)
        }else if (pending.isNotEmpty()) runtime.audio.fail(pending, detail)
        pending = ""
        Toast.makeText(this, detail, Toast.LENGTH_SHORT).show()
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("audioRequest", pending)
        outState.putBoolean("consumed", consumed)
        super.onSaveInstanceState(outState)
    }

    override fun onStop() {
        runtime.foregroundStarted(this, false)
        super.onStop()
    }

    override fun onDestroy() {
        if (isFinishing && pending.isNotEmpty()) {
            val mesh = meshSession
            if (mesh == null) runtime.audio.stop(pending)
            else if(runtime.meshAudio.capturePending(mesh,meshSink))runtime.meshAudio.captureResult(mesh,meshSink,Activity.RESULT_CANCELED,null)
        }
        runtime.foregroundStarted(this, false)
        super.onDestroy()
    }

    companion object {
        fun meshIntent(context: Context, sessionId: String, sinkId: String) =
            Intent(context, AudioShareConsentActivity::class.java).putExtra("meshSession",sessionId).putExtra("meshSink",sinkId)

        fun intent(context: Context, peer: String) =
            Intent(context, AudioShareConsentActivity::class.java).putExtra("peer", peer)
    }
}

internal fun startPhoneHeadphones(context: Context, runtime: LinkRuntime, peer: String, headphone: Int) {
    val row = runtime.audio.state.value
    check(!runtime.meshAudio.state.value.enabled) { "已开启组网耳机" }
    check(row.peer == peer && row.wifi) { "设备已断开" }
    check(AudioShareService.headphones(context).any { it.id == headphone }) { "请选择已连接的耳机" }
    val id = runtime.audio.prepare("phone")
    try {
        runtime.automaticAudio.rememberHeadphone(headphone)
        ContextCompat.startForegroundService(context, Intent(context, AudioShareService::class.java)
            .putExtra("id", id).putExtra("headphone", headphone))
    } catch (error: Exception) {
        runtime.audio.fail(id, "系统未允许开始共享，请重试")
        throw error
    }
}
