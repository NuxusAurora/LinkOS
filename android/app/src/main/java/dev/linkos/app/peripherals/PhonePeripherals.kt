package dev.linkos.app.peripherals

import android.app.*
import android.content.Context
import android.content.Intent
import dev.linkos.core.*
import dev.linkos.app.transfer.AndroidFileAccess
import kotlinx.coroutines.*

class PhonePeripherals(private val context:Context,private val files:TransferController,private val fileAccess:AndroidFileAccess,private val scope:CoroutineScope,val open:()->PendingIntent,private val present:(PeripheralRequest)->Unit):PeripheralAccess {
    lateinit var controller:PeripheralController
    val folders=PhoneFolders(context)
    val album=AlbumMedia(context){folders.allEnabled(it)}
    val albumAuthorized=java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val workers=java.util.concurrent.ConcurrentHashMap<String,Job>()
    private data class Delivery(val transfer:String,val job:Job,val cleanup:()->Unit)
    private val deliveries=java.util.concurrent.ConcurrentHashMap<String,Delivery>()
    private val pendingCleanups=java.util.concurrent.ConcurrentHashMap<String,()->Unit>()
    override fun request(request:PeripheralRequest) {
        val peer=controller.state.value.connectedId?:error("电脑已断开")
        if(request.cameraFlip) {
            controller.status(request.id,"starting","正在翻转摄像头")
            context.startService(Intent(context,CaptureService::class.java).putExtra("flipId",request.id))
            return
        }
        if (request.local && request.op in setOf("camera", "microphone")) {
            val camera = request.op == "camera"
            val permission = if (camera) android.Manifest.permission.CAMERA else android.Manifest.permission.RECORD_AUDIO
            check(context.checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                if (camera) "请允许相机权限后重试" else "请允许麦克风权限后重试"
            }
            controller.status(request.id, "waiting", if (camera) "正在开启摄像头" else "正在开启麦克风")
            context.startForegroundService(Intent(context, CaptureService::class.java).putExtra("id", request.id))
            return
        }
        when(request.op) {
            "album_delete" -> {controller.status(request.id,"waiting","请在手机确认清理已备份内容");present(request)}
            "camera","microphone","photo" -> {controller.status(request.id,"waiting",if(request.op=="photo")"正在打开拍照界面" else "正在开启手机采集");present(request)}
            "stop" -> {
                album.cancelThumbnail(request.entry)
                runCatching {context.startService(Intent(context,CaptureService::class.java).putExtra("stopId",request.entry))}
                workers.remove(request.entry)?.cancel()
                deliveries.remove(request.entry)?.let {it.job.cancel();if(files.state.value.id==it.transfer)files.cancel();it.cleanup()}
                pendingCleanups.remove(request.entry)?.invoke()
            }
            else -> {
                val job=scope.launch(Dispatchers.IO,start=CoroutineStart.LAZY) {
                try {
                    when(request.op) {
                        "album" -> {
                            val(rows,next)=album.list(peer,request.offset)
                            ensureActive();check(controller.active(request.id))
                            controller.listing(request.id,rows,next);controller.finish(request.id,"completed","相册已读取")
                        }
                        "album_fetch" -> withContext(Dispatchers.Main.immediate){deliver(request.id,fileAccess.selected(album.file(peer,request.entry)))}
                        "album_thumbnail" -> {
                            val jpeg=album.thumbnail(peer,request.entry,request.id){controller.active(request.id)}
                            ensureActive();controller.thumbnail(request.id,jpeg)
                            controller.finish(request.id,"completed","缩略图已读取")
                        }
                        "album_verify" -> {
                            album.verify(peer,request.entry,request.sha256){controller.active(request.id)}
                            controller.finish(request.id,"completed","备份内容校验成功，手机原文件保留")
                        }
                        "album_commit" -> {
                            val original=controller.current(request.entry)?:error("清理请求已失效")
                            check(original.op=="album_delete" && original.sha256==request.sha256 && albumAuthorized.remove(original.id))
                            album.delete(peer,original.entry,request.sha256){controller.active(request.id) && controller.active(original.id)}
                            controller.finish(original.id,"completed","对应原文件已清理")
                            controller.finish(request.id,"completed","对应原文件已清理")
                        }
                        "roots","list" -> {
                            val (rows,next)=if(request.op=="roots")PeripheralProtocol.listingPage(folders.roots(peer),request.offset) else folders.list(peer,request.entry,request.offset)
                            ensureActive();if(!controller.active(request.id))return@launch
                            controller.listing(request.id,rows,next)
                            controller.finish(request.id,"completed",if(rows.isEmpty())"没有可用条目，请在手机共享文件夹" else "目录已读取")
                        }
                        "fetch" -> {
                            val(uri,_)=folders.file(peer,request.entry)
                            withContext(Dispatchers.Main.immediate){deliver(request.id,fileAccess.selected(uri))}
                        }
                    }
                } catch(e:CancellationException){throw e} catch(e:Exception){controller.finish(request.id,"failed",if(e is AlbumAccessFailure)e.message?:"相册访问未获允许" else if(request.op.startsWith("album"))"相册操作失败，请检查权限、文件变化和 ${TransferProtocol.MAX_FILE_LABEL} 上限；未完成项目保留" else if(e is FolderFailure)e.message?:"目录读取失败" else "手机目录读取失败，请重新授权或重试")}
                finally {workers.remove(request.id)}
            }
                workers[request.id]=job;job.start()
            }
        }
    }
    fun deliver(id:String,file:SelectedFile,cleanup:()->Unit={}) {
        check(controller.active(id)) {"请求已取消"}
        pendingCleanups[id]=cleanup
        val release={pendingCleanups.remove(id)?.invoke();Unit}
        try {files.send(file) {transferId->
            try {
            check(controller.active(id)) {"请求已取消"}
            controller.delivery(id,transferId)
            controller.status(id,"transferring","正在准备并发送到电脑")
            val job=scope.launch(start=CoroutineStart.LAZY) {
                files.state.collect {s->if(s.id==transferId && s.phase in setOf("completed","failed","cancelled","rejected")) {
                    controller.finish(id,if(s.phase=="completed")"completed" else "failed",if(s.phase=="completed")"文件已发送到电脑" else "手机文件准备或传输失败，请重试")
                    deliveries.remove(id)?.cleanup?.invoke()
                    throw CancellationException("delivery finished")
                }}
            }
            deliveries[id]=Delivery(transferId,job,release)
            job.start()
            }catch(e:Exception){release();throw e}
        }}catch(e:Exception){release();throw e}
    }
    override fun close() {
        workers.values.toList().forEach {it.cancel()};workers.clear();folders.clearSession();album.clear();albumAuthorized.clear()
        deliveries.values.toList().forEach {it.job.cancel();it.cleanup()};deliveries.clear()
        pendingCleanups.values.toList().forEach {it()};pendingCleanups.clear()
        context.stopService(Intent(context,CaptureService::class.java))
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(7301)
    }
    fun pauseSharing(peer:String) {
        folders.pause(peer,true)
        cancelFolderRequests(peer)
    }
    fun chooseFolderScope(peer:String,trees:List<android.net.Uri>?,start:Boolean=false) {
        check(controller.state.value.connectedId==peer){"电脑已断开"}
        if(trees==null)folders.chooseAll(peer) else folders.chooseSelected(peer,trees,start)
        cancelFolderRequests(peer)
    }
    fun unshare(peer:String) {
        folders.remove(peer)
        cancelFolderRequests(peer)
    }
    private fun cancelFolderRequests(peer:String) {
        album.clear();albumAuthorized.clear()
        if(controller.state.value.connectedId==peer)controller.state.value.requests.filter {it.op in setOf("roots","list","fetch","album","album_fetch","album_verify","album_delete","album_thumbnail")}.forEach {r->
            controller.finish(r.id,"failed","手机已撤回目录共享")
            workers.remove(r.id)?.cancel()
            deliveries.remove(r.id)?.let {it.job.cancel();if(files.state.value.id==it.transfer)files.cancel();it.cleanup()}
            pendingCleanups.remove(r.id)?.invoke()
        }
    }
    override fun removed(peer:String){unshare(peer)}
}
