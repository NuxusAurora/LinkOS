@file:Suppress("DEPRECATION")
package dev.linkos.app.chat

import android.content.Context
import android.hardware.Camera
import android.media.CamcorderProfile
import android.media.MediaRecorder
import android.view.SurfaceHolder
import java.io.File
import kotlin.math.abs

/** All operations and platform callbacks run on the activity's main looper. */
internal class ChatCaptureSession(private val context:Context) {
    private var camera:Camera?=null
    private var recorder:MediaRecorder?=null
    private var holder:SurfaceHolder?=null
    private var sensorRotation=0
    private var profile:CamcorderProfile?=null
    private var cameraId=(0 until Camera.getNumberOfCameras()).firstOrNull {
        info(it).facing==Camera.CameraInfo.CAMERA_FACING_BACK
    } ?: 0
    val canSwitch get()=Camera.getNumberOfCameras()>1
    fun switchLens(){close();cameraId=(cameraId+1)%Camera.getNumberOfCameras()}

    /** Returns the upright aspect ratio used by the viewfinder. */
    fun open(target:SurfaceHolder,displayDegrees:Int):Float {
        close()
        val hardware=Camera.open(cameraId)
        camera=hardware
        try {
            holder=target
            val info=info(cameraId)
            val front=info.facing==Camera.CameraInfo.CAMERA_FACING_FRONT
            val rotation=if(front)(info.orientation+displayDegrees)%360 else (info.orientation-displayDegrees+360)%360
            hardware.setDisplayOrientation(if(front)(360-rotation)%360 else rotation)
            sensorRotation=if(front)(info.orientation-displayDegrees+360)%360 else (info.orientation+displayDegrees)%360
            profile=listOf(CamcorderProfile.QUALITY_720P,CamcorderProfile.QUALITY_480P,CamcorderProfile.QUALITY_HIGH)
                .firstOrNull { CamcorderProfile.hasProfile(cameraId,it) }?.let {CamcorderProfile.get(cameraId,it)}
            val p=hardware.parameters
            val videoAspect=profile?.let {it.videoFrameWidth.toDouble()/it.videoFrameHeight} ?: (4.0/3)
            val preferred=p.preferredPreviewSizeForVideo
            val sizes=p.supportedPreviewSizes
            val size=sizes.filter {preferred==null || it.width*it.height<=preferred.width*preferred.height}
                .ifEmpty { sizes }.minWith(compareBy({abs(it.width.toDouble()/it.height-videoAspect)},{abs(it.width-1280)}))
            p.setPreviewSize(size.width,size.height)
            if(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE in p.supportedFocusModes.orEmpty())
                p.focusMode=Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
            p.setRotation(sensorRotation)
            hardware.parameters=p
            hardware.setPreviewDisplay(target)
            hardware.startPreview()
            return if(rotation%180==0)size.width.toFloat()/size.height else size.height.toFloat()/size.width
        } catch(e:Exception){close();throw e}
    }

    fun photo(path:File,finished:(Boolean)->Unit){
        val hardware=checkNotNull(camera)
        hardware.takePicture(null,null) { bytes,source ->
            if (camera === source) {
                val saved = runCatching {
                    require(bytes != null && bytes.isNotEmpty())
                    path.writeBytes(bytes)
                }.isSuccess
                finished(saved)
            }
        }
    }

    fun startVideo(path:File,audio:Boolean) {
        val hardware=checkNotNull(camera)
        val encoding=checkNotNull(profile){"相机不支持录像"}
        val output=MediaRecorder(context)
        recorder=output
        try {
            hardware.unlock()
            output.setCamera(hardware)
            if(audio)output.setAudioSource(MediaRecorder.AudioSource.CAMCORDER)
            output.setVideoSource(MediaRecorder.VideoSource.CAMERA)
            output.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            output.setVideoEncoder(encoding.videoCodec)
            output.setVideoSize(encoding.videoFrameWidth,encoding.videoFrameHeight)
            output.setVideoFrameRate(encoding.videoFrameRate)
            output.setVideoEncodingBitRate(encoding.videoBitRate)
            if(audio){
                output.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                output.setAudioSamplingRate(encoding.audioSampleRate)
                output.setAudioChannels(encoding.audioChannels)
                output.setAudioEncodingBitRate(encoding.audioBitRate)
            }
            output.setOrientationHint(sensorRotation)
            output.setPreviewDisplay(checkNotNull(holder).surface)
            output.setOutputFile(path.path)
            output.prepare()
            output.start()
        } catch(e:Exception){close();throw e}
    }
    fun stopVideo():Boolean {
        val output=recorder ?: return false
        return try { output.stop();true } catch(_:RuntimeException){false} finally {close()}
    }
    fun close(){
        recorder?.let {runCatching {it.release()}};recorder=null
        camera?.let {runCatching {it.release()}};camera=null
        holder=null
    }
    private fun info(id:Int)=Camera.CameraInfo().also {Camera.getCameraInfo(id,it)}
}
