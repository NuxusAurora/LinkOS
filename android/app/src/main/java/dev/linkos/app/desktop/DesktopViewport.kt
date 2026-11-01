package dev.linkos.app.desktop

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import dev.linkos.core.DesktopFrame
import dev.linkos.core.ReverseDesktopState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.Channel

private data class PaintedDesktopFrame(val lease:String,val frame:DesktopFrame,val bitmap:Bitmap)

@Composable internal fun DesktopViewport(state:ReverseDesktopState,modifier:Modifier,onClick:(Int,Int,String,Long)->Unit,onScroll:(Int,Long)->Unit,onError:(String)->Unit){
    val frame=state.frame
    val latest by rememberUpdatedState(state);val error by rememberUpdatedState(onError)
    val incoming=remember{Channel<Pair<String,DesktopFrame?>>(Channel.CONFLATED)}
    LaunchedEffect(state.id,frame){incoming.trySend(state.id to frame)}
    DisposableEffect(incoming){onDispose{incoming.close()}}
    // Finish one decode at a time, then consume the newest pending frame. Cancelling
    // every decode on a faster input stream can otherwise keep an old bitmap forever.
    val rendered by produceState<PaintedDesktopFrame?>(null,incoming){
        for((lease,next) in incoming){
            if(next==null){value=null;continue}
            val decoded=withContext(Dispatchers.Default){decodeDesktopFrame(next)}
            if(latest.id!=lease || latest.frame?.view!=next.view || !latest.active){decoded?.recycle();continue}
            if(decoded==null)error("电脑画面解码失败，请重新开始")else value=PaintedDesktopFrame(lease,next,decoded)
        }
    }
    val click by rememberUpdatedState(onClick);val scroll by rememberUpdatedState(onScroll)
    AndroidView(factory={DesktopView(it)},modifier=modifier,update={view->val shown=rendered?.takeIf{it.lease==state.id && frame!=null && it.frame.view==frame.view};val revision=shown?.frame?.view?:0;view.update(shown?.bitmap,revision,state.canInput && shown!=null,{x,y,b->click(x,y,b,revision)},{scroll(it,revision)})},onRelease={it.close()})
}
internal fun decodeDesktopFrame(frame:DesktopFrame):Bitmap?{
    val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(frame.jpeg,0,frame.jpeg.size,opts)
    if(opts.outWidth!=frame.width || opts.outHeight!=frame.height || opts.outWidth !in 1..1920 || opts.outHeight !in 1..1920)return null
    return runCatching{BitmapFactory.decodeByteArray(frame.jpeg,0,frame.jpeg.size)}.getOrNull()
}
/** All gesture positions use the same fitted/zoomed rectangle as painting; letterboxes do not click. */
internal class DesktopView(context:Context):View(context){
    private var bitmap:Bitmap?=null;private var viewId=0L;private var enabledInput=false
    private var click:(Int,Int,String)->Unit={_,_,_->};private var scroll:(Int)->Unit={}
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var zoom=1f;private var panX=0f;private var panY=0f;private var multitouch=false;private var gestureView=0L;private var lastScroll=0L
    private val scale=ScaleGestureDetector(context,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(detector:ScaleGestureDetector):Boolean{multitouch=true;zoom=(zoom*detector.scaleFactor).coerceIn(1f,4f);constrain();invalidate();return true}
    })
    private val gestures=GestureDetector(context,object:GestureDetector.SimpleOnGestureListener(){
        override fun onDown(e:MotionEvent):Boolean{gestureView=viewId;return true}
        override fun onSingleTapConfirmed(e:MotionEvent):Boolean{if(!multitouch)sendClick(e,"left");return true}
        override fun onDoubleTap(e:MotionEvent):Boolean{if(!multitouch)sendClick(e,"double");return true}
        override fun onLongPress(e:MotionEvent){if(!multitouch)sendClick(e,"right")}
        override fun onScroll(first:MotionEvent?,e:MotionEvent,dx:Float,dy:Float):Boolean{
            if(scale.isInProgress)return true
            if(zoom>1f){panX-=dx;panY-=dy;constrain();invalidate()}
            else if(enabledInput && gestureView==viewId && !multitouch && kotlin.math.abs(dy)>4f && android.os.SystemClock.uptimeMillis()-lastScroll>=100){lastScroll=android.os.SystemClock.uptimeMillis();scroll(if(dy>0)-120 else 120)}
            return true
        }
    })
    init{contentDescription="电脑画面，轻点点击，长按右键，双指缩放";isFocusable=true;setBackgroundColor(android.graphics.Color.rgb(23,24,27))}
    fun update(next:Bitmap?,view:Long,input:Boolean,onClick:(Int,Int,String)->Unit,onScroll:(Int)->Unit){
        if(view!=viewId){zoom=1f;panX=0f;panY=0f;viewId=view;gestures.setIsLongpressEnabled(false);gestures.setIsLongpressEnabled(true)}
        bitmap=next;enabledInput=input;click=onClick;scroll=onScroll;invalidate()
    }
    private fun rect():RectF{val b=bitmap?:return RectF();val fit=minOf(width.toFloat()/b.width,height.toFloat()/b.height)*zoom;val w=b.width*fit;val h=b.height*fit;val left=(width-w)/2+panX;val top=(height-h)/2+panY;return RectF(left,top,left+w,top+h)}
    private fun constrain(){val b=bitmap?:return;val fit=minOf(width.toFloat()/b.width,height.toFloat()/b.height)*zoom;val x=((b.width*fit-width)/2).coerceAtLeast(0f);val y=((b.height*fit-height)/2).coerceAtLeast(0f);panX=panX.coerceIn(-x,x);panY=panY.coerceIn(-y,y)}
    private fun sendClick(e:MotionEvent,button:String){val r=rect();if(enabledInput && gestureView==viewId && r.contains(e.x,e.y)){click(((e.x-r.left)/r.width()*10000).toInt().coerceIn(0,10000),((e.y-r.top)/r.height()*10000).toInt().coerceIn(0,10000),button);performClick()}}
    override fun performClick():Boolean{super.performClick();return true}
    override fun onDraw(canvas:Canvas){super.onDraw(canvas);bitmap?.let{canvas.drawBitmap(it,null,rect(),paint)}}
    override fun onTouchEvent(event:MotionEvent):Boolean{if(event.actionMasked==MotionEvent.ACTION_DOWN)multitouch=false;if(event.pointerCount>1)multitouch=true;scale.onTouchEvent(event);gestures.onTouchEvent(event);return true}
    fun close(){bitmap=null;enabledInput=false;click={_,_,_->};scroll={}}
}
