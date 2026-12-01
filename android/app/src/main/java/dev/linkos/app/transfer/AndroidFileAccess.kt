package dev.linkos.app.transfer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import dev.linkos.core.*
import java.io.FileOutputStream
import android.webkit.MimeTypeMap

data class ReceivedFile(val uri:Uri,val name:String,val mime:String,val size:Long)

class AndroidFileAccess(private val context:Context,private val folder:String="Download/LinkOS/Received/"):ReceiveDestination {
    private val resolver=context.contentResolver
    private var initialized=false
    private fun destinations():List<Pair<Uri,String>> = listOf(MediaStore.Downloads.EXTERNAL_CONTENT_URI to folder)+if(folder=="Download/LinkOS/Received/")listOf(MediaStore.Downloads.EXTERNAL_CONTENT_URI to "Download/LinkOS/",MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "Pictures/LinkOS/",MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "Movies/LinkOS/")else emptyList()
    fun received():List<ReceivedFile> {
        val rows=mutableListOf<Pair<ReceivedFile,Long>>()
        for((collection,path) in destinations()) {
        resolver.query(collection,arrayOf(MediaStore.Downloads._ID,MediaStore.Downloads.DISPLAY_NAME,MediaStore.Downloads.MIME_TYPE,MediaStore.Downloads.SIZE,MediaStore.Downloads.DATE_ADDED),
            "${MediaStore.Downloads.IS_PENDING}=0 AND ${MediaStore.Downloads.RELATIVE_PATH}=? AND ${MediaStore.Downloads.OWNER_PACKAGE_NAME}=?",arrayOf(path,context.packageName),"${MediaStore.Downloads.DATE_ADDED} DESC")?.use {c->
            var count=0;while(c.moveToNext() && count++<50) {val name=c.getString(1);val mime=c.getString(2).takeUnless {it=="application/octet-stream"}?:mimeFor(name);rows+=ReceivedFile(android.content.ContentUris.withAppendedId(collection,c.getLong(0)),name,mime,c.getLong(3)) to c.getLong(4)}
        }};return rows.sortedByDescending{it.second}.take(50).map{it.first}
    }
    private fun mimeFor(name:String)=MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.',"").lowercase())?:"application/octet-stream"
    fun completed(location:String):ReceivedFile? {
        if(!location.startsWith(folder))return null
        val name=location.removePrefix(folder);if(!TransferProtocol.validName(name))return null
        val collection=MediaStore.Downloads.EXTERNAL_CONTENT_URI
        return resolver.query(collection,arrayOf(MediaStore.Downloads._ID,MediaStore.Downloads.MIME_TYPE,MediaStore.Downloads.SIZE),"${MediaStore.Downloads.IS_PENDING}=0 AND ${MediaStore.Downloads.RELATIVE_PATH}=? AND ${MediaStore.Downloads.OWNER_PACKAGE_NAME}=? AND ${MediaStore.Downloads.DISPLAY_NAME}=?",arrayOf(folder,context.packageName,name),null)?.use {c->if(c.moveToFirst())ReceivedFile(android.content.ContentUris.withAppendedId(collection,c.getLong(0)),name,c.getString(1).takeUnless {it=="application/octet-stream"}?:mimeFor(name),c.getLong(2))else null}
    }
    fun selected(uri:Uri):SelectedFile {
        if(uri.scheme=="file") {
            val file=java.io.File(requireNotNull(uri.path))
            return object:SelectedFile {override val retryable=true;override val name=file.name;override fun open()=file.inputStream()}
        }
        val name=resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {c->if(c.moveToFirst()) c.getString(0) else null}?:error("无法读取文件名称")
        return object:SelectedFile {override val retryable=true;override val name=name;override fun open()=resolver.openInputStream(uri)?:error("无法读取所选文件")}
    }
    @Synchronized fun cleanAbandoned() {
        if(initialized)return
        for((collection,path) in destinations()) {
        resolver.query(collection,arrayOf(MediaStore.Downloads._ID),"${MediaStore.Downloads.IS_PENDING}=1 AND ${MediaStore.Downloads.RELATIVE_PATH}=? AND ${MediaStore.Downloads.OWNER_PACKAGE_NAME}=?",arrayOf(path,context.packageName),null)?.use { c ->
            while(c.moveToNext()) {check(resolver.delete(android.content.ContentUris.withAppendedId(collection,c.getLong(0)),null,null)==1) {"未完成收件清理失败"}}
        }
        }
        initialized=true
    }
    @Synchronized override fun create(name:String):PendingFile {
        cleanAbandoned()
        return createAt(name,mimeFor(name),folder,MediaStore.Downloads.EXTERNAL_CONTENT_URI)
    }
    fun createSaved(offer:FileControl):PendingFile {
        cleanAbandoned()
        val mime=offer.content?.mime?:error("缺少保存用途")
        val (collection,path)=when {
            mime.startsWith("image/")->MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "Pictures/LinkOS/"
            mime.startsWith("video/")->MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "Movies/LinkOS/"
            else->MediaStore.Downloads.EXTERNAL_CONTENT_URI to "Download/LinkOS/"
        }
        return createAt(offer.name,mime,path,collection,if(mime.startsWith("image/") || mime.startsWith("video/"))({uri->validateMedia(context,uri,mime)})else({_->}))
    }
    private fun createAt(name:String,mime:String,path:String,collection:Uri,beforePublish:(Uri)->Unit={}):PendingFile {
        require(TransferProtocol.validName(name))
        val values=ContentValues().apply {put(MediaStore.Downloads.DISPLAY_NAME,name);put(MediaStore.Downloads.MIME_TYPE,mime);put(MediaStore.Downloads.RELATIVE_PATH,path);put(MediaStore.Downloads.IS_PENDING,1)}
        val uri=resolver.insert(collection,values)?:error("无法创建收件文件，请检查存储空间")
        try {
            val descriptor=resolver.openFileDescriptor(uri,"w")?:error("无法打开收件文件")
            val stream=FileOutputStream(descriptor.fileDescriptor)
            return object:PendingFile {
                override val stream=stream
                private var completed=false;private var closed=false
                private fun closeStream() {if(!closed) {closed=true;try {stream.close()} finally {descriptor.close()}}}
                override fun commit():String {
                    stream.flush();stream.fd.sync();closeStream()
                    beforePublish(uri)
                    check(resolver.update(uri,ContentValues().apply {put(MediaStore.Downloads.IS_PENDING,0)},null,null)==1) {"无法完成收件保存"}
                    completed=true
                    val savedName=resolver.query(uri,arrayOf(MediaStore.Downloads.DISPLAY_NAME),null,null,null)?.use {c->if(c.moveToFirst()) c.getString(0) else name}?:name
                    return "$path$savedName"
                }
                override fun abort() {try {closeStream()} finally {if(!completed) check(resolver.delete(uri,null,null)==1) {"未完成文件清理失败"}}}
                override fun discard() {try {closeStream()} finally {check(resolver.delete(uri,null,null)==1) {"已取消收件清理失败"};completed=false}}
            }
        } catch(e:Exception) {resolver.delete(uri,null,null);throw e}
    }
}

internal fun validateMedia(context:Context,uri:Uri,mime:String) {
    if(mime.startsWith("image/")) {
        val options=android.graphics.BitmapFactory.Options().apply {inJustDecodeBounds=true}
        context.contentResolver.openInputStream(uri)?.use {android.graphics.BitmapFactory.decodeStream(it,null,options);Unit}?:error("图片无法读取")
        require(options.outWidth>0 && options.outHeight>0 && options.outMimeType==mime){"图片内容与格式不符"}
    }else{
        android.media.MediaMetadataRetriever().use {r->
            r.setDataSource(context,uri)
            require(r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_MIMETYPE)==mime && (r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?:0)>0){"视频内容与格式不符"}
        }
    }
}
