package dev.linkos.app.mirror

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InputMethod
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.EditorInfo
import dev.linkos.app.LinkApplication

class MirrorAccessibilityService:AccessibilityService() {
    private val input get()=(application as LinkApplication).runtime.mirrorInput
    override fun onServiceConnected(){input.service=this;input.changed()}
    override fun onAccessibilityEvent(event:AccessibilityEvent?){input.changed()}
    override fun onInterrupt(){input.release()}
    override fun onUnbind(intent:Intent?):Boolean {input.release();if(input.service===this)input.service=null;input.changed();return super.onUnbind(intent)}
    override fun onDestroy(){input.release();if(input.service===this)input.service=null;super.onDestroy()}
    @androidx.annotation.RequiresApi(33)
    override fun onCreateInputMethod():InputMethod=object:InputMethod(this){
        override fun onStartInput(attribute:EditorInfo,restarting:Boolean){super.onStartInput(attribute,restarting);input.editorChanged()}
        override fun onFinishInput(){super.onFinishInput();input.editorChanged()}
    }
}
