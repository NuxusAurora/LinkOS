package dev.linkos.app.audio

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioRecord
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.linkos.app.R
import java.util.concurrent.CountDownLatch

/** Debug APK only. No peer, fake online state, persisted PCM, or release entry point. */
object CaptureProbe {
    @Volatile var result = ""
    @Volatile var complete = CountDownLatch(1)
    fun reset() { result = ""; complete = CountDownLatch(1) }
}

class CaptureProbeActivity : ComponentActivity() {
    private val consent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK && it.data != null) {
            ContextCompat.startForegroundService(this, Intent(this, CaptureProbeService::class.java)
                .putExtra("consent", it.data))
        } else { CaptureProbe.result = "consent rejected"; CaptureProbe.complete.countDown() }
        finish()
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (state == null) consent.launch(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent())
    }
}

class CaptureProbeService : Service() {
    private var capture: PlaybackCapture? = null
    private var reader: Thread? = null
    private val main = Handler(Looper.getMainLooper())
    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(NotificationChannel("capture-probe", "音频平台测试", NotificationManager.IMPORTANCE_LOW))
        startForeground(7502, NotificationCompat.Builder(this, "capture-probe").setSmallIcon(R.drawable.ic_linkos)
            .setContentTitle("音频平台测试").build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        try {
            @Suppress("DEPRECATION")
            val consent = if(Build.VERSION.SDK_INT>=33) intent!!.getParcelableExtra("consent", Intent::class.java)!! else intent!!.getParcelableExtra<Intent>("consent")!!
            capture = PlaybackCapture.open(this, consent) { CaptureProbe.result += ";revoked"; stopSelf() }
            val input = capture!!.input
            reader = Thread({
                try {
                    val pcm = ByteArray(7680)
                    val n = input.read(pcm, 0, pcm.size, AudioRecord.READ_BLOCKING)
                    check(n > 0 && n % 4 == 0 && input.sampleRate == 48000 && input.channelCount == 2)
                    CaptureProbe.result = "stereo-pcm:$n"
                    main.post { capture?.revokeProjection() }
                } catch (e: Exception) { CaptureProbe.result = "failed:${e.javaClass.simpleName}"; main.post { stopSelf() } }
            }, "capture-probe-reader").apply { start() }
        } catch (e: Exception) { CaptureProbe.result = "failed:${e.javaClass.simpleName}"; stopSelf() }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        runCatching { capture?.input?.stop() }; reader?.join(1000)
        val input = capture?.input
        capture?.close(); capture = null
        if (input?.state == AudioRecord.STATE_UNINITIALIZED) CaptureProbe.result += ";released"
        stopForeground(STOP_FOREGROUND_REMOVE); CaptureProbe.complete.countDown(); super.onDestroy()
    }
}
