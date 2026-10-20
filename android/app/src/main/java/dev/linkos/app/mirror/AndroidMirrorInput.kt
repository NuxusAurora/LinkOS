package dev.linkos.app.mirror

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.os.*
import android.view.KeyEvent
import dev.linkos.core.*

/** Platform endpoint, without a socket or editor-content export. */
class AndroidMirrorInput(private val context:Context):MirrorInputAccess {
    private val main=Handler(Looper.getMainLooper())
    @Volatile internal var service:MirrorAccessibilityService?=null
    @Volatile internal var ime:MirrorImeService?=null
    @Volatile private var epoch=0L
    @Volatile private var editor=1
    private var pointer:Pointer?=null
    @Volatile internal var cancelledGestures=0;private set
    private class Pointer(val owner:MirrorAccessibilityService,val live:()->Boolean,var x:Float,var y:Float,var touched:Long) {
        var targetX=x;var targetY=y;var up=false;var stroke:GestureDescription.StrokeDescription?=null
    }
    override fun capabilities():MirrorCapabilities {
        val s=service
        val keyboard=ime?.editing==true || (Build.VERSION.SDK_INT>=33 && s?.inputMethod?.currentInputStarted==true && s.inputMethod?.currentInputConnection!=null)
        val content=ime?.editing==true && !ime?.currentInputEditorInfo?.contentMimeTypes.isNullOrEmpty()
        return MirrorCapabilities(s!=null,keyboard,content,if(keyboard)editor else 0)
    }
    fun editorChanged(){editor=if(editor==Int.MAX_VALUE)1 else editor+1;changed()}
    fun changed(){runCatching {(context.applicationContext as dev.linkos.app.LinkApplication).runtime.mirror.refresh()}}
    override fun execute(message:MirrorMessage,live:()->Boolean,done:(Boolean,String)->Unit) {
        val ticket=epoch
        main.post {
            if(ticket!=epoch || !live()){done(false,"控制已暂停");return@post}
            try {
                val s=service
                val bounds=context.getSystemService(android.view.WindowManager::class.java).maximumWindowMetrics.bounds
                val x=message.x/1_000_000f*(bounds.width()-1);val y=message.y/1_000_000f*(bounds.height()-1)
                val ok=when(message.op) {
                    "down"->{if(s==null || pointer!=null)false else {val p=Pointer(s,live,x,y,SystemClock.uptimeMillis());pointer=p;step(p);true}}
                    "move","up"->{val p=pointer;if(p==null)false else {p.targetX=x;p.targetY=y;p.touched=SystemClock.uptimeMillis();if(message.op=="up")p.up=true;true}}
                    "scroll"->{if(s==null || pointer!=null)false else {
                        val endX=(x-message.dx/1_000_000f*bounds.width()*.65f).coerceIn(1f,(bounds.width()-2).toFloat())
                        val endY=(y-message.dy/1_000_000f*bounds.height()*.65f).coerceIn(1f,(bounds.height()-2).toFloat())
                        s.dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(Path().apply {moveTo(x,y);lineTo(endX,endY)},0,180)).build(),null,main)
                    }}
                    "navigate"->s?.performGlobalAction(when(message.key){"back"->AccessibilityService.GLOBAL_ACTION_BACK;"home"->AccessibilityService.GLOBAL_ACTION_HOME;else->AccessibilityService.GLOBAL_ACTION_RECENTS})==true
                    "text"->editText(message.text)
                    "key"->editKey(message.key)
                    else->false
                }
                done(ok,if(ok)"" else "当前界面暂不支持此操作")
            } catch(_:Exception){done(false,"手机输入暂不可用")}
        }
    }
    private fun step(p:Pointer) {
        if(pointer!==p)return
        if(!p.live() || SystemClock.uptimeMillis()-p.touched>1500)p.up=true
        // AOSP rejects a stationary continuation with willContinue=true: it generates
        // neither MOVE nor UP. Keep the held stroke and continue only on movement/end.
        if(p.stroke!=null && !p.up && p.x==p.targetX && p.y==p.targetY){main.postDelayed({step(p)},24);return}
        val path=Path().apply {moveTo(p.x,p.y);lineTo(p.targetX,p.targetY)}
        val next=p.stroke?.continueStroke(path,0,32,!p.up)?:GestureDescription.StrokeDescription(path,0,32,!p.up)
        p.x=p.targetX;p.y=p.targetY;p.stroke=next
        val finishing=p.up
        val ok=p.owner.dispatchGesture(GestureDescription.Builder().addStroke(next).build(),object:AccessibilityService.GestureResultCallback(){
            override fun onCompleted(g:GestureDescription){if(pointer!==p)return;if(finishing)pointer=null else main.post {step(p)}}
            override fun onCancelled(g:GestureDescription){cancelledGestures++;if(pointer===p)pointer=null}
        },main)
        if(!ok && pointer===p)pointer=null
    }
    override fun release(){epoch++;main.post {pointer?.let {it.up=true}}}
    private fun editText(text:String):Boolean {
        ime?.takeIf {it.editing}?.currentInputConnection?.let {return it.commitText(text,1)}
        if(Build.VERSION.SDK_INT>=33)service?.inputMethod?.currentInputConnection?.let {it.commitText(text,1,null);return true}
        return false
    }
    private fun editKey(key:String):Boolean {
        val code=when(key){"ArrowUp"->KeyEvent.KEYCODE_DPAD_UP;"ArrowDown"->KeyEvent.KEYCODE_DPAD_DOWN;"ArrowLeft"->KeyEvent.KEYCODE_DPAD_LEFT;"ArrowRight"->KeyEvent.KEYCODE_DPAD_RIGHT;"Backspace"->KeyEvent.KEYCODE_DEL;"Delete"->KeyEvent.KEYCODE_FORWARD_DEL;"Enter"->KeyEvent.KEYCODE_ENTER;"Tab"->KeyEvent.KEYCODE_TAB;"Home"->KeyEvent.KEYCODE_MOVE_HOME;"End"->KeyEvent.KEYCODE_MOVE_END;"selectAll"->KeyEvent.KEYCODE_A;"copy"->KeyEvent.KEYCODE_C;"cut"->KeyEvent.KEYCODE_X;else->return false}
        val meta=if(key in setOf("selectAll","copy","cut"))KeyEvent.META_CTRL_ON else 0;val at=SystemClock.uptimeMillis()
        fun event(action:Int)=KeyEvent(at,at,action,code,0,meta)
        ime?.takeIf {it.editing}?.currentInputConnection?.let {return it.sendKeyEvent(event(KeyEvent.ACTION_DOWN)) && it.sendKeyEvent(event(KeyEvent.ACTION_UP))}
        if(Build.VERSION.SDK_INT>=33)service?.inputMethod?.currentInputConnection?.let {it.sendKeyEvent(event(KeyEvent.ACTION_DOWN));it.sendKeyEvent(event(KeyEvent.ACTION_UP));return true}
        return false
    }
}
