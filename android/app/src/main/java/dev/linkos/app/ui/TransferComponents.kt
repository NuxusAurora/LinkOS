package dev.linkos.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
import dev.linkos.app.chat.IslandConnectionPhase
import java.util.Locale

fun fileSize(bytes:Long):String = when {bytes>=1048576 -> String.format(Locale.ROOT,"%.1f MB",bytes/1048576.0);bytes>=1024 -> String.format(Locale.ROOT,"%.1f KB",bytes/1024.0);else -> "$bytes B"}

@Composable fun ConnectionIsland(state: PairingState, onConnection: () -> Unit) {
    val phase = when { state.busy -> IslandConnectionPhase.CONNECTING; state.connectedId != null -> IslandConnectionPhase.CONNECTED; else -> IslandConnectionPhase.IDLE }
    val title = when(phase) { IslandConnectionPhase.CONNECTING -> "正在连接…"; IslandConnectionPhase.CONNECTED -> "设备已连接"; else -> "等待连接" }
    IslandSurface(phase, Modifier.padding(horizontal=20.dp, vertical=10.dp).widthIn(max=520.dp)
        .fillMaxWidth().clip(RoundedCornerShape(28.dp))) {
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp)
            .clickable(role=Role.Button, onClickLabel="打开连接设备", onClick=onConnection)
            .padding(horizontal=20.dp, vertical=14.dp).semantics(mergeDescendants=true) { contentDescription="LinkOS 灵动岛"; stateDescription=title },
            verticalAlignment=Alignment.CenterVertically) {
            Text("L", color=Color.White, fontWeight=FontWeight.Bold, modifier=Modifier.padding(end=12.dp))
            Text(title, color=Color.White, style=MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable fun CaptureOperationBanner(active:Boolean,onOpen:()->Unit,onStop:()->Unit) {
    AnimatedVisibility(visible=active,
        enter=androidx.compose.animation.expandVertically(tween(300),expandFrom=Alignment.Top) +
            androidx.compose.animation.fadeIn(tween(180)),
        exit=shrinkVertically(tween(300),shrinkTowards=Alignment.Top) + fadeOut(tween(180))) {
        ActivePhoneOperation("手机外设使用中",onOpen,onStop)
    }
}

@Composable fun DeviceGlyph(modifier:Modifier=Modifier,phone:Boolean=false) {
    val ink=MaterialTheme.colorScheme.onSurface;val fill=MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.size(68.dp)) {
        val w=size.width;val h=size.height
        if(phone) {drawRoundRect(fill,Offset(w*.3f,h*.12f),Size(w*.4f,h*.72f),androidx.compose.ui.geometry.CornerRadius(w*.07f));drawRoundRect(ink,Offset(w*.3f,h*.12f),Size(w*.4f,h*.72f),androidx.compose.ui.geometry.CornerRadius(w*.07f),style=Stroke(w*.025f));drawLine(ink,Offset(w*.44f,h*.2f),Offset(w*.56f,h*.2f),w*.025f)}
        else {drawRoundRect(fill,Offset(w*.1f,h*.12f),Size(w*.8f,h*.52f),androidx.compose.ui.geometry.CornerRadius(w*.05f));drawRoundRect(ink,Offset(w*.1f,h*.12f),Size(w*.8f,h*.52f),androidx.compose.ui.geometry.CornerRadius(w*.05f),style=Stroke(w*.025f));drawLine(ink,Offset(w*.5f,h*.64f),Offset(w*.5f,h*.78f),w*.025f);drawLine(ink,Offset(w*.33f,h*.79f),Offset(w*.67f,h*.79f),w*.025f)}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TransferIsland(state:TransferState,onCancel:()->Unit) {
    if(state.phase=="idle")return
    var expanded by remember(state.id) {mutableStateOf(true)}
    var visible by remember(state.id) {mutableStateOf(true)}
    var dismissed by rememberSaveable(state.id) {mutableStateOf(false)}
    LaunchedEffect(state.id,state.phase) {
        visible=true
        if(state.phase=="completed") {kotlinx.coroutines.delay(2500);visible=false}
        else if(state.phase in setOf("cancelled","rejected","failed")) {kotlinx.coroutines.delay(2500);expanded=false}
    }
    val ratio=if(state.size>0) (state.bytes.toFloat()/state.size).coerceIn(0f,1f) else if(state.phase=="completed") 1f else 0f
    val progress by animateFloatAsState(ratio,label="文件进度")
    val title=when(state.phase) {"preparing"->"准备发送";"waiting"->"等待接收";"offered"->"收到文件请求";"transferring"->if(state.direction=="send") "正在发送" else "正在接收";"verifying"->"正在校验";"completed"->"传输完成";"failed"->"传输未完成";"rejected"->"未接收";else->"已取消"}
    val phase = when { state.phase=="completed" -> IslandConnectionPhase.CONNECTED; state.active -> IslandConnectionPhase.CONNECTING; else -> null }
    key(state.connectedId,state.id) {
        val swipe=rememberSwipeToDismissBoxState()
        LaunchedEffect(swipe.currentValue) {
            if(swipe.currentValue!=SwipeToDismissBoxValue.Settled)dismissed=true
        }
        AnimatedVisibility(visible=visible && !dismissed,exit=fadeOut(tween(220)) +
            shrinkVertically(animationSpec=tween(320), shrinkTowards=Alignment.Top)) {
            SwipeToDismissBox(state=swipe,backgroundContent={},modifier=Modifier.semantics {
                dismiss { dismissed=true;true }
            }) {
                IslandSurface(phase, Modifier.padding(horizontal=20.dp,vertical=10.dp).widthIn(max=520.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))) {
                    Column(Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio=.82f,stiffness=400f))
                        .clickable(role=Role.Button,onClickLabel=if(expanded) "收起传输详情" else "展开传输详情") {expanded=!expanded}
                        .padding(horizontal=20.dp,vertical=14.dp)
                        .semantics {contentDescription="$title ${state.name}";stateDescription=if(expanded) "已展开" else "已收起"}) {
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
            }
        }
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
