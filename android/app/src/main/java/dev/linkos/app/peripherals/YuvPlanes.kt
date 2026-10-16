package dev.linkos.app.peripherals

import java.nio.ByteBuffer

/** Plane layout adapter only. Preserves each buffer's position and excludes row padding. */
internal object YuvPlanes {
    data class Plane(val buffer:ByteBuffer,val rowStride:Int,val pixelStride:Int)
    fun nv21(width:Int,height:Int,y:Plane,u:Plane,v:Plane):ByteArray {
        require(width in 2..4096 && height in 2..4096 && width%2==0 && height%2==0)
        val output=ByteArray(width*height*3/2)
        copy(y,width,height,output,0,1)
        copy(v,width/2,height/2,output,width*height,2)
        copy(u,width/2,height/2,output,width*height+1,2)
        return output
    }
    private fun copy(plane:Plane,width:Int,height:Int,out:ByteArray,offset:Int,step:Int) {
        require(plane.pixelStride in 1..16 && plane.rowStride>0)
        val rowBytes=(width-1)*plane.pixelStride+1
        require(plane.rowStride>=rowBytes)
        val source=plane.buffer.duplicate();val start=source.position()
        require(start.toLong()+(height-1).toLong()*plane.rowStride+rowBytes<=source.limit())
        if(plane.pixelStride==1 && step==1) {
            if(plane.rowStride==width)source.get(out,offset,width*height)
            else for(row in 0 until height){source.position(start+row*plane.rowStride);source.get(out,offset+row*width,width)}
            return
        }
        val rowData=ByteArray(rowBytes)
        for(row in 0 until height) {
            source.position(start+row*plane.rowStride);source.get(rowData,0,rowBytes)
            var target=offset+row*width*step
            for(col in 0 until width){out[target]=rowData[col*plane.pixelStride];target+=step}
        }
    }
}
