package com.markani.studio;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    WebView web; ValueCallback<Uri[]> chooser; OutputWriter writer;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);writer=new OutputWriter(this);
        web=StudioWeb.make(this,StudioWeb.HOST,new Bridge(),new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest r){return StudioWeb.response(MainActivity.this,StudioWeb.HOST,r);}
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return !StudioWeb.trusted(StudioWeb.HOST,r.getUrl());}
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onShowFileChooser(WebView w,ValueCallback<Uri[]> cb,FileChooserParams p){if(chooser!=null)chooser.onReceiveValue(null);chooser=cb;try{startActivityForResult(p.createIntent(),50);return true;}catch(Exception e){chooser=null;cb.onReceiveValue(null);return true;}}
        });
        setContentView(web);web.loadUrl("https://"+StudioWeb.HOST+"/index.html");
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},51);
    }
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==50&&chooser!=null){chooser.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result,data));chooser=null;}}
    @Override protected void onDestroy(){if(chooser!=null)chooser.onReceiveValue(null);if(writer!=null)writer.abort();if(web!=null){web.removeJavascriptInterface("MarkaniNative");web.destroy();}super.onDestroy();}
    class Bridge {
        @JavascriptInterface public String role(){return "editor";}
        @JavascriptInterface public String start(String json){
            if(json==null||json.length()>64*1024*1024)return "프로젝트가 너무 큽니다";
            if(!RenderService.busy.compareAndSet(false,true))return "이미 영상 출력 중입니다";
            File f=new File(getFilesDir(),"render-job.json");
            try(FileOutputStream out=new FileOutputStream(f)){out.write(json.getBytes(StandardCharsets.UTF_8));}
            catch(Exception e){RenderService.busy.set(false);return e.toString();}
            try{startForegroundService(new Intent(MainActivity.this,RenderService.class));return "";}
            catch(Exception e){RenderService.busy.set(false);f.delete();return e.toString();}
        }
        @JavascriptInterface public String status(){return RenderService.status;}
        @JavascriptInterface public void cancel(){if(RenderService.busy.get())startService(new Intent(MainActivity.this,RenderService.class).setAction("cancel"));}
        @JavascriptInterface public String beginFile(String n,String m,long l){return writer.begin(n,m,l);}
        @JavascriptInterface public String writeFile(String s){return writer.write(s);}
        @JavascriptInterface public String finishFile(){String e=writer.finish();if(e.isEmpty())runOnUiThread(()->Toast.makeText(MainActivity.this,"Download/Markani에 저장됨",Toast.LENGTH_SHORT).show());return e;}
        @JavascriptInterface public void abortFile(){writer.abort();}
    }
}
