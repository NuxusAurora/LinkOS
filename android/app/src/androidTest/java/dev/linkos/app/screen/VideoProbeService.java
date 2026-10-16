package dev.linkos.app.screen;

import android.app.*;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.util.Log;
import android.view.Surface;
import android.view.WindowManager;
import java.io.DataOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

/** Single-use projection, bounded output, local ADB-reverse probe; not a production transport. */
public class VideoProbeService extends Service {
    private final HandlerThread worker=new HandlerThread("linkos-avc-probe");
    private Handler handler;
    private MediaProjection projection;
    private VirtualDisplay display;
    private MediaCodec encoder;
    private Surface surface;
    private Socket socket;
    private DataOutputStream wire;
    private boolean stopped,started;
    private int width,height,generation;
    private long frames,bytes,keys,startNs,lastPts=-1,deadlineNs;
    private final MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
    @Override public void onCreate() { super.onCreate();worker.start();handler=new Handler(worker.getLooper()); }
    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public int onStartCommand(Intent intent,int flags,int startId) {
        if(started)return START_NOT_STICKY;
        started=true;
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("avc-probe","AVC test capture",NotificationManager.IMPORTANCE_LOW));
        Notification notice=new Notification.Builder(this,"avc-probe").setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("LinkOS test: sharing screen").setContentText("Temporary codec capability measurement")
            .setOngoing(true).build();
        startForeground(7411,notice,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        handler.post(()->begin(intent));
        return START_NOT_STICKY;
    }
    private void begin(Intent intent) {
        try {
            int port=intent.getIntExtra("port",0),seconds=intent.getIntExtra("seconds",20);
            String token=intent.getStringExtra("token");
            if(port<1024 || port>65535 || seconds<5 || seconds>660 || token==null || !token.matches("[a-f0-9]{64}"))throw new Exception("Invalid probe parameters");
            socket=new Socket();socket.setSendBufferSize(65536);socket.setTcpNoDelay(true);
            socket.connect(new InetSocketAddress("127.0.0.1",port),5000);
            wire=new DataOutputStream(socket.getOutputStream());
            json(0,new JSONObject().put("type","hello").put("token",token));
            Intent consent=intent.getParcelableExtra("consent",Intent.class);
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,consent);
            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { finish("system_stop"); }
                @Override public void onCapturedContentResize(int w,int h) { if(display!=null)resize(w,h); }
            },handler);
            android.graphics.Rect bounds=getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
            configure(bounds.width(),bounds.height());
            display=projection.createVirtualDisplay("LinkOS AVC probe",width,height,getResources().getConfiguration().densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,surface,null,handler);
            startNs=SystemClock.elapsedRealtimeNanos();deadlineNs=startNs+seconds*1_000_000_000L;
            handler.post(drain);
        } catch(Exception error) { fail(error); }
    }
    private int[] fit(int w,int h) {
        double scale=Math.min(1,Math.min(1280.0/Math.max(w,h),720.0/Math.min(w,h)));
        return new int[]{Math.max(16,((int)(w*scale)/16)*16),Math.max(16,((int)(h*scale)/16)*16)};
    }
    private void configure(int w,int h) throws Exception {
        int[] size=fit(w,h);width=size[0];height=size[1];generation++;lastPts=-1;
        MediaFormat format=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,width,height);
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
        format.setInteger(MediaFormat.KEY_BIT_RATE,4_000_000);
        format.setInteger(MediaFormat.KEY_FRAME_RATE,30);
        format.setFloat(MediaFormat.KEY_MAX_FPS_TO_ENCODER,30f);
        format.setInteger(MediaFormat.KEY_MAX_B_FRAMES,0);
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);
        format.setInteger(MediaFormat.KEY_PROFILE,MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline);
        format.setInteger(MediaFormat.KEY_LEVEL,MediaCodecInfo.CodecProfileLevel.AVCLevel31);
        encoder=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
        encoder.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);
        surface=encoder.createInputSurface();encoder.start();
    }
    private JSONArray array(ByteBuffer buffer) throws Exception {
        JSONArray result=new JSONArray();if(buffer==null)return result;
        ByteBuffer copy=buffer.duplicate();if(copy.remaining()>8192)throw new Exception("Oversized codec configuration");
        while(copy.hasRemaining())result.put(copy.get()&255);return result;
    }
    private void configuration() throws Exception {
        MediaFormat output=encoder.getOutputFormat();MediaCodecInfo codec=encoder.getCodecInfo();
        json(0,new JSONObject().put("type","config").put("generation",generation).put("width",width).put("height",height)
            .put("encoder",codec.getName()).put("hardwareAccelerated",codec.isHardwareAccelerated())
            .put("softwareOnly",codec.isSoftwareOnly()).put("configuredFps",30).put("bitrate",4_000_000)
            .put("maxBFrames",0).put("gopSeconds",1).put("maxInputFps",30)
            .put("format",output.toString()).put("csd0",array(output.getByteBuffer("csd-0")))
            .put("csd1",array(output.getByteBuffer("csd-1"))));
    }
    private final Runnable drain=new Runnable() { @Override public void run() {
        if(stopped)return;
        try {
            if(SystemClock.elapsedRealtimeNanos()>=deadlineNs) { finish("duration");return; }
            for(int attempt=0;attempt<8;attempt++) {
                int index=encoder.dequeueOutputBuffer(info,0);
                if(index==MediaCodec.INFO_TRY_AGAIN_LATER)break;
                if(index==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { configuration();continue; }
                if(index<0)continue;
                try {
                    if(info.size>0 && (info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0) {
                        if(info.size>1_048_576)throw new Exception("Encoded access unit exceeds probe budget");
                        if(info.presentationTimeUs<=lastPts)throw new Exception("Non-monotonic AVC timestamp");
                        lastPts=info.presentationTimeUs;
                        ByteBuffer output=encoder.getOutputBuffer(index).duplicate();output.position(info.offset);output.limit(info.offset+info.size);
                        byte[] data=new byte[info.size];output.get(data);
                        wire.writeInt(13+data.length);wire.writeByte(1);wire.writeInt(info.flags);wire.writeLong(info.presentationTimeUs);wire.write(data);wire.flush();
                        frames++;bytes+=data.length;if((info.flags&MediaCodec.BUFFER_FLAG_KEY_FRAME)!=0)keys++;
                    }
                } finally { encoder.releaseOutputBuffer(index,false); }
            }
            handler.postDelayed(this,3);
        } catch(Exception error) { fail(error); }
    }};
    private void json(int type,JSONObject value) throws Exception {
        byte[] data=value.toString().getBytes(StandardCharsets.UTF_8);
        if(data.length>16384)throw new Exception("Probe metadata too large");
        wire.writeInt(data.length+1);wire.writeByte(type);wire.write(data);wire.flush();
    }
    private void resize(int w,int h) {
        if(stopped || w<=0 || h<=0)return;
        int[] size=fit(w,h);if(width==size[0] && height==size[1])return;
        try { display.setSurface(null);releaseEncoder();configure(w,h);
            display.resize(width,height,getResources().getConfiguration().densityDpi);display.setSurface(surface);
        } catch(Exception error) { fail(error); }
    }
    private void fail(Exception error) {
        Log.e("LinkOSVideoProbe","Capability probe failed",error);
        try { if(wire!=null)json(3,new JSONObject().put("error",error.toString())); }catch(Exception ignored){}
        finish("error");
    }
    private void finish(String reason) {
        if(stopped)return;stopped=true;handler.removeCallbacksAndMessages(null);
        try { if(wire!=null)json(2,new JSONObject().put("reason",reason).put("frames",frames).put("bytes",bytes).put("keyFrames",keys)
            .put("generations",generation).put("seconds",(SystemClock.elapsedRealtimeNanos()-startNs)/1e9)); }catch(Exception ignored){}
        if(display!=null)display.release();display=null;releaseEncoder();
        if(projection!=null)projection.stop();projection=null;
        try { if(socket!=null)socket.close(); }catch(Exception ignored){}socket=null;wire=null;
        stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();worker.quitSafely();
    }
    private void releaseEncoder() {
        if(encoder!=null) { try {encoder.stop();}catch(Exception ignored){}encoder.release();encoder=null; }
        if(surface!=null)surface.release();surface=null;
    }
    @Override public void onDestroy() {
        // Close the socket first so a blocked writer cannot prevent serialized resource release.
        try {if(socket!=null)socket.close();}catch(Exception ignored){}
        handler.post(()->finish("service_destroyed"));super.onDestroy();
    }
}
