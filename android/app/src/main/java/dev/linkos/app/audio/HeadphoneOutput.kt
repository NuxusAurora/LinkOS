package dev.linkos.app.audio

import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import android.media.*
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/** A media track which remains silent until its actual single headphone route is verified. */
internal class HeadphoneOutput(context:Context,private val selected:Int,private val lost:(String)->Unit):AutoCloseable {
    private val app=context.applicationContext
    private val manager=app.getSystemService(AudioManager::class.java)
    private val ended=AtomicBoolean(false)
    private val attrs=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE).build()
    private val track=AudioTrack.Builder().setAudioAttributes(attrs)
        .setAudioFormat(AudioFormat.Builder().setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
        .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(maxOf(7680,AudioTrack.getMinBufferSize(48000,
            AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT))).build()
    @Volatile private var verified=false
    private val route=AudioRouting.OnRoutingChangedListener {
        if(verified && !ended.get() && !routed())interrupt()
    }
    private val noisy=object:BroadcastReceiver(){
        override fun onReceive(context:Context,intent:Intent){if(intent.action==AudioManager.ACTION_AUDIO_BECOMING_NOISY)interrupt()}
    }
    private val devices=object:AudioDeviceCallback(){
        override fun onAudioDevicesRemoved(list:Array<out AudioDeviceInfo>){
            if(list.any{it.id==selected})interrupt()
        }
    }
    init{
        try {
            check(track.state==AudioTrack.STATE_INITIALIZED && headphones(app).any{it.id==selected}){"请连接并选择耳机"}
            track.setVolume(0f)
            ContextCompat.registerReceiver(app,noisy,IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),ContextCompat.RECEIVER_EXPORTED)
            track.addOnRoutingChangedListener(route,Handler(Looper.getMainLooper()))
            manager.registerAudioDeviceCallback(devices,Handler(Looper.getMainLooper()))
            // Use the ordinary media strategy, so local media and shared media agree on the endpoint.
            track.play()
        }catch(e:Exception){close();throw e}
    }
    private fun routed():Boolean=runCatching {
        val actual=if(Build.VERSION.SDK_INT>=36)track.routedDevices else listOfNotNull(track.routedDevice)
        actual.size==1 && actual[0].id==selected && (Build.VERSION.SDK_INT<33 ||
            manager.getAudioDevicesForAttributes(attrs).let{routes->routes.isNotEmpty() && routes.all{it.id==selected}})
    }.getOrDefault(false)

    /** Some devices only route after the first write. Only zeroes may be queued before verification. */
    fun prepare(){
        val deadline=android.os.SystemClock.elapsedRealtime()+1200
        val silence=ShortArray(480*2)
        while(!ended.get() && !routed() && android.os.SystemClock.elapsedRealtime()<deadline){
            check(track.write(silence,0,silence.size,AudioTrack.WRITE_NON_BLOCKING)>=0)
            Thread.sleep(10)
        }
        check(!ended.get() && routed()){"系统媒体尚未输出到所选耳机"}
        verified=true
        check(routed()){"耳机输出已变化"}
    }
    private fun interrupt(){
        if(ended.compareAndSet(false,true)){
            silence()
            lost("耳机输出已断开，声音共享已停止")
        }
    }
    fun silence(){
        ended.set(true)
        runCatching{track.setVolume(0f)}
        runCatching{track.pause()};runCatching{track.flush()}
    }
    fun gain(value:Int){
        check(value in 0..100 && verified && !ended.get() && routed()){"耳机输出已变化"}
        check(track.setVolume(value/100f)==AudioTrack.SUCCESS)
    }
    fun write(pcm:ShortArray){
        var offset=0
        while(offset<pcm.size){
            if(ended.get() || !routed()){interrupt();error("耳机输出已变化")}
            val n=track.write(pcm,offset,minOf(960,pcm.size-offset),AudioTrack.WRITE_NON_BLOCKING)
            check(n>=0)
            if(n==0)Thread.sleep(3) else offset+=n
        }
    }
    fun endpointVolume(value:Int?=null):Int {
        check(verified && !ended.get() && routed()){"需要已连接的耳机"}
        val stream=AudioManager.STREAM_MUSIC
        val min=manager.getStreamMinVolume(stream);val max=manager.getStreamMaxVolume(stream)
        check(max>min)
        if(value!=null){
            require(value in 0..100);check(!manager.isVolumeFixed){"系统锁定耳机音量"}
            manager.setStreamVolume(stream,min+((max-min)*value/100f).roundToInt(),0)
        }
        return ((manager.getStreamVolume(stream)-min)*100f/(max-min)).roundToInt().coerceIn(0,100)
    }
    override fun close(){
        silence()
        runCatching{app.unregisterReceiver(noisy)}
        runCatching{manager.unregisterAudioDeviceCallback(devices)}
        runCatching{track.removeOnRoutingChangedListener(route)}
        runCatching{track.release()}
    }

    companion object {
        fun headphones(context:Context):List<AudioDeviceInfo> {
            val manager=context.getSystemService(AudioManager::class.java)
            return manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter{device->
                when(device.type){
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_USB_HEADSET,AudioDeviceInfo.TYPE_BLE_HEADSET->true
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP->runCatching {
                        val adapter=context.getSystemService(BluetoothManager::class.java).adapter
                        val kind=adapter?.getRemoteDevice(device.address)?.bluetoothClass?.deviceClass
                        kind==BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES ||
                            kind==BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET
                    }.getOrDefault(false)
                    else->false
                }
            }
        }
    }
}
