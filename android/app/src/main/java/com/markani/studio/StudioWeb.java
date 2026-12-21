package com.markani.studio;
import android.content.Context;
import android.net.Uri;
import android.webkit.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class StudioWeb {
    static final String HOST="studio.markani.invalid", RENDER="renderer.markani.invalid";
    static WebView make(Context c, String host, Object bridge, WebViewClient client) {
        WebView w=new WebView(c);
        WebSettings s=w.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false); s.setAllowContentAccess(true);
        s.setAllowFileAccessFromFileURLs(false); s.setAllowUniversalAccessFromFileURLs(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setMediaPlaybackRequiresUserGesture(false); s.setOffscreenPreRaster(true);
        w.addJavascriptInterface(bridge,"MarkaniNative");
        w.setWebViewClient(client);
        return w;
    }
    static WebResourceResponse response(Context c, String host, WebResourceRequest req) {
        Uri u=req.getUrl();
        if (!"https".equals(u.getScheme()) || !host.equals(u.getHost())) return denied();
        String p=u.getPath();
        if (p==null || p.equals("/")) p="/index.html";
        try {
            if (p.equals("/index.html")) {
                String html=new String(c.getAssets().open("index.html").readAllBytes(),StandardCharsets.UTF_8);
                int at=html.lastIndexOf("</script>");
                if(at<0) return denied();
                String bridge=new String(c.getAssets().open("android-bridge.js").readAllBytes(),StandardCharsets.UTF_8);
                html=html.substring(0,at)+"\n"+bridge+"\n"+html.substring(at);
                return new WebResourceResponse("text/html","UTF-8",new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)));
            }
            if(p.equals("/icon-192.png")||p.equals("/icon-512.png"))return new WebResourceResponse("image/png",null,c.getAssets().open(p.substring(1)));
            if(p.equals("/manifest.webmanifest"))return new WebResourceResponse("application/manifest+json","UTF-8",c.getAssets().open("manifest.webmanifest"));
        } catch(Exception e){android.util.Log.e("Markani","Asset load",e);}
        return denied();
    }
    static WebResourceResponse denied(){return new WebResourceResponse("text/plain","UTF-8",403,"Forbidden",java.util.Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
    static boolean trusted(String host,Uri uri){return "https".equals(uri.getScheme())&&host.equals(uri.getHost());}
}
