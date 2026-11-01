package dev.linkos.app.desktop

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication
import dev.linkos.app.ui.PhoneHeader
import dev.linkos.app.ui.PhoneTheme
import dev.linkos.core.ReverseDesktopController
import dev.linkos.core.ReverseDesktopState

class ReverseDesktopActivity:ComponentActivity(){
    private val runtime get()=(application as LinkApplication).runtime
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState);enableEdgeToEdge()
        setContent{val state by runtime.reverseDesktop.state.collectAsStateWithLifecycle();PhoneTheme{Surface(Modifier.fillMaxSize()){ReverseDesktopPage(state,runtime.reverseDesktop,::finish)}}}
    }
    override fun onStart(){super.onStart();runtime.foregroundStarted(this,true)}
    override fun onPause(){runtime.reverseDesktop.stop();super.onPause()}
    override fun onStop(){runtime.foregroundStarted(this,false);super.onStop()}
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(!hasFocus)runtime.reverseDesktop.stop()}
}

@Composable internal fun ReverseDesktopPage(state:ReverseDesktopState,controller:ReverseDesktopController,back:()->Unit){
    var problem by remember {mutableStateOf("")};var keyboard by rememberSaveable {mutableStateOf(false)};var draft by rememberSaveable {mutableStateOf("")}
    fun act(block:()->Unit){runCatching(block).onSuccess{problem=""}.onFailure{problem=it.message?:"操作失败"}}
    LaunchedEffect(state.active){if(!state.active)keyboard=false}
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()){
        PhoneHeader("使用我的电脑",back=back)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            FilterChip(selected=state.mode=="phone",onClick={act{controller.mode("phone")}},label={Text("手机模式",style=MaterialTheme.typography.bodyLarge)},enabled=state.phase!="starting")
            FilterChip(selected=state.mode=="traditional",onClick={act{controller.mode("traditional")}},label={Text("传统模式",style=MaterialTheme.typography.bodyLarge)},enabled=state.phase!="starting")
        }
        Text(problem.ifEmpty {state.detail},Modifier.padding(horizontal=16.dp,vertical=6.dp),style=MaterialTheme.typography.bodyLarge,color=if(problem.isNotEmpty() || state.phase=="failed")MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        if(state.active){
            Row(Modifier.weight(1f).fillMaxWidth()){
                DesktopViewport(state,Modifier.weight(1f).fillMaxHeight(),onClick={x,y,button,view->act{controller.click(x,y,button,view)}},onScroll={delta,view->act{controller.scroll(delta,view)}},onError={controller.stop(it)})
                Column(Modifier.widthIn(min=80.dp,max=112.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(4.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Text("应用",Modifier.padding(8.dp),style=MaterialTheme.typography.titleMedium)
                    if(state.windows.isEmpty())Text("暂无窗口",Modifier.padding(8.dp),style=MaterialTheme.typography.bodyMedium)
                    state.windows.forEach {window->
                        if(window.token==state.selected)FilledTonalButton(onClick={act{controller.select(window.token)}},modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),contentPadding=PaddingValues(8.dp)){Text(window.title,maxLines=3,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,style=MaterialTheme.typography.bodyMedium)}
                        else TextButton(onClick={act{controller.select(window.token)}},modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),contentPadding=PaddingValues(8.dp)){Text(window.title,maxLines=3,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,style=MaterialTheme.typography.bodyMedium)}
                    }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=8.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                TextButton(onClick={keyboard=!keyboard},enabled=state.canInput){Text("键盘")}
                listOf("enter" to "回车","backspace" to "退格","escape" to "Esc","tab" to "Tab").forEach{(key,title)->TextButton(onClick={act{controller.key(key)}},enabled=state.canInput){Text(title)}}
                TextButton(onClick={controller.stop()}){Text("停止",color=MaterialTheme.colorScheme.error)}
            }
            if(keyboard)Row(Modifier.fillMaxWidth().padding(8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedTextField(value=draft,onValueChange={if(it.toByteArray().size<=1024 && it.none {c->c.isISOControl()})draft=it},label={Text("输入到电脑")},singleLine=true,modifier=Modifier.weight(1f))
                Button(onClick={act{controller.text(draft);draft=""}},enabled=state.canInput && draft.isNotEmpty()){Text("输入")}
            }
        }else{
            Spacer(Modifier.weight(1f))
            Button(onClick={act{controller.start()}},enabled=state.supported && state.phase!="stopping",modifier=Modifier.fillMaxWidth().padding(20.dp).heightIn(min=52.dp)){Text("开始使用",style=MaterialTheme.typography.titleMedium)}
        }
    }
}
