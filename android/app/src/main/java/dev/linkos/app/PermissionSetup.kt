package dev.linkos.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/** Requests the permissions used by LinkOS, without enabling capture or OTP features. */
class PermissionSetup(private val activity:ComponentActivity,private val done:()->Unit={}) {
    var busy=false;private set
    private val prefs by lazy {activity.getSharedPreferences("linkos-permission-setup",0)}
    private val overlay=activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {complete()}
    private val storage=activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {requestOverlay()}
    private val runtime=activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {requestStorage()}
    fun once() {if(!prefs.getBoolean("offered",false))request()}
    fun request() {
        if(busy)return
        busy=true
        prefs.edit().putBoolean("offered",true).apply()
        val needed=listOf(Manifest.permission.CAMERA,Manifest.permission.RECORD_AUDIO,Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.RECEIVE_SMS)+
            if(Build.VERSION.SDK_INT>=33)listOf(Manifest.permission.POST_NOTIFICATIONS)else emptyList()
        val missing=needed.filter {activity.checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED}
        if(missing.isEmpty())requestStorage()else runtime.launch(missing.toTypedArray())
    }
    private fun requestStorage() {
        if(Environment.isExternalStorageManager()){requestOverlay();return}
        val intent=Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:${activity.packageName}"))
        try {storage.launch(intent)}catch(_:android.content.ActivityNotFoundException){
            try {storage.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))}catch(_:android.content.ActivityNotFoundException){requestOverlay()}
        }
    }
    private fun requestOverlay() {
        if(!Settings.canDrawOverlays(activity))try {overlay.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:${activity.packageName}")))}catch(_:android.content.ActivityNotFoundException){complete()}else complete()
    }
    private fun complete(){busy=false;done()}
}
