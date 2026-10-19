package dev.linkos.app.scan

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import dev.linkos.app.ui.PhoneHeader

@Composable internal fun DocumentScanScreen(state: ScanState, peer: String?, transferBusy: Boolean,
    onBack: () -> Unit, onCapture: () -> Unit, onOriginal: (Boolean) -> Unit, onSend: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            PhoneHeader("扫描文件", back = onBack)
            val image = if (state.showOriginal) state.original else state.enhanced
            var zoom by remember(image) { mutableFloatStateOf(1f) }
            var pan by remember(image) { mutableStateOf(Offset.Zero) }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp).clipToBounds(), contentAlignment = Alignment.Center) {
                if (image != null) Image(image.asImageBitmap(), if (state.showOriginal) "扫描原图" else "扫描增强结果",
                    Modifier.fillMaxSize().pointerInput(image) {
                        detectTransformGestures { _, drag, scale, _ ->
                            zoom = (zoom * scale).coerceIn(1f, 5f)
                            val limit = (zoom - 1) * minOf(size.width, size.height) / 2
                            pan = if (zoom == 1f) Offset.Zero else Offset((pan.x + drag.x).coerceIn(-limit, limit), (pan.y + drag.y).coerceIn(-limit, limit))
                        }
                    }.graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }, contentScale = ContentScale.Fit)
                else Text(if (state.cameraPending) "等待相机拍照" else if (state.busy) "正在处理…" else "尚未拍照", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.enhanced != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(state.showOriginal, { onOriginal(true) }, label = { Text("原图") })
                        FilterChip(!state.showOriginal, { onOriginal(false) }, label = { Text("扫描效果") })
                    }
                }
                if (state.busy) Text("正在处理…", style = MaterialTheme.typography.bodyMedium)
                if (state.error.isNotEmpty()) Text(state.error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                Text(if (peer == null) "未连接电脑" else "发送至 $peer", style = MaterialTheme.typography.bodyMedium)
                if (transferBusy) Text("已有文件正在传输", style = MaterialTheme.typography.bodySmall)
                Button(onClick = onSend, enabled = state.enhanced != null && peer != null && !state.busy && !transferBusy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("发送到电脑") }
                OutlinedButton(onClick = onCapture, enabled = !state.busy && !state.cameraPending,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(if (state.enhanced == null) "拍照扫描" else "重新拍照") }
            }
        }
    }
}
