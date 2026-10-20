package dev.linkos.app.mirror

import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.projection.MediaProjection
import dev.linkos.app.LinkRuntime
import dev.linkos.app.audio.PlaybackRecorder
import dev.linkos.app.pairing.PairingClient
import dev.linkos.app.screen.openVideo
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicBoolean

/** Dedicated signed socket and borrowed recorder. The video service remains projection owner. */
class MirrorAudioSender private constructor(private val recorder:PlaybackRecorder,private val socket:ScreenVideoConnection,private val runtime:LinkRuntime,private val id:String):AutoCloseable {
    private val running=AtomicBoolean(true)
    private val reader=Thread({
        val input=recorder.input;val pcm=ByteArray(7680);val stamp=AudioTimestamp();var frames=0L;var sequence=0;var generation=0;var lastTime=-1L
        try {while(running.get() && runtime.mirror.current(id)) {
            var filled=0
            while(filled<pcm.size && running.get()){val n=input.read(pcm,filled,pcm.size-filled,AudioRecord.READ_BLOCKING);check(n>0 && n%4==0);filled+=n}
            if(!running.get())break
            val first=frames;frames+=filled/4
            val row=runtime.mirror.state.value
            if(row.generation==0 || !row.audio || row.id!=id)continue
            if(row.generation!=generation){generation=row.generation;sequence=0;lastTime=-1}
            val at=if(input.getTimestamp(stamp,AudioTimestamp.TIMEBASE_MONOTONIC)==AudioRecord.SUCCESS)stamp.nanoTime/1000+(first-stamp.framePosition)*1_000_000/48000 else System.nanoTime()/1000-filled/4*1_000_000L/48000
            if(socket.queuedBytes>32768)continue
            val time=maxOf(0,lastTime+1,at)
            socket.sendBinary(MirrorAudioProtocol.encode(MirrorAudioPacket(id,row.binding,generation,sequence++,time,pcm.copyOf(filled))))
            lastTime=time
        }}catch(_:Exception){if(running.get() && runtime.mirror.current(id))runtime.mirror.audioFailed(id,"手机声音已停止")}
        finally {running.set(false);socket.close();recorder.close()}
    },"linkos-mirror-audio")
    init {reader.start()}
    override fun close(){running.set(false);runCatching {recorder.input.stop()};socket.close();reader.join(1500);recorder.close()}
    companion object {
        suspend fun open(runtime:LinkRuntime,id:String,projection:MediaProjection,selected:ScreenMediaControl):MirrorAudioSender? {
            val row=runtime.mirror.state.value
            if(!row.active || row.id!=id || !row.audio)return null
            withTimeout(15000){runtime.mirror.state.first {it.id!=id || !it.active || it.accepted}}
            if(!runtime.mirror.current(id))return null
            val target=runtime.screenVideo.target(id)
            val socket=openVideo(PairingClient(runtime.app),target,selected,true)
            try {
                check(runtime.mirror.current(id));val recorder=PlaybackRecorder.open(projection)
                if(!runtime.mirror.current(id)){recorder.close();socket.close();return null}
                return MirrorAudioSender(recorder,socket,runtime,id)
            }catch(e:Exception){socket.close();throw e}
        }
    }
}
