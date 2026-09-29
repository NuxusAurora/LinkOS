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
@Composable fun ChatScreen(pairing:PairingState,chat:ChatState,files:List<ReceivedFile>,background:Boolean,automatic:Boolean,backgroundRunning:Boolean,
    onSend:(String)->Boolean,onCopy:(String)->Unit,onPick:(Boolean)->Unit,onOpen:(ReceivedFile)->Unit,onBackground:(Boolean)->Unit,onAutomatic:(Boolean)->Unit,
    onConnection:()->Unit,transfer:TransferState,
    clipboard:ClipboardState=ClipboardState(),otp:Boolean=false,hasSmsPermission:Boolean=false,
    onClipboard:(Boolean)->Unit={},onOtp:(Boolean)->Unit={},onClipboardSync:()->Unit={}) {
    var draft by rememberSaveable {mutableStateOf("")}
    var attachments by remember {mutableStateOf(false)}
    var settings by remember {mutableStateOf(false)}
    val peer = pairing.connectedId ?: pairing.devices.firstOrNull()?.deviceId
    val messages = chat.messages.filter {it.peerId == peer}
    val typing = WindowInsets.isImeVisible
    Column(Modifier.fillMaxSize().padding(horizontal=20.dp,vertical=8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
            Text("聊天",style=MaterialTheme.typography.headlineMedium,modifier=Modifier.weight(1f))
            TextButton(onClick={settings=true}) {Text("设置")}
        }
        if(!typing) Text(if(pairing.devices.isEmpty()) "未连接" else pairing.message,
            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(!typing && pairing.connectedId==null) Row(verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick=onConnection) {Text("连接设备")}
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(messages,key={"message-${it.id}"}) {message->
                Surface(shape=RoundedCornerShape(16.dp),color=if(message.outgoing)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(message.text)
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Text(if(message.outgoing) when(message.status){"delivered"->"已送达";"failed"->"未送达";else->"发送中"} else "电脑",
                                style=MaterialTheme.typography.labelSmall,modifier=Modifier.weight(1f))
                            TextButton(onClick={onCopy(message.text)},contentPadding=PaddingValues(horizontal=8.dp)) {Text("复制")}
                        }
                    }
                }
            }
            if(files.isNotEmpty()) item {Text("收到的文件",style=MaterialTheme.typography.titleSmall,modifier=Modifier.padding(top=12.dp))}
            items(files,key={"file-${it.uri}"}) {file->
                OutlinedButton(onClick={onOpen(file)},modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth()) {Text(file.name);Text("${fileSize(file.size)} · 点此打开",style=MaterialTheme.typography.labelSmall)}
                }
            }
            if(transfer.phase=="completed" && transfer.location.isNotEmpty()) item {
                Text(transfer.location,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Box {
                OutlinedButton(onClick={attachments=true},enabled=pairing.connectedId!=null && !transfer.active,
                    modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp).semantics {contentDescription="添加图片或文件"},contentPadding=PaddingValues(12.dp)) {Text("＋")}
                DropdownMenu(expanded=attachments,onDismissRequest={attachments=false}) {
                    DropdownMenuItem(text={Text("图片")},onClick={attachments=false;onPick(true)})
                    DropdownMenuItem(text={Text("文件")},onClick={attachments=false;onPick(false)})
                }
            }
            OutlinedTextField(draft,onValueChange={if(it.toByteArray().size<=2048)draft=it},placeholder={Text("消息或验证码")},
                modifier=Modifier.weight(1f).semantics {contentDescription="消息输入"},maxLines=3)
            TextButton(onClick={if(onSend(draft))draft=""},enabled=pairing.connectedId!=null && ChatProtocol.validText(draft),modifier=Modifier.heightIn(min=48.dp)) {Text("发送")}
        }
    }
    if(settings) AlertDialog(onDismissRequest={settings=false},title={Text("聊天设置")},text={
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text("后台灵动胶囊",Modifier.weight(1f))
                Switch(background,onCheckedChange=onBackground,modifier=Modifier.semantics {contentDescription="后台灵动胶囊"})
            }
            if(background && !backgroundRunning) TextButton(onClick={onBackground(true)}) {Text("授权并开启灵动岛")}
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text("可信设备自动接收",Modifier.weight(1f))
                Switch(automatic,onCheckedChange=onAutomatic,modifier=Modifier.semantics {contentDescription="可信设备自动接收"})
            }
            HorizontalDivider(Modifier.padding(vertical=12.dp))
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text("共享剪贴板",Modifier.weight(1f))
                Switch(clipboard.enabled,onCheckedChange=onClipboard,modifier=Modifier.semantics {contentDescription="共享剪贴板"})
            }
            Text(clipboard.detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text("同步文本；手机复制后轻点后台灵动胶囊即可同步，也可返回或分享到 LinkOS。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick=onClipboardSync,enabled=clipboard.enabled && clipboard.connected) {Text("同步当前剪贴板")}
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text("短信验证码自动复制",Modifier.weight(1f))
                Switch(otp && hasSmsPermission,onCheckedChange=onOtp,enabled=clipboard.enabled,modifier=Modifier.semantics {contentDescription="短信验证码自动复制"})
            }
            Text("授权短信接收后，只在共享就绪时复制新验证码。部分系统会拦截验证码短信。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    },confirmButton={TextButton(onClick={settings=false}) {Text("完成")}})
}
