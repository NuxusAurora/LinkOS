package dev.linkos.app.notifications

import android.app.Notification

/** Only original, locally held PendingIntents. Labels never grant authority. */
internal object PhoneNotificationActions {
    data class Choice(val action:Notification.Action,val open:Boolean=false) {
        val reply get()=action.remoteInputs?.singleOrNull()?.allowFreeFormInput==true
    }
    fun select(n:Notification,allowOpen:Boolean):List<Choice> {
        val native=n.actions.orEmpty().toList()
        val wearable=runCatching {Notification.WearableExtender(n).actions}.getOrDefault(emptyList())
        val actions=(native+wearable).filter {a->
            a.actionIntent!=null && !a.title.isNullOrBlank() &&
                (a.remoteInputs.isNullOrEmpty() || a.remoteInputs.size==1 && a.remoteInputs[0].allowFreeFormInput)
        }.distinctBy {it.actionIntent to it.remoteInputs.orEmpty().map {r->r.resultKey}}
            .map {Choice(it)}.sortedBy {when {PhoneCallNotice.isControl(n,it.action.actionIntent)->0;it.reply->1;else->2}}
        // Keep direct reply ahead of the three-slot limit. Content opening is a
        // fallback, never a synthetic reply or an arbitrary package/Intent command.
        val open=if(allowOpen && actions.none {it.reply} && n.contentIntent?.isActivity==true && n.category!=Notification.CATEGORY_CALL)
            Choice(Notification.Action.Builder(null,"打开并投屏",n.contentIntent).build(),open=true) else null
        return (listOfNotNull(open)+actions).take(3)
    }
    fun signature(n:Notification):String = buildString {
        append(n.contentIntent?.hashCode())
        for(a in n.actions.orEmpty().toList()+runCatching {Notification.WearableExtender(n).actions}.getOrDefault(emptyList())) {
            append('|');append(a.title);append(':');append(a.actionIntent?.hashCode())
            for(r in a.remoteInputs.orEmpty()){append(':');append(r.resultKey);append(':');append(r.allowFreeFormInput);append(':');append(r.choices?.contentToString())}
        }
    }
}
