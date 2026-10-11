package dev.linkos.app.screen;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;

/** Real dynamic pixels and real system consent, present only in the opt-in test APK. */
public class VideoProbeActivity extends Activity {
    private boolean running;
    private View scene;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        int port=getIntent().getIntExtra("port",0);
        String token=getIntent().getStringExtra("token");
        if(port<1024 || port>65535 || token==null || !token.matches("[a-f0-9]{64}")) { finish(); return; }
        scene=new View(this) {
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            final long start=SystemClock.elapsedRealtime();
            @Override protected void onDraw(Canvas canvas) {
                long elapsed=SystemClock.elapsedRealtime()-start;
                int width=getWidth(),height=getHeight();
                canvas.drawColor(Color.rgb(20,28,38));
                for(int row=0;row<10;row++) {
                    paint.setColor(Color.rgb(30+row*18,170-row*9,200-row*7));
                    float x=((elapsed*(0.11f+row*0.01f)+row*70)%(width+240))-120;
                    canvas.drawRect(x,height*(0.15f+row*0.07f),x+width*0.3f,height*(0.20f+row*0.07f),paint);
                }
                // A visible changing counter and binary cells make repeated images observable.
                paint.setColor(Color.WHITE);paint.setTextSize(42);
                canvas.drawText("LinkOS AVC capability probe",28,80,paint);
                canvas.drawText("System capture / "+elapsed+" ms",28,140,paint);
                long frame=elapsed/33;
                for(int bit=0;bit<12;bit++) {
                    paint.setColor(((frame>>bit)&1)==1?Color.WHITE:Color.BLACK);
                    canvas.drawRect(bit*width/12f,height*0.90f,(bit+1)*width/12f,height*0.98f,paint);
                }
                if(running)postInvalidateOnAnimation();
            }
        };
        setContentView(scene);
        startActivityForResult(getSystemService(MediaProjectionManager.class)
            .createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay()),41);
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=41)return;
        if(result!=RESULT_OK || data==null) { finish(); return; }
        Intent service=new Intent(this,VideoProbeService.class)
            .putExtra("consent",data).putExtra("port",getIntent().getIntExtra("port",0))
            .putExtra("token",getIntent().getStringExtra("token"))
            .putExtra("seconds",getIntent().getIntExtra("seconds",20));
        startForegroundService(service);
    }
    @Override protected void onResume() { super.onResume();running=true;if(scene!=null)scene.invalidate(); }
    @Override protected void onPause() { running=false;super.onPause(); }
}
