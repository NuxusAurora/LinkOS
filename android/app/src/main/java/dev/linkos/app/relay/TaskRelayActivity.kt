package dev.linkos.app.relay

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import dev.linkos.app.ui.PhoneTheme
import dev.linkos.app.mirror.MirrorShareActivity
import dev.linkos.core.ChatProtocol
import dev.linkos.core.TaskRelay
import dev.linkos.core.SelectedFile
import dev.linkos.core.TransferProtocol
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** Owns the explicit share job only; session, ACK and storage stay in their controllers. */
class RelayShareModel(app:Application):AndroidViewModel(app) {
    val runtime=(app as LinkApplication).runtime
    private val mutable=MutableStateFlow("");val detail=mutable.asStateFlow()
    private val working=MutableStateFlow(false);val busy=working.asStateFlow()
    private val prepared=MutableStateFlow(false);val ready=prepared.asStateFlow()
    private val namesMutable=MutableStateFlow<List<String>>(emptyList());val names=namesMutable.asStateFlow()
    private var sources:List<SelectedFile> = emptyList()
    var input:ShareInput?=null;private set
    private var job:Job?=null
    @Volatile private var transfer=""
    var sent=false;private set
    fun initialize(intent:Intent){if(input!=null)return;input=ShareInput.read(intent,getApplication<Application>().packageName)
        val share=input!!
        if(share.uris.isEmpty()){prepared.value=share.error.isEmpty();return}
        mutable.value="正在读取文件名称"
        viewModelScope.launch {try {
            val selected=withContext(Dispatchers.IO){share.uris.map {uri->runtime.fileAccess.selected(uri).also {require(TransferProtocol.validName(it.name)){"文件名称无效"}}}}
            sources=selected;namesMutable.value=selected.map {it.name};prepared.value=true;mutable.value=""
        }catch(e:CancellationException){throw e}catch(e:Exception){mutable.value=e.message?:"无法读取分享文件"}}
    }
    fun send(peer:String,text:String?=null){
        check(job?.isActive!=true){"已有接力任务"};check(runtime.chat.state.value.connectedId==peer){"请先连接接收设备"}
        val share=input?:ShareInput();val message=text?:share.text
        if(message!=null){
            val id=runtime.chat.sendTo(peer,message);mutable.value="正在发送";sent=true;working.value=true;runtime.foregroundStarted(this,true)
            job=viewModelScope.launch {try {
                val end=withTimeoutOrNull(30_000){runtime.chat.state.first {s->s.connectedId!=peer || s.messages.any {it.peerId==peer && it.id==id && it.status!="sending"}}}
                runtime.chat.expire();mutable.value=if(end?.messages?.any {it.peerId==peer && it.id==id && it.status=="delivered"}==true)"已送达" else "未确认送达，请在聊天中查看"
            }finally{working.value=false;runtime.foregroundStarted(this@RelayShareModel,false)}};return
        }
        require(share.uris.isNotEmpty()){"请选择要分享的内容"}
        check(prepared.value){"请等待读取分享文件"}
        working.value=true;sent=true;mutable.value="正在发送";runtime.foregroundStarted(this,true)
        job=viewModelScope.launch {
            var completed=0
            try {sources.forEachIndexed {index,source->
                ensureActive();check(runtime.files.state.value.connectedId==peer){"连接已变化，请重新分享"}
                val started=CompletableDeferred<String>();val batch=currentCoroutineContext().job
                runtime.files.sendTo(peer,source){id->check(batch.isActive){"分享已取消"};transfer=id;started.complete(id)}
                val id=withTimeout(30_000){started.await()}
                val end=withTimeout(7_200_000){runtime.files.state.first {it.id==id && !it.active}}
                check(end.phase=="completed"){end.detail};transfer="";completed=index+1;mutable.value="已发送 ${completed}/${share.uris.size}"
            };mutable.value="发送完成"}
            catch(e:CancellationException){mutable.value="已取消";throw e}
            catch(e:Exception){
                val failure=e.message ?: "发送失败"
                mutable.value=if(completed==0) failure else "已发送 $completed/${sources.size}，$failure。请重新分享剩余文件"
                sent=completed>0
            }
            finally{cancelOwnTransfer();working.value=false;runtime.foregroundStarted(this@RelayShareModel,false)}
        }
    }
    private fun cancelOwnTransfer(){if(transfer.isNotEmpty() && runtime.files.state.value.let {it.id==transfer && it.active})runtime.files.cancel();transfer=""}
    fun cancel(){job?.cancel();cancelOwnTransfer()}
    override fun onCleared(){cancel();runtime.foregroundStarted(this,false);super.onCleared()}
}

data class ShareInput(val text:String?=null, val uris:List<Uri> = emptyList(), val error:String="") {
    companion object {
        @Suppress("DEPRECATION")
        fun read(intent:Intent,ownPackage:String):ShareInput = try {
            val streams = when (intent.action) {
                Intent.ACTION_SEND -> listOfNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
                Intent.ACTION_SEND_MULTIPLE -> intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
                else -> emptyList()
            }
            if (intent.action !in setOf(Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE)) ShareInput()
            else {
                val uris = streams.ifEmpty {
                    val clip = intent.clipData
                    if (clip == null) emptyList() else {
                        require(clip.itemCount <= 20) { "每次最多分享20个文件" }
                        (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
                    }
                }
                if (uris.isEmpty()) {
                    val shared = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
                    val message = TaskRelay.sharedUrl(shared) ?: shared
                    require(ChatProtocol.validText(message)) { "请选择文件，或分享最多2048字节的文本" }
                    ShareInput(text=message)
                } else {
                    require(uris.size <= 20) { "每次最多分享20个文件" }
                    require(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0 && uris.all {
                        val authority = it.authority.orEmpty().substringAfterLast('@')
                        it.scheme == "content" && authority.isNotBlank() && !authority.startsWith(ownPackage)
                    }) { "请通过系统分享选择可读取的文件" }
                    ShareInput(uris=uris.toList())
                }
            }
        } catch (e:Exception) { ShareInput(error=e.message ?: "分享内容无效") }
    }
}

class TaskRelayActivity:ComponentActivity() {
    private val model:RelayShareModel by viewModels()
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);enableEdgeToEdge();model.initialize(intent)
        onBackPressedDispatcher.addCallback(this){model.cancel();finish()}
        setContent {
            val chat by model.runtime.chat.state.collectAsStateWithLifecycle();val files by model.runtime.files.state.collectAsStateWithLifecycle()
            val detail by model.detail.collectAsStateWithLifecycle();val busy by model.busy.collectAsStateWithLifecycle()
            val ready by model.ready.collectAsStateWithLifecycle();val names by model.names.collectAsStateWithLifecycle()
            var draft by rememberSaveable {mutableStateOf(model.input?.text.orEmpty())};var problem by remember {mutableStateOf("")}
            val share=model.input?:ShareInput();val sharing=intent.action in setOf(Intent.ACTION_SEND,Intent.ACTION_SEND_MULTIPLE)
            val pairing by model.runtime.controller.state.collectAsStateWithLifecycle()
            val mirror by model.runtime.mirror.state.collectAsStateWithLifecycle()
            // Freeze the target shown for a share. Reconnection to another device never redirects it.
            var recipient by rememberSaveable {mutableStateOf<String?>(null)}
            LaunchedEffect(chat.connectedId){if(recipient==null && chat.connectedId!=null)recipient=chat.connectedId}
            val peer=if(sharing)recipient else chat.connectedId
            PhoneTheme {Surface(Modifier.fillMaxSize()){Column(Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Text(if(sharing) "发送到设备" else "任务接力",style=MaterialTheme.typography.headlineSmall)
                if (sharing) {
                    if (pairing.devices.isEmpty()) {
                        Text(if (pairing.loaded) "请先在 LinkOS 的「添加设备」中绑定接收设备" else "正在读取设备")
                    } else {
                        Text("接收设备", style=MaterialTheme.typography.titleMedium)
                        pairing.devices.forEach { device ->
                            val selected = peer == device.deviceId
                            val connected = chat.connectedId == device.deviceId
                            OutlinedButton(onClick={
                                recipient = device.deviceId
                                problem = ""
                                if (!connected) model.runtime.controller.resume(device)
                            },enabled=!busy && !model.sent && !pairing.busy,
                                modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {
                                val name = if (pairing.devices.count { it.deviceName == device.deviceName } > 1)
                                    "${device.deviceName} · ${device.deviceId.take(8)}" else device.deviceName
                                Text(if (selected) "已选择 · $name" else name)
                            }
                        }
                        if (peer != null && peer != chat.connectedId) Text(pairing.message)
                    }
                } else {
                    Text(if(peer != null) "接收设备 · ${files.deviceName}" else "请连接接收设备")
                }
                if(share.error.isNotEmpty())Text(share.error,color=MaterialTheme.colorScheme.error)
                if(share.uris.isNotEmpty()){Text("${share.uris.size} 个文件");names.forEach {Text(it,maxLines=2,overflow=TextOverflow.Ellipsis)}}
                else if(share.error.isEmpty()) OutlinedTextField(value=draft,onValueChange={draft=it},label={Text(if(sharing) "分享内容" else "网页链接")},singleLine=false,maxLines=4,enabled=!busy && (!sharing || !model.sent),modifier=Modifier.fillMaxWidth())
                if(problem.isNotEmpty())Text(problem,color=MaterialTheme.colorScheme.error)
                if(detail.isNotEmpty())Text(detail,style=MaterialTheme.typography.bodyMedium)
                if(busy && share.uris.isNotEmpty()){LinearProgressIndicator(modifier=Modifier.fillMaxWidth());Text(files.detail)}
                val message = if (sharing) draft.takeIf(ChatProtocol::validText) else TaskRelay.url(draft)
                val canSend = peer != null && peer == chat.connectedId && ready && !busy && share.error.isEmpty() &&
                    (!sharing || !model.sent) && (share.uris.isNotEmpty() || message != null)
                Button(enabled=canSend, onClick={
                    runCatching {
                        model.send(requireNotNull(peer), if (share.uris.isEmpty()) message else null)
                        if (!sharing) draft=""
                        problem=""
                    }.onFailure { problem=it.message ?: "无法发送" }
                },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("发送")}
                if (sharing && share.uris.isNotEmpty() && mirror.active && canSend) {
                    TextButton(onClick={
                        val mirrorIntent = Intent(this@TaskRelayActivity, MirrorShareActivity::class.java)
                            .setAction(Intent.ACTION_SEND_MULTIPLE)
                            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(share.uris))
                            .putExtra("mirrorSession", mirror.id)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        startActivity(mirrorIntent)
                    }) { Text("发送到镜像文件架") }
                }
                if(!sharing){
                    Text("最近链接",style=MaterialTheme.typography.titleMedium)
                    val links=chat.messages.filter {it.peerId==chat.connectedId && TaskRelay.url(it.text)!=null}.takeLast(20).reversed()
                    if(links.isEmpty())Text("暂无链接",color=MaterialTheme.colorScheme.onSurfaceVariant)
                    links.forEach {message->
                        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            Text(message.text,maxLines=3,overflow=TextOverflow.Ellipsis)
                            Text(if(message.outgoing)when(message.status){"delivered"->"已送达";"failed"->"未送达";else->"发送中"}else "来自设备",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(enabled=!message.outgoing || message.status=="delivered",onClick={runCatching {
                                val current=model.runtime.chat.state.value.messages.find {it.id==message.id && it.peerId==message.peerId}?:error("链接已失效")
                                startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(TaskRelay.url(current.text)?:error("链接无效"))).addCategory(Intent.CATEGORY_BROWSABLE))
                            }.onFailure {problem="无法打开浏览器，可在聊天中复制链接"}},modifier=Modifier.heightIn(min=48.dp)){Text("打开链接")}
                            HorizontalDivider()
                        }
                    }
                    OutlinedButton(onClick={startActivity(Intent(this@TaskRelayActivity,MainActivity::class.java).putExtra("receivedFiles",true));finish()},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("收到的文件")}
                }
                OutlinedButton(onClick={model.cancel();finish()},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(if(busy)"取消发送" else "关闭")}
            }}}
        }
    }
    override fun onStart(){super.onStart();model.runtime.foregroundStarted(this,true)}
    override fun onStop(){model.runtime.foregroundStarted(this,false);super.onStop()}
    override fun onDestroy(){model.runtime.foregroundStarted(this,false);super.onDestroy()}
}
