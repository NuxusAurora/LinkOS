package dev.linkos.app.ui

import android.content.Context
import android.content.Intent
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkRuntime
import dev.linkos.app.audio.AudioShareActivity
import dev.linkos.app.audio.AudioShareService
import dev.linkos.app.peripherals.CaptureService
import dev.linkos.app.peripherals.MicrophoneSource

private enum class Quick(val title:String,val icon:String,val page:PhoneAction) {
    Desktop("使用我的电脑","device",PhoneAction.Desktop), Games("游戏","game",PhoneAction.Games),
    Screen("屏幕投屏","cast",PhoneAction.Screen), Audio("共享耳机","audio",PhoneAction.Audio),
    Camera("开启摄像头","camera",PhoneAction.Camera), Microphone("开启麦克风","microphone",PhoneAction.Microphone),
    Folders("共享文件夹","folder",PhoneAction.Folders)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun QuickDeviceControls(runtime:LinkRuntime, navigate:(PhoneAction)->Unit, storagePermission:()->Unit) {
    val context=LocalContext.current
    val devices by runtime.controller.state.collectAsStateWithLifecycle()
    val audio by runtime.audio.state.collectAsStateWithLifecycle()
    val peripherals by runtime.peripherals.state.collectAsStateWithLifecycle()
    val desktop by runtime.reverseDesktop.state.collectAsStateWithLifecycle()
    val screen by runtime.screenVideo.state.collectAsStateWithLifecycle()
    val legacy by runtime.screen.state.collectAsStateWithLifecycle()
    val peer=peripherals.connectedId
    val folders=runtime.peripheralAccess.folders
    var revision by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME){revision++}
    var menu by rememberSaveable { mutableStateOf<Quick?>(null) }
    val preferences=remember { context.getSharedPreferences("quick-devices",Context.MODE_PRIVATE) }
    var anchor by remember { mutableStateOf(preferences.getString("anchor","computer") ?: "computer") }
    DisposableEffect(context,menu) {
        val manager=context.getSystemService(android.media.AudioManager::class.java)
        val watch=menu==Quick.Audio || menu==Quick.Microphone
        val callback=object:android.media.AudioDeviceCallback(){
            override fun onAudioDevicesAdded(added:Array<out android.media.AudioDeviceInfo>){revision++}
            override fun onAudioDevicesRemoved(removed:Array<out android.media.AudioDeviceInfo>){revision++}
        }
        if(watch)manager.registerAudioDeviceCallback(callback,android.os.Handler(android.os.Looper.getMainLooper()))
        onDispose { if(watch)manager.unregisterAudioDeviceCallback(callback) }
    }
    val headphones=remember(menu,revision){ AudioShareService.headphones(context) }
    var headphone by rememberSaveable { mutableIntStateOf(preferences.getInt("headphone",-1)) }
    val folderOn=remember(peer,revision){peer!=null && !folders.paused(peer) && ((Environment.isExternalStorageManager() && folders.allEnabled(peer)) || folders.names(peer).isNotEmpty())}
    fun active(item:Quick)=when(item){
        Quick.Audio -> audio.phase=="streaming"
        Quick.Camera -> peripherals.camera
        Quick.Microphone -> peripherals.microphone
        Quick.Folders -> folderOn
        Quick.Screen -> screen.phase=="streaming" || legacy.phase=="streaming"
        Quick.Desktop -> desktop.phase=="ready"
        Quick.Games -> false
    }
    fun click(item:Quick) {
        runCatching {
            when(item){
                Quick.Audio -> if(audio.active) runtime.audio.stop() else {
                    check(audio.peer!=null && audio.wifi){"请先通过 Wi-Fi 连接电脑"}
                    val target=headphones.firstOrNull { it.id==headphone } ?: headphones.singleOrNull()
                    if(anchor=="phone" && target==null){menu=Quick.Audio;return}
                    context.startActivity(Intent(context,AudioShareActivity::class.java)
                        .putExtra("quickAnchor",anchor).putExtra("quickHeadphone",target?.id ?: -1).putExtra("quickPeer",audio.peer))
                }
                Quick.Camera,Quick.Microphone -> {
                    val op=if(item==Quick.Camera)"camera" else "microphone"
                    val running=peripherals.requests.firstOrNull { it.op==op && !it.cameraFlip }
                    if(running!=null){
                        runtime.peripherals.finish(running.id,"stopped","手机已停止")
                        context.startService(Intent(context,CaptureService::class.java).putExtra("stopId",running.id))
                    }else runtime.peripherals.startLocal(op)
                }
                Quick.Folders -> {
                    check(peer!=null){"请先连接电脑"}
                    if(folderOn)runtime.peripheralAccess.pauseSharing(peer) else {
                        if(folders.paused(peer))folders.pause(peer,false)
                        if(folders.names(peer).isEmpty()){
                            folders.setAll(peer,true)
                            if(!Environment.isExternalStorageManager()) storagePermission()
                        }
                    }
                    revision++
                }
                Quick.Screen -> if(screen.active) runtime.screenVideo.stop(screen.id) else if(legacy.active) runtime.screen.stop(legacy.id)
                    else context.startActivity(Intent(context,dev.linkos.app.screen.ScreenActivity::class.java).putExtra("quickPeer",devices.connectedId))
                Quick.Desktop -> if(desktop.active)runtime.reverseDesktop.stop() else navigate(item.page)
                else -> navigate(item.page)
            }
        }.onFailure { Toast.makeText(context,it.message ?: "设备暂时不可用",Toast.LENGTH_LONG).show() }
    }
    LaunchedEffect(peripherals.audioChoices){if(peripherals.audioChoices.isNotEmpty())menu=Quick.Microphone}
    Quick.entries.chunked(2).forEach { items ->
        Row(Modifier.fillMaxWidth().padding(bottom=10.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            items.forEach { item ->
                val on=active(item)
                Surface(modifier=Modifier.weight(1f),shape=RoundedCornerShape(16.dp),
                    color=if(on)phoneActionBlue() else MaterialTheme.colorScheme.surface,
                    contentColor=if(on)Color.White else MaterialTheme.colorScheme.onSurface) {
                    Row(Modifier.combinedClickable(onClick={click(item)},onLongClickLabel="选项",onLongClick={menu=item})
                        .semantics { if(item!=Quick.Games)stateDescription=if(on)"已开启" else "未开启" }
                        .heightIn(min=64.dp).padding(12.dp),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        PhoneSymbol(item.icon,Modifier.size(26.dp))
                        Text(item.title,style=MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if(items.size==1)Spacer(Modifier.weight(1f))
        }
    }
    val item=menu ?: return
    Dialog(onDismissRequest={menu=null}) {
        Surface(shape=RoundedCornerShape(26.dp),color=MaterialTheme.colorScheme.surfaceContainerHigh){
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)){
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(item.title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    if(item!=Quick.Games) Switch(checked=active(item),onCheckedChange={click(item)},colors=phoneActionSwitchColors())
                }
                val current=devices.devices.firstOrNull {it.deviceId==devices.connectedId}
                Text(current?.deviceName ?: "尚未连接电脑",Modifier.padding(vertical=12.dp),style=MaterialTheme.typography.bodyMedium)
                if(item==Quick.Audio) {
                    Text("耳机连接位置",style=MaterialTheme.typography.titleSmall)
                    listOf("computer" to "电脑","phone" to "手机").forEach { (key,label) ->
                        Option(label,anchor==key,!audio.active){anchor=key;preferences.edit().putString("anchor",key).apply()}
                    }
                    if(anchor=="phone"){
                        if(headphones.isEmpty())Text("请先连接手机耳机",Modifier.padding(8.dp))
                        headphones.forEach { h->Option(h.productName.toString(),headphone==h.id,!audio.active) {
                            headphone=h.id;preferences.edit().putInt("headphone",h.id).apply()
                        } }
                    }
                }
                if(item==Quick.Microphone){
                    Text("手机输入设备",style=MaterialTheme.typography.titleSmall)
                    val selected=remember(revision){MicrophoneSource.selected(context)}
                    Option("系统默认",selected==null,!peripherals.microphone){MicrophoneSource.select(context,null);revision++}
                    val inputs=remember(revision){MicrophoneSource.inputs(context)}
                    inputs.forEach { input->
                        val key=MicrophoneSource.key(input)
                        Option(MicrophoneSource.label(input,inputs),selected==key,!peripherals.microphone){MicrophoneSource.select(context,key);revision++}
                    }
                    if(peripherals.audioChoices.isNotEmpty()){
                        Text("电脑接收设备",style=MaterialTheme.typography.titleSmall)
                        peripherals.audioChoices.forEach { output->Option(output.name,false,true){runtime.peripherals.selectAudio(output.id);menu=null} }
                    }
                }
                if(item in setOf(Quick.Folders,Quick.Audio,Quick.Screen,Quick.Games)){
                    TextButton(onClick={menu=null;navigate(item.page)},modifier=Modifier.fillMaxWidth()){
                        Text(if(item==Quick.Games)"打开游戏" else "更多设置")
                    }
                }
            }
        }
    }
}

@Composable private fun Option(label:String,selected:Boolean,enabled:Boolean,choose:()->Unit) {
    Surface(onClick=choose,enabled=enabled,shape=RoundedCornerShape(12.dp),modifier=Modifier.fillMaxWidth().padding(top=4.dp)){
        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            RadioButton(selected,null,enabled=enabled)
            Text(label,style=MaterialTheme.typography.bodyMedium)
        }
    }
}
