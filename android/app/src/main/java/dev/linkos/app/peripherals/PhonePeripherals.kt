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
        when(request.op) {
            "camera","microphone","photo" -> {controller.status(request.id,"waiting",if(request.op=="photo")"正在打开拍照界面" else "正在开启手机采集");present(request)}
            "stop" -> {
                runCatching {context.startService(Intent(context,CaptureService::class.java).putExtra("stopId",request.entry))}
                workers.remove(request.entry)?.cancel()
                deliveries.remove(request.entry)?.let {it.job.cancel();if(files.state.value.id==it.transfer)files.cancel();it.cleanup()}
                pendingCleanups.remove(request.entry)?.invoke()
            }
            else -> {
                val job=scope.launch(Dispatchers.IO,start=CoroutineStart.LAZY) {
                try {
                    when(request.op) {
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
                } catch(e:CancellationException){throw e} catch(e:Exception){controller.finish(request.id,"failed",if(e is FolderFailure)e.message?:"目录读取失败" else "手机目录读取失败，请重新授权或重试")}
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
        workers.values.toList().forEach {it.cancel()};workers.clear();folders.clearSession()
        deliveries.values.toList().forEach {it.job.cancel();it.cleanup()};deliveries.clear()
        pendingCleanups.values.toList().forEach {it()};pendingCleanups.clear()
        context.stopService(Intent(context,CaptureService::class.java))
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(7301)
    }
    fun unshare(peer:String) {
        if(controller.state.value.connectedId==peer)controller.state.value.requests.filter {it.op in setOf("roots","list","fetch")}.forEach {r->
            controller.finish(r.id,"failed","手机已撤回目录共享")
            workers.remove(r.id)?.cancel()
            deliveries.remove(r.id)?.let {it.job.cancel();if(files.state.value.id==it.transfer)files.cancel();it.cleanup()}
            pendingCleanups.remove(r.id)?.invoke()
        }
        folders.remove(peer)
    }
    override fun removed(peer:String){unshare(peer)}
}
