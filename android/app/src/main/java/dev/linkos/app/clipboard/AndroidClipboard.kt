package dev.linkos.app.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import dev.linkos.core.ClipboardController
import dev.linkos.core.ClipboardPort
import dev.linkos.core.ClipboardProtocol

class AndroidClipboard(context:Context):ClipboardPort {
    private val manager=context.getSystemService(ClipboardManager::class.java)
    private var focused=false
    private var listener:ClipboardManager.OnPrimaryClipChangedListener?=null
    private var controller:ClipboardController?=null
    override fun write(text:String,sensitive:Boolean) {
        val clip=ClipData.newPlainText("LinkOS",text)
        if(sensitive)clip.description.extras=PersistableBundle().apply {putBoolean("android.content.extra.IS_SENSITIVE",true)}
        manager.setPrimaryClip(clip)
    }
    fun connect(controller:ClipboardController) {
        this.controller=controller
        val callback=ClipboardManager.OnPrimaryClipChangedListener {if(focused)capture()}
        listener=callback;manager.addPrimaryClipChangedListener(callback)
    }
    fun focus(value:Boolean) {focused=value;if(value)capture()}
    fun capture() {
        captureFromFocusedWindow(focused)
    }
    /** One explicit overlay tap; the caller supplies the actual window focus callback.
     * Does not grant a lasting read lease or alter the Activity's focus state. */
    fun captureFromFocusedWindow(hasFocus:Boolean):Boolean {
        val controller=controller?:return false
        if(!hasFocus || !controller.ready())return false
        return read()?.let {controller.capture(it)}?:false
    }
    fun read():String?=try {
        val clip=manager.primaryClip
        if(clip==null || clip.itemCount!=1 || !clip.description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN))null
        else clip.getItemAt(0).text?.toString()?.takeIf {ClipboardProtocol.validText(it)}
    }catch(_:SecurityException){null}
    fun close(){listener?.let {manager.removePrimaryClipChangedListener(it)};listener=null;controller=null}
}
