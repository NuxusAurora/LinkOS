package dev.linkos.app.update
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.core.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
@RunWith(AndroidJUnit4::class)
class PackageDeltaDeviceTest {
 @Suppress("DEPRECATION") @Test fun rebuildActualApkAndVerifyOriginalSignerSet() {
  val context=InstrumentationRegistry.getInstrumentation().targetContext;val root=File(context.getExternalFilesDir(null),"release-delta")
  val offer=DeltaOffer.parse(File(root,"delta.json").readText());val base=File(root,"base.apk");val patch=File(root,"from-${offer.baseVersion}.ldp");val output=File(root,"rebuilt.apk");output.delete()
  try {
   BinaryDelta.apply(base,patch,output,offer);assertEquals(offer.targetSha,BinaryDelta.sha(output))
   val flags=PackageManager.GET_SIGNING_CERTIFICATES;val old=context.packageManager.getPackageArchiveInfo(base.absolutePath,flags)!!;val next=context.packageManager.getPackageArchiveInfo(output.absolutePath,flags)!!
   val signers={p:android.content.pm.PackageInfo->p.signingInfo?.apkContentsSigners?.map{it.toCharsString()}?.toSet().orEmpty()}
   assertTrue(AppUpdateOffer(next.longVersionCode,offer.targetVersion,offer.targetSize,offer.targetSha).accepts(next.packageName,next.longVersionCode,next.versionName,signers(next),old.longVersionCode,signers(old)))
   val installed=context.packageManager.getPackageInfo(context.packageName,0)
   assertEquals(installed.versionName,next.versionName);assertEquals(installed.longVersionCode,next.longVersionCode)
   output.delete();val changed=offer.copy(targetSha="0".repeat(64));assertTrue(runCatching{BinaryDelta.apply(base,patch,output,changed)}.isFailure);assertFalse(output.exists())
  }finally{output.delete()}
 }
}
