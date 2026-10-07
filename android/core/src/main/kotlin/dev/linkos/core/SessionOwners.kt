package dev.linkos.core

import kotlinx.coroutines.*

/** Serialized by its caller. Owners are concrete activity/service instances.
 * A short handoff allows Android's old onStop -> new onStart ordering.
 * Explicit user disconnect remains the controller's immediate command.
 */
class SessionOwners(private val scope:CoroutineScope,private val handoffMs:Long=250,private val changed:(Boolean)->Unit) {
    private val owners=mutableSetOf<Any>()
    private var closing:Job?=null
    private var active=false
    fun set(owner:Any,present:Boolean) {
        if(present) {
            owners.add(owner);closing?.cancel();closing=null
            if(!active){active=true;changed(true)}
        } else {
            if(!owners.remove(owner) || owners.isNotEmpty())return
            closing?.cancel()
            closing=scope.launch {delay(handoffMs);if(owners.isEmpty() && active){active=false;changed(false)}}
        }
    }
}
