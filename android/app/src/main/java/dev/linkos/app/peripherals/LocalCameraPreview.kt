package dev.linkos.app.peripherals

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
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
internal fun LocalCameraPreview(fullScreen:Boolean=false) {
    val outputs=remember {CaptureService.preview.map {it.output}.distinctUntilChanged()}
    val output by outputs.collectAsStateWithLifecycle(null)
    output?.let {DirectCameraPreview(it,fullScreen);return}
    val frames=CaptureService.preview.collectAsStateWithLifecycle()
    val dimensions=remember {CaptureService.preview.map {
        it.bitmap?.let {bitmap->PreviewDimensions(bitmap.width,bitmap.height,it.rotation)}
    }.distinctUntilChanged()}
    val dimensionsState by dimensions.collectAsStateWithLifecycle(null)
    val shape=dimensionsState?:return
    BoxWithConstraints(if(fullScreen)Modifier.fillMaxSize().clipToBounds()else Modifier.fillMaxWidth()) {
        // Match the original Image painter's intrinsic pixel height and 360dp bound.
        val intrinsicHeight=with(LocalDensity.current){shape.displayHeight.toDp()}
        val height=minOf(maxWidth/shape.aspectRatio,intrinsicHeight,360.dp)
        val viewport=if(fullScreen)Modifier.fillMaxSize()else Modifier.fillMaxWidth().height(height)
        Canvas(viewport.semantics {contentDescription="实时摄像头预览"}) {
            val frame=frames.value
            val bitmap=frame.bitmap?:return@Canvas
            val geometry=PreviewDimensions(bitmap.width,bitmap.height,frame.rotation)
            val xScale=size.width/geometry.displayWidth;val yScale=size.height/geometry.displayHeight
            val scale=if(fullScreen)maxOf(xScale,yScale)else minOf(xScale,yScale)
            val width=(bitmap.width*scale).roundToInt().coerceAtLeast(1)
            val heightPx=(bitmap.height*scale).roundToInt().coerceAtLeast(1)
            rotate(frame.rotation.toFloat()) {
                drawImage(bitmap.asImageBitmap(),dstOffset=IntOffset(((size.width-width)/2).roundToInt(),((size.height-heightPx)/2).roundToInt()),dstSize=IntSize(width,heightPx))
            }
        }
    }
}

@Composable
private fun DirectCameraPreview(output:CameraPreviewOutput,fullScreen:Boolean) {
    val configuration=LocalConfiguration.current
    val display=LocalView.current.display
    val rotation=remember(output,configuration){output.rotation((display?.rotation?:0)*90)}
    val shape=PreviewDimensions(output.width,output.height,rotation)
    BoxWithConstraints(if(fullScreen)Modifier.fillMaxSize().clipToBounds()else Modifier.fillMaxWidth()) {
        val intrinsicHeight=with(LocalDensity.current){shape.displayHeight.toDp()}
        val height=minOf(maxWidth/shape.aspectRatio,intrinsicHeight,360.dp)
        val viewport=if(fullScreen)Modifier.fillMaxSize()else Modifier.fillMaxWidth().height(height)
        key(output,fullScreen) {
            AndroidView(factory={context->ViewfinderView(context,output,rotation,fullScreen)},modifier=viewport.semantics {contentDescription="实时摄像头预览"},onReset=null,onRelease={it.release()},update={it.refreshRotation()})
        }
    }
}

private class ViewfinderView(context:android.content.Context,private val output:CameraPreviewOutput,rotation:Int,private val fill:Boolean):android.view.TextureView(context),android.view.TextureView.SurfaceTextureListener {
    private var lease:CameraPreviewOutput.ViewLease?=null
    private var rotationDegrees=rotation
    private val displays=context.getSystemService(android.hardware.display.DisplayManager::class.java)
    private val displayListener=object:android.hardware.display.DisplayManager.DisplayListener {
        override fun onDisplayAdded(id:Int){}
        override fun onDisplayRemoved(id:Int){}
        override fun onDisplayChanged(id:Int){if(display?.displayId==id)refreshRotation()}
    }
    init {
        contentDescription="实时摄像头预览"
        importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_YES
        surfaceTextureListener=this
        isOpaque=false
        attachOutput()
        addOnLayoutChangeListener {_,_,_,_,_,_,_,_,_->refreshRotation()}
    }
    private fun transformPreview(){if(width>0 && height>0)setTransform(output.transform(width,height,rotationDegrees,fill))}
    fun refreshRotation(){rotationDegrees=output.rotation((display?.rotation?:0)*90);transformPreview()}
    private fun attachOutput(){runCatching {if(lease==null)lease=output.borrow();if(surfaceTexture!==output.texture)setSurfaceTexture(output.texture);lease?.visible(isAttachedToWindow && windowVisibility==VISIBLE)}.onFailure {output.displayFailed()}}
    fun release(){lease?.close();lease=null}
    override fun onAttachedToWindow(){super.onAttachedToWindow();displays.registerDisplayListener(displayListener,null);lease?.visible(windowVisibility==VISIBLE);refreshRotation()}
    override fun onWindowVisibilityChanged(visibility:Int){super.onWindowVisibilityChanged(visibility);lease?.visible(isAttachedToWindow && visibility==VISIBLE)}
    override fun onDetachedFromWindow(){displays.unregisterDisplayListener(displayListener);lease?.visible(false);super.onDetachedFromWindow()}
    override fun onSurfaceTextureAvailable(texture:android.graphics.SurfaceTexture,width:Int,height:Int){attachOutput();transformPreview()}
    override fun onSurfaceTextureSizeChanged(texture:android.graphics.SurfaceTexture,width:Int,height:Int){transformPreview()}
    override fun onSurfaceTextureDestroyed(texture:android.graphics.SurfaceTexture):Boolean {release();return false}
    override fun onSurfaceTextureUpdated(texture:android.graphics.SurfaceTexture){output.presented()}
}

internal data class PreviewDimensions(val width:Int,val height:Int,val rotation:Int) {
    init {require(width>0 && height>0 && rotation in setOf(0,90,180,270))}
    private val swapped get()=rotation==90 || rotation==270
    val displayWidth get()=if(swapped)height else width
    val displayHeight get()=if(swapped)width else height
    val aspectRatio get()=displayWidth.toFloat()/displayHeight
}
