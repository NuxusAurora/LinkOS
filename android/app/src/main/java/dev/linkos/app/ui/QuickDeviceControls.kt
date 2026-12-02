package dev.linkos.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.selection.selectable
import kotlin.math.roundToInt
import androidx.compose.foundation.clickable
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
import dev.linkos.app.audio.AudioShareConsentActivity
import dev.linkos.app.audio.startPhoneHeadphones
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
@Composable internal fun QuickDeviceControls(runtime:LinkRuntime, navigate:(PhoneAction)->Unit, storagePermission:()->Unit,
    openAudioOptions:Boolean=false, audioOptionsOpened:()->Unit={}) {
    val context=LocalContext.current
    val devices by runtime.controller.state.collectAsStateWithLifecycle()
    val audio by runtime.audio.state.collectAsStateWithLifecycle()
    val meshAudio by runtime.meshAudio.state.collectAsStateWithLifecycle()
    val localAudioId=runtime.meshAudio.localId()
    val peripherals by runtime.peripherals.state.collectAsStateWithLifecycle()
    val desktop by runtime.reverseDesktop.state.collectAsStateWithLifecycle()
    val screen by runtime.screenVideo.state.collectAsStateWithLifecycle()
    val legacy by runtime.screen.state.collectAsStateWithLifecycle()
    val peer=peripherals.connectedId
    var permissionPeer by rememberSaveable { mutableStateOf<String?>(null) }
    var permissionOp by rememberSaveable { mutableStateOf<String?>(null) }
    val capturePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val target = permissionPeer
        val op = permissionOp
        permissionPeer = null
        permissionOp = null
        if (target != null && op != null) {
            val problem = when {
                !granted -> if (op == "camera") "需要相机权限才能开启" else "需要麦克风权限才能开启"
                target != runtime.peripherals.state.value.connectedId -> "设备已断开"
                else -> runCatching { runtime.peripherals.startLocal(op) }.exceptionOrNull()?.let {
                    it.message ?: "无法开启采集"
                }
            }
            if (problem != null) Toast.makeText(context, problem, Toast.LENGTH_SHORT).show()
        }
    }
    val folders=runtime.peripheralAccess.folders
    var revision by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME){revision++}
    var menu by rememberSaveable { mutableStateOf<Quick?>(null) }
    LaunchedEffect(openAudioOptions) {
        if(openAudioOptions) {menu=Quick.Audio;audioOptionsOpened()}
    }
    val preferences=remember { context.getSharedPreferences("quick-devices",Context.MODE_PRIVATE) }
    var anchor by remember { mutableStateOf(preferences.getString("anchor","phone") ?: "phone") }
    var chosenAudioPeer by remember { mutableStateOf(preferences.getString("audio-peer",null)) }
    val preferredSink = if(anchor=="phone") localAudioId else chosenAudioPeer ?: audio.peer
    val groupAudio = meshAudio.enabled || meshAudio.peers.isNotEmpty()
    fun chooseAudioSink(id:String){
        anchor=if(id==localAudioId)"phone" else "computer"
        chosenAudioPeer=id.takeUnless {it==localAudioId}
        preferences.edit().putString("anchor",anchor).putString("audio-peer",chosenAudioPeer).apply()
    }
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
    val folderOn=remember(peer,revision){peer!=null && folders.active(peer)}
    fun active(item:Quick)=when(item){
        Quick.Audio -> meshAudio.ready || audio.phase=="streaming"
        Quick.Camera -> peripherals.camera
        Quick.Microphone -> peripherals.microphone
        Quick.Folders -> folderOn
        Quick.Screen -> screen.phase=="streaming" || legacy.phase=="streaming"
        Quick.Desktop -> desktop.phase=="ready"
        Quick.Games -> false
    }
    fun startAudio(requested:String?,replacing:Boolean=false):Boolean {
        val available=AudioShareService.headphones(context)
        val output=available.firstOrNull {it.id==headphone} ?: available.singleOrNull()
        val remoteSinks=meshAudio.sinks-localAudioId
        val sink=when {
            requested!=localAudioId -> requested
            !replacing && available.isEmpty() && remoteSinks.size==1 -> remoteSinks.single()
            else -> localAudioId
        }
        if(sink==localAudioId && output==null){
            menu=Quick.Audio
            val message=if(available.isEmpty())"请连接耳机或选择已开启的远端耳机" else "请在更多设置中选择耳机"
            Toast.makeText(context,message,Toast.LENGTH_SHORT).show()
            return false
        }
        val grouped=sink!=null && runtime.meshAudio.supports(sink)
        val legacyPeer=audio.peer
        if(grouped){
            check(sink==localAudioId || sink in meshAudio.sinks){"对端尚未开启耳机"}
        }else{
            check(legacyPeer!=null && audio.wifi && (sink==localAudioId || sink==legacyPeer)){"设备已断开，请连接可信 Wi-Fi 设备"}
        }
        if(replacing){
            if(meshAudio.enabled)runtime.meshAudio.stop()
            if(audio.active)runtime.audio.stop()
        }
        if(grouped)runtime.meshAudio.start(checkNotNull(sink),output?.id ?: -1)
        else if(sink==localAudioId)startPhoneHeadphones(context,runtime,checkNotNull(legacyPeer),checkNotNull(output).id)
        else context.startActivity(AudioShareConsentActivity.intent(context,checkNotNull(legacyPeer)))
        return true
    }
    fun switchAudio(id:String){
        val current=meshAudio.sinkId ?: if(audio.active){if(audio.anchor=="phone")localAudioId else audio.peer} else null
        if(current==id)return
        runCatching {
            if(current==null || startAudio(id,replacing=true))chooseAudioSink(id)
        }.onFailure {Toast.makeText(context,it.message ?: "无法切换耳机设备",Toast.LENGTH_SHORT).show()}
    }
    fun click(item:Quick) {
        runCatching {
            when(item){
                Quick.Audio -> when {
                    meshAudio.enabled -> runtime.meshAudio.stop()
                    audio.active -> runtime.audio.stop()
                    else -> startAudio(preferredSink)
                }
                Quick.Camera,Quick.Microphone -> {
                    val op=if(item==Quick.Camera)"camera" else "microphone"
                    val running=peripherals.requests.firstOrNull { it.op==op && !it.cameraFlip }
                    if(running!=null){
                        runtime.peripherals.finish(running.id,"stopped","手机已停止")
                        context.startService(Intent(context,CaptureService::class.java).putExtra("stopId",running.id))
                    } else {
                        check(peer != null) { "请先连接电脑" }
                        val permission = if (item == Quick.Camera) Manifest.permission.CAMERA else Manifest.permission.RECORD_AUDIO
                        if (context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
                            runtime.peripherals.startLocal(op)
                        } else if (permissionPeer == null) {
                            permissionPeer = peer
                            permissionOp = op
                            capturePermission.launch(permission)
                        }
                    }
                }
                Quick.Folders -> {
                    check(peer!=null){"请先连接电脑"}
                    when {
                        folderOn -> runtime.peripheralAccess.pauseSharing(peer)
                        folders.wantsAll(peer) -> {
                            folders.pause(peer,false)
                            if(!Environment.isExternalStorageManager())storagePermission()
                        }
                        folders.hasSelection(peer) -> folders.pause(peer,false)
                        else -> context.startActivity(dev.linkos.app.peripherals.FolderSelectionActivity.intent(context,peer,start=true))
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
    val entries=if(devices.androidPeer)listOf(Quick.Audio) else Quick.entries
    entries.chunked(2).forEach { items ->
        Row(Modifier.fillMaxWidth().padding(bottom=10.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            items.forEach { item ->
                val on=active(item)
                Surface(modifier=Modifier.weight(1f),shape=RoundedCornerShape(16.dp),
                    color=if(on)phoneActionBlue() else MaterialTheme.colorScheme.surface,
                    contentColor=if(on)Color.White else MaterialTheme.colorScheme.onSurface) {
                    val action = if (item == Quick.Camera) {
                        Modifier.clickable { click(item) }
                    } else {
                        Modifier.combinedClickable(onClick={click(item)},onLongClickLabel="选项",onLongClick={menu=item})
                    }
                    Row(action.semantics { if(item!=Quick.Games)stateDescription=if(on)"已开启" else "未开启" }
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
    if(item==Quick.Folders){
        Dialog(onDismissRequest={menu=null}){
            Surface(shape=RoundedCornerShape(26.dp),color=MaterialTheme.colorScheme.surfaceContainerHigh){
                Column(Modifier.fillMaxWidth().padding(16.dp)){
                    val all=peer?.let(folders::wantsAll)
                    Option("共享所有文件夹",all==true,peer!=null){
                        peer?.let { runtime.peripheralAccess.chooseFolderScope(it,null);revision++ }
                        menu=null
                    }
                    Option("共享指定文件夹",all==false,peer!=null){
                        menu=null
                        peer?.let { context.startActivity(dev.linkos.app.peripherals.FolderSelectionActivity.intent(context,it)) }
                    }
                }
            }
        }
        return
    }
    Dialog(onDismissRequest={menu=null}) {
        Surface(shape=RoundedCornerShape(26.dp),color=MaterialTheme.colorScheme.surfaceContainerHigh){
            Column(Modifier.fillMaxWidth().heightIn(max=androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp*0.85f).padding(20.dp)){
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(item.title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    if(item!=Quick.Games) Switch(checked=active(item),onCheckedChange={click(item)},colors=phoneActionSwitchColors())
                }
                Column(Modifier.fillMaxWidth().weight(1f,fill=false).verticalScroll(rememberScrollState())){
                val current=devices.devices.firstOrNull {it.deviceId==devices.connectedId}
                if(item==Quick.Audio) {
                    val localName by runtime.deviceName.collectAsStateWithLifecycle()
                    val automatic by runtime.automaticAudio.enabled.collectAsStateWithLifecycle()
                    val peerName=devices.devices.firstOrNull {it.deviceId==audio.peer}?.deviceName
                        ?.takeIf {it.isNotBlank()} ?: audio.name.ifBlank {"尚未连接设备"}
                    val selected=when {
                        meshAudio.enabled -> meshAudio.sinkId
                        audio.active -> if(audio.anchor=="phone")localAudioId else audio.peer
                        else -> preferredSink
                    }
                    var expanded by rememberSaveable { mutableStateOf(false) }
                    Text("耳机连接位置",Modifier.padding(vertical=10.dp),style=MaterialTheme.typography.titleSmall)
                    val localMember=meshAudio.sources.firstOrNull {it.local}
                    AudioEndpointRow(localName,selected==localAudioId,true,localMember?.volume,
                        subtitle=if(meshAudio.ready && selected==localAudioId)"耳机总音量" else null,
                        choose={switchAudio(localAudioId)},setVolume={runtime.meshAudio.volume(localAudioId,it)})
                    val members=meshAudio.peers.toMutableMap().apply {
                        meshAudio.sources.filterNot {it.local}.forEach { put(it.id,it.name) }
                        remove(localAudioId)
                    }
                    val duplicateNames=(members.values+localName).groupingBy {it}.eachCount()
                    members.entries.sortedWith(compareBy({it.value},{it.key})).forEach { (id,name)->
                        key(id){
                            val label=if((duplicateNames[name] ?: 0)>1)"$name · ${id.take(6)}" else name
                            AudioEndpointRow(label,selected==id,id in meshAudio.sinks,
                                meshAudio.sources.firstOrNull {it.id==id}?.volume,
                                choose={switchAudio(id)},setVolume={runtime.meshAudio.volume(id,it)})
                        }
                    }
                    val legacyPeer=audio.peer
                    if((legacyPeer!=null && legacyPeer !in members) || (legacyPeer==null && members.isEmpty())){
                        // Older receivers do not publish group gain. Only the local playback track can adjust their PCM.
                        val receivedAudio=audio.active && audio.anchor=="phone"
                        AudioEndpointRow(peerName,legacyPeer!=null && selected==legacyPeer,legacyPeer!=null,
                            audio.volume.takeIf {receivedAudio},choose={legacyPeer?.let(::switchAudio)},setVolume={runtime.audio.volume(it)})
                    }
                    TextButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()){
                        Text(if(expanded)"收起设置" else "更多设置")
                    }
                    if(expanded){
                        Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()){
                            Text("自动共享耳机",Modifier.weight(1f))
                            Switch(checked=automatic,onCheckedChange={value->
                                runCatching {runtime.automaticAudio.setEnabled(value)}.onFailure {
                                    Toast.makeText(context,"无法保存耳机设置",Toast.LENGTH_SHORT).show()
                                }
                            },colors=phoneActionSwitchColors())
                        }
                        if(selected==localAudioId){
                            if(headphones.isEmpty())Text("请先连接耳机",Modifier.padding(vertical=8.dp))
                            headphones.forEach { h->
                                Option(h.productName.toString(),headphone==h.id || (headphones.size==1 && headphones.none {it.id==headphone}),!audio.active) {
                                    headphone=h.id;preferences.edit().putInt("headphone",h.id).apply()
                                    runtime.automaticAudio.rememberHeadphone(h.id)
                                }
                            }
                        }
                        if(groupAudio && meshAudio.detail.isNotBlank())Text(meshAudio.detail,Modifier.padding(vertical=8.dp))
                        else if(audio.active || audio.phase=="failed")Text(audio.detail,Modifier.padding(vertical=8.dp))
                    }
                }else Text(current?.deviceName ?: "尚未连接电脑",Modifier.padding(vertical=12.dp),style=MaterialTheme.typography.bodyMedium)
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
                if(item in setOf(Quick.Screen,Quick.Games)){
                    TextButton(onClick={menu=null;navigate(item.page)},modifier=Modifier.fillMaxWidth()){
                        Text(if(item==Quick.Games)"打开游戏" else "更多设置")
                    }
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

@Composable private fun AudioEndpointRow(
    name:String, selected:Boolean, selectable:Boolean, volume:Int?, subtitle:String?=null, choose:()->Unit, setVolume:(Int)->Unit
) {
    val context=LocalContext.current
    var dragging by remember(name,volume==null){mutableStateOf<Float?>(null)}
    Row(Modifier.fillMaxWidth().padding(vertical=2.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.weight(1f).selectable(selected,selectable,role=Role.RadioButton,onClick=choose)
            .heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            RadioButton(selected,null,enabled=selectable)
            Column {
                Text(name,style=MaterialTheme.typography.bodyMedium)
                if(subtitle!=null)Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Slider(value=dragging ?: volume?.toFloat() ?: 0f,onValueChange={dragging=it},
            onValueChangeFinished={
                dragging?.let {
                    runCatching {setVolume(it.roundToInt())}.onFailure { error ->
                        Toast.makeText(context,error.message ?: "无法调整音量",Toast.LENGTH_SHORT).show()
                    }
                }
                dragging=null
            },
            enabled=volume!=null,valueRange=0f..100f,modifier=Modifier.weight(1f).semantics {
                contentDescription=if(subtitle==null)"$name 音量" else "$name $subtitle"
                stateDescription=if(volume==null)"不可用" else "${dragging?.roundToInt() ?: volume}%"
            })
    }
}
