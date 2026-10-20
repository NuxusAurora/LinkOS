package dev.linkos.app.mirror

import android.content.*
import android.database.MatrixCursor
import android.net.Uri
import android.os.*
import android.provider.OpenableColumns
import dev.linkos.app.transfer.ReceivedFile
import java.io.File
import java.util.UUID

/** Read-only, opaque per-file grants. Public receipts are never removed by this cache. */
class MirrorContentProvider:ContentProvider() {
    override fun onCreate()=true
    private fun row(uri:Uri):Entry=synchronized(lock){
        require(uri.authority==context!!.packageName+".mirror" && uri.pathSegments.size==1)
        val id=uri.lastPathSegment!!;require(id.matches(Regex("[a-f0-9]{32}")))
        val file=File(root(context!!),id)
        entries[id]?:run {
            val remaining=(file.lastModified()+TTL-System.currentTimeMillis()).coerceAtMost(TTL)
            if(!file.isFile || remaining<=0 || file.canonicalFile.parentFile!=root(context!!).canonicalFile)throw java.io.FileNotFoundException()
            val name=uri.getQueryParameter("name")?:id;require(dev.linkos.core.TransferProtocol.validName(name))
            val mime=uri.getQueryParameter("mime")?:"application/octet-stream";require(mime.length<=128&&mime.matches(Regex("[a-zA-Z0-9.+-]+/[a-zA-Z0-9.+-]+")))
            Entry(file,name,mime,SystemClock.elapsedRealtime()+remaining).also {entries[id]=it}
        }
    }
    override fun getType(uri:Uri)=row(uri).mime
    override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):android.database.Cursor {
        val e=row(uri);val columns=(projection?:arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE)).filter {it in setOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE)}.toTypedArray()
        return MatrixCursor(columns).apply {addRow(columns.map {if(it==OpenableColumns.SIZE)e.file.length() else e.name})}
    }
    override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor {
        require(mode=="r"){"Read only"};val e=row(uri)
        return synchronized(lock){e.open++;try {ParcelFileDescriptor.open(e.file,ParcelFileDescriptor.MODE_READ_ONLY,Handler(Looper.getMainLooper())) {synchronized(lock){e.open--;e.until=SystemClock.elapsedRealtime()+TTL;e.file.setLastModified(System.currentTimeMillis())}}}catch(t:Exception){e.open--;throw t}}
    }
    override fun insert(uri:Uri,values:ContentValues?):Uri?=throw SecurityException("Read only")
    override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?)=throw SecurityException("Read only")
    override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?)=throw SecurityException("Read only")
    companion object {
        private const val TTL=600_000L
        private val lock=Any()
        private data class Entry(val file:File,val name:String,val mime:String,var until:Long,var open:Int=0)
        private val entries=mutableMapOf<String,Entry>()
        private fun root(c:Context)=File(c.cacheDir,"mirror-content").apply {mkdirs()}
        fun clean(c:Context)=synchronized(lock){
            val now=SystemClock.elapsedRealtime();val expired=entries.filterValues {it.open==0 && it.until<=now}.keys.toList()
            expired.forEach {id->entries.remove(id)?.let {c.revokeUriPermission(uri(c,id,it.name,it.mime),Intent.FLAG_GRANT_READ_URI_PERMISSION);it.file.delete()}}
            root(c).listFiles()?.filter {f->entries.values.none {it.file==f} && System.currentTimeMillis()-f.lastModified()>TTL}?.forEach {it.delete()}
        }
        fun stage(c:Context,receipt:ReceivedFile,live:()->Boolean={true}):Uri=synchronized(lock){
            clean(c);require(receipt.size in 0..64L*1024*1024){"插入内容最大64MiB，文件已保存"}
            val files=root(c).listFiles()?.toList().orEmpty()
            require(files.size<20 && files.sumOf {it.length()}+receipt.size<=256L*1024*1024){"内容缓存已满，文件已保存"}
            val available=minOf(64L*1024*1024,256L*1024*1024-files.sumOf {it.length()})
            val id=UUID.randomUUID().toString().replace("-","");val file=File(root(c),id)
            try {c.contentResolver.openInputStream(receipt.uri)!!.use {source->file.outputStream().use {out->val b=ByteArray(65536);var total=0L;while(true){check(live()){ "内容交付已取消" };val n=source.read(b);if(n<0)break;total+=n;require(total<=available);out.write(b,0,n)}}};check(live())
                entries[id]=Entry(file,receipt.name,receipt.mime,SystemClock.elapsedRealtime()+TTL)
                uri(c,id,receipt.name,receipt.mime)
            }catch(e:Exception){file.delete();throw e}
        }
        private fun uri(c:Context,id:String,name:String,mime:String)=Uri.Builder().scheme("content").authority(c.packageName+".mirror").appendPath(id).appendQueryParameter("name",name).appendQueryParameter("mime",mime).build()
    }
}
