package com.markani.studio;
import android.content.*;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import java.io.*;

final class OutputWriter {
    final Context context; Uri uri; OutputStream stream; long bytes,expected;
    OutputWriter(Context c){context=c.getApplicationContext();}
    synchronized String begin(String name,String mime,long length){
        abort();
        if(length<=0)return "빈 파일";
        try{
            name=name.replaceAll("[^a-zA-Z0-9._-]","_"); if(name.length()>100)name=name.substring(name.length()-100);
            ContentValues v=new ContentValues();v.put(MediaStore.Downloads.DISPLAY_NAME,name);
            v.put(MediaStore.Downloads.MIME_TYPE,mime);v.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/Markani");
            v.put(MediaStore.Downloads.IS_PENDING,1);
            uri=context.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);
            if(uri==null)throw new IOException("저장소 접근 실패");
            stream=context.getContentResolver().openOutputStream(uri,"w");if(stream==null)throw new IOException("파일 열기 실패");expected=length;bytes=0;return "";
        }catch(Exception e){abort();return e.toString();}
    }
    synchronized String write(String b64){
        try{if(stream==null)throw new IOException("파일이 열리지 않음");byte[] b=Base64.decode(b64,Base64.DEFAULT);if(bytes+b.length>expected)throw new IOException("길이 초과");stream.write(b);bytes+=b.length;return "";}catch(Exception e){abort();return e.toString();}
    }
    synchronized String finish(){
        try{if(stream==null||bytes!=expected)throw new IOException("파일 길이 불일치");stream.close();stream=null;ContentValues v=new ContentValues();v.put(MediaStore.Downloads.IS_PENDING,0);if(context.getContentResolver().update(uri,v,null,null)!=1)throw new IOException("파일 공개 실패");uri=null;return "";}catch(Exception e){abort();return e.toString();}
    }
    synchronized void abort(){try{if(stream!=null)stream.close();}catch(Exception ignored){}stream=null;if(uri!=null){try{context.getContentResolver().delete(uri,null,null);}catch(Exception ignored){}}uri=null;bytes=0;expected=0;}
}
