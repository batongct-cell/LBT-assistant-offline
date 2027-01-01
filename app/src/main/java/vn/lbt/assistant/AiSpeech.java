package vn.lbt.assistant;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.media.audiofx.NoiseSuppressor;
import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

final class AiSpeech {
    // The source checkpoints are PhoWhisper-small (VinAI, BSD-3-Clause) and
    // Whisper-small (OpenAI, MIT). The model files are quantized GGML weights.
    static final String VI_FILE="ggml-phowhisper-small-q5_1.bin";
    static final String MULTI_FILE="ggml-small-q5_1.bin";
    static final String VI_SHA="c93fb04f6f586de4eb9b82501f371d4b0bdd033e266264a5ab4f787dea25343e";
    static final String MULTI_SHA="ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb";
    static final String VI_URL="https://huggingface.co/byteview-co/zizi-models/resolve/main/"+VI_FILE;
    static final String MULTI_URL="https://huggingface.co/ggerganov/whisper.cpp/resolve/fb5ed9369c26eaf08392504d8446da431e0fffb9/"+MULTI_FILE;
    static final String LANGUAGES="en zh de es ru ko fr ja pt tr pl ca nl ar sv it id hi fi vi he uk el ms cs ro da hu ta no th ur hr bg lt la mi ml cy sk te fa lv bn sr az sl kn et mk br eu is hy ne mn bs kk sq sw gl mr pa si km sn yo so af oc ka be tg sd gu am yi lo uz fo ht ps tk nn mt sa lb my bo tl mg as tt haw ln ha ba jw su yue";
    static final long MAX_BYTES=260L*1024*1024;
    private static boolean loaded=false;
    static synchronized void ensureNative(){if(!loaded){System.loadLibrary("lbtwhisper");loaded=true;}}
    private static native byte[] nativeDecode(String path,String language,short[] pcm,int threads)throws IOException;
    private static native void nativeRelease();
    static void releaseAsync(){if(loaded)new Thread(()->{try{nativeRelease();}catch(LinkageError ignored){}},"ai-release").start();}
    static boolean supports(String code){return Arrays.asList(LANGUAGES.split(" ")).contains(code);}
    static String label(String code){return "vi".equals(code)?"PhoWhisper Small":"Whisper Small";}
    static File file(Context c,String code){return new File(c.getFilesDir(),"ai-speech/"+("vi".equals(code)?VI_FILE:MULTI_FILE));}
    static File receipt(Context c,String code){return new File(file(c,code).getPath()+".verified");}
    static String hash(String code){return "vi".equals(code)?VI_SHA:MULTI_SHA;}
    static boolean installed(Context c,String code){return supports(code)&&file(c,code).isFile()&&file(c,code).length()>100L*1024*1024&&receipt(c,code).isFile();}
    static void remove(Context c,String code)throws IOException{
        File f=file(c,code), r=receipt(c,code);
        if(r.exists()&&!r.delete())throw new IOException("Cannot remove model marker");
        if(f.exists()&&!f.delete())throw new IOException("Cannot remove model");
    }
    static void download(Context c,String code,OfflineSpeech.Progress progress)throws Exception{
        if(!supports(code))throw new IOException("Language unsupported");
        File target=file(c,code), parent=target.getParentFile();
        if(!parent.exists()&&!parent.mkdirs())throw new IOException("Storage unavailable");
        if(parent.getUsableSpace()<MAX_BYTES+64L*1024*1024)throw new IOException("Not enough free memory");
        File temp=new File(target.getPath()+".part");
        URL url=new URL("vi".equals(code)?VI_URL:MULTI_URL); HttpsURLConnection conn=null;
        try{
            for(int i=0;i<8;i++){
                if(!"https".equals(url.getProtocol()))throw new IOException("HTTPS required");
                conn=(HttpsURLConnection)url.openConnection();conn.setConnectTimeout(25000);conn.setReadTimeout(45000);conn.setInstanceFollowRedirects(false);
                int status=conn.getResponseCode();
                if(status==200)break;
                if(status==301||status==302||status==303||status==307||status==308){
                    String next=conn.getHeaderField("Location");conn.disconnect();conn=null;
                    if(next==null)throw new IOException("Invalid download redirect");
                    url=new URL(url,next);continue;
                }
                throw new IOException("HTTP "+status);
            }
            if(conn==null||conn.getResponseCode()!=200)throw new IOException("Download redirect limit");
            long total=conn.getContentLengthLong(); if(total>MAX_BYTES)throw new IOException("Model too large");
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            long received=0;int last=-1;byte[] buf=new byte[65536];
            try(InputStream in=conn.getInputStream();FileOutputStream out=new FileOutputStream(temp)){
                int n;while((n=in.read(buf))!=-1){
                    if(Thread.currentThread().isInterrupted())throw new IOException("Download cancelled");
                    received+=n;if(received>MAX_BYTES)throw new IOException("Model too large");
                    out.write(buf,0,n);digest.update(buf,0,n);
                    int p=(int)Math.min(98,received*100/(total>0?total:200L*1024*1024));
                    if(p!=last){last=p;progress.update(p);}
                }
                out.getFD().sync();
            }
            if(total>0&&received!=total)throw new IOException("Incomplete model");
            StringBuilder actual=new StringBuilder();for(byte b:digest.digest())actual.append(String.format(Locale.ROOT,"%02x",b&255));
            if(!hash(code).equals(actual.toString()))throw new IOException("Model checksum mismatch");
            // Only publish a ready model after an exact SHA-256 match.
            if(target.exists()&&!target.delete())throw new IOException("Cannot replace model");
            if(!temp.renameTo(target))throw new IOException("Cannot save model");
            try(FileOutputStream ready=new FileOutputStream(receipt(c,code))){ready.write(hash(code).getBytes(StandardCharsets.US_ASCII));ready.getFD().sync();}
            progress.update(100);
        }finally{if(conn!=null)conn.disconnect();if(temp.exists())temp.delete();}
    }

    interface Listener {void listening();void processing();void result(String text);void error(String message);}
    static final class Session implements OfflineSpeech.Turn,Runnable {
        final Context context; final String code;final Listener listener;final boolean reduceNoise;
        volatile boolean cancelled=false,finish=false;
        Session(Context c,String code,boolean noise,Listener l){context=c.getApplicationContext();this.code=code;reduceNoise=noise;listener=l;}
        public void cancel(){cancelled=true;}
        public void finish(){finish=true;}
        @Override @android.annotation.SuppressLint("MissingPermission") public void run(){
            AudioRecord record=null; NoiseSuppressor ns=null;
            short[] samples=new short[16000*25];int count=0;boolean heard=false;
            try{
                ensureNative();
                if(cancelled)return;
                int min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
                if(min<=0)throw new IOException("Microphone unavailable");
                record=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min*2,6400));
                if(record.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException("Microphone unavailable");
                if(reduceNoise&&NoiseSuppressor.isAvailable()){try{ns=NoiseSuppressor.create(record.getAudioSessionId());if(ns!=null)ns.setEnabled(true);}catch(RuntimeException ignored){}}
                record.startRecording();
                if(record.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException("Microphone did not start");
                listener.listening();
                short[] frame=new short[1600];long start=SystemClock.elapsedRealtime(),lastVoice=start;
                double noiseFloor=90;int loudFrames=0;
                while(!cancelled&&!finish&&count<samples.length){
                    int n=record.read(frame,0,Math.min(frame.length,samples.length-count));if(n<0)throw new IOException("Microphone read "+n);if(n==0)continue;
                    System.arraycopy(frame,0,samples,count,n);count+=n;
                    double energy=0;for(int i=0;i<n;i++){double v=frame[i];energy+=v*v;}
                    double rms=Math.sqrt(energy/n);
                    double threshold=Math.max(130,Math.min(750,noiseFloor*2.8));
                    long now=SystemClock.elapsedRealtime();
                    if(rms>threshold){loudFrames++;if(loudFrames>=2){heard=true;lastVoice=now;}}
                    else {loudFrames=0;if(!heard)noiseFloor=.94*noiseFloor+.06*rms;}
                    if(heard&&now-lastVoice>1450)break;
                    if(!heard&&now-start>11000)break;
                }
            }catch(Exception|LinkageError e){if(!cancelled)listener.error(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());return;}
            finally{if(record!=null){try{record.stop();}catch(Exception ignored){}if(ns!=null)ns.release();record.release();}}
            if(cancelled)return;
            if(!heard||count<6400){listener.result("");return;}
            try{
                listener.processing();
                byte[] bytes=nativeDecode(file(context,code).getAbsolutePath(),code,Arrays.copyOf(samples,count),Math.min(4,Runtime.getRuntime().availableProcessors()));
                if(!cancelled)listener.result(new String(bytes,StandardCharsets.UTF_8).trim());
            }catch(Exception|LinkageError e){if(!cancelled)listener.error(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());}
        }
    }
}
