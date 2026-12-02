package dev.linkos.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.linkos.core.*
import dev.linkos.app.transfer.ReceivedFile

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ChatScreen(pairing:PairingState,chat:ChatState,files:List<ReceivedFile>,
    onSend:(String)->Boolean,onCopy:(String)->Unit,onPick:(Boolean)->Unit,onOpen:(ReceivedFile)->Unit,
    onConnection:()->Unit,transfer:TransferState,receivedFilesRequest:Int=0,
    shared: SharedChatState = SharedChatState(),
    onMembers: (Set<String>) -> Unit = {},
    onSendShared: (String) -> Boolean = { false }
) {
    var draft by rememberSaveable {mutableStateOf("")}
    var sharedDraft by rememberSaveable {mutableStateOf("")}
    var sharedError by remember {mutableStateOf(false)}
    var showShared by rememberSaveable {mutableStateOf(false)}
    var memberPicker by remember {mutableStateOf(false)}
    if (memberPicker) {
        var selection by remember { mutableStateOf(shared.members.intersect(pairing.devices.map { it.deviceId }.toSet())) }
        AlertDialog(
            onDismissRequest = { memberPicker = false },
            title = { Text("共享会话成员") },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    Text("在对方设备上也选中本机即可共享新消息。")
                    pairing.devices.forEach { device ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(device.deviceId in selection, enabled = device.deviceId in selection || selection.size < 8,
                                onCheckedChange = { enabled ->
                                    selection = if (enabled) selection + device.deviceId else selection - device.deviceId
                                }, modifier = Modifier.semantics { contentDescription = device.deviceName })
                            Text(device.deviceName)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { onMembers(selection); memberPicker = false }) { Text("保存") } },
            dismissButton = { TextButton(onClick = { memberPicker = false }) { Text("取消") } }
        )
    }
    var attachments by remember {mutableStateOf(false)}
    var showFiles by rememberSaveable {mutableStateOf(false)}
    var handledFilesRequest by rememberSaveable {mutableStateOf(0)}
    LaunchedEffect(receivedFilesRequest) {
        if(receivedFilesRequest!=handledFilesRequest){showFiles=true;showShared=false;attachments=false;handledFilesRequest=receivedFilesRequest}
    }
    val peer=pairing.connectedId?:pairing.devices.firstOrNull()?.deviceId
    val messages=chat.messages.filter {it.peerId==peer}
    val typing=WindowInsets.isImeVisible
    Column(Modifier.fillMaxSize()) {
        PhoneHeader("聊天",action={TextButton(onClick=onConnection){Text("设备")}})
        Column(Modifier.weight(1f).padding(horizontal=20.dp)) {
            if(!typing) {
                if (showShared) {
                    if (sharedError) Text("消息未发送，请重试", color = MaterialTheme.colorScheme.error)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${shared.online.size} / ${shared.members.size} 台在线", Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { memberPicker = true }) { Text("成员") }
                    }
                } else {
                Text(pairing.devices.firstOrNull{it.deviceId==peer}?.deviceName?:"未连接设备",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(pairing.message!="等待设备连接")Text(pairing.message,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(pairing.connectedId==null)TextButton(onClick=onConnection){Text("连接设备")}
                }
                Row(Modifier.fillMaxWidth().padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected=!showFiles && !showShared,onClick={showFiles=false;showShared=false},label={Text("消息")})
                    FilterChip(selected=showShared,onClick={showFiles=false;showShared=true;attachments=false},label={Text("共享会话")})
                    FilterChip(selected=showFiles,onClick={showFiles=true;showShared=false},label={Text("收到的文件")})
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                if (showShared) items(shared.messages, key = { "shared-${it.sender}-${it.id}" }) { message ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.sender == null) Arrangement.End else Arrangement.Start) {
                        Surface(shape = RoundedCornerShape(16.dp), color = if (message.sender == null)
                            MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface, modifier = Modifier.widthIn(max = 340.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Text(message.text)
                                val status = if (message.sender == null) {
                                    val delivered = message.delivery.values.count { it == "delivered" }
                                    "$delivered / ${message.delivery.size} 台已送达"
                                } else pairing.devices.firstOrNull { it.deviceId == message.sender }?.deviceName ?: "对端"
                                Text(status, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                if(!showFiles && !showShared)items(messages,key={"message-${it.id}"}) {message->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=if(message.outgoing)Arrangement.End else Arrangement.Start) {
                        Surface(shape=RoundedCornerShape(16.dp),color=if(message.outgoing)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,modifier=Modifier.widthIn(max=340.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Text(message.text)
                                Row(verticalAlignment=Alignment.CenterVertically) {
                                    Text(if(message.outgoing)when(message.status){"delivered"->"已送达";"failed"->"未送达";else->"发送中"}else pairing.devices.firstOrNull{it.deviceId==message.peerId}?.deviceName?:"对端",style=MaterialTheme.typography.labelSmall)
                                    TextButton(onClick={onCopy(message.text)},contentPadding=PaddingValues(horizontal=8.dp)){Text("复制")}
                                }
                            }
                        }
                    }
                }
                if(showFiles) {
                    if(files.isEmpty())item{Text("暂无收到的文件",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                    items(files,key={"file-${it.uri}"}) {file->
                        OutlinedButton(onClick={onOpen(file)},modifier=Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()){Text(file.name);Text(fileSize(file.size),style=MaterialTheme.typography.labelSmall)}
                        }
                    }
                    if(transfer.phase=="completed" && transfer.location.isNotEmpty())item{Text(transfer.location,style=MaterialTheme.typography.bodySmall)}
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom=8.dp),verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                if (!showShared) Box {
                    OutlinedButton(onClick={attachments=true},enabled=pairing.connectedId!=null && !transfer.active,modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp).semantics{contentDescription="添加图片、视频或文件"},contentPadding=PaddingValues(12.dp)){Text("＋")}
                    DropdownMenu(expanded=attachments,onDismissRequest={attachments=false}) {
                        DropdownMenuItem(text={Text("图片和视频")},onClick={attachments=false;onPick(true)})
                        DropdownMenuItem(text={Text("文件")},onClick={attachments=false;onPick(false)})
                    }
                }
                val text = if (showShared) sharedDraft else draft
                OutlinedTextField(text,onValueChange={ if(it.toByteArray().size<=2048) { if (showShared) sharedDraft=it else draft=it } },placeholder={Text("输入消息")},modifier=Modifier.weight(1f).semantics{contentDescription="消息输入"},maxLines=3)
                TextButton(onClick={
                    if (showShared) { sharedError = !onSendShared(sharedDraft); if (!sharedError) sharedDraft = "" }
                    else if(onSend(draft)) { draft=""; showFiles=false }
                },enabled=(if (showShared) shared.online.isNotEmpty() else pairing.connectedId!=null) && ChatProtocol.validText(text),modifier=Modifier.heightIn(min=48.dp)){Text("发送")}
            }
        }
    }
}
