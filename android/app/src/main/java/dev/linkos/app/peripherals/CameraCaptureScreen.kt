package dev.linkos.app.peripherals

import android.view.Window
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** Presentation only: the original service still owns confirmation, shutter, stop and resources. */
@Composable
internal fun CameraCaptureScreen(window:Window,photoBusy:Boolean,microphone:Boolean,onBack:()->Unit,onStop:()->Unit,onShutter:(()->Unit)?) {
    DisposableEffect(window) {
        val bars=WindowInsetsControllerCompat(window,window.decorView)
        val previous=bars.systemBarsBehavior
        bars.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {bars.systemBarsBehavior=previous;bars.show(WindowInsetsCompat.Type.systemBars())}
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        LocalCameraPreview(fullScreen=true)
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(Color.Black.copy(alpha=.6f)).safeDrawingPadding().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            TextButton(onClick=onBack,modifier=Modifier.defaultMinSize(minHeight=48.dp).background(Color.Black.copy(alpha=.5f),CircleShape),colors=ButtonDefaults.textButtonColors(contentColor=Color.White)){Text("返回")}
            Text(if(photoBusy)"正在拍照…" else if(microphone)"相机 · 麦克风" else "相机",Modifier.weight(1f),color=Color.White,style=MaterialTheme.typography.titleMedium,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
            TextButton(onClick=onStop,modifier=Modifier.defaultMinSize(minHeight=48.dp).background(Color.Black.copy(alpha=.5f),CircleShape).semantics {contentDescription="停止全部采集"},colors=ButtonDefaults.textButtonColors(contentColor=Color.White)){Text("停止")}
        }
        if(onShutter!=null) {
            Button(onClick=onShutter,enabled=!photoBusy,modifier=Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom=28.dp).size(88.dp).semantics {contentDescription="拍照并发送电脑"},shape=CircleShape,contentPadding=PaddingValues(6.dp),colors=ButtonDefaults.buttonColors(containerColor=Color.White,disabledContainerColor=Color.Gray)) {
                Box(Modifier.fillMaxSize().border(2.dp,Color.Black,CircleShape))
            }
        }
    }
}
