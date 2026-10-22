package dev.linkos.app.transfer

import android.content.ContentUris
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.core.FileContent
import dev.linkos.core.FileControl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** Exercises the production receive destination against real Android MediaStore. */
@RunWith(AndroidJUnit4::class)
class MediaAlbumDeviceTest {
    @Test fun savedMediaPublishesToAlbumsWhileOrdinaryAttachmentsStayInDownloads()=runBlocking(Dispatchers.IO) {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val destination=(context.applicationContext as LinkApplication).runtime.mediaClipboard
        val resolver=context.contentResolver
        val prefix="album-test-${UUID.randomUUID()}"
        val images=MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val videos=MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val downloads=MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val names=mutableListOf<String>()
        fun rows(collection:Uri,name:String):List<Uri> {
            val found=mutableListOf<Uri>()
            resolver.query(collection,arrayOf("_id"),"_display_name=? AND owner_package_name=?",arrayOf(name,context.packageName),null)?.use {c->
                while(c.moveToNext())found+=ContentUris.withAppendedId(collection,c.getLong(0))
            }
            return found
        }
        fun offer(name:String,bytes:ByteArray,mime:String?)=FileControl("offer",UUID.randomUUID().toString().replace("-",""),name,bytes.size.toLong(),MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)},content=mime?.let{FileContent("save",it)})
        fun save(name:String,bytes:ByteArray,mime:String?,collection:Uri,path:String) {
            names+=name
            val pending=destination.create(offer(name,bytes,mime))
            try {
                pending.stream.write(bytes)
                assertEquals(path+name,pending.commit())
                val uri=rows(collection,name).single()
                assertArrayEquals(bytes,resolver.openInputStream(uri)!!.use{it.readBytes()})
                resolver.query(uri,arrayOf("relative_path","is_pending"),null,null,null)!!.use {c->
                    assertTrue(c.moveToFirst());assertEquals(path,c.getString(0));assertEquals(0,c.getInt(1))
                }
                if(collection!=downloads)assertTrue(rows(downloads,name).isEmpty())
            } catch(e:Throwable) {pending.abort();throw e}
        }
        try {
            val bitmap=Bitmap.createBitmap(4,3,Bitmap.Config.ARGB_8888)
            val png=ByteArrayOutputStream().also {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}.toByteArray();bitmap.recycle()
            val video=File(context.filesDir,"album-test.mp4").readBytes()
            save("$prefix.png",png,"image/png",images,"Pictures/LinkOS/")
            save("$prefix.mp4",video,"video/mp4",videos,"Movies/LinkOS/")
            save("$prefix-attachment.png",png,null,downloads,"Download/LinkOS/Received/")
            save("$prefix.txt","ordinary file".toByteArray(),null,downloads,"Download/LinkOS/Received/")
            for((suffix,bytes) in listOf("cancel" to png,"corrupt" to "invalid image".toByteArray())) {
                val name="$prefix-$suffix.png";names+=name
                val pending=destination.create(offer(name,bytes,"image/png"))
                pending.stream.write(bytes)
                if(suffix=="corrupt") {
                    try {pending.commit();fail("Corrupt media must not publish")}catch(_:IllegalArgumentException){}
                }
                pending.abort()
                assertTrue(rows(images,name).isEmpty());assertTrue(rows(downloads,name).isEmpty())
            }
        } finally {
            for(name in names)for(collection in listOf(images,videos,downloads))for(uri in rows(collection,name))resolver.delete(uri,null,null)
        }
    }
}
