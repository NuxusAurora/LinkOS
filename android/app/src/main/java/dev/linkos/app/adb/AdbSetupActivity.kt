package dev.linkos.app.adb

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.linkos.app.LinkApplication
import dev.linkos.app.ui.PhoneHeader
import dev.linkos.app.ui.PhoneTheme

class AdbSetupActivity:ComponentActivity() {
    private var info by mutableStateOf(WirelessAdbInfo())
    private var error by mutableStateOf("")
    private fun refresh(){info=WirelessAdbPlatform.read(this);error=""}
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PhoneTheme {
                Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                        PhoneHeader("ADB",back=::finish)
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(bottom=24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                            Text("Wi-Fi IP",style=MaterialTheme.typography.titleMedium)
                            if(info.addresses.isNotEmpty())SelectionContainer {
                                Text(info.addresses.joinToString("\n"),style=MaterialTheme.typography.headlineSmall)
                            }
                            Text(info.status,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            if(error.isNotEmpty())Text(error,color=MaterialTheme.colorScheme.error)
                            OutlinedButton(onClick=::refresh,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("刷新地址")}
                            Button(onClick={
                                when(WirelessAdbPlatform.open(this@AdbSetupActivity,::startActivity)) {
                                    AdbSettingsDestination.Wireless->error=""
                                    AdbSettingsDestination.Developer->Toast.makeText(this@AdbSetupActivity,"在开发者选项中选择无线调试",Toast.LENGTH_LONG).show()
                                    AdbSettingsDestination.Settings->Toast.makeText(this@AdbSetupActivity,"请先开启开发者选项，再选择无线调试",Toast.LENGTH_LONG).show()
                                    AdbSettingsDestination.Unavailable->error="无法打开系统设置"
                                }
                            },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("打开无线调试")}
                        }
                    }
                }
            }
        }
    }
    override fun onStart(){super.onStart();(application as LinkApplication).runtime.foregroundStarted(this,true)}
    override fun onResume(){super.onResume();refresh()}
    override fun onStop(){(application as LinkApplication).runtime.foregroundStarted(this,false);super.onStop()}
    override fun onDestroy(){(application as LinkApplication).runtime.foregroundStarted(this,false);super.onDestroy()}
}
