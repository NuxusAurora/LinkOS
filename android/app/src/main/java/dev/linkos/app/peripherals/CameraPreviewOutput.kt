package dev.linkos.app.peripherals

import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.view.Surface
import java.util.concurrent.atomic.AtomicLong

/** Camera owns the producer; views borrow the consumer without releasing each other's resources. */
class CameraPreviewOutput internal constructor(val width:Int,val height:Int,private val sensorRotation:Int,private val front:Boolean,private val viewChanged:()->Unit={},private val displayFailure:()->Unit={}) : AutoCloseable {
    internal val texture=SurfaceTexture(false).apply {setDefaultBufferSize(width,height)}
    internal val surface=Surface(texture)
    private var references=1
    private var retired=false
    private var visibleViews=0
    private val frames=AtomicLong()
    val presentedFrames get()=frames.get()
    @Synchronized internal fun hasView()=visibleViews>0 && !retired
    @Synchronized internal fun borrow():ViewLease {
        check(!retired){"预览已停止"}
        references++
        return ViewLease()
    }
    internal inner class ViewLease:AutoCloseable {
        private var closed=false
        private var visible=false
        fun visible(value:Boolean)=synchronized(this@CameraPreviewOutput) {
            if(!closed && !retired && visible!=value){visible=value;visibleViews+=if(value)1 else -1;viewChanged()}
        }
        override fun close()=synchronized(this@CameraPreviewOutput) {
            if(!closed){closed=true;if(visible){visible=false;visibleViews--};releaseReference();if(!retired)viewChanged()}
        }
    }
    @Synchronized private fun releaseReference(){references--;check(references>=0);if(references==0)texture.release()}
    @Synchronized override fun close(){if(!retired){retired=true;surface.release();releaseReference()}}
    internal fun presented(){frames.incrementAndGet()}
    @Synchronized internal fun displayFailed(){if(!retired)displayFailure()}
    internal fun rotation(displayRotation:Int)=(sensorRotation+(if(front)displayRotation else -displayRotation)+360)%360

    /** TextureView already applies sensor rotation, then stretches. Apply only device rotation + Fit. */
    internal fun transform(viewWidth:Int,viewHeight:Int,rotation:Int,fill:Boolean=false):Matrix {
        require(viewWidth>0 && viewHeight>0)
        val geometry=PreviewDimensions(width,height,rotation)
        val natural=PreviewDimensions(width,height,sensorRotation)
        val xScale=viewWidth.toFloat()/geometry.displayWidth;val yScale=viewHeight.toFloat()/geometry.displayHeight
        val scale=if(fill)maxOf(xScale,yScale)else minOf(xScale,yScale)
        val stretch=Matrix().apply {setRectToRect(RectF(0f,0f,natural.displayWidth.toFloat(),natural.displayHeight.toFloat()),RectF(0f,0f,viewWidth.toFloat(),viewHeight.toFloat()),Matrix.ScaleToFit.FILL)}
        val inverse=Matrix();check(stretch.invert(inverse))
        val fit=Matrix().apply {setTranslate(-natural.displayWidth/2f,-natural.displayHeight/2f);postRotate((rotation-sensorRotation).toFloat());postScale(scale,scale);postTranslate(viewWidth/2f,viewHeight/2f)}
        return Matrix().apply {setConcat(fit,inverse)}
    }
}
