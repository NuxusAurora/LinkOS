package dev.linkos.app.scan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import dev.linkos.app.ui.PhoneHeader
import dev.linkos.core.DocumentGeometry
import dev.linkos.core.DocumentWarp
import kotlin.math.min
import kotlin.math.roundToInt

@Composable internal fun DocumentScanScreen(state: ScanState, peer: String?, transferBusy: Boolean,
    onBack: () -> Unit, onCapture: () -> Unit, onOriginal: (Boolean) -> Unit, onSend: () -> Unit,
    onEdit: (Boolean) -> Unit, onMove: (Int, Double, Double) -> Unit, onReset: () -> Unit,
    onCancel: () -> Unit, onApply: () -> Unit, onEnhance: () -> Unit) {
    val editing = state.draft != null
    BackHandler(editing && !state.busy, onBack = onCancel)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            PhoneHeader(if (editing) if (state.curved) "纸张展平" else "调整裁边" else "扫描文档", back = { if (editing) onCancel() else onBack() }, action = {
                if (state.enhanced != null && !editing) TextButton(onClick = { onOriginal(!state.showOriginal) }, enabled = !state.busy) { Text(if (state.showOriginal) "扫描效果" else "原图") }
            })
            val image = if (editing || state.showOriginal) state.original else state.enhanced
            var zoom by remember(image, editing) { mutableFloatStateOf(1f) }
            var pan by remember(image, editing) { mutableStateOf(Offset.Zero) }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).clipToBounds(), contentAlignment = Alignment.Center) {
                if (image != null) {
                    Image(image.asImageBitmap(), if (editing) "扫描边界调整" else if (state.showOriginal) "扫描原图" else "扫描增强结果",
                        Modifier.fillMaxSize().padding(if (editing) 24.dp else 0.dp).pointerInput(image, editing) {
                            if (!editing) detectTransformGestures { _, drag, scale, _ ->
                                zoom = (zoom * scale).coerceIn(1f, 5f)
                                val limit = (zoom - 1) * minOf(size.width, size.height) / 2
                                pan = if (zoom == 1f) Offset.Zero else Offset((pan.x + drag.x).coerceIn(-limit, limit), (pan.y + drag.y).coerceIn(-limit, limit))
                            }
                        }.graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }, contentScale = ContentScale.Fit)
                    if (editing) BoundaryEditor(state.draft!!, state.curved, image.width, image.height, state.busy, onMove)
                } else if (!state.busy && !state.cameraPending) {
                    Button(onClick = onCapture, modifier = Modifier.heightIn(min = 48.dp)) { Text("拍照扫描") }
                } else Text(if (state.cameraPending) "等待相机拍照" else "正在处理…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.busy && image != null) CircularProgressIndicator(Modifier.size(32.dp).semantics { contentDescription = "正在处理" })
            }
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (state.error.isNotEmpty()) Text(state.error, Modifier.padding(horizontal = 8.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    else if (!state.detected && !editing) Text("纸边未识别", Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (editing) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = onReset, enabled = !state.busy) { Text("重置边界") }
                            TextButton(onClick = onCancel, enabled = !state.busy) { Text("取消") }
                            Button(onClick = onApply, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) { Text("应用") }
                        }
                    } else if (state.enhanced != null) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onEdit(false) }, enabled = !state.busy) { Text("裁边") }
                            TextButton(onClick = { onEdit(true) }, enabled = !state.busy) { Text("展平") }
                            FilterChip(state.enhance, onEnhance, enabled = !state.busy, label = { Text("增强") })
                            TextButton(onClick = onCapture, enabled = !state.busy && !state.cameraPending,
                                modifier = Modifier.semantics { contentDescription = "重新拍照" }) { Text("重拍") }
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (transferBusy) "已有文件正在传输" else peer?.let { "发送至 $it" } ?: "未连接电脑",
                                Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = onSend, enabled = peer != null && !state.busy && !transferBusy,
                                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "发送到电脑" }) { Text("发送") }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun BoundaryEditor(geometry: DocumentGeometry, curved: Boolean, width: Int, height: Int,
    busy: Boolean, onMove: (Int, Double, Double) -> Unit) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val latest by rememberUpdatedState(geometry)
    val move by rememberUpdatedState(onMove)
    val accent = MaterialTheme.colorScheme.primary
    val inset = with(LocalDensity.current) { 24.dp.toPx() }
    val scale = min((size.width - 2 * inset).coerceAtLeast(0f) / width, (size.height - 2 * inset).coerceAtLeast(0f) / height)
    val w = width * scale; val h = height * scale
    val left = (size.width - w) / 2; val top = (size.height - h) / 2
    val warp = remember(geometry) { runCatching { DocumentWarp(geometry) }.getOrNull() }
    Box(Modifier.fillMaxSize().onSizeChanged { size = it }) {
        Canvas(Modifier.fillMaxSize()) {
            fun pos(x: Double, y: Double) = Offset(left + x.toFloat() * w, top + y.toFloat() * h)
            val outline = Path()
            if (warp != null) {
                for (edge in 0..3) for (i in 0..32) {
                    val t = i / 32.0
                    val p = when (edge) { 0 -> warp.point(t, 0.0); 1 -> warp.point(1.0, t); 2 -> warp.point(1 - t, 1.0); else -> warp.point(0.0, 1 - t) }
                    val at = pos(p.x, p.y)
                    if (edge == 0 && i == 0) outline.moveTo(at.x, at.y) else outline.lineTo(at.x, at.y)
                }
            } else geometry.points.take(4).forEachIndexed { i, p -> val at = pos(p.x, p.y); if (i == 0) outline.moveTo(at.x, at.y) else outline.lineTo(at.x, at.y) }
            outline.close()
            val mask = Path().apply { addRect(androidx.compose.ui.geometry.Rect(Offset.Zero, this@Canvas.size)); addPath(outline); fillType = PathFillType.EvenOdd }
            drawPath(mask, Color.Black.copy(alpha = .38f))
            drawPath(outline, if (warp == null) Color.Red else accent, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        }
        val labels = listOf("左上角", "右上角", "右下角", "左下角", "上边曲线", "右边曲线", "下边曲线", "左边曲线")
        for (i in 0 until if (curved) 8 else 4) {
            val p = geometry.points[i]
            Box(Modifier.offset { IntOffset((left + p.x * w).roundToInt(), (top + p.y * h).roundToInt()) }
                .offset((-24).dp, (-24).dp).size(48.dp)
                .semantics {
                    contentDescription = labels[i]
                    stateDescription = "${(p.x * 100).roundToInt()}%, ${(p.y * 100).roundToInt()}%"
                    if (!busy) customActions = listOf("向左" to Pair(-.005,0.0), "向右" to Pair(.005,0.0), "向上" to Pair(0.0,-.005), "向下" to Pair(0.0,.005)).map { (label, d) ->
                        CustomAccessibilityAction(label) { move(i, latest.points[i].x + d.first, latest.points[i].y + d.second); true }
                    }
                }.pointerInput(i, w, h, busy) {
                    if (!busy && w > 0 && h > 0) {
                        var x = 0.0; var y = 0.0
                        detectDragGestures(onDragStart = { x = latest.points[i].x; y = latest.points[i].y }) { change, drag ->
                            change.consume()
                            // Pointer events can arrive faster than recomposition. Keep the entire
                            // gesture displacement locally instead of reading a stale rendered point.
                            x = (x + drag.x / w).coerceIn(0.0, 1.0); y = (y + drag.y / h).coerceIn(0.0, 1.0)
                            move(i, x, y)
                        }
                    }
                }, contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(if (i < 4) 18.dp else 14.dp)) {
                    drawCircle(Color.White); drawCircle(accent, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
                }
            }
        }
    }
}
