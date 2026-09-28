package dev.linkos.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.linkos.core.*
import java.util.Locale

fun fileSize(bytes:Long):String = when {bytes>=1048576 -> String.format(Locale.ROOT,"%.1f MB",bytes/1048576.0);bytes>=1024 -> String.format(Locale.ROOT,"%.1f KB",bytes/1024.0);else -> "$bytes B"}

@Composable fun DeviceGlyph(modifier:Modifier=Modifier,phone:Boolean=false) {
    val ink=MaterialTheme.colorScheme.onSurface;val fill=MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.size(68.dp)) {
        val w=size.width;val h=size.height
        if(phone) {drawRoundRect(fill,Offset(w*.3f,h*.12f),Size(w*.4f,h*.72f),androidx.compose.ui.geometry.CornerRadius(w*.07f));drawRoundRect(ink,Offset(w*.3f,h*.12f),Size(w*.4f,h*.72f),androidx.compose.ui.geometry.CornerRadius(w*.07f),style=Stroke(w*.025f));drawLine(ink,Offset(w*.44f,h*.2f),Offset(w*.56f,h*.2f),w*.025f)}
        else {drawRoundRect(fill,Offset(w*.1f,h*.12f),Size(w*.8f,h*.52f),androidx.compose.ui.geometry.CornerRadius(w*.05f));drawRoundRect(ink,Offset(w*.1f,h*.12f),Size(w*.8f,h*.52f),androidx.compose.ui.geometry.CornerRadius(w*.05f),style=Stroke(w*.025f));drawLine(ink,Offset(w*.5f,h*.64f),Offset(w*.5f,h*.78f),w*.025f);drawLine(ink,Offset(w*.33f,h*.79f),Offset(w*.67f,h*.79f),w*.025f)}
    }
}

@Composable fun TransferIsland(state:TransferState,onCancel:()->Unit) {
    if(state.phase=="idle")return
    var expanded by remember(state.id) {mutableStateOf(true)}
    LaunchedEffect(state.phase) {if(state.phase in setOf("completed","cancelled","rejected","failed")) {kotlinx.coroutines.delay(2500);expanded=false}}
    val ratio=if(state.size>0) (state.bytes.toFloat()/state.size).coerceIn(0f,1f) else if(state.phase=="completed") 1f else 0f
    val progress by animateFloatAsState(ratio,label="文件进度")
    val title=when(state.phase) {"preparing"->"准备发送";"waiting"->"等待接收";"offered"->"收到文件请求";"transferring"->if(state.direction=="send") "正在发送" else "正在接收";"verifying"->"正在校验";"completed"->"传输完成";"failed"->"传输未完成";"rejected"->"未接收";else->"已取消"}
    Column(Modifier.padding(horizontal=20.dp,vertical=10.dp).widthIn(max=520.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xff171719))
        .animateContentSize(spring(dampingRatio=.82f,stiffness=400f)).clickable(role=Role.Button,onClickLabel=if(expanded) "收起传输详情" else "展开传输详情") {expanded=!expanded}.padding(horizontal=20.dp,vertical=14.dp).semantics {contentDescription="$title ${state.name}";stateDescription=if(expanded) "已展开" else "已收起"}) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text(if(state.phase=="completed") "✓" else "L",color=if(state.phase=="completed") Color(0xff6fe49b) else Color.White,fontWeight=FontWeight.Bold,modifier=Modifier.padding(end=12.dp))
            Text(title,Modifier.weight(1f),color=Color.White,style=MaterialTheme.typography.titleSmall)
            Text(if(state.phase in setOf("transferring","verifying")) "${(ratio*100).toInt()}%" else if(expanded) "收起" else "详情",color=Color(0xffc9c9cf),style=MaterialTheme.typography.labelMedium)
        }
        if(expanded) {
            Spacer(Modifier.height(14.dp));Text(state.name,color=Color.White,style=MaterialTheme.typography.bodyMedium)
            if(state.phase in setOf("transferring","verifying","completed")) {Spacer(Modifier.height(12.dp));LinearProgressIndicator(progress={progress},Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),color=Color(0xff79b8ff),trackColor=Color(0xff444448));Spacer(Modifier.height(8.dp))
                Text("${fileSize(state.bytes)} / ${fileSize(state.size)}"+(if(state.elapsedMs>0) " · ${String.format(Locale.ROOT,"%.1f",state.elapsedMs/1000.0)} 秒" else ""),color=Color(0xffc9c9cf),style=MaterialTheme.typography.labelSmall)}
            Text(state.detail,color=Color(0xffc9c9cf),style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(top=8.dp))
            if(state.active && state.phase!="offered") TextButton(onClick=onCancel,modifier=Modifier.align(Alignment.End)) {Text("取消传输",color=Color(0xffb9d9ff))}
        }
    }
}

@Composable fun TransferScreen(pairing:PairingState,transfer:TransferState,onPick:()->Unit,onConnect:(TrustedComputer)->Unit,onPair:()->Unit,received:List<dev.linkos.app.transfer.ReceivedFile> = emptyList(),onOpen:(dev.linkos.app.transfer.ReceivedFile)->Unit={}) {
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=24.dp,vertical=16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item {Text("文件互传",style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold);Text("从你的设备，到你的设备。",style=MaterialTheme.typography.bodyLarge,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=8.dp))}
        item {
            Box(Modifier.fillMaxWidth().height(158.dp),contentAlignment=Alignment.Center) {
                val ring=MaterialTheme.colorScheme.outlineVariant
                Canvas(Modifier.size(148.dp)) {for(scale in listOf(.48f,.72f,.96f)) drawCircle(ring,radius=size.minDimension*.5f*scale,style=Stroke(1.dp.toPx()))}
                Surface(shape=CircleShape,color=MaterialTheme.colorScheme.surface,modifier=Modifier.size(84.dp)) {Box(contentAlignment=Alignment.Center) {DeviceGlyph(phone=true)}}
            }
        }
        item {Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {Text("我的电脑",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium);TextButton(onClick=onPair) {Text("连接设备")}}}
        if(pairing.devices.isEmpty()) item {Text("还没有绑定电脑",style=MaterialTheme.typography.titleMedium);Text("在电脑开启连接服务，用手机扫描绑定二维码。两台设备需接入同一局域网。",color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodyMedium,modifier=Modifier.padding(top=8.dp));OutlinedButton(onClick=onPair,modifier=Modifier.padding(top=16.dp)) {Text("扫码绑定")}}
        items(pairing.devices,key={it.deviceId}) {device ->
            val connected=pairing.connectedId==device.deviceId
            Surface(shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surfaceContainerLow,modifier=Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {DeviceGlyph();Column(Modifier.padding(start=16.dp).weight(1f)) {Text(device.deviceName,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold);Text(if(connected) "已连接 · 可以互传" else "已绑定 · 等待连接",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=6.dp))}}
                    Spacer(Modifier.height(16.dp));Button(onClick={if(connected) onPick() else onConnect(device)},enabled=!pairing.busy && !transfer.active,shape=RoundedCornerShape(14.dp),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(if(connected) "选择文件发送" else "连接电脑")}
                }
            }
        }
        item {Text("可信设备默认自动接收，可在聊天页关闭。收到的文件点此列表直接打开。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(vertical=12.dp))}
        if(received.isNotEmpty())item {Text("收到的文件",style=MaterialTheme.typography.titleMedium)}
        items(received,key={it.uri.toString()}) {file->OutlinedButton(onClick={onOpen(file)},modifier=Modifier.fillMaxWidth()) {Column(Modifier.fillMaxWidth()){Text(file.name);Text("${fileSize(file.size)} · 打开",style=MaterialTheme.typography.bodySmall)}}}
        if(transfer.phase=="completed" && transfer.location.isNotEmpty()) item {Text(transfer.location,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ReceiveFileSheet(state:TransferState,onAccept:()->Unit,onReject:()->Unit) {
    if(state.phase!="offered")return
    ModalBottomSheet(onDismissRequest=onReject) {
        Column(Modifier.fillMaxWidth().padding(horizontal=24.dp).padding(bottom=32.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            DeviceGlyph();Text(state.deviceName,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("想与你分享一个文件",color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=8.dp))
            Text(state.name,style=MaterialTheme.typography.titleMedium,modifier=Modifier.padding(top=28.dp));Text(fileSize(state.size),color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=8.dp))
            Spacer(Modifier.height(28.dp));Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {OutlinedButton(onClick=onReject,modifier=Modifier.weight(1f).heightIn(min=48.dp)) {Text("拒绝")};Button(onClick=onAccept,modifier=Modifier.weight(1f).heightIn(min=48.dp)) {Text("接收")}}
            Text("保存到 下载 / LinkOS / Received",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=16.dp))
        }
    }
}
