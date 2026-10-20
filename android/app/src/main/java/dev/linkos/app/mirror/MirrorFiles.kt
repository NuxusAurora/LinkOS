package dev.linkos.app.mirror

import android.app.*
import android.content.*
import android.net.Uri
import dev.linkos.app.LinkRuntime
import dev.linkos.app.transfer.ReceivedFile
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** Owns only file jobs belonging to the current mirror. Transport/storage stay in TransferController. */
class MirrorFiles(private val runtime:LinkRuntime) {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val received=java.util.concurrent.ConcurrentHashMap<String,ReceivedFile>()
    private val deliveries=java.util.concurrent.ConcurrentHashMap<String,Pair<String,Job>>()
    @Volatile private var sending:Job?=null
    @Volatile private var ownTransfer=""
    @Volatile private var mirrorId=""
    @Volatile private var sendingToken=""
    private val mutable=MutableStateFlow("");val detail=mutable.asStateFlow()
    init {scope.launch {runtime.files.state.collect {s->if(s.direction=="receive" && s.phase=="completed" && runtime.mirror.current(runtime.mirror.state.value.id)) {
        val receipt=withContext(Dispatchers.IO){runtime.fileAccess.completed(s.location)}
        if(receipt!=null){if(received.size>=512)received.remove(received.keys.first());received[s.id]=receipt}
    }}};scope.launch {while(isActive){delay(60_000);withContext(Dispatchers.IO){MirrorContentProvider.clean(runtime.app)}}}}
    fun stop(id:String){deliveries.values.filter {it.first==id}.forEach {it.second.cancel()};if(id==mirrorId){sending?.cancel();sending=null;if(runtime.files.state.value.id==ownTransfer && runtime.files.state.value.active)runtime.files.cancel();ownTransfer=""};received.clear()}
    fun cancelDelivery(batch:String){deliveries[batch]?.takeIf {it.first==runtime.mirror.state.value.id}?.second?.cancel()}
    fun deliver(c:MirrorMessage){val job=scope.launch(start=CoroutineStart.LAZY) {
        val outcome=runCatching {withTimeout(14_000) {
            check(runtime.mirror.current(c.id)){"镜像已结束"}
            if(c.type=="mirror_batch") {
                val rows=c.transfers.split(',').map {received[it]?:error("文件未就绪")}
                share(c.id,rows);"点手机通知选择应用"
            } else {
                val row=withTimeout(5000){while(received[c.transferId]==null){val s=runtime.files.state.value;if(s.id==c.transferId && s.direction=="receive" && s.phase=="completed")withContext(Dispatchers.IO){runtime.fileAccess.completed(s.location)}?.let {received[c.transferId]=it};check(runtime.mirror.current(c.id));delay(20)};received.getValue(c.transferId)}
                when(c.mode){
                    "content"->{check(runtime.mirror.canEdit(c.id,c.editor)){"输入框已变化，文件已保存"};val uri=withContext(Dispatchers.IO){val job=currentCoroutineContext().job;MirrorContentProvider.stage(runtime.app,row){job.isActive}};ensureActive();check(runtime.mirror.current(c.id) && runtime.mirror.canEdit(c.id,c.editor)){"输入框已变化，文件已保存"};check(runtime.mirrorInput.ime?.commit(uri,row.mime,row.name)==true){"此输入框不接受该内容，文件已保存"};"内容已插入，尚未发送"}
                    "share"->{share(c.id,listOf(row));"点手机通知选择应用"}
                    else->"文件已保存"
                }
            }
        }}
        runtime.mirror.deliveryResult(c,outcome.isSuccess,outcome.getOrElse {it.message?:"交付失败，文件已保存"})
    };deliveries[c.batch]=c.id to job;job.invokeOnCompletion{deliveries.remove(c.batch,c.id to job)};job.start()}
    private fun share(id:String,rows:List<ReceivedFile>){
        check(runtime.mirror.current(id));val intent=Intent(runtime.app,MirrorDeliveryActivity::class.java).putExtra("mirror",id).putParcelableArrayListExtra("uris",ArrayList(rows.map {it.uri})).putExtra("mime",if(rows.map {it.mime}.distinct().size==1)rows.first().mime else "*/*")
        val pending=PendingIntent.getActivity(runtime.app,7402,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val manager=runtime.app.getSystemService(NotificationManager::class.java);manager.createNotificationChannel(NotificationChannel("linkos-mirror-files","镜像文件",NotificationManager.IMPORTANCE_HIGH))
        check(manager.areNotificationsEnabled()){"文件已保存，请在手机允许LinkOS通知后选择应用"}
        manager.notify(7402,androidx.core.app.NotificationCompat.Builder(runtime.app,"linkos-mirror-files").setSmallIcon(dev.linkos.app.R.drawable.ic_linkos).setContentTitle("选择接收文件的应用").setContentText("${rows.size}个文件已保存").setContentIntent(pending).setAutoCancel(true).build())
    }
    fun send(uris:List<Uri>):String {
        check(sending?.isActive!=true){"已有镜像文件批次"};val id=runtime.mirror.state.value.id;check(runtime.mirror.current(id)){"请先开始交互投屏"};require(uris.size in 1..20 && uris.all {it.scheme=="content"}){"每次最多分享20个文件"}
        val token=java.util.UUID.randomUUID().toString();sendingToken=token
        mirrorId=id;ownTransfer="";mutable.value="正在发送"
        sending=scope.launch {var owned="";try {
            uris.forEachIndexed {index,uri->
                ensureActive();check(runtime.mirror.current(id));val source=withContext(Dispatchers.IO){runtime.fileAccess.selected(uri)}
                runtime.files.send(source){transfer->check(runtime.mirror.current(id) && isActive && sendingToken==token);owned=transfer;ownTransfer=transfer;runtime.mirror.share(transfer)}
                val terminal=withTimeout(7_200_000){runtime.files.state.first {it.id==owned && owned.isNotEmpty() && !it.active}}
                check(terminal.phase=="completed"){terminal.detail};mutable.value="已发送 ${index+1}/${uris.size}";owned="";if(sendingToken==token)ownTransfer=""
            }
            if(sendingToken==token)mutable.value="发送完成"
        }catch(e:CancellationException){if(sendingToken==token)mutable.value="已取消";throw e}catch(e:Exception){if(sendingToken==token)mutable.value=e.message?:"发送失败"}finally{if(runtime.files.state.value.id==owned && runtime.files.state.value.active)runtime.files.cancel();if(sendingToken==token)ownTransfer=""}}
        return token
    }
    fun busy()=sending?.isActive==true
    fun cancel(token:String){if(token.isNotEmpty() && token==sendingToken){sending?.cancel();sending=null;if(runtime.files.state.value.id==ownTransfer && runtime.files.state.value.active)runtime.files.cancel();ownTransfer="";mutable.value="已取消"}}
    fun busy(token:String)=token.isNotEmpty() && token==sendingToken && busy()
}
