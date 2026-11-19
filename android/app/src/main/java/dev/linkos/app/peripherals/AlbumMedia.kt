package dev.linkos.app.peripherals

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import dev.linkos.core.*
import java.security.MessageDigest
import android.graphics.Bitmap
import android.os.CancellationSignal
import android.util.Size
import java.io.ByteArrayOutputStream

/** Only fixed, user-actionable album messages may cross the peripheral boundary. */
class AlbumAccessFailure(message:String):Exception(message)

/** Session capabilities, never filesystem paths. Ordinary folder grants remain read-only. */
class AlbumMedia(private val context:Context,private val enabled:(String)->Boolean) {
    private data class Item(val peer:String,val uri:Uri,val row:PeripheralEntry,var verified:String="")
    private val items=linkedMapOf<String,Item>()
    private var owner=""
    private val thumbnails=mutableMapOf<String,CancellationSignal>()
    private fun allowed(peer:String) {
        if(!Environment.isExternalStorageManager())throw AlbumAccessFailure("未允许所有文件访问，请在手机为 LinkOS 开启此权限")
        if(!enabled(peer))throw AlbumAccessFailure("共享存储已关闭，请在手机为这台电脑开启共享存储")
    }
    fun clear(){val pending=synchronized(this){items.clear();owner="";thumbnails.values.toList().also {thumbnails.clear()}};pending.forEach {it.cancel()}}
    fun cancelThumbnail(request:String){val signal=synchronized(this){thumbnails.remove(request)};signal?.cancel()}
    fun thumbnail(peer:String,id:String,request:String,active:()->Boolean):ByteArray {
        val item=item(peer,id);val signal=CancellationSignal()
        synchronized(this){check(items[id]===item);thumbnails[request]=signal}
        var bitmap:Bitmap?=null
        try {
            check(active());signal.throwIfCanceled()
            val edge=PeripheralProtocol.THUMBNAIL_EDGE
            bitmap=context.contentResolver.loadThumbnail(item.uri,Size(edge,edge),signal)
            if(bitmap.width>edge || bitmap.height>edge) {
                val ratio=edge.toDouble()/maxOf(bitmap.width,bitmap.height)
                val scaled=Bitmap.createScaledBitmap(bitmap,maxOf(1,(bitmap.width*ratio).toInt()),maxOf(1,(bitmap.height*ratio).toInt()),true)
                if(scaled!==bitmap)bitmap.recycle();bitmap=scaled
            }
            signal.throwIfCanceled();check(active());allowed(peer)
            synchronized(this){check(items[id]===item && thumbnails[request]===signal)}
            val output=ByteArrayOutputStream()
            check(bitmap.compress(Bitmap.CompressFormat.JPEG,72,output)) {"缩略图生成失败"}
            return output.toByteArray().also {check(it.size<=PeripheralProtocol.THUMBNAIL_BYTES){"缩略图超过上限"}}
        } finally {bitmap?.recycle();synchronized(this){if(thumbnails[request]===signal)thumbnails.remove(request)}}
    }
    fun list(peer:String,offset:Int):Pair<List<PeripheralEntry>,Int?> {
        allowed(peer)
        if(offset==0) {
            val fresh=linkedMapOf<String,Item>()
            for((collection,kind) in listOf(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL) to "image",MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL) to "video")) {
                context.contentResolver.query(collection,arrayOf("_id","_display_name","_size","mime_type","date_modified"),"is_pending=0 AND is_trashed=0",null,"_id ASC")?.use {c->
                    while(c.moveToNext()) {
                        check(fresh.size<20000) {"相册超过本次 20000 项上限，未开始备份"}
                        val name=c.getString(1)?:error("相册文件名不可读")
                        check(TransferProtocol.validName(name)) {"相册包含不支持的文件名"}
                        val mime=c.getString(3)?:"$kind/*"
                        val row=PeripheralEntry(PeripheralProtocol.id(),name,false,c.getLong(2),mime,c.getLong(4))
                        check(row.size>=0 && row.mime.startsWith("$kind/")) {"相册条目无效"}
                        check(PeripheralProtocol.listingFits(listOf(row))) {"相册文件名过长"}
                        fresh[row.id]=Item(peer,ContentUris.withAppendedId(collection,c.getLong(0)),row)
                    }
                }?:error("相册不可读取")
            }
            synchronized(this){items.clear();items.putAll(fresh);owner=peer}
        }
        return synchronized(this){check(owner==peer) {"相册清单已失效，请重新备份"};PeripheralProtocol.listingPage(items.values.map {it.row},offset)}
    }
    @Synchronized private fun item(peer:String,id:String):Item {allowed(peer);return items[id]?.takeIf {it.peer==peer}?:error("相册条目已失效，请重新备份")}
    fun file(peer:String,id:String):Uri {val i=item(peer,id);check(i.row.size<=TransferProtocol.MAX_FILE) {"单个文件超过 ${TransferProtocol.MAX_FILE_LABEL}，手机原文件已保留"};return i.uri}
    private fun digest(i:Item,active:()->Boolean):String {
        check(active()) {"请求已取消"}
        val hash=MessageDigest.getInstance("SHA-256");var size=0L
        context.contentResolver.openInputStream(i.uri)?.use {input->
            val buffer=ByteArray(128*1024)
            while(true) {check(active()) {"请求已取消"};val n=input.read(buffer);if(n<0)break;size+=n;check(size<=TransferProtocol.MAX_FILE) {"文件超过传输上限"};hash.update(buffer,0,n)}
        }?:error("手机原文件无法读取")
        check(size==i.row.size) {"手机原文件已变化，未清理"}
        return hash.digest().joinToString("") {"%02x".format(it)}
    }
    fun verify(peer:String,id:String,sha:String,active:()->Boolean) {
        val i=item(peer,id);check(digest(i,active)==sha) {"手机原文件已变化，未清理"}
        synchronized(this){check(items[id]===i && active());i.verified=sha}
    }
    fun cleanupUri(peer:String,id:String,sha:String,active:()->Boolean):Uri {
        val i=item(peer,id);check(i.verified==sha && sha.matches(Regex("[0-9a-f]{64}"))) {"条目未经备份校验"}
        check(digest(i,active)==sha) {"手机原文件已变化，未清理"};return i.uri
    }
    fun delete(peer:String,id:String,sha:String,active:()->Boolean) {
        val uri=cleanupUri(peer,id,sha,active)
        check(active());check(context.contentResolver.delete(uri,null,null)==1) {"手机原文件未删除"}
        synchronized(this){items.remove(id)}
    }
}
