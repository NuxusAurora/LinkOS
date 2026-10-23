package dev.linkos.app.peripherals

import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.linkos.app.ui.PhoneTheme
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import dev.linkos.app.LinkApplication
import kotlinx.coroutines.*

/** Request write access first, so content can be rechecked AFTER the system confirmation. */
class AlbumCleanupActivity:ComponentActivity() {
    private val runtime get()=(application as LinkApplication).runtime
    private var id=""
    private var detail by mutableStateOf("请确认系统授权；授权后将重新校验备份")
    private val permission=registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {result->
        if(result.resultCode!=RESULT_OK){runtime.peripherals.finish(id,"failed","已取消清理，手机原文件保留");finish()}
        else lifecycleScope.launch {
            try {
                check(runtime.peripherals.active(id)) {"清理请求已取消"}
                runtime.peripheralAccess.albumAuthorized.add(id)
                detail="正在重新校验电脑备份和手机原文件"
                runtime.peripherals.status(id,"ready","手机已确认，正在重验电脑备份")
                while(runtime.peripherals.active(id)){delay(150)}
            }catch(e:Exception){runtime.peripherals.finish(id,"failed",e.message?:"清理失败，未完成项目保留")}
            runtime.peripheralAccess.albumAuthorized.remove(id);finish()
        }
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState);id=savedInstanceState?.getString("id")?:intent.getStringExtra("id")?:""
        runtime.foregroundStarted(this,true)
        setContent {PhoneTheme {Surface(Modifier.fillMaxSize()){Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
            Text("清理已备份内容",style=MaterialTheme.typography.headlineSmall)
            Text(detail,style=MaterialTheme.typography.bodyLarge)
            OutlinedButton(onClick={runtime.peripherals.finish(id,"failed","用户取消清理，未完成项目保留");finish()}){Text("保留手机原文件")}
        }}}}
        if(savedInstanceState!=null)return
        lifecycleScope.launch {
            try {
                val r=runtime.peripherals.current(id)?:error("请求已失效")
                check(r.op=="album_delete")
                val peer=runtime.peripherals.state.value.connectedId?:error("电脑已断开")
                val uri=withContext(Dispatchers.IO){runtime.peripheralAccess.album.cleanupUri(peer,r.entry,r.sha256){runtime.peripherals.active(id)}}
                check(runtime.peripherals.active(id))
                permission.launch(IntentSenderRequest.Builder(MediaStore.createWriteRequest(contentResolver,listOf(uri))).build())
            }catch(e:Exception){runtime.peripherals.finish(id,"failed",e.message?:"无法清理，手机原文件保留");finish()}
        }
    }
    override fun onSaveInstanceState(outState:Bundle){outState.putString("id",id);super.onSaveInstanceState(outState)}
    override fun onDestroy(){runtime.foregroundStarted(this,false);if(!isChangingConfigurations){runtime.peripheralAccess.albumAuthorized.remove(id);if(runtime.peripherals.active(id))runtime.peripherals.finish(id,"failed","手机清理界面已关闭，未完成项目保留")};super.onDestroy()}
}
