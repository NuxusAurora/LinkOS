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
class AndroidMediaClipboard(private val context:Context,private val files:AndroidFileAccess,private val native:AndroidClipboard,private val clipboard:ClipboardController,private val scope:CoroutineScope):ReceiveDestination {
    private val root=File(context.filesDir,"clipboard")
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
    @Volatile private var outgoing:Triple<Long,Long,String>?=null
    fun progress(state:TransferState){
        if(state.purpose!="clipboard" || state.direction!="send")return
        val expected=outgoing?:return
        if(expected.third!=state.id)return
        if(!clipboard.ready() || expected.first!=clipboard.epoch || expected.second!=native.revision){outgoing=null;return}
        clipboard.mediaStatus(when(state.phase){"completed"->"已同步到电脑，可以粘贴";"failed","cancelled","rejected"->"媒体未同步，请重新复制";else->"正在同步媒体剪贴板"})
        if(!state.active)outgoing=null
    }
    override fun create(name:String)=files.create(name)
    override fun create(offer:FileControl):PendingFile {
        cleanAbandoned()
        val content=offer.content?:return files.create(offer.name)
        require(content.valid(offer.size))
        if(content.purpose=="save")return files.createSaved(offer)
        check(clipboard.ready() && clipboard.mediaSupported){"共享剪贴板未开启"}
        val epoch=clipboard.epoch;val revision=native.revision
        val dir=File(root,"incoming").apply {check(mkdirs() || isDirectory)}
        val path=File(dir,"${offer.id}.${extension(content.mime)}")
        val partial=File(dir,"${offer.id}.partial")
        check(!path.exists() && partial.createNewFile()){"媒体缓存已存在"}
        val stream=try{partial.outputStream()}catch(e:Exception){partial.delete();throw e};var published=false;var closed=false
        fun close(){if(!closed){closed=true;stream.close()}}
        return object:PendingFile {
            override val stream=stream
            override fun commit():String {
                stream.flush();stream.fd.sync();close()
                validateMedia(context,FileProvider.getUriForFile(context,"${context.packageName}.clipboard",partial),content.mime)
                java.nio.file.Files.move(partial.toPath(),path.toPath())
                val uri=FileProvider.getUriForFile(context,"${context.packageName}.clipboard",path)
                val previous=runBlocking(Dispatchers.Main.immediate) {
                    check(clipboard.ready() && clipboard.mediaSupported && clipboard.epoch==epoch && native.revision==revision){"复制内容已变化或共享已关闭"}
                    val old=native.writeMedia(uri,content.mime,revision);published=true;clipboard.mediaStatus("已收到电脑媒体，可以粘贴");old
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
    fun capture(uri:Uri,mime:String,transport:TransferController):Boolean {
        if(!clipboard.ready() || !clipboard.mediaSupported || transport.state.value.active)return false
        val epoch=clipboard.epoch;val revision=native.revision
        outgoing=null
        clipboard.mediaStatus("正在准备媒体剪贴板")
        scope.launch {
            var source:SelectedFile?=null
            var stagedPath:File?=null
            try {
                source=withContext(Dispatchers.IO) {
                    cleanAbandoned()
                    val dir=File(root,"outgoing").apply{check(mkdirs() || isDirectory)}
                    val path=File(dir,"${java.util.UUID.randomUUID()}.${extension(mime)}")
                    stagedPath=path
                    try {
                        val limit=if(mime.startsWith("image/"))32L*1024*1024 else 256L*1024*1024
                        context.contentResolver.openInputStream(uri)?.use {input->path.outputStream().use {output->
                            val buffer=ByteArray(65536);var total=0L
                            while(true){ensureActive();val n=input.read(buffer);if(n<0)break;if(n==0)continue;total+=n;require(total<=limit){"媒体剪贴板超过大小限制"};output.write(buffer,0,n)}
                            require(total>0){"媒体内容为空"}
                        }}?:error("复制的媒体无法读取")
                        object:SelectedFile {
                            override val name="剪贴板${if(mime.startsWith("image/"))"图片" else "视频"}.${extension(mime)}"
                            override val content=FileContent("clipboard",mime)
                            override fun open()=path.inputStream()
                            override fun valid()=clipboard.ready() && clipboard.mediaSupported && clipboard.epoch==epoch && native.revision==revision
                            override fun release(){path.delete()}
                        }
                    }catch(e:Exception){path.delete();throw e}
                }
                check(source.valid()){"复制内容已变化，请重新复制"}
                transport.send(source){id->outgoing=Triple(epoch,revision,id)};source=null;stagedPath=null
            }catch(e:CancellationException){throw e}
            catch(e:Exception){outgoing=null;clipboard.mediaStatus(e.message?:"媒体未能同步，请重新复制")}
            finally{source?.release();stagedPath?.delete()}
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
