package dev.linkos.app.mirror

import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo
import android.content.ClipDescription
import dev.linkos.app.LinkApplication

/** Explicitly selected keyboard; no editor-content observation or persistence. */
class MirrorImeService:InputMethodService() {
    @Volatile internal var editing=false;private set
    private val input get()=(application as LinkApplication).runtime.mirrorInput
    override fun onCreate(){super.onCreate();input.ime=this}
    override fun onStartInput(info:EditorInfo?,restarting:Boolean){super.onStartInput(info,restarting);editing=true;input.editorChanged()}
    // Editor focus can change as a result of the very pointer gesture being dispatched.
    // Retire editing access without ending an independently owned touchscreen stroke.
    override fun onFinishInput(){editing=false;super.onFinishInput();input.editorChanged()}
    override fun onDestroy(){if(input.ime===this)input.ime=null;input.changed();super.onDestroy()}
    override fun onEvaluateInputViewShown():Boolean {super.onEvaluateInputViewShown();return false}
    fun commit(uri:Uri,mime:String,label:String):Boolean {
        if(!editing)return false
        val connection=currentInputConnection?:return false
        val types=currentInputEditorInfo?.contentMimeTypes?:return false
        if(!types.any {ClipDescription.compareMimeTypes(mime,it)})return false
        connection.finishComposingText()
        return connection.commitContent(InputContentInfo(uri,ClipDescription(label,arrayOf(mime)),null),InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,null)
    }
}
