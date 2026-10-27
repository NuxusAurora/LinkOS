package dev.linkos.app.games

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import dev.linkos.app.LinkApplication
import dev.linkos.app.modules.EmbeddedModulePackage
import dev.linkos.app.modules.SignedFeatureSpec
import dev.linkos.app.ui.*
import dev.linkos.core.GameRoomAddress
import kotlinx.coroutines.*

class GamesActivity:ComponentActivity() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val packages by lazy{EmbeddedModulePackage(this,SignedFeatureSpec.SKY_ISLAND)}
    private var installed by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var detail by mutableStateOf("未下载")
    private var version by mutableStateOf<String?>(null)
    private var operation by mutableStateOf("")
    private val room get()=(application as LinkApplication).runtime.gameRoom
    private val scan=registerForActivityResult(ScanContract()){result->result.contents?.let(::joinRoomCode)}

    /** Used only by this game's scanner; never invokes the binding controller. */
    internal fun joinRoomCode(code:String) {
        try {
            val target=GameRoomAddress.parse(code)
            check(packages.installed()){"请先下载游戏"}
            room.select(target)
            startActivity(Intent(this,EmbeddedGameActivity::class.java).putExtra("joinGameRoom",true))
        } catch(_:Exception) {detail="不是有效游戏房间码，或游戏尚未下载"}
    }
    override fun onResume(){super.onResume();installed=packages.installed();version=packages.installedVersion();if(!busy)detail=if(installed)"已下载"else"未下载"}
    override fun onCreate(state:Bundle?) {
        super.onCreate(state);enableEdgeToEdge()
        setContent{PhoneTheme{Surface(Modifier.fillMaxSize()){
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                PhoneHeader("游戏",back={finish()})
                Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    Text("空岛枪战",style=MaterialTheme.typography.titleLarge)
                    Text("1–4 人 · 电脑公共画面",style=MaterialTheme.typography.bodyMedium)
                    Text(detail+(if(installed&&version!=null)" · $version"else""),style=MaterialTheme.typography.bodyMedium)
                    if(installed) {
                        Button(onClick={scan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("扫描电脑游戏房间码").setBeepEnabled(false).setOrientationLocked(false))},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("扫码加入房间")}
                        OutlinedButton(onClick={startActivity(Intent(this@GamesActivity,EmbeddedGameActivity::class.java))},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("打开控制器")}
                        OutlinedButton(onClick={act("update")},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(if(busy&&operation=="update")"正在更新…"else"更新")}
                        TextButton(onClick={act("uninstall")},enabled=!busy,modifier=Modifier.heightIn(min=48.dp)){Text("卸载",color=MaterialTheme.colorScheme.error)}
                    } else Button(onClick={act("install")},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(if(busy)"正在下载…"else"下载游戏")}
                }
            }
        }}}
    }
    private fun stopController(){EmbeddedGameActivity.stopActive();(application as LinkApplication).runtime.games.close();room.forget()}
    private fun act(action:String) {
        if(busy||action !in setOf("install","update","uninstall"))return
        busy=true;operation=action;detail=when(action){"update"->"正在检查更新…";"install"->"正在下载…";else->"正在卸载…"}
        if(action=="uninstall")stopController()
        scope.launch{
            try{
                when(action){
                    "update"->{
                        val next=withContext(Dispatchers.IO){packages.prepareUpdate{ensureActive()}}
                        if(next==null)detail="已是最新版本"else{
                            ensureActive();stopController()
                            withContext(Dispatchers.IO){ensureActive();packages.activateUpdate(next)}
                            detail="游戏已更新"
                        }
                    }
                    "install"->{withContext(Dispatchers.IO){packages.download{ensureActive()}};detail="已下载"}
                    else->{withContext(Dispatchers.IO){packages.uninstall()};detail="未下载"}
                }
            }catch(e:Exception){if(e is CancellationException)throw e;detail=when(action){"update"->"更新失败，已保留原组件";"install"->"暂时无法下载游戏";else->"卸载失败"}}
            finally{installed=packages.installed();version=packages.installedVersion();busy=false;operation=""}
        }
    }
    override fun onDestroy(){scope.cancel();super.onDestroy()}
}
