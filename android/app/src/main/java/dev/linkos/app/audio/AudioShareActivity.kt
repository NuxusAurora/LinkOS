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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication

class AudioShareActivity:ComponentActivity() {
    private val runtime get()=(application as LinkApplication).runtime
    private var pending=""
    private var selectedHeadphone=-1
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
        setContent {
            val row by runtime.audio.state.collectAsStateWithLifecycle()
            var anchor by rememberSaveable {mutableStateOf("computer")}
            var devices by remember {mutableStateOf(AudioShareService.headphones(this))}
            var headphone by rememberSaveable {mutableIntStateOf(selectedHeadphone)}
            var problem by remember {mutableStateOf("")}
            LaunchedEffect(row.id,row.active){if(row.active)anchor=row.anchor}
            MaterialTheme(colorScheme=if(isSystemInDarkTheme())darkColorScheme(primary=Color(0xff8bc2ff))else lightColorScheme(primary=Color(0xff0066cc),background=Color.White,surface=Color.White,surfaceContainerLow=Color(0xfff5f5f7))) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        TextButton(onClick=::finish){Text("返回 LinkOS")}
                        Text("共享耳机",style=MaterialTheme.typography.headlineMedium)
                        Text("耳机保持连接一端，两边的媒体声音一起听。",style=MaterialTheme.typography.bodyLarge)
                        Text(if(row.peer==null)"先返回连接页，连接一台可信电脑。"else"电脑：${row.name}",style=MaterialTheme.typography.bodyMedium)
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
                        Text(row.detail,style=MaterialTheme.typography.bodyLarge)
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
                                else {selectedHeadphone=headphone;val id=pending;pending="";start(id,Intent(this@AudioShareActivity,AudioShareService::class.java).putExtra("id",id).putExtra("headphone",headphone))}
                            }catch(_:Exception){runtime.audio.fail(pending,"无法开始共享，请检查电脑连接后重试")}
                        },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("开始共享")}
                        Text("电脑需在“共享耳机”中选择音频设备。手机发送每次需要系统确认；部分应用不允许共享声音。发送端仍可能本地出声，耳机断开会停止共享。",style=MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    override fun onStart(){super.onStart();runtime.foregroundStarted(this,true)}
    override fun onStop(){runtime.foregroundStarted(this,false);super.onStop()}
    override fun onDestroy(){runtime.foregroundStarted(this,false);super.onDestroy()}
    override fun onSaveInstanceState(outState:Bundle){outState.putString("audioRequest",pending);outState.putInt("audioHeadphone",selectedHeadphone);super.onSaveInstanceState(outState)}
}
