package dev.linkos.app.mirror

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InputMethod
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.EditorInfo
import dev.linkos.app.LinkApplication

class MirrorAccessibilityService:AccessibilityService() {
    private val input get()=(application as LinkApplication).runtime.mirrorInput
    private val copies get()=(application as LinkApplication).runtime.clipboardCopyGesture
    private val handler=Handler(Looper.getMainLooper())
    private var pendingCopy:Runnable?=null
    override fun onServiceConnected(){input.service=this;input.changed()}
    override fun onAccessibilityEvent(event:AccessibilityEvent?){
        // Copy observation does not grant or start a mirroring/input session.
        if(event?.eventType==AccessibilityEvent.TYPE_VIEW_CLICKED){
            val runtime=(application as LinkApplication).runtime
            if(!runtime.clipboard.ready() || copies.listener==null)return
            val notBefore=copies.recognize(event,packageName)?:return
            val epoch=runtime.clipboard.epoch
            pendingCopy?.let {handler.removeCallbacks(it)}
            val receiver=copies.listener
            pendingCopy=Runnable {
                pendingCopy=null
                if(copies.listener===receiver && runtime.clipboard.ready() && runtime.clipboard.epoch==epoch)receiver?.copied(notBefore)
            }.also {handler.postDelayed(it,180)}
        } else input.changed()
    }
    private fun cancelCopy(){pendingCopy?.let {handler.removeCallbacks(it)};pendingCopy=null;copies.listener?.cancel()}
    override fun onInterrupt(){cancelCopy();input.release()}
    override fun onUnbind(intent:Intent?):Boolean {cancelCopy();input.release();if(input.service===this)input.service=null;input.changed();return super.onUnbind(intent)}
    override fun onDestroy(){cancelCopy();input.release();if(input.service===this)input.service=null;super.onDestroy()}
    @androidx.annotation.RequiresApi(33)
    override fun onCreateInputMethod():InputMethod=object:InputMethod(this){
        override fun onStartInput(attribute:EditorInfo,restarting:Boolean){super.onStartInput(attribute,restarting);input.editorChanged()}
        override fun onFinishInput(){super.onFinishInput();input.editorChanged()}
    }
}
