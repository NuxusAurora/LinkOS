package dev.linkos.app.audio

import android.content.Context
import android.media.AudioManager

/** Owned only by the phone-to-headphones sender, never by the shared recorder. */
internal class MediaMuteLease private constructor(private val context:Context) : AutoCloseable {
    @Volatile private var closed=false
    fun healthy()=!closed && context.getSystemService(AudioManager::class.java).isStreamMute(AudioManager.STREAM_MUSIC)
    override fun close() = synchronized(Companion) {
        if(!closed) { closed=true; if(active===this) {active=null;recover(context)} }
    }

    companion object {
        private const val STORE="shared_audio_mute"
        private const val OWNED="owned"
        private var active:MediaMuteLease?=null
        @Synchronized fun recover(context:Context) {
            check(active==null) { "已有媒体静音租约" }
            val journal=context.getSharedPreferences(STORE,Context.MODE_PRIVATE)
            if(!journal.getBoolean(OWNED,false))return
            val audio=context.getSystemService(AudioManager::class.java)
            // A user unmute takes precedence. Never restore a volume slider value.
            if(audio.isStreamMute(AudioManager.STREAM_MUSIC)) {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_UNMUTE,0)
                check(!audio.isStreamMute(AudioManager.STREAM_MUSIC)) { "手机媒体静音恢复失败" }
            }
            check(journal.edit().remove(OWNED).commit())
        }
        @Synchronized fun acquire(context:Context):MediaMuteLease {
            check(active==null) { "已有媒体静音租约" }
            val app=context.applicationContext
            recover(app)
            val audio=app.getSystemService(AudioManager::class.java)
            val lease=MediaMuteLease(app);active=lease
            if(audio.isStreamMute(AudioManager.STREAM_MUSIC))return lease
            val journal=app.getSharedPreferences(STORE,Context.MODE_PRIVATE)
            try {
                check(journal.edit().putBoolean(OWNED,true).commit())
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_MUTE,0)
                check(audio.isStreamMute(AudioManager.STREAM_MUSIC)) { "无法静音手机媒体" }
                return lease
            } catch(e:Exception) { runCatching {lease.close()}; throw e }
        }
    }
}
