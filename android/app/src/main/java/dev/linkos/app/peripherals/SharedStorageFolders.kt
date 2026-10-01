package dev.linkos.app.peripherals

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.storage.StorageManager
import android.webkit.MimeTypeMap
import dev.linkos.core.PeripheralProtocol
import dev.linkos.core.TransferProtocol
import java.io.File

/** Local paths never leave the phone. Every capability is peer- and session-bound. */
class SharedStorageFolders(private val context:Context,private val enabled:(String)->Boolean) {
    private data class Handle(val peer:String,val root:File,val file:File,val row:FolderEntry)
    private val handles=linkedMapOf<String,Handle>()
    private fun allowed(peer:String)=Environment.isExternalStorageManager() && enabled(peer)
    private fun checked(root:File,file:File):File {
        val base=root.canonicalFile;val path=file.canonicalFile
        if(path!=base && !path.toPath().startsWith(base.toPath()))throw FolderFailure("目录不可访问")
        val parts=base.toPath().relativize(path.toPath()).map {it.toString()}
        if(parts.firstOrNull()=="Android" && (parts.size==1 || parts[1] in setOf("data","obb")))throw FolderFailure("系统保护目录不可访问")
        if(!path.canRead())throw FolderFailure("系统未允许读取此目录或文件")
        return path
    }
    @Synchronized fun clear(peer:String?=null){if(peer==null)handles.clear()else handles.entries.removeAll {it.value.peer==peer}}
    @Synchronized fun owns(id:String)=handles.containsKey(id)
    @Synchronized private fun register(peer:String,root:File,file:File,label:String=file.name):FolderEntry {
        val path=checked(root,file)
        handles.values.firstOrNull {it.peer==peer && it.root==root && it.file==path}?.let {return it.row}
        if(handles.size>=4096)throw FolderFailure("目录条目达到本次连接上限，请重新连接")
        val name=label.take(256).let {if(it.lastOrNull()?.isHighSurrogate()==true)it.dropLast(1)else it}
        require(name.isNotEmpty() && name.none {Character.isISOControl(it)})
        val mime=if(path.isDirectory)"vnd.android.document/directory" else MimeTypeMap.getSingleton().getMimeTypeFromExtension(path.extension.lowercase())?:"application/octet-stream"
        val row=FolderEntry(PeripheralProtocol.id(),name,path.isDirectory,if(path.isDirectory)0 else path.length(),mime,path.lastModified().coerceAtLeast(0))
        handles[row.id]=Handle(peer,root,path,row);return row
    }
    fun roots(peer:String):List<FolderEntry> {
        if(!allowed(peer))return emptyList()
        return context.getSystemService(StorageManager::class.java).storageVolumes.take(16).mapNotNull {volume->
            val root=volume.directory?.canonicalFile?:return@mapNotNull null
            if(!root.isDirectory || !root.canRead())return@mapNotNull null
            register(peer,root,root,if(volume.isPrimary)"手机共享存储" else volume.getDescription(context))
        }
    }
    @Synchronized private fun handle(peer:String,id:String):Handle {
        val h=handles[id]?:throw FolderFailure("条目已失效，请刷新文件夹")
        if(h.peer!=peer || !allowed(peer))throw FolderFailure("目录权限已撤回，请在手机开启权限")
        checked(h.root,h.file);return h
    }
    fun list(peer:String,id:String,offset:Int):Pair<List<FolderEntry>,Int?> {
        val h=handle(peer,id);require(h.row.directory && offset in 0..20000)
        val files=h.file.listFiles()?.sortedBy {it.name}?.take(20000)?:throw FolderFailure("目录无法读取")
        val rows=mutableListOf<FolderEntry>();var index=offset
        while(index<files.size) {
            if(rows.size==50)return rows to index
            val file=files[index]
            val valid=runCatching {checked(h.root,file);file.name.toByteArray().size<=1024 && file.name.none {Character.isISOControl(it)}}.getOrDefault(false)
            if(!valid){index++;continue}
            val row=register(peer,h.root,file)
            if(!PeripheralProtocol.listingFits(rows+row))return rows to index
            rows+=row;index++
        }
        return rows to null
    }
    fun file(peer:String,id:String):Pair<Uri,String> {
        val h=handle(peer,id)
        if(!h.file.isFile || h.file.length()>TransferProtocol.MAX_FILE || !TransferProtocol.validName(h.file.name))throw FolderFailure("文件无法发送，请检查名称和大小")
        return Uri.fromFile(h.file) to h.file.name
    }
}
