package vn.lbt.assistant;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.SystemClock;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import java.io.*;
import java.net.URL;
import java.util.*;
import java.util.zip.*;

final class OfflineSpeech {
    static final Map<String,String> PACKS=Map.of(
        "vi","vosk-model-small-vn-0.4", "en","vosk-model-small-en-us-0.15",
        "zh","vosk-model-small-cn-0.22", "ja","vosk-model-small-ja-0.22",
        "ko","vosk-model-small-ko-0.22");
    interface Turn {void cancel();void finish();}
    interface Progress { void update(int percent); }
    interface Listener { void partial(String text); void result(String text); void error(String message); }
    static File directory(Context c,String code) {return new File(c.getFilesDir(),"speech/"+PACKS.get(code));}
    static boolean installed(Context c,String code) {return PACKS.containsKey(code)&&new File(directory(c,code),"lbt.ready").isFile();}
    static void delete(File f) {if(f.isDirectory()){File[] children=f.listFiles();if(children!=null)for(File x:children)delete(x);}f.delete();}
    static void download(Context c,String code,Progress progress)throws Exception {
        String pack=PACKS.get(code);if(pack==null)throw new IOException("Language unavailable");
        File target=directory(c,code), parent=target.getParentFile();if(!parent.exists()&&!parent.mkdirs())throw new IOException("Storage unavailable");
        File temp=new File(parent,pack+".tmp");delete(temp);if(!temp.mkdir())throw new IOException("Storage unavailable");
        javax.net.ssl.HttpsURLConnection conn=(javax.net.ssl.HttpsURLConnection)new URL("https://alphacephei.com/vosk/models/"+pack+".zip").openConnection();
        conn.setConnectTimeout(20000);conn.setReadTimeout(30000);conn.setInstanceFollowRedirects(false);
        try {
            if(conn.getResponseCode()!=200)throw new IOException("HTTP "+conn.getResponseCode());
            long total=conn.getContentLengthLong();if(total>160L*1024*1024)throw new IOException("Model too large");
            final long[] read={0};final int[] last={-1};
            InputStream counted=new FilterInputStream(conn.getInputStream()){
                void count(int n)throws IOException{if(n<=0)return;read[0]+=n;if(read[0]>160L*1024*1024)throw new IOException("Model too large");if(total>0){int p=(int)Math.min(99,read[0]*100/total);if(p/5!=last[0]/5||last[0]<0){last[0]=p;progress.update(p);}}}
                @Override public int read()throws IOException{int n=in.read();if(n>=0)count(1);return n;}
                @Override public int read(byte[] b,int o,int n)throws IOException{int r=in.read(b,o,n);count(r);return r;}
            };
            try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(counted))){
                ZipEntry e;byte[] buffer=new byte[32768];long expanded=0;int entries=0;
                while((e=zip.getNextEntry())!=null){
                    if(++entries>2000)throw new IOException("Invalid model archive");
                    String path=e.getName();if(!path.startsWith(pack+"/"))throw new IOException("Unexpected model archive");
                    String relative=path.substring(pack.length()+1);if(relative.isEmpty())continue;
                    File dest=new File(temp,relative);if(!dest.getCanonicalPath().startsWith(temp.getCanonicalPath()+File.separator))throw new IOException("Invalid archive path");
                    if(e.isDirectory()){if(!dest.isDirectory()&&!dest.mkdirs())throw new IOException("Storage unavailable");continue;}
                    File dir=dest.getParentFile();if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Storage unavailable");
                    try(OutputStream out=new FileOutputStream(dest)){int n;while((n=zip.read(buffer))!=-1){expanded+=n;if(expanded>500L*1024*1024)throw new IOException("Model too large");out.write(buffer,0,n);}}
                }
            }
            try(Model check=new Model(temp.getAbsolutePath())){}
            if(!new File(temp,"lbt.ready").createNewFile())throw new IOException("Cannot mark model ready");
            delete(target);if(!temp.renameTo(target))throw new IOException("Cannot install model");
            progress.update(100);
        }finally{conn.disconnect();delete(temp);}
    }
    static final class Session implements Turn,Runnable {
        final Context context;final String code;final Listener listener;
        volatile boolean cancelled=false,finish=false;
        Session(Context c,String code,Listener l){context=c.getApplicationContext();this.code=code;listener=l;}
        public void cancel(){cancelled=true;}
        public void finish(){finish=true;}
        @Override @android.annotation.SuppressLint("MissingPermission") public void run(){
            AudioRecord recorder=null;
            try(Model model=new Model(directory(context,code).getAbsolutePath());Recognizer recognizer=new Recognizer(model,16000.0f)){
                if(cancelled)return;
                int size=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
                if(size<=0)throw new IOException("Microphone unavailable");
                recorder=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(size*2,6400));
                if(recorder.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException("Microphone unavailable");
                recorder.startRecording();listener.partial("");
                short[] buffer=new short[1600];String text="";long end=SystemClock.elapsedRealtime()+20000;
                while(!cancelled&&!finish&&SystemClock.elapsedRealtime()<end){
                    int n=recorder.read(buffer,0,buffer.length);if(n<0)throw new IOException("Microphone read "+n);if(n==0)continue;
                    if(recognizer.acceptWaveForm(buffer,n)){text=new JSONObject(recognizer.getResult()).optString("text").trim();if(!text.isEmpty())break;}
                    else {String p=new JSONObject(recognizer.getPartialResult()).optString("partial");if(!p.isEmpty())listener.partial(p);}
                }
                if(!cancelled){if(text.isEmpty())text=new JSONObject(recognizer.getFinalResult()).optString("text").trim();listener.result(text);}
            }catch(Exception|LinkageError e){if(!cancelled)listener.error(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());}
            finally{if(recorder!=null){try{recorder.stop();}catch(Exception ignored){}recorder.release();}}
        }
    }
}

