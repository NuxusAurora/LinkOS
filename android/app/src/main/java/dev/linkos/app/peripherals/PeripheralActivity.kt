package dev.linkos.app.peripherals

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication
import dev.linkos.app.ui.PhoneHeader
import dev.linkos.app.ui.PhoneTheme
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged

class PeripheralActivity:ComponentActivity() {
    private val permissionSetup=dev.linkos.app.PermissionSetup(this)
    private val runtime get()=(application as LinkApplication).runtime
    private var permissionId:String?=null
    private var sharingPeer:String?=null
    private var startId:String?=null
    private var started=false
    private var message by mutableStateOf("")
    private var revision by mutableStateOf(0)
    private var section by mutableStateOf("capture")
    private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()) {granted->
        val id=permissionId;permissionId=null
        if(id!=null){if(granted)startCapture(id)else runtime.peripherals.finish(id,"failed","手机未授予采集权限")}
        releaseIfStopped()
    }
    private val tree=registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) {uri->
        val peer=sharingPeer;sharingPeer=null
        if(uri!=null && peer!=null && runtime.peripherals.state.value.connectedId==peer)try {runtime.peripheralAccess.folders.share(peer,uri);message="已共享，可在电脑刷新文件夹";revision++}catch(e:Exception){message=e.message?:"文件夹授权失败"}
        releaseIfStopped()
    }
    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        permissionId=savedInstanceState?.getString("permissionId");sharingPeer=savedInstanceState?.getString("sharingPeer")
        startId=savedInstanceState?.getString("startId")?:intent.getStringExtra("startId")
        intent.removeExtra("startId")
        section=savedInstanceState?.getString("section")?:intent.getStringExtra("section")?:"capture"
        getSystemService(android.app.NotificationManager::class.java).cancel(7301)
        setContent {
            val state by runtime.peripherals.state.collectAsStateWithLifecycle()
            val controls=remember {CaptureService.preview.map {it.copy(bitmap=null,rotation=0)}.distinctUntilChanged()}
            val preview by controls.collectAsStateWithLifecycle(CapturePreview())
            LaunchedEffect(Unit) {
                if(savedInstanceState==null && intent.getBooleanExtra("startPhoto",false)) {
                    intent.removeExtra("startPhoto")
                    runCatching {runtime.peripherals.startLocal("photo")}.onFailure {message=it.message?:"无法开始拍照"}
                }
            }
            PhoneTheme {
                Surface(Modifier.fillMaxSize()) {
                    if(section!="folders" && preview.camera) {
                        val photo=state.requests.firstOrNull {it.op=="photo"}
                        CameraCaptureScreen(window,preview.photoBusy,preview.microphone,onBack=::finish,onStop={stopService(Intent(this@PeripheralActivity,CaptureService::class.java))},onShutter=photo?.let {r->{startService(Intent(this@PeripheralActivity,CaptureService::class.java).putExtra("id",r.id).putExtra("shutter",true));Unit}})
                    } else {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        PhoneHeader(if(section=="folders")"共享文件夹" else "摄像头与麦克风",back=::finish)
                        TextButton(onClick={section=if(section=="folders")"capture" else "folders"}) {Text(if(section=="folders")"摄像头与麦克风" else "共享文件夹")}
                        Text(state.deviceName.ifEmpty {"尚未连接电脑"},style=MaterialTheme.typography.titleMedium)
                        Text(state.detail,style=MaterialTheme.typography.bodyMedium)
                        if(section=="folders" && state.requests.isNotEmpty())TextButton(onClick={section="capture"}){Text("查看外设请求")}
                        if(section!="folders") {
                        listOf(listOf("scan" to "扫描","photo" to "拍照给电脑"),listOf("camera" to "开启摄像头","microphone" to "开启麦克风")).forEach {actions->
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                actions.forEach {(op,label)->
                                    Button(enabled=op=="scan" || (state.connectedId!=null && state.requests.none {it.op==op} && permissionId==null),onClick={
                                        if(op=="scan")startActivity(Intent(this@PeripheralActivity,dev.linkos.app.scan.DocumentScanActivity::class.java).putExtra("capture",true))
                                        else runCatching {runtime.peripherals.startLocal(op)}.onFailure {message=it.message?:"无法开始"}
                                    },modifier=Modifier.weight(1f).heightIn(min=48.dp)) {Text(label)}
                                }
                            }
                        }
                        if(message.isNotEmpty())Text(message,style=MaterialTheme.typography.bodySmall)
                        if(state.audioChoices.isNotEmpty()) {
                            Text("接收手机声音的设备",style=MaterialTheme.typography.titleSmall)
                            state.audioChoices.forEach {device->OutlinedButton(onClick={runCatching {runtime.peripherals.selectAudio(device.id)}.onFailure {message=it.message?:"无法开始"}}){Text(device.name)}}
                        }
                        if(preview.camera || preview.microphone) {
                            Text(listOfNotNull(if(preview.camera)"摄像头使用中" else null,if(preview.microphone)"麦克风使用中" else null).joinToString(" · "))
                            OutlinedButton(onClick={stopService(Intent(this@PeripheralActivity,CaptureService::class.java))}){Text("停止全部采集")}
                        }
                        state.requests.filter {!it.cameraFlip && it.op in setOf("camera","microphone","photo")}.forEach {r->
                            Text(when(r.op){"camera"->"供电脑使用摄像头";"microphone"->"供电脑使用麦克风";else->"拍照给电脑"},style=MaterialTheme.typography.titleMedium)
                            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                if(runtime.peripherals.active(r.id) && ((r.op=="microphone" && !preview.microphone) || (r.op!="microphone" && !preview.camera)))Button(onClick={begin(r.id)}){Text(if(r.op=="photo")"打开拍照界面" else "重试")}
                                if(r.op=="photo" && preview.camera)Button(enabled=!preview.photoBusy,onClick={startService(Intent(this@PeripheralActivity,CaptureService::class.java).putExtra("id",r.id).putExtra("shutter",true))}){Text(if(preview.photoBusy)"正在拍照…" else "拍照并发送电脑")}
                                OutlinedButton(onClick={runtime.peripherals.finish(r.id,"stopped","手机已取消");startService(Intent(this@PeripheralActivity,CaptureService::class.java).putExtra("stopId",r.id))}){Text("取消")}
                            }
                            HorizontalDivider()
                        }
                        }
                        if(section=="folders") {
                        Text("仅供电脑读取",style=MaterialTheme.typography.bodySmall)
                        Text(if(android.os.Environment.isExternalStorageManager())"所有文件访问权限已开启" else "所有文件访问权限未开启",style=MaterialTheme.typography.bodyMedium)
                        if(!android.os.Environment.isExternalStorageManager())TextButton(onClick={permissionSetup.requestStorage()}){Text("允许文件访问")}
                        state.connectedId?.let {peer->
                            val all=remember(peer,revision){runtime.peripheralAccess.folders.allEnabled(peer)}
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                Text("向这台电脑共享所有目录",Modifier.weight(1f))
                                Switch(checked=all,onCheckedChange={enabled->if(enabled)runtime.peripheralAccess.folders.setAll(peer,true)else runtime.peripheralAccess.unshare(peer);revision++})
                            }
                        }
                        val names=remember(state.connectedId,revision){state.connectedId?.let {runtime.peripheralAccess.folders.names(it)}?:emptyList()}
                        names.forEach {Text(it)}
                        if(message.isNotEmpty())Text(message,style=MaterialTheme.typography.bodySmall)
                        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Button(enabled=state.connectedId!=null,onClick={sharingPeer=state.connectedId;tree.launch(null)}){Text("选择共享文件夹")}
                            if(names.isNotEmpty())OutlinedButton(onClick={state.connectedId?.let {runtime.peripheralAccess.unshare(it)};revision++;message="共享已撤回"}){Text("撤回共享")}
                        }
                        }
                    }
                    }
                }
            }
        }
    }
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);section=intent.getStringExtra("section")?:"capture";startId=intent.getStringExtra("startId");intent.removeExtra("startId");consumeStart()}
    override fun onPostResume(){super.onPostResume();window.decorView.post {consumeStart()}}
    private fun consumeStart(){if(!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) || permissionId!=null)return;val id=startId?:return;startId=null;if(runtime.peripherals.active(id))begin(id)}
    override fun onSaveInstanceState(outState:Bundle){outState.putString("section",section);outState.putString("permissionId",permissionId);outState.putString("sharingPeer",sharingPeer);outState.putString("startId",startId);super.onSaveInstanceState(outState)}
    override fun onResume(){super.onResume();revision++}
    override fun onStart(){super.onStart();started=true;runtime.foregroundStarted(this,true)}
    override fun onStop(){started=false;releaseIfStopped();super.onStop()}
    override fun onDestroy(){runtime.foregroundStarted(this,false);super.onDestroy()}
    private fun releaseIfStopped(){if(!started && permissionId==null && sharingPeer==null && !permissionSetup.busy)runtime.foregroundStarted(this,false)}
    private fun begin(id:String) {
        val r=runtime.peripherals.current(id)?:return
        if(r.op=="album_delete"){startActivity(Intent(this,AlbumCleanupActivity::class.java).putExtra("id",id));return}
        val name=if(r.op=="microphone")Manifest.permission.RECORD_AUDIO else Manifest.permission.CAMERA
        if(checkSelfPermission(name)==PackageManager.PERMISSION_GRANTED)startCapture(id)else{permissionId=id;permission.launch(name)}
    }
    private fun startCapture(id:String) {if(runtime.peripherals.active(id))try {
        val r=runtime.peripherals.current(id)?:return
        if(r.op=="photo")startActivity(Intent(this,SystemPhotoActivity::class.java).putExtra("id",id))
        else startForegroundService(Intent(this,CaptureService::class.java).putExtra("id",id).putExtra("autoPhoto",r.op=="photo"))
    }catch(e:Exception){runtime.peripherals.finish(id,"failed",e.message?:"无法启动采集")}}
}
