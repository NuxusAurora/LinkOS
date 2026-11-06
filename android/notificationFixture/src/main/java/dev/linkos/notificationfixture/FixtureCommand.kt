package dev.linkos.notificationfixture
import android.app.*
import android.content.*

/** Standalone emulator-only publisher; never bundled with LinkOS or installed on
 * user phones. Uses its own real Android UID and original notification actions. */
class FixtureCommand:BroadcastReceiver(){
    override fun onReceive(context:Context,intent:Intent){
        val manager=context.getSystemService(NotificationManager::class.java)
        if(intent.getStringExtra("command")=="cancel"){manager.cancel(821);return}
        manager.createNotificationChannel(NotificationChannel("fixture","通知验收",NotificationManager.IMPORTANCE_DEFAULT))
        fun pending(code:Int,op:String,mutable:Boolean)=PendingIntent.getBroadcast(context,code,Intent(context,FixtureAction::class.java).putExtra("operation",op),PendingIntent.FLAG_UPDATE_CURRENT or if(mutable)PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE)
        val reply=Notification.Action.Builder(null,"回复",pending(1,"reply",true)).addRemoteInput(RemoteInput.Builder("reply").setAllowFreeFormInput(true).build()).build()
        val button=Notification.Action.Builder(null,"标为已读",pending(2,"button",false)).build()
        val mode=intent.getStringExtra("mode").orEmpty()
        val builder=Notification.Builder(context,"fixture").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(intent.getStringExtra("title")?:"Fixture notice")
            .setContentText(intent.getStringExtra("text")?:"Fixture body").setDeleteIntent(pending(3,"dismissed",false))
        when(mode){
            "open"->builder.setContentIntent(PendingIntent.getActivity(context,4,Intent(context,FixtureConversationActivity::class.java),PendingIntent.FLAG_IMMUTABLE))
            "wearable"->builder.addAction(button).extend(Notification.WearableExtender().addAction(reply))
            else->builder.addAction(reply).addAction(button)
        }
        manager.notify(821,builder.build())
    }
}
class FixtureAction:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent){
    val value=RemoteInput.getResultsFromIntent(intent)?.getCharSequence("reply")?.toString()?:intent.getStringExtra("operation").orEmpty()
    context.sendBroadcast(Intent("dev.linkos.test.NOTIFICATION_RESULT").setPackage("dev.linkos.app").putExtra("value",value))
}}
class FixtureConversationActivity:Activity(){override fun onCreate(state:android.os.Bundle?){
    super.onCreate(state)
    setContentView(android.widget.TextView(this).apply {text="Notification conversation fixture";textSize=24f})
}
override fun onResume(){
    super.onResume()
    sendBroadcast(Intent("dev.linkos.test.NOTIFICATION_RESULT").setPackage("dev.linkos.app").putExtra("value","opened"))
}}
