package dev.linkos.app.mirror

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication
import dev.linkos.app.ui.PhoneTheme

/** Exported system share target: explicit send prevents an Intent confused deputy. */
class MirrorShareActivity:ComponentActivity() {
    private var token=""
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);enableEdgeToEdge()
        val runtime=(application as LinkApplication).runtime;val files=runtime.mirrorFiles
        token=savedInstanceState?.getString("batch")?:""
        @Suppress("DEPRECATION")
        val rows=runCatching {when(intent.action){Intent.ACTION_SEND->listOfNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM));Intent.ACTION_SEND_MULTIPLE->intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.toList()?:emptyList();else->emptyList()}.filterIsInstance<Uri>()}.getOrDefault(emptyList())
        val expectedSession=intent.getStringExtra("mirrorSession") ?: runtime.mirror.state.value.id
        val readable=intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION!=0
        onBackPressedDispatcher.addCallback(this){files.cancel(token);finish()}
        setContent {val detail by files.detail.collectAsStateWithLifecycle();val mirror by runtime.mirror.state.collectAsStateWithLifecycle();var problem by remember {mutableStateOf("")};var started by remember {mutableStateOf(token.isNotEmpty())}
            PhoneTheme {Surface(Modifier.fillMaxSize()){Column(Modifier.safeDrawingPadding().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                Text("发送到镜像电脑",style=MaterialTheme.typography.titleLarge)
                Text(if(started)detail else "${rows.size}个文件")
                if(problem.isNotEmpty())Text(problem,color=MaterialTheme.colorScheme.error)
                if(!mirror.active || mirror.id!=expectedSession)Text("请先开始交互投屏")
                if(!readable)Text("请通过系统分享选择文件")
                if(!started)Button(enabled=readable && mirror.active && mirror.id==expectedSession && rows.size in 1..20 && rows.all {it.scheme=="content"},onClick={runCatching {check(runtime.mirror.current(expectedSession)){"镜像已结束"};token=files.send(rows);started=true}.onFailure {problem=it.message?:"无法发送"}},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("发送")}
                OutlinedButton(onClick={files.cancel(token);finish()},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(if(files.busy(token))"取消发送" else "关闭")}
            }}}
        }
    }
    override fun onSaveInstanceState(outState:Bundle){outState.putString("batch",token);super.onSaveInstanceState(outState)}
}
