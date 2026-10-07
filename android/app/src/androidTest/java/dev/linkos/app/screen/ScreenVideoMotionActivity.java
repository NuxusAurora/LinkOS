package dev.linkos.app.screen;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/** Independent test APK process: uses only Android classes, not target-app Kotlin dependencies. */
public class ScreenVideoMotionActivity extends Activity {
    private boolean running;
    private View scene;
    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        scene=new View(this) {
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            final long initialTick=SystemClock.elapsedRealtime()/16;
            @Override protected void onDraw(Canvas canvas) {
                canvas.drawColor(Color.rgb(245,245,247));
                long tick=getIntent().getBooleanExtra("still",false)?initialTick:SystemClock.elapsedRealtime()/16;
                float y=(tick*11%(Math.max(1,getHeight())+240))-240;
                for(int row=0;row<=8;row++) {
                    paint.setColor(Color.rgb(20+row*20,100,210-row*10));
                    canvas.drawRect(36,y+row*170,getWidth()-36,y+row*170+120,paint);
                }
                paint.setColor(Color.BLACK);paint.setTextSize(48);
                canvas.drawText("LinkOS motion test",40,100,paint);
                canvas.drawText("Frame "+tick,40,160,paint);
                if(running && !getIntent().getBooleanExtra("still",false))postInvalidateOnAnimation();
            }
        };
        scene.setContentDescription("LinkOS real motion test");setContentView(scene);
    }
    @Override protected void onResume(){super.onResume();running=true;scene.invalidate();}
    @Override protected void onPause(){running=false;super.onPause();}
}
