package dev.linkos.app.games
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.linkos.app.modules.EmbeddedModulePackage
import dev.linkos.app.modules.SignedFeatureSpec
import dev.linkos.app.ui.*
import dev.linkos.app.LinkApplication
import kotlinx.coroutines.*

class GamesActivity:ComponentActivity(){
 private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
 private val packages by lazy{EmbeddedModulePackage(this,SignedFeatureSpec.SKY_ISLAND)}
 private var installed by mutableStateOf(false);private var busy by mutableStateOf(false);private var detail by mutableStateOf("未下载")
 override fun onResume(){super.onResume();installed=packages.installed();if(!busy)detail=if(installed)"已下载" else "未下载"}
 override fun onCreate(state:Bundle?){super.onCreate(state);enableEdgeToEdge();setContent{PhoneTheme{Surface(Modifier.fillMaxSize()){Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)){PhoneHeader("游戏",back={finish()});Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text("空岛枪战",style=MaterialTheme.typography.titleLarge);Text("2–4 人 · 局域网 · 电脑公共画面",style=MaterialTheme.typography.bodyMedium);Text(detail,style=MaterialTheme.typography.bodyMedium);if(installed){Button(onClick={startActivity(Intent(this@GamesActivity,EmbeddedGameActivity::class.java))},enabled=!busy,modifier=Modifier.heightIn(min=48.dp)){Text("打开控制器")};TextButton(onClick={act(false)},enabled=!busy,modifier=Modifier.heightIn(min=48.dp)){Text("卸载",color=MaterialTheme.colorScheme.error)}}else Button(onClick={act(true)},enabled=!busy,modifier=Modifier.heightIn(min=48.dp)){Text(if(busy)"正在下载…"else"下载游戏")}}}}}}}
 private fun act(download:Boolean){if(busy)return;busy=true;detail=if(download)"正在下载…"else"正在卸载…";if(!download){EmbeddedGameActivity.stopActive();(application as LinkApplication).runtime.games.close()};scope.launch{try{withContext(Dispatchers.IO){if(download)packages.download{ensureActive()}else packages.uninstall()};installed=packages.installed();detail=if(installed)"已下载"else"未下载"}catch(e:Exception){if(e is CancellationException)throw e;installed=packages.installed();detail=if(download)"游戏尚未发布或暂时无法下载"else(e.message?:"卸载失败")}finally{busy=false}}}
 override fun onDestroy(){scope.cancel();super.onDestroy()}
}
