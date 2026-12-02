package dev.linkos.app.mirror

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InputMethod
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.EditorInfo
import dev.linkos.app.LinkApplication
import dev.linkos.app.clipboard.ClipboardCopyGesture

class MirrorAccessibilityService:AccessibilityService() {
    private val input get()=(application as LinkApplication).runtime.mirrorInput
    private val copies get()=(application as LinkApplication).runtime.clipboardCopyGesture
    private val handler=Handler(Looper.getMainLooper())
    private var pendingCopy:Runnable?=null
    private fun systemCopyNotice():String? {
        val pkg=ClipboardCopyGesture.SYSTEM_UI
        return try {
            val app=packageManager.getApplicationInfo(pkg,0)
            if(app.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM==0)return null
            val resources=packageManager.getResourcesForApplication(app)
            val id=resources.getIdentifier("clipboard_text_copied","string",pkg)
            if(id==0)null else resources.getString(id)
        } catch(_:android.content.pm.PackageManager.NameNotFoundException){null}
          catch(_:android.content.res.Resources.NotFoundException){null}
    }
    override fun onServiceConnected(){input.service=this;input.changed()}
    override fun onAccessibilityEvent(event:AccessibilityEvent?){
        // Copy observation does not grant or start a mirroring/input session.
        if(event==null)return
        if(event.eventType==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType==AccessibilityEvent.TYPE_VIEW_FOCUSED)input.changed()
        if(event.eventType!=AccessibilityEvent.TYPE_VIEW_FOCUSED){
            val runtime=(application as LinkApplication).runtime
            val receiver=copies.listener
            if(receiver==null || !receiver.available()){copies.forgetMenu();return}
            val epoch=runtime.clipboard.epoch
            val notBefore=copies.recognize(event,packageName,epoch,::systemCopyNotice)?:return
            pendingCopy?.let {handler.removeCallbacks(it)}
            pendingCopy=Runnable {
                pendingCopy=null
                if(copies.listener===receiver && runtime.clipboard.ready() && runtime.clipboard.epoch==epoch)receiver.copied(notBefore)
            }.also {handler.postDelayed(it,180)}
        }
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
