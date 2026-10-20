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
    fun received():List<ReceivedFile> {
        val rows=mutableListOf<ReceivedFile>();val collection=MediaStore.Downloads.EXTERNAL_CONTENT_URI
        resolver.query(collection,arrayOf(MediaStore.Downloads._ID,MediaStore.Downloads.DISPLAY_NAME,MediaStore.Downloads.MIME_TYPE,MediaStore.Downloads.SIZE),
            "${MediaStore.Downloads.IS_PENDING}=0 AND ${MediaStore.Downloads.RELATIVE_PATH}=? AND ${MediaStore.Downloads.OWNER_PACKAGE_NAME}=?",arrayOf(folder,context.packageName),"${MediaStore.Downloads.DATE_ADDED} DESC")?.use {c->
            while(c.moveToNext() && rows.size<50) {val name=c.getString(1);val mime=c.getString(2).takeUnless {it=="application/octet-stream"}?:mimeFor(name);rows+=ReceivedFile(android.content.ContentUris.withAppendedId(collection,c.getLong(0)),name,mime,c.getLong(3))}
        };return rows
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
            return object:SelectedFile {override val name=file.name;override fun open()=file.inputStream()}
        }
        val name=resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {c->if(c.moveToFirst()) c.getString(0) else null}?:error("无法读取文件名称")
        return object:SelectedFile {override val name=name;override fun open()=resolver.openInputStream(uri)?:error("无法读取所选文件")}
    }
    @Synchronized fun cleanAbandoned() {
        if(initialized)return
        val collection=MediaStore.Downloads.EXTERNAL_CONTENT_URI
        resolver.query(collection,arrayOf(MediaStore.Downloads._ID),"${MediaStore.Downloads.IS_PENDING}=1 AND ${MediaStore.Downloads.RELATIVE_PATH}=? AND ${MediaStore.Downloads.OWNER_PACKAGE_NAME}=?",arrayOf(folder,context.packageName),null)?.use { c ->
            while(c.moveToNext()) {check(resolver.delete(android.content.ContentUris.withAppendedId(collection,c.getLong(0)),null,null)==1) {"未完成收件清理失败"}}
        }
        initialized=true
    }
    @Synchronized override fun create(name:String):PendingFile {
        cleanAbandoned()
        require(TransferProtocol.validName(name))
        val values=ContentValues().apply {put(MediaStore.Downloads.DISPLAY_NAME,name);put(MediaStore.Downloads.MIME_TYPE,mimeFor(name));put(MediaStore.Downloads.RELATIVE_PATH,folder);put(MediaStore.Downloads.IS_PENDING,1)}
        val uri=resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values)?:error("无法创建收件文件，请检查存储空间")
        try {
            val descriptor=resolver.openFileDescriptor(uri,"w")?:error("无法打开收件文件")
            val stream=FileOutputStream(descriptor.fileDescriptor)
            return object:PendingFile {
                override val stream=stream
                private var completed=false;private var closed=false
                private fun closeStream() {if(!closed) {closed=true;try {stream.close()} finally {descriptor.close()}}}
                override fun commit():String {
                    stream.flush();stream.fd.sync();closeStream()
                    check(resolver.update(uri,ContentValues().apply {put(MediaStore.Downloads.IS_PENDING,0)},null,null)==1) {"无法完成收件保存"}
                    completed=true
                    val savedName=resolver.query(uri,arrayOf(MediaStore.Downloads.DISPLAY_NAME),null,null,null)?.use {c->if(c.moveToFirst()) c.getString(0) else name}?:name
                    return "$folder$savedName"
                }
                override fun abort() {try {closeStream()} finally {if(!completed) check(resolver.delete(uri,null,null)==1) {"未完成文件清理失败"}}}
                override fun discard() {try {closeStream()} finally {check(resolver.delete(uri,null,null)==1) {"已取消收件清理失败"};completed=false}}
            }
        } catch(e:Exception) {resolver.delete(uri,null,null);throw e}
    }
}
