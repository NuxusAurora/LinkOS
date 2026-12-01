package dev.linkos.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.journeyapps.barcodescanner.BarcodeEncoder

@Composable fun PeerPairingDialog(qr:String,onDismiss:()->Unit,bluetoothHint:String?=null,rotating:Boolean=bluetoothHint!=null) {
    // Keep credentials out of SavedState and never persist or log the bitmap.
    val bitmap=remember(qr){runCatching {BarcodeEncoder().encodeBitmap(qr,BarcodeFormat.QR_CODE,640,640,mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")).asImageBitmap()}.getOrNull()}
    val configuration=LocalConfiguration.current
    val side=minOf(configuration.screenWidthDp-96,configuration.screenHeightDp-212,320).coerceAtLeast(96).dp
    AlertDialog(onDismissRequest=onDismiss,title={Text("绑定另一台安卓设备")},
        text={Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(bitmap!=null)Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){Image(bitmap,"LinkOS 绑定二维码",Modifier.size(side).background(Color.White).padding(8.dp))}
            else Text("二维码生成失败，请重试",color=MaterialTheme.colorScheme.error)
            bluetoothHint?.let { Text(it) }
            Text(if (rotating) "二维码每 2 分钟自动更新" else "等待扫码 · 2 分钟内有效",
                style=MaterialTheme.typography.bodyMedium)
        }},confirmButton={TextButton(onClick=onDismiss){Text("关闭")}})
}
