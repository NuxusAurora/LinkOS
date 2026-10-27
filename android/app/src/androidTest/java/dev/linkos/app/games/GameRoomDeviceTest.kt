package dev.linkos.app.games

import android.app.Activity
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.modules.*
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Real ephemeral room, no pairing. Desktop test launcher supplies the room's QR image. */
@RunWith(AndroidJUnit4::class)class GameRoomDeviceTest {
    @Test fun game_page_scan_joins_without_trust_and_background_releases()=runBlocking {
        val i=InstrumentationRegistry.getInstrumentation();val context=i.targetContext
        val runtime=(context.applicationContext as LinkApplication).runtime
        withTimeout(10000){runtime.controller.state.first{it.loaded}}
        val devices=runtime.controller.state.value.devices.toList();val connected=runtime.controller.state.value.connectedId
        val png=File(context.filesDir,"game-room-qr.png")
        val bitmap=android.graphics.BitmapFactory.decodeFile(png.absolutePath)
        val pixels=IntArray(bitmap.width*bitmap.height);bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
        val code=com.google.zxing.qrcode.QRCodeReader().decode(com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(com.google.zxing.RGBLuminanceSource(bitmap.width,bitmap.height,pixels))),mapOf(com.google.zxing.DecodeHintType.PURE_BARCODE to true)).text
        bitmap.recycle();png.delete();val address=GameRoomAddress.parse(code)
        assertTrue(runCatching{PairingProtocol.parseQr(code,System.currentTimeMillis()/1000)}.isFailure)
        val packages=EmbeddedModulePackage(context,SignedFeatureSpec.SKY_ISLAND)
        fun bytes(n:String)=i.context.assets.open("sky-island/$n").use{it.readBytes()}
        fun field(o:Any,n:String)=o.javaClass.getDeclaredField(n).apply{isAccessible=true}.get(o)
        suspend fun waitFor(check:()->Boolean){withTimeout(15000){while(!withContext(Dispatchers.Main){check()})delay(50)}}
        var page:GamesActivity?=null;var host:Activity?=null
        try {
            // A mismatched pin must fail before game input, independent from device trust.
            val wrong=GameRoomClient();wrong.select(address.copy(pin=if(address.pin[0]=='0')"1"+address.pin.drop(1)else"0"+address.pin.drop(1)));wrong.open()
            withTimeout(7000){wrong.state.first{it.phase=="stopped"}};assertTrue(wrong.state.value.reply.isEmpty());wrong.forget()
            packages.uninstall();packages.install(bytes("latest.json"),bytes("latest.json.sig"),bytes("payload.apk"))
            page=i.startActivitySync(Intent(context,GamesActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as GamesActivity
            withContext(Dispatchers.Main){page!!.joinRoomCode("{\"v\":1}")};assertFalse(runtime.gameRoom.selected)
            withContext(Dispatchers.Main){page!!.joinRoomCode(code)}
            waitFor {host=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).firstOrNull{it is EmbeddedGameActivity};host?.let{field(it,"module")}?.let{field(it,"core")}!=null}
            withTimeout(12000){runtime.gameRoom.state.first{it.phase=="ready"&&runCatching{JSONObject(it.reply).optInt("seq")>0}.getOrDefault(false)}}
            val reply=JSONObject(runtime.gameRoom.state.value.reply);assertEquals("waiting",reply.getString("phase"));assertEquals(100,reply.getInt("hp"))
            assertTrue(reply.getBoolean("dropSupported"))
            assertEquals(5,reply.getInt("lives"));assertEquals("rifle",reply.getString("weapon"));assertEquals("步枪",reply.getString("weaponLabel"))
            val module=field(host!!,"module")!!
            waitFor {field(module,"allowDrop")==true}
            val pad=field(module,"pad") as android.view.View
            val before=JSONObject(runtime.gameRoom.state.value.reply).getInt("seq")
            withContext(Dispatchers.Main){
                val x=pad.width*.17f;val y=pad.height*.54f;val r=minOf(pad.width*.115f,pad.height*.29f)
                for((action,py) in listOf(android.view.MotionEvent.ACTION_DOWN to y,android.view.MotionEvent.ACTION_MOVE to y+r*.8f,android.view.MotionEvent.ACTION_UP to y+r*.8f)){
                    val event=android.view.MotionEvent.obtain(0,1,action,x,py,0)
                    try{pad.onTouchEvent(event)}finally{event.recycle()}
                }
            }
            withTimeout(12000){runtime.gameRoom.state.first{runCatching{JSONObject(it.reply).optInt("seq")>before+1}.getOrDefault(false)}}
            assertEquals(1,(field(pad,"drop") as Number).toInt())
            assertEquals(devices,runtime.controller.state.value.devices);assertEquals(connected,runtime.controller.state.value.connectedId)
            assertTrue(runtime.games.state.value.id.isEmpty())
            val owners=field(runtime,"foregroundOwners") as Set<*>
            assertFalse(owners.any{it is GameBridgeService})
            withContext(Dispatchers.Main){host!!.moveTaskToBack(true)}
            waitFor{runtime.gameRoom.state.value.id.isEmpty()&&field(field(host!!,"module")!!,"bound")==false}
            assertEquals(devices,runtime.controller.state.value.devices);assertEquals(connected,runtime.controller.state.value.connectedId)
        } finally {
            withContext(Dispatchers.Main){host?.finish();page?.finish();EmbeddedGameActivity.stopActive();runtime.gameRoom.forget()};packages.uninstall()
        }
    }
}
