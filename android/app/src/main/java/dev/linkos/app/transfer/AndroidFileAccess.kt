package dev.linkos.app.transfer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import dev.linkos.core.*
import java.io.FileOutputStream

class AndroidFileAccess(private val context:Context,private val folder:String="Download/LinkOS/Received/"):ReceiveDestination {
    private val resolver=context.contentResolver
    private var initialized=false
    fun selected(uri:Uri):SelectedFile {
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
        val values=ContentValues().apply {put(MediaStore.Downloads.DISPLAY_NAME,name);put(MediaStore.Downloads.MIME_TYPE,"application/octet-stream");put(MediaStore.Downloads.RELATIVE_PATH,folder);put(MediaStore.Downloads.IS_PENDING,1)}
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
            }
        } catch(e:Exception) {resolver.delete(uri,null,null);throw e}
    }
}
