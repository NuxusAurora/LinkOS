package dev.linkos.app.clipboard;
import android.app.Activity;
import android.content.ClipboardManager;
import android.os.Bundle;
import android.widget.TextView;
import java.security.MessageDigest;
/** Independent APK/UID. Proves the system clipboard grants real URI read access. */
public final class ClipboardPasteActivity extends Activity {
    private TextView text;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);text=new TextView(this);text.setTextSize(18);text.setPadding(24,64,24,24);setContentView(text);
    }
    @Override public void onResume(){
        super.onResume();
        getWindow().getDecorView().postDelayed(()->{
            try{
                var clip=getSystemService(ClipboardManager.class).getPrimaryClip();
                if(clip==null||clip.getItemCount()!=1)throw new IllegalStateException("missing clip");
                var uri=clip.getItemAt(0).getUri();var digest=MessageDigest.getInstance("SHA-256");
                try(var input=getContentResolver().openInputStream(uri)){byte[] buffer=new byte[65536];int n;while((n=input.read(buffer))>=0){if(n>0)digest.update(buffer,0,n);}}
                StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format("%02x",b));
                text.setText("media-paste:"+getContentResolver().getType(uri)+":"+hex);
            }catch(Exception error){text.setText("media-paste-failed:"+error.getClass().getSimpleName());}
        },500);
    }
}
