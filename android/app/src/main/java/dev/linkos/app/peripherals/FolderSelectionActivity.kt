package dev.linkos.app.peripherals

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication
import dev.linkos.app.ui.PhoneHeader
import dev.linkos.app.ui.PhoneTheme

class FolderSelectionActivity:ComponentActivity() {
    private val runtime get()=(application as LinkApplication).runtime
    private val peer get()=intent.getStringExtra("peer").orEmpty()
    private val draft=mutableStateListOf<Pair<Uri,String>>()
    private var picking=false
    private var error by mutableStateOf("")
    private val picker=registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) {uri->
        picking=false
        if(!connected())finish()
        else if(uri==null && draft.isEmpty())finish()
        else if(uri!=null && draft.none {it.first==uri}) {
            runCatching {draft.add(uri to runtime.peripheralAccess.folders.folderName(uri))}
                .onFailure {error=it.message ?: "无法选择文件夹"}
        }
    }
    private fun connected()=peer.isNotEmpty() && runtime.peripherals.state.value.connectedId==peer
    private fun pick(){
        if(!connected()){finish();return}
        picking=true
        runCatching {picker.launch(draft.lastOrNull()?.first)}.onFailure {picking=false;error="系统文件选择器不可用"}
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        if(!connected()){finish();return}
        if(savedInstanceState==null)draft.addAll(runtime.peripheralAccess.folders.selected(peer).toList())
        else {
            picking=savedInstanceState.getBoolean("picking")
            val uris=savedInstanceState.getStringArrayList("uris").orEmpty()
            val names=savedInstanceState.getStringArrayList("names").orEmpty()
            draft.addAll(uris.zip(names){uri,name->Uri.parse(uri) to name})
        }
        setContent {
            val state by runtime.peripherals.state.collectAsStateWithLifecycle()
            LaunchedEffect(state.connectedId){if(state.connectedId!=peer)finish()}
            PhoneTheme {
                Surface(Modifier.fillMaxSize()){
                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=20.dp)){
                        PhoneHeader("共享指定文件夹",back=::finish)
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())){
                            draft.forEach { entry->
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                    Text(entry.second,Modifier.weight(1f))
                                    TextButton(onClick={draft.remove(entry)}){Text("移除")}
                                }
                            }
                            TextButton(onClick=::pick,enabled=draft.size<32){Text("添加文件夹")}
                            if(error.isNotEmpty())Text(error,color=MaterialTheme.colorScheme.error)
                        }
                        Button(modifier=Modifier.fillMaxWidth().padding(vertical=12.dp),enabled=draft.isNotEmpty(),onClick={
                            runCatching {
                                val access=runtime.peripheralAccess
                                val enable=intent.getBooleanExtra("start",false) || access.folders.active(peer)
                                access.chooseFolderScope(peer,draft.map {it.first},enable)
                            }.onSuccess { finish() }.onFailure {error=it.message ?: "保存失败"}
                        }){Text("保存")}
                    }
                }
            }
        }
        if(savedInstanceState==null && draft.isEmpty())pick()
    }
    override fun onSaveInstanceState(out:Bundle){
        out.putStringArrayList("uris",ArrayList(draft.map {it.first.toString()}))
        out.putStringArrayList("names",ArrayList(draft.map {it.second}))
        out.putBoolean("picking",picking);super.onSaveInstanceState(out)
    }
    override fun onStart(){super.onStart();runtime.foregroundStarted(this,true)}
    override fun onStop(){if(!picking)runtime.foregroundStarted(this,false);super.onStop()}
    override fun onDestroy(){runtime.foregroundStarted(this,false);super.onDestroy()}
    companion object {
        fun intent(context:Context,peer:String,start:Boolean=false)=Intent(context,FolderSelectionActivity::class.java)
            .putExtra("peer",peer).putExtra("start",start)
    }
}
