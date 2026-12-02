package dev.linkos.app.audio

import android.content.Intent
import android.app.PendingIntent
import android.media.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.core.AudioShareProtocol
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/** ART/platform checks. Silent PCM is not evidence of physical headphones or audible mixing. */
@RunWith(AndroidJUnit4::class)
class AudioShareDeviceTest {
    @Test fun mediaMuteRestoresAndPreservesOriginalMute() {
        val c=InstrumentationRegistry.getInstrumentation().targetContext
        val audio=c.getSystemService(AudioManager::class.java)
        val original=audio.isStreamMute(AudioManager.STREAM_MUSIC)
        try {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_UNMUTE,0)
            val volume=audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            val lease=MediaMuteLease.acquire(c)
            assertTrue(audio.isStreamMute(AudioManager.STREAM_MUSIC))
            lease.close();lease.close()
            assertFalse(audio.isStreamMute(AudioManager.STREAM_MUSIC))
            assertEquals(volume,audio.getStreamVolume(AudioManager.STREAM_MUSIC))
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_MUTE,0)
            MediaMuteLease.acquire(c).close()
            assertTrue(audio.isStreamMute(AudioManager.STREAM_MUSIC))
        } finally {audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,if(original)AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,0)}
    }
    @Test fun mutedPhoneStillCapturesExternalSyntheticMedia() {
        val i=InstrumentationRegistry.getInstrumentation()
        val audio=i.targetContext.getSystemService(AudioManager::class.java)
        val original=audio.isStreamMute(AudioManager.STREAM_MUSIC)
        try {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_UNMUTE,0)
            CaptureProbe.reset()
            i.targetContext.startActivity(Intent(i.targetContext,CaptureProbeActivity::class.java).putExtra("mute",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            assertTrue("Approve system capture within 60 seconds",CaptureProbe.complete.await(60,TimeUnit.SECONDS))
            assertTrue(CaptureProbe.result,CaptureProbe.result.contains(";mute-capture:") && CaptureProbe.result.endsWith(";revoked;released"))
            assertFalse(audio.isStreamMute(AudioManager.STREAM_MUSIC))
        } finally {audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,if(original)AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,0)}
    }
    @Test fun notificationStopTokensDoNotChangeOtherGenerations() {
        val c=InstrumentationRegistry.getInstrumentation().targetContext
        val flags=PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val old=PendingIntent.getBroadcast(c,0,AudioShareService.stopAction(c,"000102030405060708090a0b0c0d0e0f"),flags)
        val current=PendingIntent.getBroadcast(c,0,AudioShareService.stopAction(c,"100102030405060708090a0b0c0d0e0f"),flags)
        try {assertNotEquals(old,current)}finally{old.cancel();current.cancel()}
    }
    @Test fun actualPlaybackCaptureConsentRevocationAndRelease() {
        val i=InstrumentationRegistry.getInstrumentation()
        CaptureProbe.reset()
        i.targetContext.startActivity(Intent(i.targetContext,CaptureProbeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        assertTrue("Approve the API36 system capture dialog within 60 seconds",CaptureProbe.complete.await(60,TimeUnit.SECONDS))
        assertTrue(CaptureProbe.result,CaptureProbe.result.startsWith("stereo-pcm:") && CaptureProbe.result.endsWith(";revoked;released"))
    }
    @Test fun contractVectorsOnArt() {
        val c=InstrumentationRegistry.getInstrumentation().targetContext
        val v=JSONObject(c.openFileInput("audio-v1.json").bufferedReader().use {it.readText()})
        val rows=v.getJSONArray("vectors")
        for(i in 0 until rows.length()){val r=rows.getJSONObject(i);assertEquals(r.getBoolean("valid"),runCatching {AudioShareProtocol.parse(r.getString("text"))}.isSuccess)}
        val bytes=v.getString("packetVector").chunked(2).map {it.toInt(16).toByte()}.toByteArray()
        val p=AudioShareProtocol.packet(bytes);assertArrayEquals(bytes,AudioShareProtocol.packet(p.id,p.sequence,p.pcm))
    }
    @Test fun actualStereoAudioTrackSharedPlaybackAndRelease() {
        val track=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(15360).build()
        try {assertEquals(AudioTrack.STATE_INITIALIZED,track.state);assertEquals(48000,track.sampleRate);assertEquals(2,track.channelCount);track.setVolume(0f);track.play();assertEquals(7680,track.write(ByteArray(7680),0,7680,AudioTrack.WRITE_BLOCKING));track.stop();assertEquals(AudioTrack.PLAYSTATE_STOPPED,track.playState)}finally{track.release()}
        assertEquals(AudioTrack.STATE_UNINITIALIZED,track.state)
    }
    @Test fun aBuiltInSpeakerCannotBeOpenedEvenWithItsExactEndpointId() {
        val context=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val audio=context.getSystemService(android.media.AudioManager::class.java)
        val speaker=audio.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull{it.type==AudioDeviceInfo.TYPE_BUILTIN_SPEAKER}?:return
        assertTrue(runCatching{HeadphoneOutput(context,speaker.id){}.use{it.prepare()}}.isFailure)
    }
    @Test fun headphoneSelectorNeverIncludesSpeakerOrSco() {
        val c=InstrumentationRegistry.getInstrumentation().targetContext
        assertTrue(AudioShareService.headphones(c).none {it.type in setOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,AudioDeviceInfo.TYPE_BLUETOOTH_SCO)})
    }
    @Test fun disconnectedActivityHasNoAutomaticService() {
        val i=InstrumentationRegistry.getInstrumentation();val c=i.targetContext
        val activity=i.startActivitySync(Intent(c,dev.linkos.app.MainActivity::class.java).putExtra("audioOptions",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        try {i.waitForIdleSync();assertFalse((c.applicationContext as dev.linkos.app.LinkApplication).runtime.audio.state.value.active)}finally{i.runOnMainSync {activity.finish()}}
    }
}
