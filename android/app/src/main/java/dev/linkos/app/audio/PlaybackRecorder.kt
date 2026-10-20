package dev.linkos.app.audio

import android.media.*
import android.media.projection.MediaProjection
import java.util.concurrent.atomic.AtomicBoolean

/** Borrows a live projection. Closing this recorder never revokes its owner's video. */
class PlaybackRecorder private constructor(val input:AudioRecord):AutoCloseable {
    private val closed=AtomicBoolean(false)
    override fun close(){if(closed.compareAndSet(false,true)){runCatching {input.stop()};input.release()}}
    companion object {
        @Suppress("MissingPermission")
        fun open(projection:MediaProjection):PlaybackRecorder {
            val config=AudioPlaybackCaptureConfiguration.Builder(projection).addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME).addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .excludeUid(android.os.Process.myUid()).build()
            val format=AudioFormat.Builder().setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()
            val input=AudioRecord.Builder().setAudioFormat(format).setAudioPlaybackCaptureConfig(config)
                .setBufferSizeInBytes(maxOf(15360,AudioRecord.getMinBufferSize(48000,AudioFormat.CHANNEL_IN_STEREO,AudioFormat.ENCODING_PCM_16BIT))).build()
            val owner=PlaybackRecorder(input)
            try {check(input.state==AudioRecord.STATE_INITIALIZED);input.startRecording();check(input.recordingState==AudioRecord.RECORDSTATE_RECORDING);return owner}
            catch(e:Exception){owner.close();throw e}
        }
    }
}
