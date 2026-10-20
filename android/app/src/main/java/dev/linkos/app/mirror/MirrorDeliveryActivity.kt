package dev.linkos.app.mirror

import android.app.Activity
import android.content.*
import android.net.Uri
import android.os.Bundle
import dev.linkos.app.LinkApplication

/** A notification tap is explicit user interaction; remote messages cannot launch arbitrary intents. */
class MirrorDeliveryActivity:Activity() {
    override fun onCreate(state:Bundle?){super.onCreate(state)
        val runtime=(application as LinkApplication).runtime
        val rows=intent.getParcelableArrayListExtra<Uri>("uris")?:arrayListOf()
        if(state==null && runtime.mirror.current(intent.getStringExtra("mirror")?:"") && rows.size in 1..20 && rows.all {it.authority=="media"})runCatching {
            val send=Intent(if(rows.size==1)Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).setType(intent.getStringExtra("mime")?:"*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if(rows.size==1)send.putExtra(Intent.EXTRA_STREAM,rows.first())else send.putParcelableArrayListExtra(Intent.EXTRA_STREAM,rows)
            send.clipData=ClipData.newUri(contentResolver,"LinkOS",rows.first()).apply {rows.drop(1).forEach {addItem(ClipData.Item(it))}}
            startActivity(Intent.createChooser(send,"选择应用"))
        };finish()
    }
}
