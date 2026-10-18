package dev.linkos.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/** Requests only the capability explicitly chosen by the user. Never starts a feature. */
class PermissionSetup(private val activity:ComponentActivity,private val done:()->Unit={}) {
    var busy=false;private set
    private val settings=activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {complete()}
    private val runtime=activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {complete()}
    fun requestCapture()=requestRuntime(listOf(Manifest.permission.CAMERA,Manifest.permission.RECORD_AUDIO))
    fun requestSms()=requestRuntime(listOf(Manifest.permission.RECEIVE_SMS))
    private fun requestRuntime(permissions:List<String>) {
        if(busy)return
        val missing=permissions.filter {activity.checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED}
        if(missing.isEmpty()){done();return}
        busy=true;runtime.launch(missing.toTypedArray())
    }
    fun requestStorage() {
        if(busy)return
        if(Environment.isExternalStorageManager()){done();return}
        val intent=Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:${activity.packageName}"))
        open(intent)
    }
    fun requestOverlay() {
        if(busy)return
        if(Settings.canDrawOverlays(activity)){done();return}
        open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:${activity.packageName}")))
    }
    private fun open(intent:Intent) {
        busy=true
        try {settings.launch(intent)}catch(_:android.content.ActivityNotFoundException){
            try {settings.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:${activity.packageName}")))}catch(_:android.content.ActivityNotFoundException){complete()}
        }
    }
    private fun complete(){busy=false;done()}
}
