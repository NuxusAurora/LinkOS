package dev.linkos.app.games
import android.app.Activity
import android.content.Intent
import android.view.*
import android.widget.Button
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import dev.linkos.app.LinkApplication
import dev.linkos.app.modules.*
import dev.linkos.core.PairingProtocol
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Actual isolated EXE UI QR, pinned TLS, downloaded controller and independent game process. */
@RunWith(AndroidJUnit4::class)class GameSessionDeviceTest{
 @Test fun actual_controller_inputs_reach_desktop_arena_and_close_owned_player()=runBlocking{
  val i=InstrumentationRegistry.getInstrumentation();val context=i.targetContext
  val runtime=(context.applicationContext as LinkApplication).runtime
  val file=File(context.filesDir,"game-qr.png");val bitmap=android.graphics.BitmapFactory.decodeFile(file.absolutePath)
  val pixels=IntArray(bitmap.width*bitmap.height);bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
  val qr=com.google.zxing.qrcode.QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width,bitmap.height,pixels)))).text
  bitmap.recycle();file.delete();val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
  val packages=EmbeddedModulePackage(context,SignedFeatureSpec.SKY_ISLAND)
  fun bytes(n:String)=i.context.assets.open("sky-island/$n").use{it.readBytes()}
  fun field(o:Any,n:String)=o.javaClass.getDeclaredField(n).apply{isAccessible=true}.get(o)
  suspend fun waitFor(check:()->Boolean){withTimeout(15000){while(true){val ok=withContext(Dispatchers.Main){check()};if(ok)return@withTimeout;delay(50)}}}
  fun buttons(v:View):List<Button> = (if(v is Button)listOf(v)else emptyList())+(if(v is ViewGroup)(0 until v.childCount).flatMap{buttons(v.getChildAt(it))}else emptyList())
  var main:Activity?=null;var host:Activity?=null
  try{
   main=i.startActivitySync(Intent(context,dev.linkos.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
   withTimeout(5000){runtime.controller.state.first{it.loaded}};check(runtime.controller.state.value.devices.none{it.deviceId==target.serverId}){"Use a fresh isolated EXE identity"}
   withContext(Dispatchers.Main){runtime.controller.pair(qr)}
   withTimeout(25000){runtime.controller.state.first{it.connectedId==target.serverId}}
   withTimeout(10000){runtime.games.state.first{it.connected&&it.available}}
   packages.uninstall();packages.install(bytes("latest.json"),bytes("latest.json.sig"),bytes("payload.apk"))
   host=i.startActivitySync(Intent(context,EmbeddedGameActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
   waitFor{field(host!!,"module")?.let{field(it,"core")}!=null}
   withContext(Dispatchers.Main){buttons(host!!.findViewById(android.R.id.content)).single{it.text=="加入"}.performClick()}
   withTimeout(10000){runtime.games.state.first{it.phase=="ready"&&runCatching{JSONObject(it.reply).optInt("seq")>0}.getOrDefault(false)}}
   val value=field(host!!,"module")!!;val pad=field(value,"pad")!!
   withContext(Dispatchers.Main){assertTrue(host!!.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_VOLUME_UP)));assertTrue(host!!.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_VOLUME_UP)))}
   val snapshot=JSONObject(pad.javaClass.getMethod("packet",Int::class.javaPrimitiveType,Int::class.javaPrimitiveType).invoke(pad,1,1) as String)
   assertEquals(1,snapshot.getInt("firePress"));assertFalse(snapshot.getBoolean("fire"))
   val originalControlId=runtime.games.state.value.id
   withContext(Dispatchers.Main){buttons(host!!.findViewById(android.R.id.content)).single{it.text=="1队"}.performClick()}
   withTimeout(10000){runtime.games.state.first{runCatching{JSONObject(it.reply).optInt("team")==2}.getOrDefault(false)}}
   assertEquals(originalControlId,runtime.games.state.value.id)
   val before=JSONObject(runtime.games.state.value.reply).getInt("seq")
   withTimeout(10000){runtime.games.state.first{runCatching{JSONObject(it.reply).optInt("seq")>before}.getOrDefault(false)}}
   val reply=JSONObject(runtime.games.state.value.reply);assertEquals(1,reply.getInt("player"));assertEquals(100,reply.getInt("hp"));assertEquals("waiting",reply.getString("phase"));assertEquals(2,reply.getInt("team"))
   File(context.filesDir,"game-session-report.json").writeText("""{"phase":"passed","seq":${reply.getInt("seq")},"player":1}""")
   withContext(Dispatchers.Main){host!!.moveTaskToBack(true)};waitFor{runtime.games.state.value.id.isEmpty()&&field(value,"bound")==false}
  }finally{withContext(Dispatchers.Main){host?.finish();EmbeddedGameActivity.stopActive();runtime.games.close();runtime.controller.remove(target.serverId);runtime.controller.disconnect();main?.finish()};packages.uninstall()}
 }
}
