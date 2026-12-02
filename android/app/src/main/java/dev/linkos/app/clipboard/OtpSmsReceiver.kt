package dev.linkos.app.clipboard

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import dev.linkos.app.LinkApplication

/** Protected system SMS broadcast; no inbox query and no externally injectable code intent. */
class OtpSmsReceiver:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        if(intent.action!=Telephony.Sms.Intents.SMS_RECEIVED_ACTION)return
        if(ContextCompat.checkSelfPermission(context,Manifest.permission.RECEIVE_SMS)!=PackageManager.PERMISSION_GRANTED)return
        val runtime=(context.applicationContext as LinkApplication).runtime
        if(!runtime.otpEnabled.value || !runtime.clipboard.directReady())return
        val parts=runCatching {Telephony.Sms.Intents.getMessagesFromIntent(intent).toList()}.getOrNull()?:return
        if(parts.isEmpty() || parts.size>16 || parts.map {it.originatingAddress}.distinct().size!=1)return
        // SMSC timestamps describe the sender/carrier clock, not local delivery.
        // The protected SMS_RECEIVED broadcast is the new-delivery boundary;
        // rejecting it by that timestamp loses legitimate codes on clock skew.
        runtime.clipboard.otp(parts.joinToString("") {it.messageBody.orEmpty()})
    }
}
