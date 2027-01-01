package vn.lbt.assistant;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.*;
import android.speech.*;
import android.speech.tts.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import com.google.mlkit.common.model.*;
import com.google.mlkit.nl.translate.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions;
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions;
import org.json.*;
import java.util.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    static final int TEAL=0xff087f80, NAVY=0xff102d3b, BG=0xfff3f7f9, WHITE=0xffffffff, MUTED=0xff526b77, BORDER=0xffd8e5e8, BLUE=0xff245b9b;
    int bg=BG, ink=NAVY, surface=WHITE, sub=MUTED, edge=BORDER;
    LinearLayout root, body, nav; TextView status; ScrollView scroll;
    android.content.SharedPreferences prefs;
    boolean english=false, dark=false, autoSpeak=true, autoTurn=false, busy=false, recording=false, ttsReady=false, saveHistory=true;
    int current=0, seq=0, listeningSide=0; String left="vi", right="en";
    String lastSource="",lastTarget="", lastSrcCode="vi", lastDstCode="en";
    OfflineSpeech.Turn offlineSession; String speechMode="auto",fallbackMode="ai"; boolean networkSpeechAllowed=false; boolean reviewSpeech=false,reduceNoise=true; boolean voiceSettingsOpened=false; int voiceGeneration=0; Runnable pendingVoice; boolean ttsInitializing=false;
    String inputDraft=""; EditText input; SpeechRecognizer recognizer; TextToSpeech tts;
    final LinkedHashMap<String,Translator> translators=new LinkedHashMap<>(4,.75f,true); final RemoteModelManager models=RemoteModelManager.getInstance();
    Set<String> installed=new HashSet<>();
    JSONArray phrases=new JSONArray(), places=new JSONArray(), history=new JSONArray();
    LinkedHashMap<String,String> lang=new LinkedHashMap<>();
    HashMap<String,String> nativeNames=new HashMap<>();
    final Handler handler=new Handler(Looper.getMainLooper()); String statusMessage="";
    String phraseSearch="", travelSearch="", langSearch="", category="all"; int travelMode=0;
    final int PICK_IMAGE=44, CAMERA_IMAGE=45, MIC_PERMISSION=46; int pendingSide=0;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("lbt",MODE_PRIVATE);
        english=prefs.getBoolean("english",false); dark=prefs.getBoolean("dark",false); autoSpeak=prefs.getBoolean("speak",true);
        speechMode=prefs.getString("hybridMode","auto");fallbackMode=prefs.getString("fallbackMode","ai");networkSpeechAllowed=prefs.getBoolean("networkSpeechAllowed",false);reviewSpeech=prefs.getBoolean("reviewSpeech",false);reduceNoise=prefs.getBoolean("reduceNoise",true);
        autoTurn=prefs.getBoolean("autoTurn",false); saveHistory=prefs.getBoolean("historyEnabled",true);
        left=prefs.getString("left","vi"); right=prefs.getString("right","en");
        setupLanguages();
        if(!lang.containsKey(left))left="vi"; if(!lang.containsKey(right))right="en"; if(left.equals(right))right=left.equals("en")?"vi":"en";
        try{ phrases=new JSONArray(readAsset("phrases.json"));places=new JSONArray(readAsset("places.json"));history=new JSONArray(prefs.getString("history","[]")); }catch(Exception e){toast("Data: "+e.getMessage());}
        try{ String p=prefs.getString("placesOverride","");if(!p.isEmpty()) places=new JSONArray(p); }catch(Exception ignored){}
        setVolumeControlStream(AudioManager.STREAM_MUSIC);initVoice();
        applyTheme();render(); refreshModels(true);
    }
    String t(String vi,String en){return english?en:vi;}
    String readAsset(String f)throws Exception{try(InputStream i=getAssets().open(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buffer=new byte[8192];int count;while((count=i.read(buffer))!=-1){out.write(buffer,0,count);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}}
    void setupLanguages(){
        String[][] rows={{"vi","Tiếng Việt","Vietnamese"},{"en","Tiếng Anh","English"},{"zh","Tiếng Trung","Chinese"},{"ja","Tiếng Nhật","Japanese"},{"ko","Tiếng Hàn","Korean"},{"fr","Tiếng Pháp","French"},{"th","Tiếng Thái","Thai"},{"de","Tiếng Đức","German"},{"es","Tiếng Tây Ban Nha","Spanish"},{"ru","Tiếng Nga","Russian"},{"id","Tiếng Indonesia","Indonesian"},{"ms","Tiếng Malaysia","Malay"},{"ar","Tiếng Ả Rập","Arabic"},{"hi","Tiếng Hindi","Hindi"},{"it","Tiếng Ý","Italian"},{"pt","Tiếng Bồ Đào Nha","Portuguese"},{"nl","Tiếng Hà Lan","Dutch"},{"tr","Tiếng Thổ Nhĩ Kỳ","Turkish"},{"af","Afrikaans","Afrikaans"},{"sq","Albanian","Albanian"},{"be","Belarusian","Belarusian"},{"bn","Bengali","Bengali"},{"bg","Bulgarian","Bulgarian"},{"ca","Catalan","Catalan"},{"hr","Croatian","Croatian"},{"cs","Czech","Czech"},{"da","Danish","Danish"},{"eo","Esperanto","Esperanto"},{"et","Estonian","Estonian"},{"fi","Finnish","Finnish"},{"gl","Galician","Galician"},{"ka","Georgian","Georgian"},{"el","Greek","Greek"},{"gu","Gujarati","Gujarati"},{"ht","Haitian Creole","Haitian Creole"},{"he","Hebrew","Hebrew"},{"hu","Hungarian","Hungarian"},{"is","Icelandic","Icelandic"},{"ga","Irish","Irish"},{"kn","Kannada","Kannada"},{"lv","Latvian","Latvian"},{"lt","Lithuanian","Lithuanian"},{"mk","Macedonian","Macedonian"},{"mr","Marathi","Marathi"},{"mt","Maltese","Maltese"},{"no","Norwegian","Norwegian"},{"fa","Persian","Persian"},{"pl","Polish","Polish"},{"ro","Romanian","Romanian"},{"sk","Slovak","Slovak"},{"sl","Slovenian","Slovenian"},{"sw","Swahili","Swahili"},{"sv","Swedish","Swedish"},{"tl","Tagalog","Tagalog"},{"ta","Tamil","Tamil"},{"te","Telugu","Telugu"},{"uk","Ukrainian","Ukrainian"},{"ur","Urdu","Urdu"},{"cy","Welsh","Welsh"}};
        Set<String> available=new HashSet<>(TranslateLanguage.getAllLanguages());
        for(String[] r:rows)if(available.contains(r[0])){lang.put(r[0],r[1]);nativeNames.put(r[0],r[2]);}
    }
    String name(String code){return english?nativeNames.getOrDefault(code,code):lang.getOrDefault(code,code);}
    Locale locale(String code){return Locale.forLanguageTag(code.equals("zh")?"zh-CN":code.equals("en")?"en-US":code.equals("vi")?"vi-VN":code.equals("ja")?"ja-JP":code.equals("ko")?"ko-KR":code);}
    int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    void applyTheme(){bg=dark?0xff101e27:BG;surface=dark?0xff203441:WHITE;ink=dark?0xffeaf4f4:NAVY;sub=dark?0xffb3c8cd:MUTED;edge=dark?0xff3c5360:BORDER;getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);}
    GradientDrawable shape(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    TextView txt(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setGravity(Gravity.CENTER_VERTICAL);v.setPadding(0,dp(4),0,dp(4));return v;}
    void add(LinearLayout p,View v){p.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    void gap(LinearLayout p,int n){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    LinearLayout card(LinearLayout p){LinearLayout c=col();c.setPadding(dp(16),dp(13),dp(16),dp(13));c.setBackground(shape(surface,18,edge));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);p.addView(c,lp);return c;}
    TextView button(String s,int color,int fg,Runnable action){TextView b=txt(s,15,fg,true);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(48));b.setPadding(dp(10),dp(9),dp(10),dp(9));b.setBackground(shape(color,13,color==surface?edge:0));b.setClickable(true);b.setFocusable(true);b.setOnClickListener(v->action.run());return b;}
    void pair(LinearLayout p,View a,View b){LinearLayout r=row();LinearLayout.LayoutParams x=new LinearLayout.LayoutParams(0,-2,1);x.rightMargin=dp(5);r.addView(a,x);LinearLayout.LayoutParams y=new LinearLayout.LayoutParams(0,-2,1);y.leftMargin=dp(5);r.addView(b,y);add(p,r);}
    void title(LinearLayout p,String s,String desc){add(p,txt(s,26,ink,true));if(!desc.isEmpty())add(p,txt(desc,14,sub,false));gap(p,10);}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void sayStatus(String s){statusMessage=s;if(status!=null)status.setText(s);}
    void stash(){if(input!=null&&current==0)inputDraft=input.getText().toString();}
    void switchTo(int tab){stash();stopRecording();autoCycleCancel();current=tab;render();}
    void render(){
        applyTheme();input=null;status=null;root=col();root.setBackgroundColor(bg);root.setPadding(0,0,0,0);
        root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());android.graphics.Insets k=i.getInsets(WindowInsets.Type.ime());v.setPadding(a.left,a.top,a.right,Math.max(a.bottom,k.bottom));return WindowInsets.CONSUMED;});
        LinearLayout head=row();head.setPadding(dp(18),dp(10),dp(18),dp(8));TextView logo=txt("LBT",18,WHITE,true);logo.setGravity(Gravity.CENTER);logo.setBackground(shape(TEAL,12,0)); head.addView(logo,new LinearLayout.LayoutParams(dp(46),dp(46)));
        LinearLayout brand=col();brand.setPadding(dp(11),0,0,0);add(brand,txt("LBT Assistant",19,ink,true));add(brand,txt(t("Trợ lý offline • v1.2.0","Offline assistant • v1.2.0"),12,sub,false));head.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView toggle=button(english?"VI":"EN",surface,ink,()->{stash();english=!english;prefs.edit().putBoolean("english",english).apply();render();});head.addView(toggle,new LinearLayout.LayoutParams(dp(52),dp(42)));add(root,head);
        scroll=new ScrollView(this);scroll.setFillViewport(true);body=col();body.setPadding(dp(16),dp(6),dp(16),dp(10));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(current==0)conversation();else if(current==1)phrasebook();else if(current==2)travel();else if(current==3)languagePacks();else settings();
        nav=row();nav.setBackgroundColor(surface);nav.setPadding(dp(4),dp(6),dp(4),dp(6));String[] icons={"↔","▤","⌖","↓","⚙"};String[] labels={t("Dịch","Translate"),t("Mẫu câu","Phrases"),t("Du lịch","Explore"),t("Gói dịch","Models"),t("Cài đặt","Settings")};
        for(int i=0;i<5;i++){final int tab=i;TextView b=txt(icons[i]+"\n"+labels[i],12,i==current?TEAL:sub,i==current);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(56));b.setBackground(shape(i==current?(dark?0xff244b4f:0xffdef1ed):surface,12,0));b.setOnClickListener(v->switchTo(tab));nav.addView(b,new LinearLayout.LayoutParams(0,-2,1));}add(root,nav);setContentView(root);
    }
    boolean ready(String c){return c.equals("en")||installed.contains(c);}
    void conversation(){
        title(body,t("Kết nối không rào cản","Talk without barriers"),t("Phiên dịch qua giọng nói hoặc văn bản.","Voice or text translation."));
        LinearLayout c=card(body);add(c,txt(t("CẶP NGÔN NGỮ","LANGUAGE PAIR"),12,sub,true));
        pair(c,button(name(left)+"  ▾",surface,ink,()->pickLanguage(0)),button(name(right)+"  ▾",surface,ink,()->pickLanguage(1)));
        gap(c,7);pair(c,button("⇄  "+t("Đổi chiều","Swap"),surface,ink,()->{if(busy||recording)return;stash();String s=left;left=right;right=s;persistPair();render();}),button(t("Tải gói cần thiết","Prepare models"),TEAL,WHITE,()->downloadPair()));
        gap(c,5);add(c,txt(t("Dịch: ","Translation: ")+(ready(left)&&ready(right)?t("đã chuẩn bị*","prepared*"):t("cần tải gói","models needed")),13,sub,false));
        add(c,txt(t("* Gói nhận giọng AI và giọng đọc là hai gói riêng.","* AI recognition and voice use separate models."),12,sub,false));
        LinearLayout voice=card(body);add(voice,txt(t("Đàm thoại hai chiều","Two-way conversation"),20,ink,true));
        add(voice,button(t("Nhận dạng: ","Recognition: ")+speechModeLabel()+" ▾",surface,ink,()->chooseSpeechMode()));
        add(voice,txt((hasInternet()?t("Có Internet","Internet available"):t("Không Internet","No Internet"))+" · "+t("Dịch văn bản trên máy","Text translation on device"),13,sub,false));
        pair(voice,button("🎙 "+t("Nói","Speak")+"\n"+name(left)+" → "+name(right),TEAL,WHITE,()->mic(0)),button("🎙 "+t("Nói","Speak")+"\n"+name(right)+" → "+name(left),BLUE,WHITE,()->mic(1)));
        add(voice,txt(t("Bấm mic của mình, nói một câu rồi ngừng. App tự dịch và đọc cho người kia.","Tap your microphone, say a sentence, then pause. The app translates and speaks."),13,sub,false));
        gap(voice,8);pair(voice,button(t("✓ Nói xong","✓ Finish speaking"),surface,ink,()->{if(offlineSession!=null){offlineSession.finish();sayStatus(t("Đang nhận dạng…","Recognizing…"));}else if(recognizer!=null){recognizer.stopListening();}else{autoCycleCancel();sayStatus(t("Đã dừng.","Stopped."));}}),button(autoTurn?t("Tự động: Bật","Auto-turn: ON"):t("Tự động: Tắt","Auto-turn: OFF"),surface,ink,()->{autoTurn=!autoTurn;prefs.edit().putBoolean("autoTurn",autoTurn).apply();if(!autoTurn&&!recording)autoCycleCancel();stash();render();}));
        status=txt(statusMessage.isEmpty()?t("Sẵn sàng. Chọn nút mic của người nói.","Ready. Tap the speaker's microphone."):statusMessage,13,sub,false);add(voice,status);
        LinearLayout typing=card(body);add(typing,txt(t("Dịch văn bản / thực đơn","Text / menu translation"),18,ink,true));
        input=new EditText(this);input.setTextColor(ink);input.setHintTextColor(sub);input.setTextSize(17);input.setHint(t("Nhập câu cần dịch…","Type a message…"));input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);input.setGravity(Gravity.TOP);input.setMinLines(2);input.setText(inputDraft);input.setBackground(shape(bg,12,edge));input.setPadding(dp(12),dp(12),dp(12),dp(12));add(typing,input);
        gap(typing,8);pair(typing,button(name(left)+" → "+name(right),TEAL,WHITE,()->translate(input.getText().toString(),left,right,false)),button(name(right)+" → "+name(left),BLUE,WHITE,()->translate(input.getText().toString(),right,left,false)));
        gap(typing,8);pair(typing,button(t("▧ Chọn ảnh","▧ Choose image"),surface,ink,()->chooseOcr(false)),button(t("◉ Chụp ảnh","◉ Camera"),surface,ink,()->chooseOcr(true)));
        if(!lastTarget.isEmpty()){LinearLayout result=card(body);add(result,txt(name(lastSrcCode),13,sub,true));add(result,txt(lastSource,18,ink,false));add(result,button(t("✎ Sửa câu gốc và dịch lại","✎ Edit source and translate"),surface,ink,()->editRecognized(lastSource,lastSrcCode,lastDstCode,false)));gap(result,7);add(result,txt(name(lastDstCode),13,TEAL,true));TextView out=txt(lastTarget,26,ink,true);out.setTextIsSelectable(true);add(result,out);
            gap(result,8);pair(result,button("🔊 "+name(lastSrcCode),surface,ink,()->speak(lastSource,lastSrcCode,null)),button("🔊 "+name(lastDstCode),TEAL,WHITE,()->speak(lastTarget,lastDstCode,null)));add(result,button(t("Sao chép bản dịch","Copy translation"),surface,ink,()->copy(lastTarget)));gap(result,8);add(result,button(t("⛶ Chữ lớn","⛶ Full screen"),surface,ink,()->fullText(lastTarget)));}
        add(body,txt("Translation by Google",11,sub,false));
    }
    void autoCycleCancel(){seq++;voiceGeneration++;pendingVoice=null;if(tts!=null)tts.stop();}
    void persistPair(){prefs.edit().putString("left",left).putString("right",right).apply();}
    void pickLanguage(int side){if(busy||recording){toast(t("Chờ thao tác hiện tại.","Wait for current action."));return;}stash();String[] codes=lang.keySet().toArray(new String[0]);String[] options=Arrays.stream(codes).map(k->name(k)+"  ·  "+nativeNames.get(k)).toArray(String[]::new);new AlertDialog.Builder(this).setTitle(t("Chọn ngôn ngữ","Choose language")).setItems(options,(d,i)->{String c=codes[i];if(side==0){if(c.equals(right))right=left;left=c;}else{if(c.equals(left))left=right;right=c;}persistPair();render();}).show();}
    TranslateRemoteModel model(String code){return new TranslateRemoteModel.Builder(code).build();}
    void refreshModels(boolean notify){models.getDownloadedModels(TranslateRemoteModel.class).addOnSuccessListener(set->{installed.clear();for(TranslateRemoteModel m:set)installed.add(m.getLanguage());if(notify&&(current==0||current==3)){stash();render();}}).addOnFailureListener(e->{if(notify)toast(e.getLocalizedMessage());});}
    void downloadPair(){if(busy||recording)return;Set<String> need=new LinkedHashSet<>();if(!left.equals("en"))need.add(left);if(!right.equals("en"))need.add(right);downloadMany(new ArrayList<>(need),0);}
    void downloadMany(List<String> codes,int i){if(i==codes.size()){busy=false;refreshModels(true);toast(t("Đã chuẩn bị gói dịch.","Models prepared."));return;}busy=true;String c=codes.get(i);sayStatus(t("Đang tải ","Downloading ")+name(c));toast(t("Đang tải ","Downloading ")+name(c));models.download(model(c),new DownloadConditions.Builder().build()).addOnSuccessListener(v->{installed.add(c);downloadMany(codes,i+1);}).addOnFailureListener(e->{busy=false;sayStatus(t("Không tải được: ","Download failed: ")+e.getLocalizedMessage());toast(statusMessage);refreshModels(true);});}
    void translate(String value,String from,String to,boolean speech){
        value=value.trim();if(value.isEmpty()){toast(t("Chưa có nội dung.","Enter some text."));return;}if(busy||recording){toast(t("Đang xử lý.","Working."));return;}
        if(value.length()>8000){toast(t("Giới hạn 8.000 ký tự mỗi lần.","Maximum 8,000 characters."));return;}
        if(!ready(from)||!ready(to)){toast(t("Hãy tải gói dịch trước.","Download translation models first."));return;}
        stash();busy=true;String src=value;int token=++seq;
        sayStatus(t("Đang dịch trên thiết bị…","Translating on device…"));
        final Translator translator=translatorFor(from,to);
        translator.translate(src).addOnSuccessListener(result->{busy=false;lastSource=src;lastTarget=result;lastSrcCode=from;lastDstCode=to;if(saveHistory)addHistory(src,result,from,to);
            sayStatus(t("Đã dịch ngoại tuyến.","Translated on device."));if(current==0){stash();render();scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));}
            if(autoSpeak&&token==seq){Runnable next=speech&&autoTurn?()->{if(token==seq&&current==0)handler.postDelayed(()->{if(token==seq&&current==0)mic(to.equals(left)?0:1);},450);}:null;speak(result,to,next);}
        }).addOnFailureListener(e->{busy=false;sayStatus(t("Dịch thất bại: ","Translation failed: ")+e.getLocalizedMessage());toast(statusMessage);});
    }
    Translator translatorFor(String from,String to){
        String key=from+"-"+to;Translator existing=translators.get(key);if(existing!=null)return existing;
        while(translators.size()>=2){Iterator<Translator> i=translators.values().iterator();Translator old=i.next();i.remove();old.close();}
        Translator created=Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build());translators.put(key,created);return created;
    }
    void clearTranslators(){for(Translator v:translators.values())v.close();translators.clear();}
    boolean hasInternet(){try{ConnectivityManager cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);NetworkCapabilities n=cm==null?null:cm.getNetworkCapabilities(cm.getActiveNetwork());return n!=null&&n.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)&&n.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);}catch(Exception e){return false;}}
    Intent speechIntent(String code){return speechIntent(code,true);}
    Intent speechIntent(String code,boolean offline){Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,locale(code).toLanguageTag());i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,offline);i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);return i;}
    void mic(int side){
        if(busy||recording)return;autoCycleCancel();String from=side==0?left:right,to=side==0?right:left;
        if(!ready(from)||!ready(to)){new AlertDialog.Builder(this).setTitle(t("Cần gói dịch","Translation packs required")).setMessage(t("Tải gói dịch cho cặp ngôn ngữ này trước khi đàm thoại.","Download translation packs for this language pair before speaking.")).setPositiveButton(t("Tải gói dịch","Download translation packs"),(d,w)->downloadPair()).setNegativeButton(t("Hủy","Cancel"),null).show();return;}
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){pendingSide=side;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC_PERMISSION);return;}
        if("auto".equals(speechMode)||"online".equals(speechMode)){
            if(hasInternet()&&SpeechRecognizer.isRecognitionAvailable(this)){
                if(networkSpeechAllowed){onlineMic(side,from,to);return;}
                new AlertDialog.Builder(this).setTitle(t("Cho phép nhận giọng qua Internet?","Allow network speech recognition?"))
                    .setMessage(t("Bộ nhận giọng Android có thể gửi âm thanh đến dịch vụ của hệ thống. LBT không dùng máy chủ công ty; bản dịch văn bản vẫn xử lý trên máy. Bạn có thể tắt quyền này trong Cài đặt.","Android speech recognition may send audio to its provider. LBT uses no company server; text translation stays on device. Disable this in Settings."))
                    .setPositiveButton(t("Cho phép","Allow"),(d,w)->{networkSpeechAllowed=true;prefs.edit().putBoolean("networkSpeechAllowed",true).apply();if(hasInternet())onlineMic(side,from,to);else localMic(side,from,to,fallbackMode);})
                    .setNegativeButton(t("Chỉ offline","Offline only"),(d,w)->localMic(side,from,to,fallbackMode)).show();return;
            }
            localMic(side,from,to,fallbackMode);return;
        }
        localMic(side,from,to,speechMode);
    }
    void localMic(int side,String from,String to,String mode){
        if(busy||recording)return;
        if("system".equals(mode)){systemMic(side,from,to);return;}
        if(("ai".equals(mode)||"base".equals(mode))&&AiSpeech.supports(from)){
            String pack="base".equals(mode)?"base":from;
            if(AiSpeech.installed(this,pack)){startAiMic(from,to,pack);return;}
            if(!hasInternet()){
                if(AiSpeech.installed(this,from)){startAiMic(from,to,from);return;}
                if(AiSpeech.installed(this,"base")){startAiMic(from,to,"base");return;}
                if(OfflineSpeech.installed(this,from)){startOfflineMic(from,to);return;}
                if(SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){systemMic(side,from,to);return;}
                sayStatus(t("Chưa có gói mic offline. Hãy tải gói AI khi có mạng.","No offline speech model. Download an AI pack when online."));return;
            }
            new AlertDialog.Builder(this).setTitle(AiSpeech.label(pack)+" · "+name(from))
                .setMessage("base".equals(pack)?t("Whisper Base khoảng 60 MB, ưu tiên tốc độ; tiếng Việt có thể kém chính xác hơn PhoWhisper.","Whisper Base approx. 60 MB, faster; Vietnamese may be less accurate than PhoWhisper."):t("Tải mô hình AI khoảng 190 MB một lần. Sau đó nhận giọng offline.","Download the ~190 MB AI model once for offline recognition."))
                .setPositiveButton(t("Tải gói AI","Download AI model"),(d,w)->downloadAi(pack,()->localMic(side,from,to,mode)))
                .setNeutralButton(t("Dùng mic nhanh","Use quick mic"),(d,w)->quickMic(side,from,to))
                .setNegativeButton(t("Hủy","Cancel"),null).show();return;
        }
        quickMic(side,from,to);
    }
    void onlineMic(int side,String from,String to){
        if(!networkSpeechAllowed||!hasInternet()||!SpeechRecognizer.isRecognitionAvailable(this)){localMic(side,from,to,fallbackMode);return;}
        try{
            stopRecording();final SpeechRecognizer r=SpeechRecognizer.createSpeechRecognizer(this);recognizer=r;recording=true;listeningSide=side;
            final int token=seq;
            final Runnable fallback=()->{if(recognizer!=r||seq!=token)return;stopRecording();sayStatus(t("Chuyển sang offline – hãy nói lại.","Switching offline – please repeat."));toast(statusMessage);handler.postDelayed(()->{if(seq==token&&!recording&&current==0&&!isFinishing()&&!isDestroyed())localMic(side,from,to,fallbackMode);},350);};
            final Runnable checkNetwork=new Runnable(){public void run(){if(recognizer!=r||seq!=token)return;if(!hasInternet()){fallback.run();return;}handler.postDelayed(this,800);}};
            r.setRecognitionListener(new RecognitionListener(){
                public void onReadyForSpeech(Bundle b){if(recognizer==r)sayStatus(t("Đang nghe (ưu tiên Internet) ","Listening (network preferred) ")+name(from)+"…");}
                public void onBeginningOfSpeech(){} public void onRmsChanged(float rms){}public void onBufferReceived(byte[] b){}
                public void onEndOfSpeech(){if(recognizer==r){sayStatus(t("Đang nhận dạng qua hệ thống…","System recognition in progress…"));handler.postDelayed(fallback,5500);}}
                public void onError(int error){if(recognizer==r)fallback.run();}
                public void onResults(Bundle b){if(recognizer!=r)return;ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(a==null||a.isEmpty()||a.get(0).trim().isEmpty()){fallback.run();return;}stopRecording();recognized(a.get(0),from,to);}
                public void onPartialResults(Bundle b){if(recognizer!=r)return;ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(a!=null&&!a.isEmpty())sayStatus(a.get(0));} public void onEvent(int type,Bundle b){}
            });
            r.startListening(speechIntent(from,false));sayStatus(t("Đang mở mic ưu tiên Internet…","Opening network-preferred microphone…"));handler.postDelayed(checkNetwork,800);handler.postDelayed(fallback,30000);
        }catch(Exception e){stopRecording();toast(t("Mic hệ thống không khả dụng. Chuyển offline.","System recognition unavailable. Switching offline."));localMic(side,from,to,fallbackMode);}
    }
    void quickMic(int side,String from,String to){
        if(OfflineSpeech.installed(this,from)){startOfflineMic(from,to);return;}
        if(!hasInternet()){if(AiSpeech.installed(this,"base")&&AiSpeech.supports(from)){startAiMic(from,to,"base");return;}if(AiSpeech.installed(this,from)){startAiMic(from,to,from);return;}systemMic(side,from,to);return;}
        if(OfflineSpeech.PACKS.containsKey(from)){
            new AlertDialog.Builder(this).setTitle(t("Chuẩn bị mic offline","Prepare offline microphone")+" · "+name(from))
                .setMessage(t("Tải gói nhận giọng riêng của LBT (Vosk) một lần qua Internet, sau đó không cần mạng. Gói này độc lập với gói dịch.","Download the LBT speech model (Vosk) once online, then use it offline. Separate from translation models."))
                .setPositiveButton(t("Tải gói mic","Download speech pack"),(d,w)->downloadSpeech(from,()->quickMic(side,from,to)))
                .setNeutralButton(t("Dùng mic hệ thống","Use device mic"),(d,w)->systemMic(side,from,to))
                .setNegativeButton(t("Hủy","Cancel"),null).show();return;}
        systemMic(side,from,to);
    }
    void startOfflineMic(String from,String to){
        recording=true;sayStatus(t("Đang mở mic offline…","Opening offline microphone…"));final int token=seq;
        OfflineSpeech.Session session=new OfflineSpeech.Session(this,from,new OfflineSpeech.Listener(){
            public void partial(String value){handler.post(()->{if(recording&&seq==token)sayStatus(value.isEmpty()?t("Đang nghe ","Listening in ")+name(from)+"…":value);});}
            public void result(String value){handler.post(()->{if(seq!=token||offlineSession==null)return;offlineSession=null;recording=false;if(value.isEmpty())sayStatus(t("Không nghe rõ. Bấm mic và nói lại.","No speech recognized. Tap and try again."));else recognized(value,from,to);});}
            public void error(String message){handler.post(()->{if(seq!=token||offlineSession==null)return;offlineSession=null;recording=false;sayStatus(t("Mic offline lỗi: ","Offline microphone error: ")+message);toast(statusMessage);});}
        });offlineSession=session;new Thread(session,"lbt-offline-mic").start();
    }
    String speechModeLabel(){return modeLabel(speechMode);}
    String modeLabel(String mode){switch(mode){case "auto":return t("Tự động Online / Offline","Auto Online / Offline");case "online":return t("Ưu tiên Internet","Network preferred");case "base":return t("AI cân bằng – Whisper Base","Balanced AI – Whisper Base");case "quick":return t("Vosk nhanh","Vosk quick");case "system":return t("Mic hệ thống offline","Offline device mic");default:return t("AI chính xác","AI accuracy");}}
    void chooseFallback(){if(busy||recording)return;String[] values={"ai","base","quick","system"};String[] names=Arrays.stream(values).map(this::modeLabel).toArray(String[]::new);new AlertDialog.Builder(this).setTitle(t("Khi mất mạng","When offline")).setSingleChoiceItems(names,Arrays.asList(values).indexOf(fallbackMode),(d,i)->{fallbackMode=values[i];prefs.edit().putString("fallbackMode",fallbackMode).apply();d.dismiss();stash();render();}).setNegativeButton(t("Đóng","Close"),null).show();}
    void chooseSpeechMode(){if(busy||recording)return;String[] modes={"auto","online","ai","base","quick","system"};String[] labels=Arrays.stream(modes).map(this::modeLabel).toArray(String[]::new);
        int selected=Arrays.asList(modes).indexOf(speechMode);
        new AlertDialog.Builder(this).setTitle(t("Chọn bộ nhận dạng","Choose speech engine")).setSingleChoiceItems(labels,selected,(d,i)->{speechMode=modes[i];prefs.edit().putString("hybridMode",speechMode).apply();d.dismiss();stash();render();}).setNegativeButton(t("Đóng","Close"),null).show();}
    void recognized(String value,String from,String to){if(reviewSpeech)editRecognized(value,from,to,true);else translate(value,from,to,true);}
    void editRecognized(String value,String from,String to,boolean speech){
        if(busy||recording)return;EditText edit=new EditText(this);edit.setText(value);edit.setTextSize(19);edit.setMinLines(2);edit.setPadding(dp(18),dp(14),dp(18),dp(14));
        new AlertDialog.Builder(this).setTitle(t("Kiểm tra câu ","Review ")+name(from)).setView(edit)
            .setPositiveButton(t("Dịch và đọc","Translate and speak"),(d,w)->translate(edit.getText().toString(),from,to,speech))
            .setNegativeButton(t("Hủy","Cancel"),null).show();
    }
    void startAiMic(String from,String to,String pack){
        recording=true;sayStatus(t("Đang mở mic AI…","Opening AI microphone…"));final int token=seq;
        AiSpeech.Session session=new AiSpeech.Session(this,from,pack,reduceNoise,new AiSpeech.Listener(){
            public void listening(){handler.post(()->{if(recording&&seq==token)sayStatus(t("Đang nghe ","Listening in ")+name(from)+" · "+AiSpeech.label(pack));});}
            public void processing(){handler.post(()->{if(recording&&seq==token)sayStatus(t("AI đang nhận dạng trên máy…","AI recognizing on device…"));});}
            public void result(String text){handler.post(()->{if(seq!=token||offlineSession==null)return;offlineSession=null;recording=false;if(text.isEmpty())sayStatus(t("Không nghe rõ. Bấm mic và nói lại.","No speech recognized. Tap and try again."));else recognized(text,from,to);});}
            public void error(String message){handler.post(()->{if(seq!=token||offlineSession==null)return;offlineSession=null;recording=false;sayStatus(t("AI lỗi: ","AI error: ")+message);new AlertDialog.Builder(MainActivity.this).setTitle(t("Không nhận được giọng AI","AI speech unavailable")).setMessage(statusMessage+"\n"+t("Có thể đổi sang Vosk hoặc mic hệ thống trong màn hình Dịch.","You can switch to Vosk or the device mic on Translate.")).setPositiveButton(t("Chọn bộ nhận dạng","Choose engine"),(d,w)->chooseSpeechMode()).setNegativeButton(t("Đóng","Close"),null).show();});}
        });offlineSession=session;new Thread(session,"lbt-ai-mic").start();
    }
    void downloadAi(String code,Runnable then){
        if(busy||recording)return;busy=true;ProgressDialog dialog=new ProgressDialog(this);
        dialog.setTitle(t("Tải ","Download ")+AiSpeech.label(code));dialog.setMessage(("base".equals(code)?t("Khoảng 60 MB","Approx. 60 MB"):t("Khoảng 190 MB","Approx. 190 MB"))+" · SHA-256");dialog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);dialog.setMax(100);dialog.setCancelable(false);dialog.show();
        new Thread(()->{try{AiSpeech.download(this,code,p->handler.post(()->dialog.setProgress(p)));handler.post(()->{if(isFinishing()||isDestroyed())return;busy=false;dialog.dismiss();toast(t("Gói AI đã xác minh và lưu offline.","AI model verified and installed offline."));if(then!=null)then.run();else{stash();render();}});}
        catch(Exception|LinkageError e){handler.post(()->{if(isFinishing()||isDestroyed())return;busy=false;dialog.dismiss();toast(t("Không tải được AI: ","AI download failed: ")+e.getMessage());});}},"ai-model-download").start();
    }
    void aiPack(String code){
        if(busy||recording)return;boolean ready=AiSpeech.installed(this,code);String message="base".equals(code)?t("Whisper Base đa ngôn ngữ · khoảng 60 MB. Nhanh hơn dự kiến nhưng có thể giảm độ chính xác.","Multilingual Whisper Base · approx. 60 MB. Expected faster but potentially less accurate."):"vi".equals(code)?t("Mô hình chuyên tiếng Việt · khoảng 190 MB.","Vietnamese-specific model · approx. 190 MB."):t("Mô hình dùng chung cho các ngôn ngữ Whisper hỗ trợ, chỉ tải một lần · khoảng 190 MB.","One shared model for supported Whisper languages · approx. 190 MB.");
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(AiSpeech.label(code)).setMessage(message+"\n"+(ready?t("✓ Đã cài, SHA-256 đã xác minh.","✓ Installed, SHA-256 verified."):t("Chưa cài.","Not installed."))).setPositiveButton(ready?t("Tải lại","Redownload"):t("Tải gói AI","Download"),(d,w)->downloadAi(code,null)).setNegativeButton(t("Đóng","Close"),null);
        if(ready)b.setNeutralButton(t("Xóa gói","Remove"),(d,w)->new AlertDialog.Builder(this).setMessage(t("Xóa mô hình AI? Mô hình dùng chung sẽ bị xóa cho tất cả ngôn ngữ liên quan.","Remove this AI model? Shared model is removed for all associated languages.")).setPositiveButton(t("Xóa","Remove"),(dd,ww)->{try{AiSpeech.remove(this,code);AiSpeech.releaseAsync();render();}catch(Exception e){toast(e.getMessage());}}).setNegativeButton(t("Hủy","Cancel"),null).show());b.show();
    }
    void downloadSpeech(String code,Runnable then){
        if(busy||recording)return;busy=true;
        ProgressDialog dialog=new ProgressDialog(this);dialog.setTitle(t("Tải gói mic ","Downloading microphone pack ")+name(code));dialog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);dialog.setMax(100);dialog.setCancelable(false);dialog.show();
        new Thread(()->{try{OfflineSpeech.download(this,code,p->handler.post(()->dialog.setProgress(p)));handler.post(()->{if(isFinishing()||isDestroyed())return;busy=false;dialog.dismiss();toast(t("Đã tải gói mic offline.","Offline microphone pack installed."));if(then!=null)then.run();else render();});}
        catch(Exception|LinkageError e){handler.post(()->{if(isFinishing()||isDestroyed())return;busy=false;dialog.dismiss();toast(t("Không tải được gói mic: ","Speech model download failed: ")+e.getMessage());});}},"lbt-speech-download").start();
    }
    void systemMic(int side,String from,String to){
        if(!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){sayStatus(t("Điện thoại không có nhận giọng offline. Dùng nhập chữ.","No on-device recognizer. Use text input."));return;}
        try{stopRecording();final SpeechRecognizer r=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);recognizer=r;listeningSide=side;recording=true;
            r.setRecognitionListener(new RecognitionListener(){
                public void onReadyForSpeech(Bundle b){if(recognizer==r)sayStatus(t("Đang nghe ","Listening in ")+name(from)+"…");}
                public void onBeginningOfSpeech(){} public void onRmsChanged(float rms){} public void onBufferReceived(byte[] b){} public void onEndOfSpeech(){if(recognizer==r)sayStatus(t("Đang nhận dạng…","Recognizing…"));}
                public void onError(int e){if(recognizer!=r)return;stopRecording();sayStatus(e==SpeechRecognizer.ERROR_NO_MATCH||e==SpeechRecognizer.ERROR_SPEECH_TIMEOUT?t("Không nghe rõ, hãy nói lại.","No speech recognized; try again."):t("Mic hệ thống lỗi (","Device mic error (")+e+"). "+t("Tải gói mic offline trong Gói dịch.","Download offline speech pack in Models."));}
                public void onResults(Bundle b){if(recognizer!=r)return;ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);stopRecording();if(a!=null&&!a.isEmpty())recognized(a.get(0),from,to);else sayStatus(t("Không nghe rõ.","Nothing recognized."));}
                public void onPartialResults(Bundle b){if(recognizer!=r)return;ArrayList<String>a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(a!=null&&!a.isEmpty())sayStatus(a.get(0));} public void onEvent(int type,Bundle b){}
            });r.startListening(speechIntent(from));sayStatus(t("Đang khởi động mic…","Starting microphone…"));
        }catch(Exception e){stopRecording();sayStatus(e.getLocalizedMessage());}
    }
    void stopRecording(){recording=false;OfflineSpeech.Turn session=offlineSession;offlineSession=null;if(session!=null)session.cancel();SpeechRecognizer r=recognizer;recognizer=null;if(r!=null){try{r.cancel();r.destroy();}catch(Exception ignored){}}}
    @Override public void onRequestPermissionsResult(int request,String[] p,int[] res){super.onRequestPermissionsResult(request,p,res);if(request==MIC_PERMISSION&&res.length>0&&res[0]==PackageManager.PERMISSION_GRANTED)mic(pendingSide);else if(request==MIC_PERMISSION)toast(t("Cần quyền mic để đàm thoại.","Microphone permission required."));}
    void initVoice(){
        ttsInitializing=true;ttsReady=false;
        if(tts!=null){tts.stop();tts.shutdown();}
        tts=new TextToSpeech(this,s->handler.post(()->{if(isDestroyed())return;ttsInitializing=false;ttsReady=s==TextToSpeech.SUCCESS;Runnable queued=pendingVoice;pendingVoice=null;if(queued!=null)queued.run();}));
    }
    void voiceIssue(String message){
        sayStatus(message);if(isFinishing()||isDestroyed())return;
        new AlertDialog.Builder(this).setTitle(t("Chưa phát được âm thanh","Cannot play speech")).setMessage(message)
            .setPositiveButton(t("Cài giọng đọc","Install voice"),(d,w)->openVoiceSettings()).setNegativeButton(t("Đóng","Close"),null).show();
    }
    Voice offlineVoice(String code){
        Voice best=null;int bestScore=Integer.MIN_VALUE;Set<Voice> voices=tts.getVoices();
        if(voices!=null)for(Voice v:voices){
            if(v.isNetworkConnectionRequired()||!v.getLocale().getLanguage().equals(locale(code).getLanguage())||(v.getFeatures()!=null&&v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)))continue;
            int score=v.getQuality()+(v.getLocale().equals(locale(code))?1000:0);if(score>bestScore){best=v;bestScore=score;}
        }return best;
    }
    void speak(String text,String code,Runnable done){
        if(text.trim().isEmpty())return;
        if(ttsInitializing){pendingVoice=()->speak(text,code,done);sayStatus(t("Đang khởi tạo giọng đọc…","Preparing speech engine…"));return;}
        if(!ttsReady){voiceIssue(t("Máy chưa có bộ đọc văn bản. Hãy chọn bộ đọc Google hoặc Samsung và tải giọng offline.","No speech engine. Select Google or Samsung TTS and install an offline voice."));return;}
        try{
            Voice chosen=offlineVoice(code);
            if(chosen==null){voiceIssue(t("Chưa có giọng đọc offline cho ","No installed offline voice for ")+name(code)+". "+t("Bản dịch vẫn hiển thị. Cài giọng đọc rồi thử lại.","Translation remains visible. Install the voice and try again."));return;}
            if(tts.setVoice(chosen)!=TextToSpeech.SUCCESS){voiceIssue(t("Không chọn được giọng đọc.","Cannot select voice."));return;}
            tts.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            tts.setSpeechRate(prefs.getFloat("speechRate",.95f));final int generation=++voiceGeneration;final String id=UUID.randomUUID().toString();
            final int max=Math.min(3500,TextToSpeech.getMaxSpeechInputLength());List<String> chunks=new ArrayList<>();for(int pos=0;pos<text.length();){int end=Math.min(pos+max,text.length());if(end<text.length()&&Character.isHighSurrogate(text.charAt(end-1)))end--;chunks.add(text.substring(pos,end));pos=end;}
            final String lastId=id+"-"+(chunks.size()-1);
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                public void onStart(String s){if(s.startsWith(id))handler.post(()->{if(generation==voiceGeneration)sayStatus(t("Đang đọc ","Speaking ")+name(code)+"…");});}
                public void onDone(String s){if(lastId.equals(s))handler.post(()->{if(generation!=voiceGeneration)return;sayStatus(t("Đã đọc xong.","Speech finished."));if(done!=null)done.run();});}
                public void onError(String s){if(s.startsWith(id))handler.post(()->{if(generation==voiceGeneration){voiceGeneration++;tts.stop();voiceIssue(t("Không phát được. Kiểm tra gói giọng đọc offline và âm lượng đa phương tiện.","Speech failed. Check offline voice data and media volume."));}});}
            });
            for(int i=0;i<chunks.size();i++){Bundle params=new Bundle();params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,1f);if(tts.speak(chunks.get(i),i==0?TextToSpeech.QUEUE_FLUSH:TextToSpeech.QUEUE_ADD,params,id+"-"+i)==TextToSpeech.ERROR){voiceGeneration++;tts.stop();voiceIssue(t("Không phát được giọng đọc.","Speech playback unavailable."));break;}}
        }catch(Exception e){voiceIssue(t("Giọng đọc chưa khả dụng.","Voice unavailable."));}
    }
    void copy(String s){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("LBT",s));toast(t("Đã sao chép.","Copied."));}
    void fullText(String s){TextView v=txt(s,34,ink,true);v.setPadding(dp(24),dp(18),dp(24),dp(18));v.setTextIsSelectable(true);ScrollView box=new ScrollView(this);box.addView(v);new AlertDialog.Builder(this,dark?AlertDialog.THEME_DEVICE_DEFAULT_DARK:AlertDialog.THEME_DEVICE_DEFAULT_LIGHT).setView(box).setPositiveButton(t("Đóng","Close"),null).show();}
    void addHistory(String a,String b,String f,String g){JSONObject j=new JSONObject();try{j.put("a",a).put("b",b).put("f",f).put("g",g);JSONArray next=new JSONArray();next.put(j);for(int i=0;i<Math.min(history.length(),99);i++)next.put(history.get(i));history=next;prefs.edit().putString("history",history.toString()).apply();}catch(Exception ignored){}}
    void chooseOcr(boolean camera){if(busy||recording)return;stash();String[] names={t("Latin: Việt / Anh","Latin: Vietnamese / English"),t("Trung","Chinese"),t("Nhật","Japanese"),t("Hàn","Korean")};new AlertDialog.Builder(this).setTitle(t("Chữ trong ảnh","Text script")).setItems(names,(d,i)->{prefs.edit().putInt("ocrScript",i).apply();try{if(camera){startActivityForResult(new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE),CAMERA_IMAGE);}else{Intent p=new Intent(Intent.ACTION_OPEN_DOCUMENT);p.setType("image/*");p.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(p,PICK_IMAGE);}}catch(Exception e){toast(t("Không mở được camera/ảnh.","Cannot open camera/image."));}}).show();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null)return;try{InputImage image;if(request==PICK_IMAGE&&data.getData()!=null)image=InputImage.fromFilePath(this,data.getData());else if(request==CAMERA_IMAGE&&data.getExtras()!=null&&data.getExtras().get("data") instanceof android.graphics.Bitmap)image=InputImage.fromBitmap((android.graphics.Bitmap)data.getExtras().get("data"),0);else return;
        int script=prefs.getInt("ocrScript",0);TextRecognizer r=script==1?TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build()):script==2?TextRecognition.getClient(new JapaneseTextRecognizerOptions.Builder().build()):script==3?TextRecognition.getClient(new KoreanTextRecognizerOptions.Builder().build()):TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        busy=true;sayStatus(t("Đang đọc chữ…","Reading text…"));r.process(image).addOnSuccessListener(text->{busy=false;inputDraft=text.getText();current=0;render();sayStatus(inputDraft.isEmpty()?t("Không thấy chữ.","No text found."):t("Kiểm tra chữ đã nhận và bấm dịch.","Review recognized text and translate."));}).addOnFailureListener(e->{busy=false;toast(e.getLocalizedMessage());}).addOnCompleteListener(q->r.close());}catch(Exception e){toast(t("Không đọc được ảnh.","Cannot read image."));}}
    void searchBox(LinearLayout p,String initial,String hint,java.util.function.Consumer<String> changed){EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(ink);e.setHintTextColor(sub);e.setHint(hint);e.setText(initial);e.setPadding(dp(12),dp(10),dp(12),dp(10));e.setBackground(shape(surface,12,edge));add(p,e);gap(p,10);e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){changed.accept(s.toString());}public void afterTextChanged(Editable e){}});}
    boolean match(String query,String content){return content.toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT));}
    void phrasebook(){
        title(body,t("Giao tiếp nhanh","Quick phrases"),t("Mẫu câu sẵn có, không cần tải gói dịch.","Built-in phrases; no model download needed."));
        String[] ids={"all","cafe","food","travel","shopping","help"};String[] names={t("Tất cả","All"),t("Cà phê","Cafe"),t("Ăn uống","Dining"),t("Đi lại","Travel"),t("Mua sắm","Shopping"),t("Trợ giúp","Help")};
        Spinner cat=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names);cat.setAdapter(adapter);cat.setSelection(Arrays.asList(ids).indexOf(category));add(body,cat);gap(body,8);
        LinearLayout list=col();searchBox(body,phraseSearch,t("Tìm mẫu câu…","Search phrases…"),q->{phraseSearch=q;fillPhrases(list);});add(body,list);fillPhrases(list);
        cat.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> a){}public void onItemSelected(android.widget.AdapterView<?> a,View v,int pos,long id){category=ids[pos];fillPhrases(list);}});
    }
    void fillPhrases(LinearLayout list){list.removeAllViews();int count=0;for(int i=0;i<phrases.length();i++){JSONObject j=phrases.optJSONObject(i);if(j==null||(!category.equals("all")&&!j.optString("category").equals(category)))continue;String vi=j.optString("vi"),en=j.optString("en");if(!match(phraseSearch,vi+" "+en+" "+j.optString(right)))continue;count++;LinearLayout c=card(list);add(c,txt(vi,18,ink,true));add(c,txt(en,16,sub,false));String other=right.equals("vi")||right.equals("en")?"":j.optString(right);if(!other.isEmpty())add(c,txt(other,19,TEAL,true));gap(c,5);pair(c,button("♫ VI",surface,ink,()->speak(vi,"vi",null)),button("♫ EN",surface,ink,()->speak(en,"en",null)));if(!other.isEmpty()){gap(c,6);pair(c,button("♫ "+name(right),TEAL,WHITE,()->speak(other,right,null)),button(t("Chữ lớn","Full screen"),surface,ink,()->fullText(other)));}else add(c,button(t("Chữ lớn / sao chép","Full screen"),surface,ink,()->fullText(vi+"\n\n"+en)));}if(count==0)add(list,txt(t("Không tìm thấy mẫu câu.","No matching phrases."),16,sub,false));}
    void travel(){
        title(body,t("Khám phá miền Tây","Explore the Mekong Delta"),t("Cẩm nang Việt – Anh có sẵn ngoại tuyến.","Vietnamese–English offline travel guide."));
        String[] modes={"VI / EN","Tiếng Việt","English"};Spinner sp=new Spinner(this);sp.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,modes));sp.setSelection(travelMode);add(body,sp);gap(body,10);LinearLayout list=col();searchBox(body,travelSearch,t("Tìm địa điểm hoặc tỉnh…","Find a place or region…"),q->{travelSearch=q;fillPlaces(list);});add(body,list);fillPlaces(list);
        sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> a){}public void onItemSelected(android.widget.AdapterView<?> a,View v,int pos,long id){travelMode=pos;fillPlaces(list);}});
    }
    void fillPlaces(LinearLayout list){list.removeAllViews();int count=0;for(int i=0;i<places.length();i++){JSONObject j=places.optJSONObject(i);if(j==null)continue;if(!match(travelSearch,j.optString("vi")+" "+j.optString("en")+" "+j.optString("region")+" "+j.optString("regionEn")))continue;count++;LinearLayout c=card(list);
        add(c,txt(j.optString("icon","⌖")+"  "+(travelMode==2?j.optString("regionEn"):j.optString("region")),13,TEAL,true));
        if(travelMode!=2){add(c,txt(j.optString("vi"),22,ink,true));add(c,txt(j.optString("descVi"),15,ink,false));add(c,txt(j.optString("tipsVi"),13,sub,false));}
        if(travelMode!=1){gap(c,5);add(c,txt(j.optString("en"),19,travelMode==0?TEAL:ink,true));add(c,txt(j.optString("descEn"),15,ink,false));add(c,txt(j.optString("tipsEn"),13,sub,false));}
        gap(c,6);pair(c,button("♫ VI",surface,ink,()->speak(j.optString("vi")+". "+j.optString("descVi")+". "+j.optString("tipsVi"),"vi",null)),button("♫ EN",surface,ink,()->speak(j.optString("en")+". "+j.optString("descEn")+". "+j.optString("tipsEn"),"en",null)));
        gap(c,6);pair(c,button(t("⌖ Chỉ đường","⌖ Directions"),TEAL,WHITE,()->openUri("geo:0,0?q="+Uri.encode(j.optString("vi")+" "+j.optString("region")+" Việt Nam"))),button(t("Nguồn / thông tin","Source / info"),surface,ink,()->openUri(j.optString("source"))));
        }if(count==0)add(list,txt(t("Không thấy địa điểm.","No places found."),16,sub,false));}
    void openUri(String address){if(address.isEmpty())return;try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(address)));}catch(Exception e){toast(t("Không có ứng dụng mở liên kết.","No app can open the link."));}}
    void languagePacks(){
        title(body,t("Kho ngôn ngữ","Language models"),t("Dịch văn bản offline • quản lý bộ nhớ","Offline text translation • manage storage"));
        LinearLayout info=card(body);add(info,txt(t("Chuẩn bị trước khi đón khách","Prepare before welcoming guests"),19,ink,true));add(info,txt(t("ML Kit quản lý mô hình dịch. Phiên bản chính xác không được API công khai; có thể kiểm tra gói đã cài hoặc yêu cầu tải lại. Giọng nói/đọc là gói độc lập của thiết bị.","ML Kit manages translation models. Exact model versions are not exposed; check installed packs or request a fresh download. Recognition and voices are separate device models."),14,sub,false));pair(info,button(t("↻ Kiểm tra gói","↻ Check models"),TEAL,WHITE,()->refreshModels(true)),button(t("Gói giọng đọc","Voice settings"),surface,ink,()->openVoiceSettings()));
        LinearLayout ai=card(body);add(ai,txt(t("Gói AI nhận dạng","AI recognition models"),19,ink,true));add(ai,txt(t("AI offline không gửi âm thanh. Tải Small cho độ chính xác hoặc Base cho tốc độ; giọng đọc TTS là gói riêng.","Offline AI does not send audio. Download Small for accuracy or Base for speed; TTS voices are separate."),14,sub,false));pair(ai,button("PhoWhisper • "+(AiSpeech.installed(this,"vi")?"✓":"↓"),TEAL,WHITE,()->aiPack("vi")),button("Whisper • "+(AiSpeech.installed(this,"en")?"✓":"↓"),BLUE,WHITE,()->aiPack("en")));add(ai,button("Whisper Base (60 MB) · "+(AiSpeech.installed(this,"base")?"✓":"↓"),surface,ink,()->aiPack("base")));
        LinearLayout list=col();searchBox(body,langSearch,t("Tìm ngôn ngữ…","Find languages…"),q->{langSearch=q;fillLanguages(list);});add(body,list);fillLanguages(list);
        add(body,txt("Translation by Google",11,sub,false));
    }
    void fillLanguages(LinearLayout list){list.removeAllViews();for(String c:lang.keySet()){if(!match(langSearch,lang.get(c)+" "+nativeNames.get(c)+" "+c))continue;LinearLayout p=card(list);add(p,txt(name(c)+"  ·  "+c.toUpperCase(Locale.ROOT),18,ink,true));add(p,txt(c.equals("en")?t("Ngôn ngữ trung gian tích hợp","Built-in pivot language"):(ready(c)?t("✓ Đã tải","✓ Downloaded"):t("Chưa tải","Not downloaded")),13,ready(c)?TEAL:sub,true));if(!c.equals("en")){
        pair(p,button(ready(c)?t("Tải lại","Refresh download"):t("↓ Tải gói","↓ Download"),TEAL,WHITE,()->{if(busy||recording)return;if(ready(c))new AlertDialog.Builder(this).setTitle(t("Tải lại mô hình?","Refresh model?")).setMessage(t("Xóa gói cũ rồi tải lại qua Internet; không đảm bảo có phiên bản mới.","Deletes the current pack and downloads again; a newer version is not guaranteed.")).setNegativeButton(t("Hủy","Cancel"),null).setPositiveButton(t("Tải lại","Refresh"),(d,w)->removeModel(c,true)).show();else downloadMany(Collections.singletonList(c),0);}),button(t("Xóa","Delete"),surface,ink,()->{if(!ready(c)||busy||recording)return;new AlertDialog.Builder(this).setMessage(t("Xóa gói dịch ","Delete translation model ")+name(c)+"?").setNegativeButton(t("Hủy","Cancel"),null).setPositiveButton(t("Xóa","Delete"),(d,w)->removeModel(c,false)).show();}));}
        gap(p,5);if(AiSpeech.supports(c)){add(p,txt(AiSpeech.label(c)+" · "+(AiSpeech.installed(this,c)?t("✓ Đã tải","✓ Installed"):t("Chưa tải","Not installed")),13,sub,false));add(p,button(t("Gói AI chính xác","AI speech model"),TEAL,WHITE,()->aiPack(c)));}if(OfflineSpeech.PACKS.containsKey(c))add(p,txt(OfflineSpeech.installed(this,c)?t("✓ Mic LBT offline đã tải","✓ LBT offline mic installed"):t("Mic LBT offline: chưa tải","LBT offline mic: not downloaded"),13,sub,false));pair(p,button(t("Gói nhận giọng","Speech model"),surface,ink,()->speechModel(c)),button(t("Thử giọng đọc","Test voice"),surface,ink,()->{String sample="";for(int i=0;i<phrases.length();i++){sample=phrases.optJSONObject(i).optString(c);if(!sample.isEmpty())break;}if(sample.isEmpty())sample=name(c);speak(sample,c,null);}));
    }}
    void removeModel(String c,boolean again){if(busy||recording)return;clearTranslators();busy=true;models.deleteDownloadedModel(model(c)).addOnSuccessListener(v->{installed.remove(c);busy=false;if(again)downloadMany(Collections.singletonList(c),0);else refreshModels(true);}).addOnFailureListener(e->{busy=false;toast(e.getLocalizedMessage());});}
    void speechModel(String c){if(recording||busy)return;if(OfflineSpeech.PACKS.containsKey(c)){if(OfflineSpeech.installed(this,c)){toast(t("Gói mic LBT đã cài: ","LBT speech pack installed: ")+name(c));}else downloadSpeech(c,null);return;}if(!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){toast(t("Thiết bị không hỗ trợ nhận giọng offline.","No on-device recognizer."));return;}if(Build.VERSION.SDK_INT<33){toast(t("Hãy tải gói nhận giọng từ cài đặt bàn phím/Google của thiết bị.","Install offline speech packs through device settings."));return;}
        try{SpeechRecognizer r=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);if(Build.VERSION.SDK_INT>=34){r.triggerModelDownload(speechIntent(c),getMainExecutor(),new ModelDownloadListener(){public void onProgress(int i){sayStatus(t("Tải giọng nói ","Speech download ")+i+"%");}public void onSuccess(){toast(t("Đã tải gói nhận giọng.","Speech model downloaded."));r.destroy();}public void onScheduled(){toast(t("Thiết bị đã lên lịch tải.","Download scheduled by device."));r.destroy();}public void onError(int e){toast(t("Không tải được gói giọng: ","Speech model unavailable: ")+e);r.destroy();}});}else{r.triggerModelDownload(speechIntent(c));toast(t("Đã yêu cầu hệ thống tải gói.","Requested device model download."));handler.postDelayed(r::destroy,15000);}}catch(Exception e){toast(t("Không thể yêu cầu gói giọng nói.","Cannot request speech model."));}}
    void openVoiceSettings(){voiceSettingsOpened=true;new AlertDialog.Builder(this).setTitle(t("Cài đặt bộ đọc giọng nói","Voice engine settings")).setMessage(t("Chọn Google hoặc Samsung, tải giọng Việt và giọng của khách; chỉnh âm lượng đa phương tiện.","Select Google or Samsung, install both languages and check media volume.")).setPositiveButton(t("Tải giọng đọc","Install voice"),(d,w)->{try{startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA));}catch(Exception e){openTtsSystem();}}).setNeutralButton(t("Chọn bộ đọc","Choose engine"),(d,w)->openTtsSystem()).setNegativeButton(t("Hủy","Cancel"),(d,w)->voiceSettingsOpened=false).show();}
    void openTtsSystem(){try{startActivity(new Intent("com.android.settings.TTS_SETTINGS"));}catch(Exception e){startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));}}
    @Override protected void onResume(){super.onResume();if(voiceSettingsOpened){voiceSettingsOpened=false;initVoice();}}
    void settings(){
        title(body,t("Cài đặt","Settings"),"LBT Assistant Offline  ·  1.2.0");
        LinearLayout settings=card(body);toggle(settings,t("Giao diện tối","Dark theme"),dark,b->{dark=b;prefs.edit().putBoolean("dark",b).apply();render();});toggle(settings,t("Giao diện tiếng Anh","English interface"),english,b->{english=b;prefs.edit().putBoolean("english",b).apply();render();});toggle(settings,t("Tự đọc bản dịch (mic và văn bản)","Speak voice and text translations"),autoSpeak,b->{autoSpeak=b;prefs.edit().putBoolean("speak",b).apply();});toggle(settings,t("Lưu lịch sử dịch trên máy","Store local translation history"),saveHistory,b->{saveHistory=b;prefs.edit().putBoolean("historyEnabled",b).apply();});
        add(settings,button(t("Bộ nhận dạng: ","Speech engine: ")+speechModeLabel(),surface,ink,()->chooseSpeechMode()));add(settings,button(t("Khi mất mạng: ","Offline fallback: ")+modeLabel(fallbackMode),surface,ink,()->chooseFallback()));toggle(settings,t("Cho phép mic gửi âm thanh qua mạng","Allow network speech provider"),networkSpeechAllowed,b->{networkSpeechAllowed=b;prefs.edit().putBoolean("networkSpeechAllowed",b).apply();});toggle(settings,t("Kiểm tra câu trước khi dịch","Review recognized text before translation"),reviewSpeech,b->{reviewSpeech=b;prefs.edit().putBoolean("reviewSpeech",b).apply();});toggle(settings,t("Lọc ồn mic AI (nếu máy hỗ trợ)","AI noise suppression (if supported)"),reduceNoise,b->{reduceNoise=b;prefs.edit().putBoolean("reduceNoise",b).apply();});
        add(settings,txt(t("Tốc độ phát âm","Speech rate"),16,ink,true));SeekBar speed=new SeekBar(this);speed.setMax(100);speed.setProgress((int)((prefs.getFloat("speechRate",.95f)-.5f)*100));speed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean u){if(u)prefs.edit().putFloat("speechRate",.5f+v/100f).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});add(settings,speed);add(settings,button(t("Cài đặt giọng đọc offline","Offline voice settings"),surface,ink,()->openVoiceSettings()));
        LinearLayout data=card(body);add(data,txt(t("Dữ liệu du lịch","Travel data"),19,ink,true));add(data,txt(t("Phiên bản: ","Version: ")+prefs.getInt("placesVersion",1)+"  ·  "+places.length()+" "+t("địa điểm","places"),14,sub,false));
        add(data,txt(t("Nhập URL HTTPS của manifest dữ liệu do anh quản lý (chưa có máy chủ mặc định).","Enter the HTTPS manifest URL you maintain (no default server configured)."),14,sub,false));EditText url=new EditText(this);url.setTextColor(ink);url.setSingleLine(true);url.setHint("https://…/manifest.json");url.setText(prefs.getString("updateUrl",""));add(data,url);add(data,button(t("Kiểm tra & cập nhật","Check & update"),TEAL,WHITE,()->{String u=url.getText().toString().trim();prefs.edit().putString("updateUrl",u).apply();checkUpdate(u);}));
        LinearLayout hist=card(body);add(hist,txt(t("Lịch sử","History")+"  ·  "+history.length(),19,ink,true));for(int i=0;i<Math.min(20,history.length());i++){JSONObject j=history.optJSONObject(i);if(j==null)continue;add(hist,txt(j.optString("a")+"\n"+j.optString("b"),15,ink,false));add(hist,button(t("Sao chép bản dịch","Copy translation"),surface,ink,()->copy(j.optString("b"))));}
        add(hist,button(t("Xóa lịch sử","Clear history"),surface,ink,()->new AlertDialog.Builder(this).setMessage(t("Xóa toàn bộ lịch sử trên máy?","Delete local history?")).setNegativeButton(t("Hủy","Cancel"),null).setPositiveButton(t("Xóa","Delete"),(d,i)->{history=new JSONArray();prefs.edit().remove("history").apply();render();}).show()));
        LinearLayout help=card(body);add(help,txt(t("Hướng dẫn & giới thiệu","Help & about"),19,ink,true));add(help,txt(t("1. Tải hai gói dịch cần thiết khi có mạng.\n2. Tải gói nhận giọng và giọng đọc của điện thoại.\n3. Bật chế độ máy bay để thử trước khi sử dụng.\n4. Đàm thoại luân phiên ở nơi yên tĩnh. Nếu thiếu giọng nói, hãy dùng nhập chữ.\n5. Không dựa hoàn toàn vào bản dịch tự động khi xử lý thông tin y tế, dị ứng hoặc pháp lý.\n\nPhát triển theo yêu cầu LBT • v1.2.0\nKhông cần đăng nhập, không lưu âm thanh.","1. Download both translation models while online.\n2. Install device speech-recognition and voice packs.\n3. Test in airplane mode before use.\n4. Speak in turns in a quiet place. Use typing if speech is unavailable.\n5. Do not rely solely on machine translation for medical, allergy or legal matters.\n\nDeveloped for LBT • v1.2.0\nNo account required; no audio recordings saved."),14,sub,false));add(help,txt("Translation: Google ML Kit | ASR: PhoWhisper (VinAI), Whisper (OpenAI), whisper.cpp (MIT), Vosk (Apache 2.0)",12,sub,false));add(help,button(t("Tài liệu ML Kit","ML Kit documentation"),surface,ink,()->openUri("https://developers.google.com/ml-kit/language/translation")));
    }
    void toggle(LinearLayout p,String label,boolean v,java.util.function.Consumer<Boolean> cb){Switch s=new Switch(this);s.setText(label);s.setTextColor(ink);s.setTextSize(15);s.setPadding(0,dp(8),0,dp(8));s.setChecked(v);s.setOnCheckedChangeListener((a,b)->cb.accept(b));add(p,s);}
    void checkUpdate(String u){if(busy||recording)return;if(!u.startsWith("https://")){toast(t("Nhập URL HTTPS hợp lệ.","Enter a valid HTTPS URL."));return;}busy=true;toast(t("Đang kiểm tra…","Checking…"));new Thread(()->{try{JSONObject manifest=new JSONObject(fetch(u,256000));int version=manifest.getInt("version");if(version<=prefs.getInt("placesVersion",1)){handler.post(()->{busy=false;toast(t("Không có dữ liệu mới.","No new content."));});return;}String dataUrl=manifest.getString("places_url");String json=fetch(dataUrl,1000000);String sha=manifest.getString("sha256");byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(json.getBytes(StandardCharsets.UTF_8));StringBuilder h=new StringBuilder();for(byte b:hash)h.append(String.format(Locale.ROOT,"%02x",b&255));if(!h.toString().equalsIgnoreCase(sha))throw new IOException("SHA-256 mismatch");JSONArray arr=new JSONArray(json);if(arr.length()==0||arr.length()>500)throw new IOException("Invalid place count");for(int i=0;i<arr.length();i++){JSONObject j=arr.getJSONObject(i);for(String field:new String[]{"vi","en","region","regionEn","descVi","descEn","tipsVi","tipsEn","source"})if(j.getString(field).trim().isEmpty())throw new IOException("Missing "+field);if(!j.getString("source").startsWith("https://"))throw new IOException("Invalid source");}handler.post(()->{busy=false;new AlertDialog.Builder(this).setTitle(t("Có bản mới","Update available")).setMessage("v"+version+" · "+arr.length()+" "+t("địa điểm. Áp dụng?","places. Apply?")).setNegativeButton(t("Hủy","Cancel"),null).setPositiveButton(t("Cập nhật","Update"),(d,w)->{prefs.edit().putInt("placesVersion",version).putString("placesOverride",json).apply();places=arr;render();toast(t("Đã cập nhật.","Updated."));}).show();});}catch(Exception e){handler.post(()->{busy=false;toast(t("Lỗi cập nhật: ","Update failed: ")+e.getMessage());});}}).start();}
    String fetch(String url,int max)throws Exception{URL u=new URL(url);if(!u.getProtocol().equals("https"))throw new IOException("HTTPS required");javax.net.ssl.HttpsURLConnection c=(javax.net.ssl.HttpsURLConnection)u.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(12000);try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("File too large");out.write(b,0,n);}return out.toString("UTF-8");}}finally{c.disconnect();}}
    @Override public void onBackPressed(){if(recording){autoCycleCancel();stopRecording();sayStatus(t("Đã dừng mic.","Microphone stopped."));return;}if(current!=0){switchTo(0);return;}super.onBackPressed();}
    @Override public void onTrimMemory(int level){super.onTrimMemory(level);if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW&&!recording){AiSpeech.releaseAsync();if(!busy)clearTranslators();}}
    @Override protected void onStop(){super.onStop();stopRecording();autoCycleCancel();}
    @Override protected void onDestroy(){super.onDestroy();stopRecording();if(tts!=null){tts.stop();tts.shutdown();}clearTranslators();AiSpeech.releaseAsync();handler.removeCallbacksAndMessages(null);}
}



