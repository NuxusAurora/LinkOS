package dev.linkos.app.peripherals

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

/** No bitmap ownership here: the immutable snapshot is read only in the draw phase. */
@Composable
internal fun LocalCameraPreview() {
    val frames=CaptureService.preview.collectAsStateWithLifecycle()
    val dimensions=remember {CaptureService.preview.map {
        it.bitmap?.let {bitmap->PreviewDimensions(bitmap.width,bitmap.height,it.rotation)}
    }.distinctUntilChanged()}
    val dimensionsState by dimensions.collectAsStateWithLifecycle(null)
    val shape=dimensionsState?:return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Match the original Image painter's intrinsic pixel height and 360dp bound.
        val intrinsicHeight=with(LocalDensity.current){shape.displayHeight.toDp()}
        val height=minOf(maxWidth/shape.aspectRatio,intrinsicHeight,360.dp)
        Canvas(Modifier.fillMaxWidth().height(height).semantics {contentDescription="实时摄像头预览"}) {
            val frame=frames.value
            val bitmap=frame.bitmap?:return@Canvas
            val geometry=PreviewDimensions(bitmap.width,bitmap.height,frame.rotation)
            val scale=minOf(size.width/geometry.displayWidth,size.height/geometry.displayHeight)
            val width=(bitmap.width*scale).roundToInt().coerceAtLeast(1)
            val heightPx=(bitmap.height*scale).roundToInt().coerceAtLeast(1)
            rotate(frame.rotation.toFloat()) {
                drawImage(bitmap.asImageBitmap(),dstOffset=IntOffset(((size.width-width)/2).roundToInt(),((size.height-heightPx)/2).roundToInt()),dstSize=IntSize(width,heightPx))
            }
        }
    }
}

internal data class PreviewDimensions(val width:Int,val height:Int,val rotation:Int) {
    init {require(width>0 && height>0 && rotation in setOf(0,90,180,270))}
    private val swapped get()=rotation==90 || rotation==270
    val displayWidth get()=if(swapped)height else width
    val displayHeight get()=if(swapped)width else height
    val aspectRatio get()=displayWidth.toFloat()/displayHeight
}
