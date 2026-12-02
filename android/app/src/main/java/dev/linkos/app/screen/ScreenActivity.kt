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
import kotlinx.coroutines.delay

class ScreenActivity:ComponentActivity() {
    private val runtime get()=(application as LinkApplication).runtime
    private var pending=""
    private var launchPeer=""
    private var allowControl=true
    private var allowSound=true
    private var problem by mutableStateOf("")
    private var openToken by mutableStateOf("")
    private var openProjection=""
    private var expectedProjection=""
    private var resumed by mutableStateOf(false)
    private val soundPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()){beginProjection()}
    private val preferences by lazy { ScreenPreferences(this) }
    private fun requestProjection(peer:String, control:Boolean, sound:Boolean){
        val supported=runtime.mirror.state.value.supported
        problem=""
        launchPeer=peer
        allowControl=control && supported
        allowSound=sound && supported
        if(allowSound && ContextCompat.checkSelfPermission(this,android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            soundPermission.launch(android.Manifest.permission.RECORD_AUDIO)
        else beginProjection()
    }
    private fun beginProjection(){
        try {
            if(openToken.isNotEmpty() && runtime.notificationAccess.opening(openToken)?.peer!=launchPeer){problem="通知已更新或请求已失效，请从电脑重新打开";cancelOpen();return}
            check(!(runtime.audio.state.value.active && runtime.audio.state.value.anchor=="computer"))
            pending=runtime.screenVideo.prepare(launchPeer)
            if(openToken.isNotEmpty()){openProjection=pending;expectedProjection=pending}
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
        if(result.resultCode!=Activity.RESULT_OK || result.data==null){runtime.screenVideo.stop(id,"未开始投屏，可再次申请系统确认");cancelOpen();return@registerForActivityResult}
        if(!runtime.screenVideo.current(id)){return@registerForActivityResult}
        try {ContextCompat.startForegroundService(this,Intent(this,ScreenVideoCaptureService::class.java).putExtra("id",id).putExtra("result",result.resultCode).putExtra("consent",result.data))}
        catch(e:Exception){runtime.screenVideo.fail(id,"系统未允许启动投屏，请回到本页重新开始")}
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState);pending=savedInstanceState?.getString("screenRequest")?:"";launchPeer=savedInstanceState?.getString("mirrorPeer")?:"";allowControl=savedInstanceState?.getBoolean("mirrorControl")?:true;allowSound=savedInstanceState?.getBoolean("mirrorSound")?:true;openToken=savedInstanceState?.getString("notificationOpen")?:intent.getStringExtra("notificationOpen").orEmpty();openProjection=savedInstanceState?.getString("openProjection")?:"";expectedProjection=savedInstanceState?.getString("expectedProjection")?:runtime.screenVideo.state.value.takeIf {it.phase=="streaming"}?.id.orEmpty();enableEdgeToEdge()
        setContent {
            val pairing by runtime.controller.state.collectAsStateWithLifecycle()
            val screen by runtime.screenVideo.state.collectAsStateWithLifecycle()
            val mirror by runtime.mirror.state.collectAsStateWithLifecycle()
            var control by rememberSaveable {mutableStateOf(true)}
            var sound by rememberSaveable {mutableStateOf(false)}
            var selected by rememberSaveable {mutableStateOf(runtime.notificationAccess.opening(openToken)?.peer?:pairing.connectedId?:"")}
            var choosing by rememberSaveable {mutableStateOf(false)}
            val opening=if(openToken.isNotEmpty())runtime.notificationAccess.opening(openToken) else null
            LaunchedEffect(openToken,screen.phase,screen.peer,screen.id,resumed) {
                if(openToken.isEmpty() || !resumed)return@LaunchedEffect
                if(opening==null){problem="通知已更新或请求已失效，请从电脑重新打开";return@LaunchedEffect}
                if(screen.peer==opening.peer && screen.phase=="streaming") {
                    delay(250) // Send only from the visible, resumed consent surface.
                    val token=openToken
                    val result=if(expectedProjection!=screen.id)"expired" else runtime.notificationAccess.finishOpening(token,expectedProjection,this@ScreenActivity)
                    cancelOpen()
                    if(result=="submitted"){openProjection="";finish()} else {stopOwnProjection();problem=if(result=="locked")"请先解锁手机" else "未能打开原通知，请在手机核对"}
                }
            }
            LaunchedEffect(pairing.devices,screen.peer,pairing.connectedId){if(selected.isEmpty())selected=screen.peer?:pairing.connectedId?:pairing.devices.firstOrNull()?.deviceId?:""}
            LaunchedEffect(resumed,screen.peer) {
                val quickPeer=intent.getStringExtra("quickPeer")
                if(!resumed || quickPeer==null)return@LaunchedEffect
                intent.removeExtra("quickPeer")
                if(quickPeer!=screen.peer || !screen.wifi || screen.active)return@LaunchedEffect
                requestProjection(quickPeer,preferences.control,preferences.sound)
            }
            PhoneTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        PhoneHeader(if(openToken.isEmpty())"屏幕投屏" else "打开通知",back=::finish)
                        if(openToken.isNotEmpty())Text("确认投屏后打开原通知，回复由你确认发送。",style=MaterialTheme.typography.bodyMedium)
                        if(pairing.devices.isEmpty())Text("先返回连接页，绑定一台电脑。")
                        pairing.devices.filter {choosing || it.deviceId==selected}.forEach {device->
                            OutlinedCard(onClick={if(!screen.active && openToken.isEmpty()){selected=device.deviceId;choosing=false;if(pairing.connectedId!=selected)runtime.controller.resume(device)}},enabled=!screen.active && openToken.isEmpty(),modifier=Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                    RadioButton(selected==device.deviceId,onClick=null)
                                    Column {Text(device.deviceName,style=MaterialTheme.typography.titleMedium);Text(if(pairing.connectedId==device.deviceId)"已连接" else "点此连接",style=MaterialTheme.typography.bodyMedium)}
                                }
                            }
                        }
                        if(pairing.devices.size>1 && !screen.active && openToken.isEmpty())TextButton(onClick={choosing=!choosing}){Text(if(choosing)"收起电脑列表" else "更换电脑")}
                        HorizontalDivider()
                        if(mirror.supported && !screen.active) {
                            if(openToken.isNotEmpty()) {
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("允许电脑控制");Switch(control,onCheckedChange={control=it})}
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("共享声音");Switch(sound,onCheckedChange={sound=it})}
                            }
                            Row {if(openToken.isNotEmpty())TextButton(onClick={startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))}){Text("控制权限")};TextButton(onClick={getSystemService(android.view.inputmethod.InputMethodManager::class.java).showInputMethodPicker()}){Text("选择输入法")};TextButton(onClick={startActivity(Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS))}){Text("输入法设置")}}
                        }
                        if(problem.isNotEmpty())Text(problem,color=MaterialTheme.colorScheme.error)
                        Text(screen.detail,style=MaterialTheme.typography.bodyLarge)
                        if(pairing.connectedId==selected && !screen.wifi)Text("当前使用蓝牙。请在连接页开启 Wi-Fi，并重新连接电脑。")
                        if(screen.active) {
                            FilledTonalButton(onClick={runtime.screenVideo.stop(screen.id)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("停止投屏")}
                        } else {
                            Button(enabled=screen.peer==selected && screen.wifi && selected.isNotEmpty() && (openToken.isEmpty() || opening?.peer==selected),onClick={
                                if(openToken.isEmpty())requestProjection(selected,preferences.control,preferences.sound)
                                else requestProjection(selected,control,sound)
                            },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(if(openToken.isEmpty())"开始投屏" else "投屏并打开通知")}
                        }
                        Text("每次开始需系统确认；受保护内容可能无法显示。",style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    override fun onStart(){super.onStart();runtime.foregroundStarted(this,true)}
    override fun onResume(){super.onResume();resumed=true}
    override fun onPause(){resumed=false;super.onPause()}
    override fun onStop(){runtime.foregroundStarted(this,false);super.onStop()}
    private fun cancelOpen(){runtime.notificationAccess.cancelOpening(openToken);openToken=""}
    private fun stopOwnProjection(){if(openProjection.isNotEmpty())runtime.screenVideo.stop(openProjection);openProjection=""}
    override fun onDestroy(){if(isFinishing){if(openToken.isNotEmpty())stopOwnProjection();cancelOpen()};runtime.foregroundStarted(this,false);super.onDestroy()}
    override fun onSaveInstanceState(outState:Bundle){outState.putString("screenRequest",pending);outState.putString("mirrorPeer",launchPeer);outState.putBoolean("mirrorControl",allowControl);outState.putBoolean("mirrorSound",allowSound);outState.putString("notificationOpen",openToken);outState.putString("openProjection",openProjection);outState.putString("expectedProjection",expectedProjection);super.onSaveInstanceState(outState)}
}
