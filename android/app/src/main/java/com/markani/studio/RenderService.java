package com.markani.studio;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.hardware.display.*;
import android.media.Image;
import android.media.ImageReader;
import android.os.*;
import android.webkit.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

public class RenderService extends Service {
    static final AtomicBoolean busy=new AtomicBoolean(false);
    static volatile String status="대기 중";
    static final String CHANNEL="markani_render", COMPLETE_CHANNEL="markani_render_complete";
    Handler main=new Handler(Looper.getMainLooper()); WebView renderer; Presentation presentation; VirtualDisplay display; ImageReader images; HandlerThread drainThread;
    PowerManager.WakeLock wake; OutputWriter writer; File job; boolean finishing; long lastUpdate;
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onCreate(){super.onCreate();writer=new OutputWriter(this);job=new File(getFilesDir(),"render-job.json");
        NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel(CHANNEL,"영상 렌더링",NotificationManager.IMPORTANCE_LOW));nm.createNotificationChannel(new NotificationChannel(COMPLETE_CHANNEL,"영상 완료",NotificationManager.IMPORTANCE_DEFAULT));
    }
    Notification notice(String message,int progress,boolean done){
        PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder n=new Notification.Builder(this,done?COMPLETE_CHANNEL:CHANNEL).setSmallIcon(android.R.drawable.ic_menu_camera).setContentTitle("마크 애니 스튜디오").setContentText(message).setContentIntent(open).setOnlyAlertOnce(true).setOngoing(!done).setAutoCancel(done);
        if(!done){n.setProgress(100,Math.max(0,progress),progress<0);PendingIntent cancel=PendingIntent.getService(this,2,new Intent(this,RenderService.class).setAction("cancel"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);n.addAction(new Notification.Action.Builder(null,"출력 취소",cancel).build());}
        return n.build();
    }
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i!=null&&"cancel".equals(i.getAction())){if(renderer!=null||busy.get())end("영상 출력 취소",false);else stopSelf();return START_NOT_STICKY;}
        if(renderer!=null)return START_NOT_STICKY;
        try{
            if(Build.VERSION.SDK_INT>=35)startForeground(90,notice("영상 준비 중",-1,false),ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING);
            else startForeground(90,notice("영상 준비 중",-1,false),ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            busy.set(true);status="영상 준비 중";if(!job.isFile())throw new IOException("출력 프로젝트 없음");
            wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Markani:Render");wake.acquire(6*60*60*1000L);
            // Private virtual display: keep rendering view separate from the editor Activity.
            drainThread=new HandlerThread("Markani-display");drainThread.start();
            images=ImageReader.newInstance(640,480,PixelFormat.RGBA_8888,2);
            images.setOnImageAvailableListener(r->{try(Image image=r.acquireLatestImage()){}catch(Exception ignored){}},new Handler(drainThread.getLooper()));
            display=getSystemService(DisplayManager.class).createVirtualDisplay("MarkaniRender",640,480,160,images.getSurface(),DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY|DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION);
            if(display==null)throw new IOException("가상 화면 생성 실패");
            presentation=new Presentation(this,display.getDisplay());
            renderer=StudioWeb.make(presentation.getContext(),StudioWeb.RENDER,new Bridge(),new WebViewClient(){
                @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){return StudioWeb.response(RenderService.this,StudioWeb.RENDER,r);}
                @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return !StudioWeb.trusted(StudioWeb.RENDER,r.getUrl());}
                @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){main.post(()->end("렌더러가 종료되었습니다",false));return true;}
            });
            presentation.setContentView(renderer);presentation.show();renderer.loadUrl("https://"+StudioWeb.RENDER+"/index.html");
            main.postDelayed(()->{if(renderer!=null&&status.equals("영상 준비 중"))end("렌더러 시작 시간 초과",false);},120000);
        }catch(Exception e){end("출력 시작 실패: "+e.getMessage(),false);}
        return START_NOT_STICKY;
    }
    void report(String s,int p){if(finishing)return;status=s;long now=SystemClock.elapsedRealtime();if(now-lastUpdate>500||p==100){lastUpdate=now;try{getSystemService(NotificationManager.class).notify(90,notice(s,p,false));}catch(Exception ignored){}}}
    void end(String message,boolean ok){if(finishing)return;finishing=true;status=message;writer.abort();job.delete();stopForeground(STOP_FOREGROUND_REMOVE);try{getSystemService(NotificationManager.class).notify(91,notice(message,100,true));}catch(Exception ignored){}stopSelf();}
    @Override public void onTimeout(int startId,int type){end("안드로이드 출력 시간 제한 도달",false);}
    @Override public void onDestroy(){if(renderer!=null){renderer.removeJavascriptInterface("MarkaniNative");if(presentation!=null)presentation.dismiss();renderer.destroy();renderer=null;}if(display!=null)display.release();if(images!=null)images.close();if(drainThread!=null)drainThread.quitSafely();if(wake!=null&&wake.isHeld())wake.release();if(writer!=null)writer.abort();if(!finishing){status="출력 중단됨";}busy.set(false);super.onDestroy();}
    public class Bridge{
        @JavascriptInterface public String role(){return "renderer";}
        @JavascriptInterface public String getJob(){try{return new String(java.nio.file.Files.readAllBytes(job.toPath()),StandardCharsets.UTF_8);}catch(Exception e){return "";}}
        @JavascriptInterface public void progress(int p,String s){main.post(()->report(s,p));}
        @JavascriptInterface public void failure(String s){main.post(()->end("출력 실패: "+s,false));}
        @JavascriptInterface public String beginFile(String n,String m,long l){return writer.begin(n,m,l);}
        @JavascriptInterface public String writeFile(String s){return writer.write(s);}
        @JavascriptInterface public String finishFile(){return writer.finish();}
        @JavascriptInterface public void abortFile(){writer.abort();}
        @JavascriptInterface public void complete(String name){main.post(()->end("영상 저장 완료 · "+name,true));}
    }
}
