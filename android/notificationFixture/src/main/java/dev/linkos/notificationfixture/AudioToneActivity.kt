package dev.linkos.notificationfixture

import android.app.Activity
import android.media.*
import android.os.Bundle
import kotlin.math.sin

/** Separate-UID synthetic media source for capture tests; never reads user audio. */
class AudioToneActivity:Activity() {
    private var tone:AudioTrack?=null
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val pcm=ShortArray(48000*2) { (sin(2*Math.PI*440*(it/2)/48000)*8000).toInt().toShort() }
        tone=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_ALL).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size*2).build().also {
                check(it.write(pcm,0,pcm.size)==pcm.size);it.setLoopPoints(0,48000,-1);it.play()
            }
    }
    override fun onDestroy(){tone?.stop();tone?.release();super.onDestroy()}
}
