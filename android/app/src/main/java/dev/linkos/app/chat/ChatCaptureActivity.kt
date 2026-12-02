package dev.linkos.app.chat

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowInsets
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File
import kotlin.math.roundToInt

class ChatCaptureActivity : ComponentActivity() {
    private enum class Phase { Waiting, Ready, Photo, Recording, Review }
    private var phase=Phase.Waiting
    private lateinit var id:String
    private val session by lazy { ChatCaptureSession(this) }
    private lateinit var root:FrameLayout
    private lateinit var canvas:FrameLayout
    private lateinit var surface:SurfaceView
    private lateinit var shutter:Button
    private lateinit var switch:Button
    private lateinit var hint:TextView
    private lateinit var accept:Button
    private lateinit var retake:Button
    private var player:VideoView?=null
    private var reviewing:String?=null
    private var resumed=false
    private var permissionAsked=false
    private var confirmed=false
    private val mic=registerForActivityResult(ActivityResultContracts.RequestPermission()){
        updateHint()
        Toast.makeText(this,if(it)"按住快门开始录像" else "按住快门可录制无声视频",Toast.LENGTH_SHORT).show()
    }
    private fun file(ext:String)=captureFile(this,id,ext)
    private fun dp(n:Int)=(n*resources.displayMetrics.density).roundToInt()
    private fun hasAudio()=checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED

    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        id=intent.getStringExtra("capture").orEmpty()
        if(!validCaptureId(id)){finish();return}
        val directory=checkNotNull(file("jpg").parentFile)
        if(!directory.isDirectory && !directory.mkdirs()){finish();return}
        permissionAsked=state?.getBoolean("asked")==true
        root=FrameLayout(this).apply {setBackgroundColor(Color.BLACK)}
        root.setOnApplyWindowInsetsListener {v,i->
            val bars=i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);i
        }
        setContentView(root)
        canvas=FrameLayout(this)
        root.addView(canvas,FrameLayout.LayoutParams(-1,-1))
        fun button(label:String,gravity:Int,onClick:()->Unit):Button {
            val control=Button(this).apply {
                text=label;isAllCaps=false;setTextColor(Color.WHITE)
                setBackgroundColor(0x99000000.toInt())
                setOnClickListener {onClick()}
            }
            root.addView(control,FrameLayout.LayoutParams(-2,dp(48),gravity).apply {setMargins(dp(12),dp(12),dp(12),dp(16))})
            return control
        }
        button("取消",Gravity.TOP or Gravity.START){finish()}
        switch=button("切换镜头",Gravity.TOP or Gravity.END){
            if(phase==Phase.Ready){session.switchLens();phase=Phase.Waiting;openPreview()}
        }
        hint=TextView(this).apply {
            setTextColor(Color.WHITE);setShadowLayer(4f,0f,1f,Color.BLACK);gravity=Gravity.CENTER
        }
        root.addView(hint,FrameLayout.LayoutParams(-1,dp(44),Gravity.BOTTOM).apply {bottomMargin=dp(102)})
        shutter=Button(this).apply {
            contentDescription="快门";setOnClickListener { if(phase==Phase.Recording)endVideo(true) else photo() }
            setOnLongClickListener { if(phase==Phase.Ready)beginVideo();true }
            setOnTouchListener { _,event->
                when(event.actionMasked){
                    MotionEvent.ACTION_UP -> if(phase==Phase.Recording)endVideo(true)
                    MotionEvent.ACTION_CANCEL -> if(phase==Phase.Recording)endVideo(false)
                }
                false // Keep Android's click, long press timeout, touch slop and accessibility actions.
            }
        }
        root.addView(shutter,FrameLayout.LayoutParams(dp(76),dp(76),Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {bottomMargin=dp(20)})
        retake=button("重拍",Gravity.BOTTOM or Gravity.START){reviewing?.let {file(it).delete()};reviewing=null;viewfinder()}
        accept=button("发送",Gravity.BOTTOM or Gravity.END){
            reviewing?.let { format->confirmed=true;setResult(RESULT_OK,Intent().putExtra("format",format));finish() }
        }
        val saved=state?.getString("review")?.takeIf {it in setOf("jpg","mp4") && file(it).length()>0}
        if(saved==null)viewfinder() else review(saved)
    }

    private fun viewfinder(){
        player?.stopPlayback();player=null
        phase=Phase.Waiting
        canvas.removeAllViews()
        surface=SurfaceView(this)
        canvas.addView(surface,FrameLayout.LayoutParams(-1,-1,Gravity.CENTER))
        surface.holder.addCallback(object:SurfaceHolder.Callback {
            override fun surfaceCreated(holder:SurfaceHolder){openPreview()}
            override fun surfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int){}
            override fun surfaceDestroyed(holder:SurfaceHolder){if(phase!=Phase.Review)interrupt()}
        })
        updateControls()
    }

    private fun openPreview(){
        if(!resumed || phase!=Phase.Waiting || !::surface.isInitialized || !surface.holder.surface.isValid)return
        try {
            val ratio=session.open(surface.holder,(display?.rotation ?: 0)*90)
            val w=canvas.width;val h=canvas.height
            if(w>0 && h>0){
                val width=minOf(w,(h*ratio).roundToInt())
                surface.layoutParams=FrameLayout.LayoutParams(width,(width/ratio).roundToInt(),Gravity.CENTER)
            }
            phase=Phase.Ready;updateControls()
        } catch(_:Exception){hint.text="相机暂时不可用，请返回后重试"}
    }

    private fun photo(){
        if(phase!=Phase.Ready)return
        phase=Phase.Photo;updateControls()
        runCatching { session.photo(file("jpg")) { ok->if(ok)review("jpg") else retry("照片未保存") } }
            .onFailure {retry("拍照失败，请重试")}
    }
    private fun beginVideo(){
        if(!hasAudio() && !permissionAsked){
            permissionAsked=true
            mic.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        try {
            session.startVideo(file("mp4"),hasAudio())
            phase=Phase.Recording
            updateControls()
        } catch(_:Exception){retry("录像未能开始，请重试")}
    }
    private fun endVideo(keep:Boolean){
        if(phase!=Phase.Recording)return
        val ok=session.stopVideo()
        if(ok && keep)review("mp4") else retry(if(keep)"录制时间太短，请再试一次" else "已取消录像")
    }
    private fun retry(message:String){
        file("jpg").delete();file("mp4").delete()
        session.close();phase=Phase.Waiting;updateControls();openPreview()
        Toast.makeText(this,message,Toast.LENGTH_SHORT).show()
    }
    private fun review(ext:String){
        reviewing=ext;phase=Phase.Review;session.close()
        canvas.removeAllViews()
        try {
            if(ext=="mp4"){
                val video=VideoView(this);player=video
                canvas.addView(video,FrameLayout.LayoutParams(-1,-1,Gravity.CENTER))
                video.setVideoPath(file(ext).path)
                video.setOnPreparedListener {it.isLooping=true;video.start()}
                video.setOnClickListener { if(video.isPlaying)video.pause() else video.start() }
            } else {
                val image=ImageView(this)
                image.scaleType=ImageView.ScaleType.FIT_CENTER
                image.setImageDrawable(ImageDecoder.decodeDrawable(ImageDecoder.createSource(file(ext))) { decoder,info,_->
                    decoder.setTargetSampleSize(maxOf(1,(maxOf(info.size.width,info.size.height)+1599)/1600))
                })
                canvas.addView(image,FrameLayout.LayoutParams(-1,-1))
            }
        } catch(_:Exception){
            file(ext).delete();reviewing=null;viewfinder()
            Toast.makeText(this,"无法预览，请重新拍摄",Toast.LENGTH_SHORT).show();return
        }
        updateControls()
    }
    private fun updateHint(){hint.text=when(phase){
        Phase.Ready -> if(permissionAsked && !hasAudio())"点按拍照，长按录制无声视频" else "点按拍照，长按录像"
        Phase.Recording -> "正在录像，松开结束"
        Phase.Waiting -> "正在打开相机"
        Phase.Photo -> "正在拍照"
        Phase.Review -> ""
    }}
    private fun updateControls(){
        val review=phase==Phase.Review
        accept.visibility=if(review)View.VISIBLE else View.GONE
        retake.visibility=accept.visibility
        switch.visibility=if(phase==Phase.Ready && session.canSwitch)View.VISIBLE else View.GONE
        shutter.visibility=if(review)View.GONE else View.VISIBLE
        shutter.isEnabled=phase==Phase.Ready || phase==Phase.Recording
        shutter.background=GradientDrawable().apply {
            shape=GradientDrawable.OVAL
            setColor(if(phase==Phase.Recording)0xffed4949.toInt() else Color.WHITE)
            setStroke(dp(4),0xff999999.toInt())
        }
        updateHint()
    }
    private fun interrupt(){
        val pending=phase
        session.close()
        if(pending!=Phase.Review){
            phase=Phase.Waiting
            if(pending==Phase.Recording)file("mp4").delete()
            if(pending==Phase.Photo)file("jpg").delete()
            updateControls()
        }
    }
    override fun onResume(){super.onResume();resumed=true;if(::root.isInitialized)openPreview()}
    override fun onPause(){resumed=false;if(::root.isInitialized){player?.pause();interrupt()};super.onPause()}
    override fun onSaveInstanceState(outState:Bundle){super.onSaveInstanceState(outState);outState.putString("review",reviewing);outState.putBoolean("asked",permissionAsked)}
    override fun onDestroy(){
        player?.stopPlayback()
        if(::root.isInitialized && isFinishing && !confirmed){file("jpg").delete();file("mp4").delete()}
        super.onDestroy()
    }
}
