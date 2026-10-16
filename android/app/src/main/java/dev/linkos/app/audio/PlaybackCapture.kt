package dev.linkos.app.audio

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicBoolean

/** A single-use system token and its media-only recorder. Close after stopping the reader. */
class PlaybackCapture private constructor(
    private val projection: MediaProjection,
    private val ended: () -> Unit
) : AutoCloseable {
    private val closed = AtomicBoolean(false)
    lateinit var input: AudioRecord
        private set

    init {
        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { if (!closed.get()) ended() }
        }, Handler(Looper.getMainLooper()))
    }

    private fun initialize() {
        val config = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .excludeUid(android.os.Process.myUid()).build()
        val format = AudioFormat.Builder().setSampleRate(48000)
            .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()
        @Suppress("MissingPermission")
        val recorder = AudioRecord.Builder().setAudioFormat(format)
            .setAudioPlaybackCaptureConfig(config)
            .setBufferSizeInBytes(maxOf(15360, AudioRecord.getMinBufferSize(
                48000, AudioFormat.CHANNEL_IN_STEREO, AudioFormat.ENCODING_PCM_16BIT))).build()
        input = recorder
        check(recorder.state == AudioRecord.STATE_INITIALIZED)
        recorder.startRecording()
        check(recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING)
    }

    internal fun revokeProjection() { projection.stop() }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        if (::input.isInitialized) { runCatching { input.stop() }; input.release() }
        projection.stop()
    }

    companion object {
        fun open(context: Context, consent: Intent, ended: () -> Unit): PlaybackCapture {
            val projection = context.getSystemService(MediaProjectionManager::class.java)
                .getMediaProjection(Activity.RESULT_OK, consent)
            val owner = PlaybackCapture(checkNotNull(projection), ended)
            try { owner.initialize(); return owner } catch (e: Exception) { owner.close(); throw e }
        }
    }
}
