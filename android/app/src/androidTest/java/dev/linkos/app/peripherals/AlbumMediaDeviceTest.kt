package dev.linkos.app.peripherals

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
class AlbumMediaDeviceTest {
    private val context=InstrumentationRegistry.getInstrumentation().targetContext
    private val peer="d".repeat(64)
    private fun denied(block:()->Unit){assertTrue("Operation must be rejected",runCatching(block).isFailure)}
    @Test fun imageVideoVerificationPreservesOriginalsAndOnlyMatchingVerifiedItemsCanDelete(){
        assertTrue(Environment.isExternalStorageManager())
        val image=ByteArrayOutputStream().also {out->Bitmap.createBitmap(8,8,Bitmap.Config.ARGB_8888).let {it.compress(Bitmap.CompressFormat.JPEG,90,out);it.recycle()}}.toByteArray()
        // Deterministic video container fixture; backup is byte-preserving, independent of codecs.
        val video=byteArrayOf(0,0,0,24)+"ftypmp42".toByteArray()+ByteArray(20){it.toByte()}
        val prefix="LinkOSAlbumTest-${System.nanoTime()}"
        val fixtures=listOf(Triple(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,"$prefix.jpg",image),Triple(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,"$prefix.mp4",video))
        val uris=fixtures.mapIndexed {index,(collection,name,bytes)->
            val uri=context.contentResolver.insert(collection,ContentValues().apply{put("_display_name",name);put("mime_type",if(index==0)"image/jpeg" else "video/mp4");put("relative_path","DCIM/LinkOSAlbumTest");put("is_pending",1)})!!
            context.contentResolver.openOutputStream(uri)!!.use {it.write(bytes)};context.contentResolver.update(uri,ContentValues().apply{put("is_pending",0)},null,null);uri
        }
        val album=AlbumMedia(context){true}
        try {
            val rows=mutableListOf<dev.linkos.core.PeripheralEntry>();var offset=0
            do {val(page,next)=album.list(peer,offset);rows+=page;if(next==null)break;assertTrue(next>offset);offset=next}while(true)
            val mine=rows.filter {it.name.startsWith(prefix)};assertEquals(2,mine.size)
            for(row in mine){
                val bytes=fixtures.first {it.second==row.name}.third
                val sha=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
                denied {album.cleanupUri(peer,row.id,sha){true}}
                denied {album.file("e".repeat(64),row.id)}
                album.verify(peer,row.id,sha){true}
                assertArrayEquals(bytes,context.contentResolver.openInputStream(album.file(peer,row.id))!!.use {it.readBytes()})
                denied {album.delete(peer,row.id,sha){false}}
                if(row.mime.startsWith("image/")){
                    context.contentResolver.openOutputStream(album.file(peer,row.id),"wt")!!.use {it.write(bytes+1)}
                    denied {album.delete(peer,row.id,sha){true}}
                    assertNotNull(context.contentResolver.openInputStream(album.file(peer,row.id))!!.use{it.read()})
                }else{
                    album.delete(peer,row.id,sha){true};denied {album.file(peer,row.id)}
                }
            }
            album.clear();denied {album.file(peer,mine.first().id)}
        }finally{uris.forEach {runCatching {context.contentResolver.delete(it,null,null)}};album.clear()}
    }
}
