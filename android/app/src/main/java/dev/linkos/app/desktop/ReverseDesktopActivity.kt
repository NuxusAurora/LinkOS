package dev.linkos.app.desktop

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication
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
    private var lease by mutableStateOf<String?>(null)
    private var startOnFocus=true
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        if(savedInstanceState!=null){finish();return}
        enableEdgeToEdge()
        setContent {
            val state by runtime.reverseDesktop.state.collectAsStateWithLifecycle()
            val id=lease
            LaunchedEffect(id,state.id,state.phase){
                if(id!=null && (state.id!=id || !state.active))leave(state.detail)
            }
            BackHandler { leave("投屏已结束") }
            PhoneTheme {
                if(id!=null && state.id==id && state.active) ReverseDesktopPage(state,runtime.reverseDesktop){leave("投屏已结束")}
                else Box(Modifier.fillMaxSize().background(Color(0xff0c0d11)),contentAlignment=Alignment.Center){
                    Text("正在连接电脑",color=Color.White)
                }
            }
        }
    }
    private fun leave(message:String?){
        if(isFinishing)return
        startOnFocus=false
        if(lease!=null && lease==runtime.reverseDesktop.state.value.id)runtime.reverseDesktop.stop()
        lease=null
        if(!message.isNullOrBlank())Toast.makeText(this,message,Toast.LENGTH_SHORT).show()
        finish()
    }
    override fun onStart(){super.onStart();runtime.foregroundStarted(this,true)}
    override fun onPause(){leave(null);super.onPause()}
    override fun onStop(){runtime.foregroundStarted(this,false);super.onStop()}
    override fun onWindowFocusChanged(hasFocus:Boolean){
        super.onWindowFocusChanged(hasFocus)
        if(!hasFocus){if(lease!=null)leave(null);return}
        if(!startOnFocus || isFinishing)return
        startOnFocus=false
        val target=intent.getStringExtra(START_TARGET)
        if(target==null || target!=runtime.controller.state.value.connectedId || !runtime.reverseDesktop.state.value.supported){
            leave("请先连接支持投屏的电脑");return
        }
        runCatching {runtime.reverseDesktop.start("traditional");lease=runtime.reverseDesktop.state.value.id}
            .onFailure {leave(it.message ?: "连接电脑失败")}
    }
}

@Composable internal fun ReverseDesktopPage(state:ReverseDesktopState,controller:ReverseDesktopController,stop:()->Unit){
    var problem by remember(state.id) { mutableStateOf("") }
    fun act(command:()->Unit) { runCatching(command).onSuccess { problem="" }.onFailure { problem=it.message?:"操作失败" } }
    var expanded by rememberSaveable(state.id) { mutableStateOf(true) }
    var keyboard by rememberSaveable(state.id) { mutableStateOf(DesktopKeyboard.Closed) }
    var draft by rememberSaveable(state.id) { mutableStateOf("") }
    val input=state.canInput
    val extended=input && state.toolbar && state.mode=="traditional"
    fun submit(){
        if(input && draft.isNotEmpty())act{
            controller.text(draft)
            draft=""
            if(keyboard==DesktopKeyboard.System)keyboard=DesktopKeyboard.Closed
        }
    }
    BackHandler(keyboard!=DesktopKeyboard.Closed){
        keyboard=if(keyboard==DesktopKeyboard.System)DesktopKeyboard.Compact else DesktopKeyboard.Closed
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xff0c0d11))
        .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
        .then(if(keyboard==DesktopKeyboard.System)Modifier.imePadding() else Modifier)){
        val keyboardWidth=(maxWidth*.46f).coerceAtMost(435.dp)
        val sidebarWidth=(maxWidth*.16f).coerceIn(132.dp,196.dp)
        Row(Modifier.fillMaxSize()){
            Box(Modifier.weight(1f).fillMaxHeight()){
                DesktopViewport(state,Modifier.fillMaxSize(),
                    onClick={x,y,button,view->act{controller.click(x,y,button,view)}},
                    onScroll={delta,view->act{controller.scroll(delta,view)}},onError=controller::stop)
                val status=problem.ifEmpty { if(state.frame==null)state.detail else "" }
                if(status.isNotEmpty())Text(status,Modifier.align(Alignment.Center).background(Color(0xe0242730),RoundedCornerShape(8.dp)).padding(10.dp),
                    style=MaterialTheme.typography.bodyMedium,color=Color.White)
                if(keyboard==DesktopKeyboard.System)DesktopSystemInput(draft,{draft=it},::submit,{keyboard=DesktopKeyboard.Compact},Modifier.fillMaxWidth().align(Alignment.BottomCenter))
            }
            if(keyboard==DesktopKeyboard.Compact)DesktopCompactInput(draft,{draft=it},::submit,{act{controller.key("backspace")}},
                {keyboard=DesktopKeyboard.System},{keyboard=DesktopKeyboard.Closed},Modifier.width(keyboardWidth).fillMaxHeight(),input)
            else if(expanded && keyboard==DesktopKeyboard.Closed) Column(Modifier.width(sidebarWidth).fillMaxHeight().padding(horizontal=6.dp,vertical=4.dp)){
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    ToolbarButton("收起",Modifier.fillMaxWidth()){expanded=false}
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        ToolbarButton("键盘",Modifier.weight(1f),input){keyboard=DesktopKeyboard.Compact}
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
                ToolbarButton("停止",Modifier.fillMaxWidth(),stop=true){stop()}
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
