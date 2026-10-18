package dev.linkos.core

/** Event-based decisions only. Does not own a socket, platform capture or UI. */
class AutomaticAudioPolicy {
    enum class Action { NONE, PHONE_HEADPHONES, COMPUTER_CONSENT }
    private var event=""
    private var attempted=false
    fun reset(){event="";attempted=false}
    fun decide(state:AudioShareState,headphone:Int,enabled:Boolean,captureBusy:Boolean):Action {
        val next=if(state.peer!=null && state.wifi && state.automatic && state.route.isNotEmpty())"${state.peer}|${state.route}|$headphone" else ""
        if(next!=event){event=next;attempted=false}
        if(next.isEmpty())return Action.NONE
        if(state.active || !enabled){attempted=true;return Action.NONE}
        if(attempted)return Action.NONE
        if(headphone>=0 && state.computerCapture){attempted=true;return Action.PHONE_HEADPHONES}
        if(headphone<0 && state.computerHeadphones && !captureBusy){attempted=true;return Action.COMPUTER_CONSENT}
        return Action.NONE
    }
}
