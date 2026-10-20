package dev.linkos.app.screen

import android.app.Activity
import android.content.Intent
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication
import dev.linkos.app.ui.PhoneHeader
import dev.linkos.app.ui.PhoneTheme

class ScreenActivity:ComponentActivity() {
    private val runtime get()=(application as LinkApplication).runtime
    private var pending=""
    private var launchPeer=""
    private var allowControl=true
    private var allowSound=true
    private var problem by mutableStateOf("")
    private val soundPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()){beginProjection()}
    private fun beginProjection(){
        try {
            check(!(runtime.audio.state.value.active && runtime.audio.state.value.anchor=="computer"))
            pending=runtime.screenVideo.prepare(launchPeer)
            val audio=allowSound && ContextCompat.checkSelfPermission(this,android.Manifest.permission.RECORD_AUDIO)==android.content.pm.PackageManager.PERMISSION_GRANTED
            runtime.mirror.prepare(pending,runtime.screenVideo.binding(pending),allowControl,audio)
            val manager=getSystemService(MediaProjectionManager::class.java)
            val intent=if(android.os.Build.VERSION.SDK_INT>=34 && allowControl)manager.createScreenCaptureIntent(android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay()) else manager.createScreenCaptureIntent()
            consent.launch(intent)
        }catch(_:Exception){runtime.screenVideo.fail(pending,"无法开始投屏");problem="请检查电脑连接及声音共享状态"}
    }
    private val consent=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        val id=pending;pending=""
        if(runtime.audio.state.value.active && runtime.audio.state.value.anchor=="computer"){runtime.screenVideo.fail(id,"请先停止手机声音共享");return@registerForActivityResult}
        if(result.resultCode!=Activity.RESULT_OK || result.data==null){runtime.screenVideo.stop(id,"未开始投屏，可再次申请系统确认");return@registerForActivityResult}
        if(!runtime.screenVideo.current(id)){return@registerForActivityResult}
        try {ContextCompat.startForegroundService(this,Intent(this,ScreenVideoCaptureService::class.java).putExtra("id",id).putExtra("result",result.resultCode).putExtra("consent",result.data))}
        catch(e:Exception){runtime.screenVideo.fail(id,"系统未允许启动投屏，请回到本页重新开始")}
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState);pending=savedInstanceState?.getString("screenRequest")?:"";launchPeer=savedInstanceState?.getString("mirrorPeer")?:"";allowControl=savedInstanceState?.getBoolean("mirrorControl")?:true;allowSound=savedInstanceState?.getBoolean("mirrorSound")?:true;enableEdgeToEdge()
        setContent {
            val pairing by runtime.controller.state.collectAsStateWithLifecycle()
            val screen by runtime.screenVideo.state.collectAsStateWithLifecycle()
            val mirror by runtime.mirror.state.collectAsStateWithLifecycle()
            var control by rememberSaveable {mutableStateOf(true)}
            var sound by rememberSaveable {mutableStateOf(true)}
            var selected by rememberSaveable {mutableStateOf(pairing.connectedId?:"")}
            var choosing by rememberSaveable {mutableStateOf(false)}
            LaunchedEffect(pairing.devices,screen.peer,pairing.connectedId){if(selected.isEmpty())selected=screen.peer?:pairing.connectedId?:pairing.devices.firstOrNull()?.deviceId?:""}
            PhoneTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        PhoneHeader("屏幕投屏",back=::finish)
                        if(pairing.devices.isEmpty())Text("先返回连接页，绑定一台电脑。")
                        pairing.devices.filter {choosing || it.deviceId==selected}.forEach {device->
                            OutlinedCard(onClick={if(!screen.active){selected=device.deviceId;choosing=false;if(pairing.connectedId!=selected)runtime.controller.resume(device)}},enabled=!screen.active,modifier=Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                    RadioButton(selected==device.deviceId,onClick=null)
                                    Column {Text(device.deviceName,style=MaterialTheme.typography.titleMedium);Text(if(pairing.connectedId==device.deviceId)"已连接" else "点此连接",style=MaterialTheme.typography.bodyMedium)}
                                }
                            }
                        }
                        if(pairing.devices.size>1 && !screen.active)TextButton(onClick={choosing=!choosing}){Text(if(choosing)"收起电脑列表" else "更换电脑")}
                        HorizontalDivider()
                        if(mirror.supported && !screen.active) {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("允许电脑控制");Switch(control,onCheckedChange={control=it})}
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("共享声音");Switch(sound,onCheckedChange={sound=it})}
                            Row {TextButton(onClick={startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))}){Text("控制权限")};TextButton(onClick={getSystemService(android.view.inputmethod.InputMethodManager::class.java).showInputMethodPicker()}){Text("选择输入法")};TextButton(onClick={startActivity(Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS))}){Text("输入法设置")}}
                        }
                        if(problem.isNotEmpty())Text(problem,color=MaterialTheme.colorScheme.error)
                        Text(screen.detail,style=MaterialTheme.typography.bodyLarge)
                        if(pairing.connectedId==selected && !screen.wifi)Text("当前使用蓝牙。请在连接页开启 Wi-Fi，并重新连接电脑。")
                        if(screen.active) {
                            FilledTonalButton(onClick={runtime.screenVideo.stop(screen.id)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("停止投屏")}
                        } else {
                            Button(enabled=screen.peer==selected && screen.wifi && selected.isNotEmpty(),onClick={
                                problem="";launchPeer=selected;allowControl=control&&mirror.supported;allowSound=sound&&mirror.supported
                                if(allowSound && ContextCompat.checkSelfPermission(this@ScreenActivity,android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED)soundPermission.launch(android.Manifest.permission.RECORD_AUDIO) else beginProjection()
                            },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("开始投屏")}
                        }
                        Text("每次开始需系统确认；受保护内容可能无法显示。",style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    override fun onStart(){super.onStart();runtime.foregroundStarted(this,true)}
    override fun onStop(){runtime.foregroundStarted(this,false);super.onStop()}
    override fun onDestroy(){runtime.foregroundStarted(this,false);super.onDestroy()}
    override fun onSaveInstanceState(outState:Bundle){outState.putString("screenRequest",pending);outState.putString("mirrorPeer",launchPeer);outState.putBoolean("mirrorControl",allowControl);outState.putBoolean("mirrorSound",allowSound);super.onSaveInstanceState(outState)}
}
