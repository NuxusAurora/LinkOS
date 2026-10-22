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
                .putExtra("consent", it.data).putExtra("video",intent.getBooleanExtra("video",false))
                .putExtra("mute",intent.getBooleanExtra("mute",false)))
        } else { CaptureProbe.result = "consent rejected"; CaptureProbe.complete.countDown() }
        finish()
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (state == null) consent.launch(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent())
    }
}

class CaptureProbeService : Service() {
    private var display:android.hardware.display.VirtualDisplay?=null
    private var images:android.media.ImageReader?=null
    private var capture: PlaybackCapture? = null
    private var reader: Thread? = null
    private var muteLease:MediaMuteLease?=null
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
            if(intent.getBooleanExtra("video",false)) {
                val projection=capture!!.javaClass.getDeclaredField("projection").apply {isAccessible=true}.get(capture) as android.media.projection.MediaProjection
                images=android.media.ImageReader.newInstance(256,256,android.graphics.PixelFormat.RGBA_8888,2)
                display=projection.createVirtualDisplay("LinkOS combined capture probe",256,256,resources.configuration.densityDpi,android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,images!!.surface,null,main)
            }
            val input = capture!!.input
            val muteTest=intent.getBooleanExtra("mute",false)
            reader = Thread({
                try {
                    val pcm = ByteArray(7680)
                    val n = input.read(pcm, 0, pcm.size, AudioRecord.READ_BLOCKING)
                    check(n > 0 && n % 4 == 0 && input.sampleRate == 48000 && input.channelCount == 2)
                    val stamp=android.media.AudioTimestamp();var valid=false
                    repeat(20){if(input.getTimestamp(stamp,android.media.AudioTimestamp.TIMEBASE_MONOTONIC)==AudioRecord.SUCCESS)valid=true;Thread.sleep(10)}
                    var image:android.media.Image?=null
                    repeat(20){if(image==null){image=images?.acquireLatestImage();if(image==null)Thread.sleep(20)}}
                    val combined=if(display!=null){checkNotNull(image);check(valid);check(kotlin.math.abs(image!!.timestamp-stamp.nanoTime)<2_000_000_000L);";combined-monotonic"}else ""
                    var muteResult=""
                    if(muteTest) {
                        fun peak():Int {
                            var peak=0
                            repeat(25) {
                                val count=input.read(pcm,0,pcm.size,AudioRecord.READ_BLOCKING)
                                check(count>0)
                                for(offset in 0 until count-1 step 2) {
                                    val value=((pcm[offset].toInt() and 255) or (pcm[offset+1].toInt() shl 8)).toShort().toInt()
                                    peak=maxOf(peak,kotlin.math.abs(value))
                                }
                            }
                            return peak
                        }
                        val before=peak();check(before>100){"Synthetic source missing: $before"}
                        muteLease=MediaMuteLease.acquire(this)
                        check(getSystemService(android.media.AudioManager::class.java).isStreamMute(android.media.AudioManager.STREAM_MUSIC))
                        // Drain any pre-mute buffers before checking independent capture.
                        peak()
                        val after=peak();check(after>100){"Mute also silenced capture: $after"}
                        muteResult=";mute-capture:$before/$after"
                    }
                    image?.close();CaptureProbe.result = "stereo-pcm:$n$combined$muteResult"
                    main.post { capture?.revokeProjection() }
                } catch (e: Exception) { CaptureProbe.result = "failed:${e.javaClass.simpleName}:${e.message}"; main.post { stopSelf() } }
            }, "capture-probe-reader").apply { start() }
        } catch (e: Exception) { CaptureProbe.result = "failed:${e.javaClass.simpleName}"; stopSelf() }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        runCatching { capture?.input?.stop() }; reader?.join(1000)
        val input = capture?.input
        display?.release();display=null;images?.close();images=null
        capture?.close(); capture = null
        runCatching {muteLease?.close()};muteLease=null
        if (input?.state == AudioRecord.STATE_UNINITIALIZED) CaptureProbe.result += ";released"
        stopForeground(STOP_FOREGROUND_REMOVE); CaptureProbe.complete.countDown(); super.onDestroy()
    }
}
