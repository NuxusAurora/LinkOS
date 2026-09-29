package dev.linkos.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.linkos.core.*
import dev.linkos.app.transfer.ReceivedFile

@Composable fun ChatScreen(pairing:PairingState,chat:ChatState,files:List<ReceivedFile>,background:Boolean,automatic:Boolean,backgroundRunning:Boolean,
    onSend:(String)->Boolean,onCopy:(String)->Unit,onPick:(Boolean)->Unit,onOpen:(ReceivedFile)->Unit,onBackground:(Boolean)->Unit,onAutomatic:(Boolean)->Unit,onConnect:(TrustedComputer)->Unit,onBluetooth:(TrustedComputer)->Unit) {
    var draft by rememberSaveable {mutableStateOf("")};var attachments by remember {mutableStateOf(false)}
    Column(Modifier.fillMaxSize().padding(horizontal=20.dp,vertical=8.dp)) {
        Text("设备聊天",style=MaterialTheme.typography.headlineMedium)
        Text(if(pairing.connectedId!=null)pairing.message else "连接电脑，发送消息和文件",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(pairing.connectedId==null) Row {pairing.devices.take(1).forEach {device->TextButton(onClick={onConnect(device)},enabled=!pairing.busy && (pairing.policy.wifi || pairing.policy.bluetooth)){Text("自动连接 ${device.deviceName}")};TextButton(onClick={onBluetooth(device)},enabled=!pairing.busy && pairing.policy.bluetooth){Text("蓝牙地址")}}}
        Row(Modifier.fillMaxWidth()) {Text("后台灵动胶囊",Modifier.weight(1f));Switch(background,onCheckedChange=onBackground)}
        if(background && !backgroundRunning)TextButton(onClick={onBackground(true)}) {Text("授权并开启灵动岛")}
        Row(Modifier.fillMaxWidth()) {Text("可信设备自动接收",Modifier.weight(1f));Switch(automatic,onCheckedChange=onAutomatic)}
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(chat.messages.filter {it.peerId==(pairing.connectedId?:pairing.devices.firstOrNull()?.deviceId)},key={it.id}) {message->
                Surface(shape=RoundedCornerShape(16.dp),color=if(message.outgoing)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)){Text(message.text);Row {Text(if(message.outgoing) when(message.status){"delivered"->"已送达";"failed"->"未送达";else->"发送中"} else "电脑",style=MaterialTheme.typography.labelSmall,modifier=Modifier.weight(1f));TextButton(onClick={onCopy(message.text)},contentPadding=PaddingValues(0.dp)){Text("复制")}}}
                }
            }
            if(files.isNotEmpty())item {Text("收到的文件",style=MaterialTheme.typography.titleSmall,modifier=Modifier.padding(top=12.dp))}
            items(files,key={it.uri.toString()}) {file->OutlinedButton(onClick={onOpen(file)},modifier=Modifier.fillMaxWidth()){Column(Modifier.fillMaxWidth()){Text(file.name);Text("${fileSize(file.size)} · 点此打开",style=MaterialTheme.typography.labelSmall)}}}
        }
        Row(Modifier.fillMaxWidth().imePadding(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Box {OutlinedButton(onClick={attachments=true},enabled=pairing.connectedId!=null,contentPadding=PaddingValues(12.dp)){Text("＋")};DropdownMenu(expanded=attachments,onDismissRequest={attachments=false}){DropdownMenuItem(text={Text("图片")},onClick={attachments=false;onPick(true)});DropdownMenuItem(text={Text("文件")},onClick={attachments=false;onPick(false)})}}
            OutlinedTextField(draft,onValueChange={if(it.toByteArray().size<=2048)draft=it},placeholder={Text("消息或验证码")},modifier=Modifier.weight(1f),maxLines=3)
            TextButton(onClick={if(onSend(draft))draft=""},enabled=pairing.connectedId!=null && ChatProtocol.validText(draft)){Text("发送")}
        }
    }
}
