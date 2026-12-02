package dev.linkos.app.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import dev.linkos.core.ClipboardController
import dev.linkos.core.ClipboardPort
import dev.linkos.core.ClipboardProtocol

class AndroidClipboard(private val context:Context):ClipboardPort {
    private val manager=context.getSystemService(ClipboardManager::class.java)
    private var focused=false
    private var listener:ClipboardManager.OnPrimaryClipChangedListener?=null
    private var controller:ClipboardController?=null
    var onMedia:((android.net.Uri,String,Long)->Boolean)?=null
    @Volatile var revision=0L;private set
    private var lastMediaKey:String?=null
    private var expectedUri:android.net.Uri?=null
    private var leasedMedia:android.net.Uri?=null
    override fun write(text:String,sensitive:Boolean) {
        // Binder delivers OnPrimaryClipChanged asynchronously. Invalidate a
        // pending media apply before the native text write can change the OS clip.
        revision++;expectedUri=null;lastMediaKey=null
        val clip=ClipData.newPlainText("LinkOS",text)
        clip.description.extras=PersistableBundle().apply {
            putBoolean("dev.linkos.clipboard.ORIGIN",true)
            if(sensitive)putBoolean("android.content.extra.IS_SENSITIVE",true)
        }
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
    fun captureFromFocusedWindow(hasFocus:Boolean,textCopiedAfter:Long?=null):Boolean {
        val controller=controller?:return false
        if(!hasFocus || !controller.ready())return false
        try {
            val clip=manager.primaryClip
            // Automatic gestures only synchronize a fresh plain-text copy; never
            // fall through to an older clip or start a media capture.
            if(textCopiedAfter!=null && (clip==null || clip.description.timestamp<textCopiedAfter ||
                    clip.itemCount!=1 || clip.getItemAt(0).uri!=null ||
                    !clip.description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN)))return false
            if(clip==null){if(lastMediaKey!="empty"){revision++;lastMediaKey="empty";expectedUri=null};controller.baseline(null);return false}
            if(clip.itemCount!=1){val key="other:${clip.description.timestamp}:${clip.itemCount}";if(lastMediaKey!=key){revision++;lastMediaKey=key};controller.baseline(null);expectedUri=null;return false}
            if(clip.itemCount==1) {
                if(clip.description.extras?.getBoolean("dev.linkos.clipboard.ORIGIN")==true)return false
                val sensitive=clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE")==true
                val item=clip.getItemAt(0);val uri=item.uri
                if(uri!=null) {
                    val key="uri:${clip.description.timestamp}:$uri"
                    if(key==lastMediaKey)return false
                    // A new local copy supersedes a pending receive, including private or unsupported files.
                    revision++;lastMediaKey=key
                    controller.baseline(null)
                    if(sensitive)return false
                    if(uri==expectedUri || uri.authority=="${context.packageName}.clipboard")return false
                    val mime=context.contentResolver.getType(uri)?:clip.description.getMimeType(0)
                    if(uri.scheme!="content" || !dev.linkos.core.FileContent("clipboard",mime).valid(1))return false
                    if(!controller.mediaSupported){controller.mediaStatus("双方更新后才能同步媒体");return false}
                    val sent=onMedia?.invoke(uri,mime,clip.description.timestamp)==true
                    if(!sent)lastMediaKey=null
                    return sent
                }
                // A new local text copy supersedes any media snapshot still being prepared.
                if(clip.description.timestamp.toString()!=lastMediaKey){revision++;lastMediaKey=clip.description.timestamp.toString()}
                if(clip.description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN)) {
                    val text=item.text?.toString() ?: return false
                    return controller.capture(text,shareWithGroup=!sensitive,copiedAt=clip.description.timestamp)
                }
            }
        } catch(_:Exception){controller.mediaStatus("媒体无法读取，请重新复制");return false}
        controller.baseline(null);return false
    }
    fun writeMedia(uri:android.net.Uri,mime:String,expectedRevision:Long):android.net.Uri? {
        check(revision==expectedRevision){"复制内容已变化，请重新复制"}
        expectedUri=uri;revision++;lastMediaKey=null
        val clip=ClipData("LinkOS",arrayOf(mime),ClipData.Item(uri))
        clip.description.extras=PersistableBundle().apply { putBoolean("dev.linkos.clipboard.ORIGIN",true) }
        try {manager.setPrimaryClip(clip)}
        catch(e:Exception){expectedUri=null;throw e}
        controller?.baseline(null)
        val previous=leasedMedia;leasedMedia=uri;return previous
    }
    fun read():String?=try {
        val clip=manager.primaryClip
        if(clip==null || clip.itemCount!=1 || !clip.description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN))null
        else clip.getItemAt(0).text?.toString()?.takeIf {ClipboardProtocol.validText(it)}
    }catch(_:SecurityException){null}
    fun close(){listener?.let {manager.removePrimaryClipChangedListener(it)};listener=null;controller=null;onMedia=null}
}
