package dev.linkos.app.pairing

import android.content.SharedPreferences
import dev.linkos.core.PairingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Only observed online-to-offline transitions are recorded. Pairing/last-seen times are unrelated. */
internal class DeviceDisconnectTimes(
    scope: CoroutineScope, states: StateFlow<PairingState>, preferences: SharedPreferences,
    now: () -> Long = { System.currentTimeMillis() / 1000 }
) {
    private val mutable=MutableStateFlow(preferences.all.mapNotNull { (id,value) ->
        (value as? Long)?.let { id to it }
    }.toMap())
    val state=mutable.asStateFlow()
    private val phones=MutableStateFlow(preferences.getStringSet("mobile-devices",emptySet()).orEmpty().toSet())
    val mobileDevices=phones.asStateFlow()

    init {
        scope.launch {
            var prior=emptySet<String>()
            states.collect { snapshot ->
                if(!snapshot.loaded)return@collect
                val online=snapshot.onlineIds
                val known=snapshot.devices.mapTo(HashSet()) {it.deviceId}
                val mobile=(phones.value.intersect(known)-online)+online.filter(snapshot::isMobile)
                if(mobile!=phones.value){
                    preferences.edit().putStringSet("mobile-devices",mobile).apply()
                    phones.value=mobile
                }
                val updated=mutable.value.filterKeys {it in known && it !in online}.toMutableMap()
                for(id in prior-online)if(id in known)updated[id]=now()
                prior=online
                if(updated!=mutable.value) {
                    val edit=preferences.edit()
                    (mutable.value.keys-updated.keys).forEach {edit.remove(it)}
                    updated.forEach { (id,time)->if(mutable.value[id]!=time)edit.putLong(id,time) }
                    edit.apply()
                    mutable.value=updated
                }
            }
        }
    }
}
