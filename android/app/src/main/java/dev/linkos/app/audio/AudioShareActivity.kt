package dev.linkos.app.audio

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication
import dev.linkos.app.ui.PhoneHeader
import dev.linkos.app.ui.PhoneTheme

class AudioShareActivity:ComponentActivity() {
    private val runtime get()=(application as LinkApplication).runtime
    private var quickRequest by mutableStateOf("")
    private var pending=""
    private var selectedHeadphone=-1
    private var automaticRequest=false
    private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted)captureConsent()else runtime.audio.fail(pending,"请允许音频权限后重试")}
    private val consent=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        val id=pending;pending=""
        if(result.resultCode!=Activity.RESULT_OK || result.data==null){runtime.audio.stop(id);return@registerForActivityResult}
        if(!runtime.audio.current(id))return@registerForActivityResult
        start(id,Intent(this,AudioShareService::class.java).putExtra("id",id).putExtra("result",result.resultCode).putExtra("consent",result.data))
    }
    private fun captureConsent(){if(!runtime.audio.current(pending))return;try {consent.launch(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent())}catch(_:Exception){runtime.audio.fail(pending,"无法申请系统声音共享")}}
    private fun start(id:String,intent:Intent){try {ContextCompat.startForegroundService(this,intent)}catch(_:Exception){runtime.audio.fail(id,"系统未允许开始共享，请回到本页重试")}}
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState);pending=savedInstanceState?.getString("audioRequest")?:"";selectedHeadphone=savedInstanceState?.getInt("audioHeadphone",-1)?:-1;enableEdgeToEdge()
        quickRequest=savedInstanceState?.getString("quickRequest").orEmpty()
        automaticRequest=savedInstanceState==null && intent.hasExtra("autoRoute")
        setContent {
            val row by runtime.audio.state.collectAsStateWithLifecycle()
            val automatic by runtime.automaticAudio.enabled.collectAsStateWithLifecycle()
            var anchor by rememberSaveable {mutableStateOf("computer")}
            var devices by remember {mutableStateOf(AudioShareService.headphones(this))}
            var headphone by rememberSaveable {mutableIntStateOf(selectedHeadphone)}
            var problem by remember {mutableStateOf("")}
            LaunchedEffect(quickRequest,row.id,row.phase){if(quickRequest==row.id && row.phase=="streaming")finish()}
            LaunchedEffect(row.id,row.active){if(row.active)anchor=row.anchor}
            PhoneTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        PhoneHeader("共享耳机",back=::finish)
                        Row(Modifier.fillMaxWidth().heightIn(min=48.dp),horizontalArrangement=Arrangement.SpaceBetween){Text("自动共享耳机",Modifier.weight(1f));Switch(automatic,{value->runCatching {runtime.automaticAudio.setEnabled(value)}.onFailure {problem="耳机设置无法保存"}})}
                        Text(if(row.peer==null)"未连接电脑"else"电脑：${row.name}",style=MaterialTheme.typography.bodyMedium)
                        Text("耳机连接在哪里",style=MaterialTheme.typography.titleMedium)
                        listOf("computer" to "电脑","phone" to "手机").forEach {(value,label)->
                            OutlinedCard(onClick={anchor=value;problem=""},enabled=!row.active,modifier=Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){RadioButton(anchor==value,onClick=null);Column {Text(label,style=MaterialTheme.typography.titleMedium);Text(if(value=="computer")"手机声音传到电脑，与电脑声音混播"else"电脑声音传到手机，与手机声音混播",style=MaterialTheme.typography.bodyMedium)}}
                            }
                        }
                        if(anchor=="phone" && !row.active) {
                            TextButton(onClick={devices=AudioShareService.headphones(this@AudioShareActivity);if(devices.none {it.id==headphone})headphone=-1}){Text("刷新手机耳机")}
                            if(devices.isEmpty())Text("请先在系统中连接耳机，连接后刷新。")
                            devices.forEach {device->OutlinedCard(onClick={headphone=device.id},modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){RadioButton(headphone==device.id,onClick=null);Text(device.productName.toString())}}}
                        }
                        HorizontalDivider()
                        Text(if(automatic && row.phase=="idle")if(row.peer==null)"等待可信电脑连接"else"等待耳机连接"else row.detail,style=MaterialTheme.typography.bodyLarge)
                        if(problem.isNotEmpty())Text(problem,color=MaterialTheme.colorScheme.error)
                        if(row.peer!=null && !row.wifi)Text("声音共享需要 Wi-Fi；请在连接页开启并连接。")
                        if(row.active && row.anchor=="phone") {
                            Text("电脑声音音量 · ${row.volume}%")
                            Slider(value=row.volume.toFloat(),onValueChange={runtime.audio.volume(it.toInt())},valueRange=0f..100f,modifier=Modifier.semantics {contentDescription="电脑共享声音音量"})
                        }
                        if(row.active)FilledTonalButton(onClick={runtime.audio.stop()},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("停止共享")}
                        else Button(enabled=row.wifi && row.peer!=null && (anchor=="computer" || devices.any {it.id==headphone}),onClick={
                            problem=""
                            if(anchor=="computer" && (runtime.screenVideo.state.value.active || runtime.screen.state.value.active)){problem="请先停止投屏再共享手机声音";return@Button}
                            try {
                                pending=runtime.audio.prepare(anchor)
                                if(anchor=="computer") {if(ContextCompat.checkSelfPermission(this@AudioShareActivity,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)captureConsent()else permission.launch(Manifest.permission.RECORD_AUDIO)}
                                else {selectedHeadphone=headphone;runtime.automaticAudio.rememberHeadphone(headphone);val id=pending;pending="";start(id,Intent(this@AudioShareActivity,AudioShareService::class.java).putExtra("id",id).putExtra("headphone",headphone))}
                            }catch(_:Exception){runtime.audio.fail(pending,"无法开始共享，请检查电脑连接后重试")}
                        },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("开始共享")}
                        Text("手机声音每次需系统确认，部分应用不支持共享。电脑共享包含所选输出端的全部声音。",style=MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    private fun startQuick(anchor:String,headphone:Int) {
        val row=runtime.audio.state.value
        if(row.active)return
        runCatching {
            check(row.peer!=null && row.peer==intent.getStringExtra("quickPeer") && row.wifi){"设备已断开"}
            if(anchor=="computer")check(!runtime.screenVideo.state.value.active && !runtime.screen.state.value.active){"请先结束投屏"}
            if(anchor=="phone")check(AudioShareService.headphones(this).any { it.id==headphone }){"请选择已连接的耳机"}
            pending=runtime.audio.prepare(anchor)
            quickRequest=pending
            if(anchor=="phone"){
                val id=pending;pending=""
                runtime.automaticAudio.rememberHeadphone(headphone)
                start(id,Intent(this,AudioShareService::class.java).putExtra("id",id).putExtra("headphone",headphone))
            } else if(ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)captureConsent()
            else permission.launch(Manifest.permission.RECORD_AUDIO)
        }.onFailure { android.widget.Toast.makeText(this,it.message?:"无法共享耳机",android.widget.Toast.LENGTH_LONG).show() }
    }
    override fun onStart(){super.onStart();runtime.foregroundStarted(this,true)}
    override fun onResume(){super.onResume()
        intent.getStringExtra("quickAnchor")?.let {anchor->
            intent.removeExtra("quickAnchor");startQuick(anchor,intent.getIntExtra("quickHeadphone",-1))
        }
        if(automaticRequest){automaticRequest=false;val row=runtime.audio.state.value
        if(runtime.automaticAudio.enabled.value && row.peer==intent.getStringExtra("autoPeer") && row.route==intent.getStringExtra("autoRoute") && !row.active){
            if(intent.getStringExtra("autoAnchor")=="phone"){
                val headphone=intent.getIntExtra("autoHeadphone",-1)
                if(row.computerCapture && AudioShareService.headphones(this).any {it.id==headphone})runCatching {val id=runtime.audio.prepare("phone");runtime.automaticAudio.rememberHeadphone(headphone);start(id,Intent(this,AudioShareService::class.java).putExtra("id",id).putExtra("headphone",headphone))}
            }else if(row.computerHeadphones && !runtime.screen.state.value.active && !runtime.screenVideo.state.value.active){
                runCatching {pending=runtime.audio.prepare("computer");if(ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)captureConsent()else permission.launch(Manifest.permission.RECORD_AUDIO)}.onFailure {runtime.audio.fail(pending,"无法准备声音共享")}
            }
        }
    }}
    override fun onStop(){runtime.foregroundStarted(this,false);super.onStop()}
    override fun onDestroy(){if(isFinishing && pending.isNotEmpty())runtime.audio.stop(pending);runtime.foregroundStarted(this,false);super.onDestroy()}
    override fun onSaveInstanceState(outState:Bundle){outState.putString("quickRequest",quickRequest);outState.putString("audioRequest",pending);outState.putInt("audioHeadphone",selectedHeadphone);super.onSaveInstanceState(outState)}
}
