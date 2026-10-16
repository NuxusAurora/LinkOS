package dev.linkos.app.screen

import android.app.Activity
import android.content.Intent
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication

class ScreenActivity:ComponentActivity() {
    private val runtime get()=(application as LinkApplication).runtime
    private var pending=""
    private val consent=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        val id=pending;pending=""
        if(runtime.audio.state.value.active && runtime.audio.state.value.anchor=="computer"){runtime.screenVideo.fail(id,"请先停止手机声音共享");return@registerForActivityResult}
        if(result.resultCode!=Activity.RESULT_OK || result.data==null){runtime.screenVideo.stop(id,"未开始投屏，可再次申请系统确认");return@registerForActivityResult}
        if(!runtime.screenVideo.current(id)){return@registerForActivityResult}
        try {ContextCompat.startForegroundService(this,Intent(this,ScreenVideoCaptureService::class.java).putExtra("id",id).putExtra("result",result.resultCode).putExtra("consent",result.data))}
        catch(e:Exception){runtime.screenVideo.fail(id,"系统未允许启动投屏，请回到本页重新开始")}
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState);pending=savedInstanceState?.getString("screenRequest")?:"";enableEdgeToEdge()
        setContent {
            val pairing by runtime.controller.state.collectAsStateWithLifecycle()
            val screen by runtime.screenVideo.state.collectAsStateWithLifecycle()
            var selected by rememberSaveable {mutableStateOf(pairing.connectedId?:"")}
            LaunchedEffect(pairing.devices,screen.peer){if(selected.isEmpty())selected=screen.peer?:pairing.devices.firstOrNull()?.deviceId?:""}
            MaterialTheme(colorScheme=if(isSystemInDarkTheme())darkColorScheme(primary=Color(0xff8bc2ff)) else lightColorScheme(primary=Color(0xff0066cc))) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        TextButton(onClick=::finish){Text("返回 LinkOS")}
                        Text("屏幕投屏",style=MaterialTheme.typography.headlineMedium)
                        Text("选择一台已绑定电脑，确认后在电脑窗口查看手机画面。",style=MaterialTheme.typography.bodyLarge)
                        if(pairing.devices.isEmpty())Text("先返回连接页，绑定一台电脑。")
                        pairing.devices.forEach {device->
                            OutlinedCard(onClick={if(!screen.active){selected=device.deviceId;if(pairing.connectedId!=selected)runtime.controller.resume(device)}},enabled=!screen.active,modifier=Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                    RadioButton(selected==device.deviceId,onClick=null)
                                    Column {Text(device.deviceName,style=MaterialTheme.typography.titleMedium);Text(if(pairing.connectedId==device.deviceId)"已连接" else "点此连接",style=MaterialTheme.typography.bodyMedium)}
                                }
                            }
                        }
                        HorizontalDivider()
                        Text(screen.detail,style=MaterialTheme.typography.bodyLarge)
                        if(pairing.connectedId==selected && !screen.wifi)Text("当前使用蓝牙。请在连接页开启 Wi-Fi，并重新连接电脑。")
                        if(screen.active) {
                            FilledTonalButton(onClick={runtime.screenVideo.stop(screen.id)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("停止投屏")}
                        } else {
                            Button(enabled=screen.peer==selected && screen.wifi && selected.isNotEmpty(),onClick={
                                try {check(!(runtime.audio.state.value.active && runtime.audio.state.value.anchor=="computer"));pending=runtime.screenVideo.prepare(selected);consent.launch(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent())}
                                catch(e:Exception){runtime.screenVideo.fail(pending,"无法申请屏幕共享，请检查电脑连接后重试")}
                            },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("开始投屏")}
                        }
                        Text("开始前需要系统确认；手机通知和电脑窗口均可停止。受保护内容可能无法显示。",style=MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    override fun onStart(){super.onStart();runtime.foregroundStarted(this,true)}
    override fun onStop(){runtime.foregroundStarted(this,false);super.onStop()}
    override fun onDestroy(){runtime.foregroundStarted(this,false);super.onDestroy()}
    override fun onSaveInstanceState(outState:Bundle){outState.putString("screenRequest",pending);super.onSaveInstanceState(outState)}
}
