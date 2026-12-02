package dev.linkos.app.peripherals

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import org.json.JSONArray
import org.json.JSONObject
import dev.linkos.core.PeripheralProtocol

typealias FolderEntry=dev.linkos.core.PeripheralEntry
private data class Grant(val peer:String,val uri:String,val name:String)
class FolderFailure(message:String):Exception(message)
private fun folderCheck(condition:Boolean,message:String){if(!condition)throw FolderFailure(message)}
class PhoneFolders(private val context:Context) {
    private val prefs=context.getSharedPreferences("linkos-folders",0)
    private val storage=SharedStorageFolders(context,::allEnabled)
    fun paused(peer:String)=prefs.getBoolean("paused-$peer",false)
    fun wantsAll(peer:String):Boolean {
        val all=prefs.getBoolean("all-$peer",true)
        // Older builds also served explicit tree grants when broad storage access was absent.
        return all && (prefs.getBoolean("exclusive-all-$peer",false) ||
            android.os.Environment.isExternalStorageManager() || names(peer).isEmpty())
    }
    fun allEnabled(peer:String)=!paused(peer) && prefs.getBoolean("all-$peer",true)
    @Synchronized fun selected(peer:String)=grants().filter {it.peer==peer}.associate {Uri.parse(it.uri) to it.name}
    fun hasSelection(peer:String):Boolean {
        val readable=context.contentResolver.persistedUriPermissions.filter {it.isReadPermission}.map {it.uri}.toSet()
        val chosen=selected(peer).keys
        return chosen.isNotEmpty() && readable.containsAll(chosen)
    }
    fun active(peer:String)=!paused(peer) && (if(wantsAll(peer)) android.os.Environment.isExternalStorageManager() else hasSelection(peer))
    @Synchronized fun chooseAll(peer:String) {
        require(dev.linkos.core.PairingProtocol.validId(peer))
        val keepActive=active(peer) && android.os.Environment.isExternalStorageManager()
        check(prefs.edit().putBoolean("all-$peer",true).putBoolean("exclusive-all-$peer",true).putBoolean("paused-$peer",!keepActive).commit())
        handles.entries.removeAll {it.value.peer==peer}
        storage.clear(peer)
    }

    @Synchronized fun pause(peer:String,enabled:Boolean) {
        require(peer.matches(Regex("[0-9a-f]{64}")))
        check(prefs.edit().putBoolean("paused-$peer",enabled).commit())
        handles.entries.removeAll {it.value.peer==peer}
        storage.clear(peer)
    }
    @Synchronized fun setAll(peer:String,enabled:Boolean){require(peer.matches(Regex("[0-9a-f]{64}")));check(prefs.edit().putBoolean("all-$peer",enabled).remove("exclusive-all-$peer").remove("paused-$peer").commit());storage.clear(peer)}
    private data class Handle(val peer:String,val tree:Uri,val document:String,val row:FolderEntry)
    private val handles=linkedMapOf<String,Handle>()
    @Synchronized private fun grants():List<Grant> = runCatching {val a=JSONArray(prefs.getString("grants","[]"));(0 until a.length()).map {val j=a.getJSONObject(it);Grant(j.getString("peer"),j.getString("uri"),j.getString("name"))}}.getOrElse {error("共享目录配置无法读取")}
    private fun encode(rows:List<Grant>):String {val a=JSONArray();rows.forEach {a.put(JSONObject().put("peer",it.peer).put("uri",it.uri).put("name",it.name))};return a.toString()}
    private fun save(rows:List<Grant>)=check(prefs.edit().putString("grants",encode(rows)).commit())
    @Synchronized fun share(peer:String,uri:Uri) {
        require(peer.matches(Regex("[0-9a-f]{64}")) && DocumentsContract.isTreeUri(uri))
        val old=grants().filterNot {it.peer==peer && it.uri==uri.toString()}
        check(old.count {it.peer==peer}<32) {"最多共享 32 个文件夹，请先撤回旧共享"}
        context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val doc=DocumentsContract.getTreeDocumentId(uri)
        val name=context.contentResolver.query(DocumentsContract.buildDocumentUriUsingTree(uri,doc),arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),null,null,null)?.use {if(it.moveToFirst())it.getString(0)else null}?:"手机文件夹"
        require(name.toByteArray().size<=1024 && name.none {Character.isISOControl(it)}) {"文件夹名称无法显示"}
        save(old+Grant(peer,uri.toString(),name))
        pause(peer,false)
        handles.clear()
    }
    fun folderName(uri:Uri):String {
        require(DocumentsContract.isTreeUri(uri))
        val doc=DocumentsContract.buildDocumentUriUsingTree(uri,DocumentsContract.getTreeDocumentId(uri))
        val name=context.contentResolver.query(doc,arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,null,null)?.use { if(it.moveToFirst())it.getString(0) else null } ?: error("无法读取文件夹")
        require(name.isNotBlank() && name.toByteArray().size<=1024 && name.none {Character.isISOControl(it)})
        return name
    }
    @Synchronized fun chooseSelected(peer:String,uris:List<Uri>,start:Boolean) {
        require(dev.linkos.core.PairingProtocol.validId(peer) && uris.size in 1..32 && uris.distinct().size==uris.size)
        val old=grants()
        val other=old.filterNot {it.peer==peer}
        val current=context.contentResolver.persistedUriPermissions.filter {it.isReadPermission}.map {it.uri}.toSet()
        val obtained=mutableListOf<Uri>()
        val rows=try {
            val chosen=uris.map { uri ->
                val label=folderName(uri)
                if(uri !in current) {
                    context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    obtained.add(uri)
                }
                Grant(peer,uri.toString(),label)
            }
            val next=other+chosen
            check(prefs.edit().putString("grants",encode(next)).putBoolean("all-$peer",false).remove("exclusive-all-$peer")
                .putBoolean("paused-$peer",!start).commit())
            next
        } catch(e:Exception){obtained.forEach(::releaseRead);throw e}
        old.filter {it.peer==peer && rows.none {keep->keep.uri==it.uri}}.forEach {releaseRead(Uri.parse(it.uri))}
        handles.entries.removeAll {it.value.peer==peer}
        storage.clear(peer)
    }
    private fun releaseRead(uri:Uri){runCatching {context.contentResolver.releasePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)}}
    @Synchronized fun names(peer:String)=runCatching {grants().filter {it.peer==peer}.map {it.name}}.getOrDefault(emptyList())
    @Synchronized fun remove(peer:String) {
        setAll(peer,false)
        val all=grants();val removed=all.filter {it.peer==peer};val keep=all.filterNot {it.peer==peer}
        save(keep)
        removed.filter {g->keep.none {it.uri==g.uri}}.forEach {runCatching {context.contentResolver.releasePersistableUriPermission(Uri.parse(it.uri),Intent.FLAG_GRANT_READ_URI_PERMISSION)}}
        handles.entries.removeAll {it.value.peer==peer}
    }
    @Synchronized fun clearSession(){handles.clear();storage.clear()}
    @Synchronized private fun register(peer:String,tree:Uri,document:String,name:String,directory:Boolean,size:Long,mime:String,modified:Long):FolderEntry {
        require(name.toByteArray().size<=1024 && name.none {Character.isISOControl(it)})
        handles.values.firstOrNull {it.peer==peer && it.tree==tree && it.document==document}?.let {return it.row}
        check(handles.size<4096) {"目录条目达到本次连接上限，请重新连接"}
        val row=FolderEntry(PeripheralProtocol.id(),name,directory,size.coerceAtLeast(0),mime,modified.coerceAtLeast(0))
        handles[row.id]=Handle(peer,tree,document,row);return row
    }
    @Synchronized fun roots(peer:String):List<FolderEntry> = if(paused(peer)) emptyList()
        else if(prefs.getBoolean("exclusive-all-$peer",false))storage.roots(peer)
        else storage.roots(peer)+grants().filter {it.peer==peer}.take(32).map {g->
        val uri=Uri.parse(g.uri)
        folderCheck(context.contentResolver.persistedUriPermissions.any {it.uri==uri && it.isReadPermission},"系统已撤回目录授权，请重新选择文件夹")
        val label=g.name.take(256).let {if(it.lastOrNull()?.isHighSurrogate()==true)it.dropLast(1)else it}
        register(peer,uri,DocumentsContract.getTreeDocumentId(uri),label,true,0,DocumentsContract.Document.MIME_TYPE_DIR,0)
    }
    @Synchronized private fun handle(peer:String,id:String):Handle {
        folderCheck(!paused(peer) && !prefs.getBoolean("exclusive-all-$peer",false),"该目录已停止共享")
        val h=handles[id]?:throw FolderFailure("条目已失效，请刷新文件夹")
        folderCheck(h.peer==peer && grants().any {it.peer==peer && it.uri==h.tree.toString()},"该电脑没有目录授权")
        folderCheck(context.contentResolver.persistedUriPermissions.any {it.uri==h.tree && it.isReadPermission},"系统已撤回目录授权")
        return h
    }
    fun list(peer:String,id:String,offset:Int):Pair<List<FolderEntry>,Int?> {
        if(storage.owns(id))return storage.list(peer,id,offset)
        val h=handle(peer,id);check(h.row.directory)
        require(offset in 0..20000)
        val projection=arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_SIZE,DocumentsContract.Document.COLUMN_LAST_MODIFIED)
        val rows=mutableListOf<FolderEntry>();var index=0;var more=false
        context.contentResolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(h.tree,h.document),projection,null,null,null)?.use {c->
            while(c.moveToNext()) {
                if(index>=20000)break
                if(index++<offset)continue
                if(rows.size==50){more=true;break}
                val mime=c.getString(2)?:"application/octet-stream";val name=c.getString(1)?:continue
                if(mime.length>200)continue
                if(name.toByteArray().size>1024 || name.any {Character.isISOControl(it)})continue
                val row=register(peer,h.tree,c.getString(0),name,mime==DocumentsContract.Document.MIME_TYPE_DIR,if(c.isNull(3))0 else c.getLong(3),mime,if(c.isNull(4))0 else c.getLong(4))
                if(!PeripheralProtocol.listingFits(rows+row)){more=true;break}
                rows+=row
            }
        }?:throw FolderFailure("手机目录无法读取，请检查提供器")
        return rows to if(more)index-1 else null
    }
    @Synchronized fun file(peer:String,id:String):Pair<Uri,String> {
        if(storage.owns(id))return storage.file(peer,id)
        val h=handle(peer,id);folderCheck(!h.row.directory && h.row.size<=dev.linkos.core.TransferProtocol.MAX_FILE,"只能打开不超过 ${dev.linkos.core.TransferProtocol.MAX_FILE_LABEL} 的文件")
        folderCheck(dev.linkos.core.TransferProtocol.validName(h.row.name),"文件名称无法在电脑保存，请先重命名")
        return DocumentsContract.buildDocumentUriUsingTree(h.tree,h.document) to h.row.name
    }
}
