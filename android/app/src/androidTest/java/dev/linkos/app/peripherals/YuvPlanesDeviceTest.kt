package dev.linkos.app.peripherals

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer

@RunWith(AndroidJUnit4::class)
class YuvPlanesDeviceTest {
    private fun plane(w:Int,h:Int,pixel:Int,padding:Int,start:Int,seed:Int):YuvPlanes.Plane {
        val stride=w*pixel+padding;val buffer=ByteBuffer.allocateDirect(start+(h-1)*stride+(w-1)*pixel+1)
        for(row in 0 until h)for(col in 0 until w)buffer.put(start+row*stride+col*pixel,((seed+row*w+col)%251).toByte())
        buffer.position(start)
        return YuvPlanes.Plane(buffer.asReadOnlyBuffer(),stride,pixel)
    }
    private fun reference(w:Int,h:Int,y:YuvPlanes.Plane,u:YuvPlanes.Plane,v:YuvPlanes.Plane):ByteArray {
        val out=ByteArray(w*h*3/2)
        for(row in 0 until h)for(col in 0 until w)out[row*w+col]=y.buffer.get(y.buffer.position()+row*y.rowStride+col*y.pixelStride)
        var at=w*h
        for(row in 0 until h/2)for(col in 0 until w/2){out[at++]=v.buffer.get(v.buffer.position()+row*v.rowStride+col*v.pixelStride);out[at++]=u.buffer.get(u.buffer.position()+row*u.rowStride+col*u.pixelStride)}
        return out
    }
    @Test fun directPaddedAndInterleavedPlanesMatchEverySampleWithoutConsumingBuffers() {
        for((w,h) in listOf(2 to 2,8 to 6,640 to 480))for(pixel in listOf(1,2))for(padding in listOf(0,7)) {
            val y=plane(w,h,1,padding,3,1);val u=plane(w/2,h/2,pixel,padding,5,41);val v=plane(w/2,h/2,pixel,padding,7,91)
            assertArrayEquals(reference(w,h,y,u,v),YuvPlanes.nv21(w,h,y,u,v))
            assertEquals(3,y.buffer.position());assertEquals(5,u.buffer.position());assertEquals(7,v.buffer.position())
        }
    }
    @Test fun truncatedPlaneAndInvalidGeometryAreRejected() {
        val y=plane(8,6,1,0,0,1);val u=plane(4,3,2,0,0,41);val v=plane(4,3,2,0,0,91)
        assertTrue(runCatching {YuvPlanes.nv21(7,6,y,u,v)}.isFailure)
        val short=y.buffer.duplicate().apply {limit(limit()-1)}
        assertTrue(runCatching {YuvPlanes.nv21(8,6,YuvPlanes.Plane(short,8,1),u,v)}.isFailure)
        assertTrue(runCatching {YuvPlanes.nv21(8,6,YuvPlanes.Plane(y.buffer,7,1),u,v)}.isFailure)
    }
    @Test fun recordsBulkCopyCostAgainstPerPixelDirectBufferReference() {
        val w=640;val h=480;val y=plane(w,h,1,0,0,1);val u=plane(w/2,h/2,2,0,0,41);val v=plane(w/2,h/2,2,0,0,91)
        repeat(3){YuvPlanes.nv21(w,h,y,u,v);reference(w,h,y,u,v)}
        val oldStart=System.nanoTime();repeat(12){reference(w,h,y,u,v)};val old=System.nanoTime()-oldStart
        val newStart=System.nanoTime();repeat(12){YuvPlanes.nv21(w,h,y,u,v)};val bulk=System.nanoTime()-newStart
        assertArrayEquals(reference(w,h,y,u,v),YuvPlanes.nv21(w,h,y,u,v))
        println("YUV_COPY_BENCHMARK frames=12 reference_ns=$old bulk_ns=$bulk")
    }
}
