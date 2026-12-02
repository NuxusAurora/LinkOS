package dev.linkos.app.clipboard

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import dev.linkos.app.transfer.AndroidFileAccess
import dev.linkos.app.transfer.validateMedia
import dev.linkos.core.*
import kotlinx.coroutines.*
import java.io.File

/** Composition of file transport with the native clipboard; no UI or pairing ownership. */
class AndroidMediaClipboard(private val context:Context,private val files:AndroidFileAccess,private val native:AndroidClipboard,private val clipboard:ClipboardController,private val scope:CoroutineScope,
    private val root:File=File(context.filesDir,"clipboard")):ReceiveDestination {
    private var cleaned=false
    private var legacyFiles=emptyList<File>()
    @Synchronized fun cleanAbandoned(){
        if(cleaned)return
        for(dir in listOf(File(root,"outgoing"),File(root,"incoming"))){
            val entries=dir.listFiles()?.filter{it.isFile && !java.nio.file.Files.isSymbolicLink(it.toPath())}?:emptyList()
            entries.filter{if(dir.name=="outgoing")it.name.matches(Regex("[0-9a-f-]{32,36}\\.(png|jpg|webp|gif|bmp|mp4|webm|3gp)"))else it.name.matches(Regex("[0-9a-f]{32}\\.partial"))}.forEach{check(it.delete()){"临时媒体无法清理"}}
            if(dir.name=="incoming")legacyFiles=entries.filter{it.name.matches(Regex("[0-9a-f]{32}\\.(png|jpg|webp|gif|bmp|mp4|webm|3gp)"))}
        }
        cleaned=true
    }
    @Synchronized private fun takeLegacyFiles():List<File>{val files=legacyFiles;legacyFiles=emptyList();return files}
    private class Delivery(val total:Int,val directOnly:Boolean) {
        private val ids=java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        var completed=0
        var failed=0
        fun register(id:String){ids.add(id)}
        fun finish(id:String,applied:Boolean):Boolean {
            if(!ids.remove(id))return false
            if(applied)completed++ else failed++
            return true
        }
    }
    private var outgoing:Delivery?=null
    fun progress(state:TransferState){
        if(state.purpose!="clipboard" || state.direction!="send")return
        val expected=outgoing?:return
        if(state.active || !expected.finish(state.id,state.phase=="completed"))return
        finishDelivery(expected)
    }
    private fun finishDelivery(expected:Delivery) {
        if(outgoing===expected && expected.completed+expected.failed>=expected.total) {
            outgoing=null
            clipboard.mediaStatus(when {
                expected.failed>0 -> "部分设备未能同步媒体"
                expected.directOnly -> "已同步到电脑，可以粘贴"
                expected.total==1 -> "已同步到对端，可以粘贴"
                else -> "已同步到 ${expected.completed} 台设备"
            })
        }
    }
    override fun create(name:String)=files.create(name)
    fun groupDestination(peer:String):ReceiveDestination=object:ReceiveDestination {
        override fun create(name:String)=files.create(name)
        override fun create(offer:FileControl):PendingFile {
            if(offer.content==null)return files.create(offer.name)
            require(offer.content?.purpose=="clipboard"){"组网文件用途无效"}
            return this@AndroidMediaClipboard.create(offer,clipboard.groupMediaLease(peer))
        }
    }
    override fun create(offer:FileControl)=create(offer,clipboard.directMediaLease())
    private fun create(offer:FileControl,permit:(()->Boolean)?):PendingFile {
        cleanAbandoned()
        val content=offer.content?:return files.create(offer.name)
        require(content.valid(offer.size))
        if(content.purpose=="save")return files.createSaved(offer)
        check(permit!=null && permit()){"共享剪贴板未开启"}
        val revision=native.revision
        val dir=File(root,"incoming").apply {check(mkdirs() || isDirectory)}
        val path=File(dir,"${offer.id}.${extension(content.mime)}")
        val partial=File(dir,"${offer.id}.partial")
        check(!path.exists() && partial.createNewFile()){"媒体缓存已存在"}
        val output=try{partial.outputStream()}catch(e:Exception){partial.delete();throw e};var published=false;var closed=false
        fun close(){if(!closed){closed=true;output.close()}}
        return object:PendingFile {
            override val stream=object:java.io.OutputStream(){
                override fun write(b:Int){check(permit());output.write(b)}
                override fun write(b:ByteArray,off:Int,len:Int){
                    check(permit() && native.revision==revision){"复制内容已变化或共享已关闭"}
                    output.write(b,off,len)
                }
            }
            override fun commit():String {
                output.flush();output.fd.sync();close()
                validateMedia(context,FileProvider.getUriForFile(context,"${context.packageName}.clipboard",partial),content.mime)
                java.nio.file.Files.move(partial.toPath(),path.toPath())
                val uri=FileProvider.getUriForFile(context,"${context.packageName}.clipboard",path)
                val previous=runBlocking(Dispatchers.Main.immediate) {
                    check(permit() && native.revision==revision){"复制内容已变化或共享已关闭"}
                    val old=native.writeMedia(uri,content.mime,revision);published=true;clipboard.mediaStatus("已收到对端媒体，可以粘贴");old
                }
                // Keep the current URI available across process exit for OS paste grants.
                val old=previous?.takeIf{it.authority=="${context.packageName}.clipboard"}?.lastPathSegment?.let{File(dir,it)}
                (takeLegacyFiles()+listOfNotNull(old)).distinct().filter{it!=path}.forEach{it.delete()}
                return "剪贴板"
            }
            override fun abort(){close();partial.delete();if(!published)path.delete()}
            override fun discard()=abort()
        }
    }
    fun capture(uri:Uri,mime:String,transport:TransferController,copiedAt:Long):Boolean {
        val targets=clipboard.mediaTargets(transport,copiedAt)
        if(targets.isEmpty())return false
        val revision=native.revision
        val delivery=Delivery(targets.size,targets.size==1 && targets.single().first===transport)
        outgoing=delivery
        clipboard.mediaStatus("正在准备媒体剪贴板")
        scope.launch {
            val path=File(File(root,"outgoing"),"${java.util.UUID.randomUUID()}.${extension(mime)}")
            // Keep one snapshot until every independent sender has released its reference.
            val users=java.util.concurrent.atomic.AtomicInteger(1)
            fun release(){if(users.decrementAndGet()==0)path.delete()}
            try {
                withContext(Dispatchers.IO) {
                    cleanAbandoned()
                    val dir=requireNotNull(path.parentFile)
                    check(dir.mkdirs() || dir.isDirectory)
                    val limit=if(mime.startsWith("image/"))32L*1024*1024 else 256L*1024*1024
                    context.contentResolver.openInputStream(uri)?.use {input->path.outputStream().use {output->
                        val buffer=ByteArray(65536)
                        var total=0L
                        while(true){
                            ensureActive()
                            val n=input.read(buffer)
                            if(n<0)break
                            total+=n
                            require(total<=limit){"媒体剪贴板超过大小限制"}
                            check(native.revision==revision && targets.any { it.second() }){"复制内容已变化或共享已关闭"}
                            output.write(buffer,0,n)
                        }
                        require(total>0){"媒体内容为空"}
                    }}?:error("复制的媒体无法读取")
                }
                coroutineScope { for((files,permit) in targets)launch {
                    fun current()=permit() && native.revision==revision
                    while(files.state.value.active && current())delay(100)
                    if(!current()){delivery.failed++;finishDelivery(delivery);return@launch}
                    users.incrementAndGet()
                    val source=object:SelectedFile {
                        override val name="剪贴板${if(mime.startsWith("image/"))"图片" else "视频"}.${extension(mime)}"
                        override val content=FileContent("clipboard",mime)
                        override fun open()=path.inputStream()
                        override fun valid()=permit() && native.revision==revision
                        override fun release(){if(users.decrementAndGet()==0)path.delete()}
                    }
                    try {files.send(source,delivery::register)}
                    catch(_:Exception){source.release();delivery.failed++;finishDelivery(delivery)}
                } }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){if(outgoing===delivery){outgoing=null;clipboard.mediaStatus(e.message?:"媒体未能同步，请重新复制")}}
            finally{release()}
        }
        return true
    }
    private fun extension(mime:String)=when(mime){"image/png"->"png";"image/jpeg"->"jpg";"image/webp"->"webp";"image/gif"->"gif";"image/bmp"->"bmp";"video/mp4"->"mp4";"video/webm"->"webm";"video/3gpp"->"3gp";else->error("媒体格式不支持")}
}

class ClipboardFileProvider:FileProvider() {
    override fun openFile(uri:Uri,mode:String):android.os.ParcelFileDescriptor {
        require(mode=="r"){"剪贴板只允许读取"}
        return requireNotNull(super.openFile(uri,mode))
    }
}
