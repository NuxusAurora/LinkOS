package dev.linkos.app.desktop

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
    companion object {
        private const val START_TARGET="desktopStartTarget"
        fun forDevice(context:Context,authenticatedDevice:String?):Intent =
            Intent(context,ReverseDesktopActivity::class.java).putExtra(START_TARGET,authenticatedDevice)
    }
    private val runtime get()=(application as LinkApplication).runtime
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState);enableEdgeToEdge()
        startOnFocus=savedInstanceState?.getBoolean("startOnFocus",false) ?: true
        setContent{val state by runtime.reverseDesktop.state.collectAsStateWithLifecycle();PhoneTheme{Surface(Modifier.fillMaxSize()){ReverseDesktopPage(state,runtime.reverseDesktop,::finish)}}}
    }
    private var startOnFocus=true
    override fun onSaveInstanceState(outState:Bundle){outState.putBoolean("startOnFocus",startOnFocus);super.onSaveInstanceState(outState)}
    override fun onStart(){super.onStart();runtime.foregroundStarted(this,true)}
    override fun onPause(){startOnFocus=false;runtime.reverseDesktop.stop();super.onPause()}
    override fun onStop(){runtime.foregroundStarted(this,false);super.onStop()}
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(!hasFocus)runtime.reverseDesktop.stop()
        else if(startOnFocus){
            startOnFocus=false
            val expected=intent.getStringExtra(START_TARGET)
            if(expected!=null && expected==runtime.controller.state.value.connectedId && runtime.reverseDesktop.state.value.supported)runCatching {runtime.reverseDesktop.start("traditional")}
                .onFailure {android.widget.Toast.makeText(this,it.message ?: "连接电脑失败",android.widget.Toast.LENGTH_LONG).show()}
        }}
}

@Composable internal fun ReverseDesktopPage(state:ReverseDesktopState,controller:ReverseDesktopController,back:()->Unit){
    var problem by remember(state.id) { mutableStateOf("") }
    fun act(command:()->Unit) { runCatching(command).onSuccess { problem="" }.onFailure { problem=it.message?:"操作失败" } }
    if(!state.active) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()){
            PhoneHeader("使用我的电脑",back=back)
            Text(problem.ifEmpty {state.detail},Modifier.padding(horizontal=16.dp),style=MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            Button(onClick={act { controller.start("traditional") }},enabled=state.supported && state.phase!="stopping",
                modifier=Modifier.fillMaxWidth().padding(16.dp).heightIn(min=48.dp)){Text("开始使用")}
        }
        return
    }

    var expanded by rememberSaveable(state.id) { mutableStateOf(true) }
    var keyboard by rememberSaveable(state.id) { mutableStateOf(false) }
    var draft by rememberSaveable(state.id) { mutableStateOf("") }
    val input=state.canInput
    val extended=input && state.toolbar && state.mode=="traditional"
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xff0c0d11)).safeDrawingPadding().imePadding()){
        val sidebarWidth=(maxWidth*.16f).coerceIn(132.dp,196.dp)
        Row(Modifier.fillMaxSize()){
            Box(Modifier.weight(1f).fillMaxHeight()){
                DesktopViewport(state,Modifier.fillMaxSize(),
                    onClick={x,y,button,view->act{controller.click(x,y,button,view)}},
                    onScroll={delta,view->act{controller.scroll(delta,view)}},onError=controller::stop)
                val status=problem.ifEmpty { if(state.frame==null)state.detail else "" }
                if(status.isNotEmpty())Text(status,Modifier.align(Alignment.Center).background(Color(0xe0242730),RoundedCornerShape(8.dp)).padding(10.dp),
                    style=MaterialTheme.typography.bodyMedium,color=Color.White)
                if(keyboard && expanded){
                    val focus=remember { FocusRequester() }
                    val ime=LocalSoftwareKeyboardController.current
                    LaunchedEffect(Unit){focus.requestFocus();ime?.show()}
                    Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xff21242c)).padding(6.dp),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        OutlinedTextField(draft,{if(it.toByteArray().size<=1024 && it.none(Char::isISOControl))draft=it},
                            label={Text("输入到电脑")},singleLine=true,modifier=Modifier.weight(1f).focusRequester(focus),
                            colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Color.White,unfocusedTextColor=Color.White,focusedLabelColor=Color.White))
                        ToolbarButton("输入",enabled=input && draft.isNotEmpty()){act{controller.text(draft);draft="";keyboard=false}}
                    }
                }
            }
            if(expanded) Column(Modifier.width(sidebarWidth).fillMaxHeight().padding(horizontal=6.dp,vertical=4.dp)){
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    ToolbarButton("收起",Modifier.fillMaxWidth()){keyboard=false;expanded=false}
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        ToolbarButton("键盘",Modifier.weight(1f),input){keyboard=!keyboard}
                        ToolbarButton("Esc",Modifier.weight(1f),input){act{controller.key("escape")}}
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        ToolbarButton("复制",Modifier.weight(1f),extended){act{controller.key("copy")}}
                        ToolbarButton("粘贴",Modifier.weight(1f),extended){act{controller.key("paste")}}
                    }
                    ToolbarButton("显示所有应用",Modifier.fillMaxWidth(),extended){act{controller.key("apps")}}
                    ToolbarButton("返回桌面",Modifier.fillMaxWidth(),extended){act{controller.key("desktop")}}
                    if(!state.toolbar)Text("更新电脑端可使用全部操作",color=Color.LightGray,style=MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(4.dp))
                ToolbarButton("停止",Modifier.fillMaxWidth(),stop=true){controller.stop()}
            }
        }
        if(!expanded)ToolbarButton("展开",Modifier.align(Alignment.CenterEnd).padding(end=4.dp)){expanded=true}
    }
}

@Composable private fun ToolbarButton(label:String,modifier:Modifier=Modifier,enabled:Boolean=true,stop:Boolean=false,onClick:()->Unit){
    Button(onClick,modifier.heightIn(min=48.dp),enabled=enabled,shape=RoundedCornerShape(8.dp),
        colors=ButtonDefaults.buttonColors(containerColor=if(stop)Color(0xff422427) else Color(0xff242730),
            contentColor=if(stop)Color(0xffffa5a4) else Color(0xfff2f3f7),disabledContainerColor=Color(0xff191b21),disabledContentColor=Color(0xff90949c)),
        contentPadding=PaddingValues(horizontal=5.dp,vertical=4.dp)){
        Text(label,style=MaterialTheme.typography.labelLarge)
    }
}
