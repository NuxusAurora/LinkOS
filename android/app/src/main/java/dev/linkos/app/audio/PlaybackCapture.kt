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
    private var recorder:PlaybackRecorder?=null

    init {
        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { if (!closed.get()) ended() }
        }, Handler(Looper.getMainLooper()))
    }

    private fun initialize() {
        recorder=PlaybackRecorder.open(projection)
        input=recorder!!.input
    }

    internal fun revokeProjection() { projection.stop() }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        recorder?.close();recorder=null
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
