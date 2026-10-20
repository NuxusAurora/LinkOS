package dev.linkos.app.mirror;
import android.app.Activity;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;

/** A separate test-APK UID supplies capturable media and receives real URI grants. */
public class MirrorSourceActivity extends Activity {
    volatile boolean running; AudioTrack audio; Thread sound; EditText editor; TextView target;
    int downs,moves,ups,contentBytes; boolean writeDenied;
    @Override public void onCreate(Bundle state){super.onCreate(state);
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(1);layout.setPadding(24,120,24,24);
        editor=new EditText(this){@Override public InputConnection onCreateInputConnection(EditorInfo info){
            InputConnection base=super.onCreateInputConnection(info);info.contentMimeTypes=new String[]{"image/png"};
            return new InputConnectionWrapper(base,false){@Override public boolean commitContent(InputContentInfo value,int flags,Bundle options){
                try {value.requestPermission();try(java.io.InputStream stream=getContentResolver().openInputStream(value.getContentUri())){contentBytes=stream.readAllBytes().length;}
                    try(android.os.ParcelFileDescriptor ignored=getContentResolver().openFileDescriptor(value.getContentUri(),"w")){writeDenied=false;}catch(Exception expected){writeDenied=true;}
                    target.setContentDescription("mirror-content:"+contentBytes+":"+writeDenied);return true;
                }catch(Exception e){target.setContentDescription("mirror-content-error");return false;}finally{value.releasePermission();}
            }};
        }};editor.setHint("Mirror source editor");editor.setMinLines(3);layout.addView(editor);
        target=new TextView(this);target.setText("Mirror pointer target");target.setTextSize(24);target.setMinHeight(350);target.setBackgroundColor(Color.LTGRAY);
        target.setOnTouchListener((v,e)->{if(e.getActionMasked()==0)downs++;else if(e.getActionMasked()==2)moves++;else if(e.getActionMasked()==1)ups++;target.setText("Touch "+downs+"/"+moves+"/"+ups);return true;});layout.addView(target);
        View pulse=new View(this){Paint paint=new Paint();@Override protected void onDraw(Canvas c){long at=audio==null?0:audio.getPlaybackHeadPosition();c.drawColor((at/24000)%2==0?Color.BLUE:Color.WHITE);paint.setColor(Color.RED);c.drawRect((at/48)%Math.max(1,getWidth()),0,(at/48)%Math.max(1,getWidth())+60,getHeight(),paint);if(running)postInvalidateOnAnimation();}};
        layout.addView(pulse,new LinearLayout.LayoutParams(-1,220));setContentView(layout);editor.requestFocus();editor.postDelayed(()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(editor,InputMethodManager.SHOW_IMPLICIT),300);
        audio=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_ALL).build()).setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()).setBufferSizeInBytes(19200).setTransferMode(AudioTrack.MODE_STREAM).build();
        audio.play();running=true;sound=new Thread(()->{short[] samples=new short[3840];long frame=0;while(running){for(int n=0;n<samples.length;n+=2){short v=(short)(Math.sin(2*Math.PI*440*frame/48000)*64);samples[n]=samples[n+1]=v;frame++;}if(audio.write(samples,0,samples.length)<0)break;}});sound.start();pulse.invalidate();
    }
    @Override protected void onDestroy(){running=false;if(audio!=null){audio.stop();try{sound.join(1000);}catch(InterruptedException e){Thread.currentThread().interrupt();}audio.release();audio=null;}super.onDestroy();}
}
