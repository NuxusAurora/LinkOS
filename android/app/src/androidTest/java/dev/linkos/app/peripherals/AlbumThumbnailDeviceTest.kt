package dev.linkos.app.peripherals

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.core.PeripheralProtocol
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

internal class AlbumThumbnailFixtures(private val context:Context):AutoCloseable {
    val prefix="LinkOSAlbumThumb-${System.nanoTime()}"
    val bytes=listOf(ByteArrayOutputStream().also {out->Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888).let {it.eraseColor(0xff1671d9.toInt());it.compress(Bitmap.CompressFormat.JPEG,95,out);it.recycle()}}.toByteArray(),java.io.File(context.filesDir,"album-thumbnail-test.mp4").readBytes())
    val names=listOf("$prefix.jpg","$prefix.mp4")
    val uris=mutableListOf<Uri>()
    init {
        try {for(i in 0..1){
            val collection=if(i==0)MediaStore.Images.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            val uri=context.contentResolver.insert(collection,ContentValues().apply {put("_display_name",names[i]);put("mime_type",if(i==0)"image/jpeg" else "video/mp4");put("relative_path","DCIM/LinkOSAlbumThumb");put("is_pending",1)})!!;uris+=uri
            context.contentResolver.openOutputStream(uri)!!.use {it.write(bytes[i])};context.contentResolver.update(uri,ContentValues().apply {put("is_pending",0)},null,null)
        }}catch(t:Throwable){close();throw t}
    }
    fun preserved(){uris.forEachIndexed {i,uri->assertArrayEquals(bytes[i],context.contentResolver.openInputStream(uri)!!.use {it.readBytes()})}}
    override fun close(){uris.forEach {context.contentResolver.delete(it,null,null)}}
}

@RunWith(AndroidJUnit4::class)
class AlbumThumbnailDeviceTest {
    @Test fun imageAndVideoPreviewsAreBoundedReadOnlyPeerScopedAndNeverGrantCleanup() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext;val peer="d".repeat(64)
        var enabled=true;val album=AlbumMedia(context){enabled}
        AlbumThumbnailFixtures(context).use {fixtures->
            try {
                val rows=mutableListOf<dev.linkos.core.PeripheralEntry>();var offset=0
                do{val(page,next)=album.list(peer,offset);rows+=page;if(next==null)break;offset=next}while(true)
                val mine=rows.filter {it.name.startsWith(fixtures.prefix)};assertEquals(2,mine.size)
                for(row in mine){
                    val started=android.os.SystemClock.elapsedRealtimeNanos()
                    val jpeg=album.thumbnail(peer,row.id,PeripheralProtocol.id()){true}
                    val elapsed=(android.os.SystemClock.elapsedRealtimeNanos()-started)/1_000_000.0
                    val bitmap=BitmapFactory.decodeByteArray(jpeg,0,jpeg.size)!!
                    assertTrue(bitmap.width in 1..160 && bitmap.height in 1..160);bitmap.recycle();assertTrue(jpeg.size<=32768)
                    println("ALBUM_THUMBNAIL ${row.mime} bytes=${jpeg.size} elapsed_ms=$elapsed")
                    assertTrue(runCatching {album.cleanupUri(peer,row.id,"c".repeat(64)){true}}.isFailure)
                    assertTrue(runCatching {album.thumbnail("e".repeat(64),row.id,PeripheralProtocol.id()){true}}.isFailure)
                    assertTrue(runCatching {album.thumbnail(peer,row.id,PeripheralProtocol.id()){false}}.isFailure)
                    var activeCalls=0
                    assertTrue(runCatching {album.thumbnail(peer,row.id,PeripheralProtocol.id()){++activeCalls==1}}.isFailure)
                }
                fixtures.preserved();enabled=false
                assertTrue(runCatching {album.thumbnail(peer,mine[0].id,PeripheralProtocol.id()){true}}.exceptionOrNull() is AlbumAccessFailure)
                enabled=true;album.clear();assertTrue(runCatching {album.thumbnail(peer,mine[0].id,PeripheralProtocol.id()){true}}.isFailure)
            } finally {album.clear()}
        }
    }
}
