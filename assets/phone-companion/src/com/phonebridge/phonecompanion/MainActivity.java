package com.phonebridge.phonecompanion;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.Context;
import android.os.Build;
import android.content.ActivityNotFoundException;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.RecognizerIntent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.*;
import org.json.JSONObject;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;
import java.security.*;
import java.security.cert.*;

public final class MainActivity extends Activity {
    private static final int SPEECH=11;
    private static final String ENDPOINT="http://127.0.0.1:8768";
    private static final int BG=Color.rgb(13,25,39), FG=Color.rgb(236,247,247), MUTED=Color.rgb(156,183,195);
    private EditText command, token;
    private TextView status, bridgeStatus, voiceStatus,pairStatus;
    private Spinner durationPicker;
    private boolean pairedMode=false;
    private Button armButton;
    private boolean resumed=false, armed=false, polling=false;
    private long armUntil=0;
    private int generation=0;
    private String sessionToken="",sessionEndpoint=ENDPOINT,sessionPin="";
    private final Set<String> usedIds=new HashSet<>();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService network=Executors.newSingleThreadExecutor();
    static final Map<String,String[]> APPS=new HashMap<>();
    static {
        APPS.put("parked",new String[]{"com.bartixxx.parked"});
        APPS.put("maps",new String[]{"com.google.android.apps.maps"});
        APPS.put("chatgpt",new String[]{"com.openai.chatgpt"});
        APPS.put("calculator",new String[]{"com.sec.android.app.popupcalculator","com.google.android.calculator"});
        APPS.put("clock",new String[]{"com.sec.android.app.clockpackage","com.google.android.deskclock"});
        APPS.put("camera",new String[]{"com.sec.android.app.camera","com.android.camera2"});
    }
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private TextView text(String s,int sp,int color,boolean bold){
        TextView v=new TextView(this); v.setText(s);v.setTextSize(sp);v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;
    }
    private void add(LinearLayout box, View v,int gap) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin=dp(gap); box.addView(v,p);
    }
    private Button button(String label, View.OnClickListener listener) {
        Button b=new Button(this);b.setText(label); b.setAllCaps(false);b.setTextSize(16);b.setOnClickListener(listener);return b;
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG); getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG); if(android.os.Build.VERSION.SDK_INT>=30){scroll.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets i=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout()|android.view.WindowInsets.Type.ime());v.setPadding(i.left,i.top,i.right,i.bottom);return insets;});}
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(24),dp(22),dp(24),dp(18));scroll.addView(content);setContentView(scroll);
        add(content,text("PRIVATE  /  手機伴侶",12,Color.rgb(98,218,200),true),9);
        add(content,text("廣東話指令",30,FG,true),6);
        add(content,text("導航 · 開 App · 開撥號器",15,MUTED,false),18);
        command=new EditText(this);command.setHint("例如：帶我去 British Museum");command.setTextColor(FG);command.setHintTextColor(MUTED);command.setTextSize(17);command.setSingleLine(false);command.setInputType(android.text.InputType.TYPE_CLASS_TEXT);add(content,command,8);
        add(content,button("執行文字指令",v->executeLocal(command.getText().toString())),6);
        add(content,button("撳一下講廣東話",v->speech()),6);
        voiceStatus=text("語音會使用手機所選辨識服務；可能需要網絡。按掣先聽，唔會長開咪。",13,MUTED,false);add(content,voiceStatus,12);
        status=text("準備就緒",16,Color.rgb(98,218,200),true);add(content,status,16);
        add(content,text("免提行程（可選）",21,FG,true),5);
        add(content,text("限時模式有不攔截觸碰嘅指示浮窗；長期待命只顯示通知。鎖屏或熄屏唔接收指令，停止掣在通知及本 App。",14,MUTED,false),6);
        durationPicker=new Spinner(this);
        ArrayAdapter<String> choices=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"10 分鐘","30 分鐘","60 分鐘"});
        durationPicker.setAdapter(choices);durationPicker.setSelection(1);add(content,durationPicker,6);
        add(content,button("開始免提 ＋ 開 ChatGPT",v->startHandsfree(false,false)),5);
        add(content,button("長期待命（直到停止） ＋ 開 ChatGPT",v->confirmStandby()),5);
        add(content,button("本人設定浮窗／通知權限",v->manageTripPermissions()),5);
        add(content,button("停止免提行程",v->{stopService(new Intent(this,TripModeService.class));status.setText("已要求停止免提行程。");}),12);
        add(content,text("指令例子",19,FG,true),5);
        add(content,text("帶我去 Liverpool Airport\n開 Google Maps / 開計數機 / 開 ChatGPT\n開撥號器 01234567890（只打開，唔會自動打出）",14,MUTED,false),16);
        add(content,text("私人連線橋接 · 測試模式",19,FG,true),6);
        add(content,text("USB 只連本機；Tailnet 只接受指定私人 IP 同 HTTPS 憑證指紋。輸入一次性配對碼；離開前景或鎖屏即停止。",14,MUTED,false),9);
        token=new EditText(this);token.setHint("電腦嘅配對碼");token.setTextColor(FG);token.setHintTextColor(MUTED);token.setSingleLine(true);token.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);token.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);token.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);token.setOnEditorActionListener((view,action,event)->{if(action==android.view.inputmethod.EditorInfo.IME_ACTION_DONE || (event!=null&&event.getKeyCode()==android.view.KeyEvent.KEYCODE_ENTER)){hideKeyboard();armBridge();return true;}return false;});add(content,token,6);
        pairStatus=text(readRemembered()==null?"未儲存一次配對":"已安全儲存一次配對",15,Color.rgb(98,218,200),true);add(content,pairStatus,6);
        add(content,button("儲存一次配對碼（PAIR1）",v->rememberPair()),6);
        add(content,button("解除本機配對",v->forgetPair()),7);
        armButton=button("啟用私人橋接",v->{if(armed) stopBridge("已停用"); else armBridge();});add(content,armButton,7);
        bridgeStatus=text("未啟用；無背景控制。",14,MUTED,false);add(content,bridgeStatus,12);
        add(content,text("無 Root、無無障礙服務、無畫面截取、無通訊錄／短訊權限。唔會更改 ChatGPT 預設助手。",12,MUTED,false),4);
    }
    private boolean unlocked(){KeyguardManager k=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);return k!=null&&!k.isKeyguardLocked();}
    private static String clean(String s){return s==null?"":s.trim().replaceAll("\\s+"," ");}
    private static String appAlias(String s){
        String l=clean(s).toLowerCase(Locale.ROOT);
        switch(l) {
            case "map":case "maps":case "google maps":case "Google 地圖":case "google 地圖":case "地圖":return "maps";
            case "chatgpt":case "chat gpt":return "chatgpt";
            case "計數機":case "計算機":case "calculator":return "calculator";
            case "時鐘":case "鬧鐘":case "clock":return "clock";
            case "相機":case "camera":return "camera";
            case "parked":case "泊車":return "parked";
            default:return "";
        }
    }
    private void executeLocal(String input){
        String t=clean(input);String lower=t.toLowerCase(Locale.ROOT);
        String[] prefixes={"幫我導航去","幫我帶我去","幫我導航到","導航去","導航到","帶我去","去返","去","navigate to ","directions to ","take me to "};
        for(String p:prefixes)if(lower.startsWith(p)) {dispatch("navigate",clean(t.substring(p.length())));return;}
        String[] appPrefixes={"幫我打開","幫我開","打開","開啟","開","open "};
        for(String p:appPrefixes)if(lower.startsWith(p)){
            String a=clean(t.substring(p.length()));
            if(a.startsWith("撥號器")){dispatch("dial",clean(a.substring(3)));return;}
            dispatch("open",appAlias(a));return;
        }
        if(lower.startsWith("dial ")){dispatch("dial",clean(t.substring(5)));return;}
        status.setText("未識別指令。試：帶我去 Liverpool Airport");
    }
    private boolean valid(String action,String arg){return TripGate.valid(action,arg);}
    private boolean dispatch(String action,String arg){
        if (!resumed||!unlocked()){status.setText("手機未解鎖或 App 不在前景，未執行。");return false;}
        if("install".equals(action)||"install-status".equals(action)){status.setText("APK 請求只支援已配對長期待命。");return false;}
        if(!valid(action,arg)){status.setText("未執行：指令不在允許範圍內。");return false;}
        try{
            if("navigate".equals(action)){
                Uri u=Uri.parse("https://www.google.com/maps/dir/?api=1&travelmode=driving&destination="+Uri.encode(arg));
                Intent i=new Intent(Intent.ACTION_VIEW,u).setPackage("com.google.android.apps.maps");startActivity(i);
                status.setText("已打開 Google Maps 路線預覽。");
            }else if("open".equals(action)){
                Intent i=null;for(String p:APPS.get(arg)){i=getPackageManager().getLaunchIntentForPackage(p);if(i!=null)break;}
                if(i==null){status.setText("未搵到指定 App。");return false;}startActivity(i);status.setText("已打開 "+arg+"。");
            }else if("dial".equals(action)){startActivity(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",arg,null)));status.setText("已打開撥號器；未打電話。");}
            else if("settings".equals(action)){startActivity(DailyControls.settings(arg));status.setText("已開啟指定設定頁；未自動更改系統權限。");}
            else if("volume".equals(action)||"media".equals(action)){boolean ok=DailyControls.apply(this,action,arg);status.setText(ok?"已接受日常控制指令。":"未能執行。");return ok;}
            return true;
        }catch(ActivityNotFoundException|SecurityException ex){status.setText("Android 未能開啟指定功能。");return false;}
    }
    private void manageTripPermissions(){
        if(!resumed||!unlocked())return;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},41);return;
        }
        if(!android.provider.Settings.canDrawOverlays(this)){
            // For recent Android versions this may open the top-level special access list.
            try{startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}
            catch(ActivityNotFoundException e){status.setText("請在 Android 設定搜尋「顯示在其他應用程式上層」。");}return;
        }
        if(!TripModeService.permissions(this)){status.setText("請開啟本 App 通知；未授權就唔會使用免提。");return;}
        status.setText("浮窗及通知已獲你授權；可開始免提行程。");
    }
    private void confirmStandby(){
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(20*getResources().getDisplayMetrics().density);body.setPadding(pad,pad,pad,0);
        TextView detail=new TextView(this);
        detail.setText("保持通知顯示，直到你停止或 Android 結束服務。螢幕熄或鎖屏即暫停；自行解鎖後只限新指令。唔會錄音、讀屏或自動開機啟用。電腦仍須在線。");
        body.addView(detail);
        CheckBox keep=new CheckBox(this);keep.setText("清除最近使用程式後仍保持待命（可經通知停止）");keep.setChecked(true);
        body.addView(keep);
        new android.app.AlertDialog.Builder(this).setTitle("開啟長期待命？").setView(body)
            .setNegativeButton("取消",null).setPositiveButton("開啟待命",(d,w)->startHandsfree(true,keep.isChecked())).show();
    }
    private void startHandsfree(boolean standby,boolean keepAfterRecents){
        if(!resumed||!unlocked())return;
        if(TripModeService.active){status.setText("免提行程已開啟。");return;}
        if(readRemembered()==null){status.setText("請先完成一次私人配對。");return;}
        if(!TripModeService.permissions(this)){status.setText("請先由本人設定浮窗及通知權限。");return;}
        stopBridge("已切換至免提模式");
        int[] d={10,30,60};int minutes=d[durationPicker.getSelectedItemPosition()];
        Intent in=new Intent(this,TripModeService.class).setAction(TripModeService.ACTION_START).putExtra("minutes",minutes).putExtra("standby",standby).putExtra("keepAfterRecents",standby&&keepAfterRecents);
        try{startForegroundService(in);}catch(RuntimeException e){status.setText("Android 未允許啟動免提服務。");return;}
        status.setText("準備免提行程…");
        ui.postDelayed(()->{
            if(!resumed||!unlocked())return;
            if(!TripModeService.active){status.setText("免提未啟動。可用原有前景模式。");return;}
            status.setText("已啟用免提，可經通知或本 App 停止。");
            Intent chat=getPackageManager().getLaunchIntentForPackage("com.openai.chatgpt");
            if(chat!=null)startActivity(chat);
        },1200);
    }
    private void speech(){
        try{
            Intent in=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            in.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            in.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"yue-HK");in.putExtra(RecognizerIntent.EXTRA_PROMPT,"講你想去邊度／想開咩 App");
            in.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);startActivityForResult(in,SPEECH);
        }catch(ActivityNotFoundException e){voiceStatus.setText("手機未有可用語音辨識 App。可先用文字。");}
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==SPEECH&&result==RESULT_OK&&data!=null){
            ArrayList<String> resultList=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if(resultList!=null&&!resultList.isEmpty()){
                command.setText(resultList.get(0));ui.postDelayed(()->executeLocal(resultList.get(0)),200);
            }
        }
    }
    @Override protected void onResume(){super.onResume();resumed=true;if(TripModeService.active&&status!=null)status.setText("免提執行中，可用通知或停止掣停止。");}
    @Override protected void onPause(){resumed=false;stopBridge("已停止（離開前景）");super.onPause();}
    @Override protected void onDestroy(){stopBridge("已停止");network.shutdownNow();super.onDestroy();}
    private void hideKeyboard(){((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(token.getWindowToken(),0);}
    private void armBridge(){ hideKeyboard(); if(TripModeService.active){bridgeStatus.setText("請先停止免提行程。");return;}
        if(!resumed||!unlocked()){bridgeStatus.setText("請先解鎖手機");return;}
        String t=clean(token.getText().toString());
        if(t.isEmpty()){
            String remembered=readRemembered();
            if(remembered!=null){startPairedSession(remembered);return;}
        }
        if(t.startsWith("PAIR1:")){bridgeStatus.setText("請先儲存一次配對碼，再啟用。");return;}
        pairedMode=false;
        String auth=t,ep=ENDPOINT,pin="";
        if(t.startsWith("TS1:")){
            String[] p=t.split(":",-1);
            if(p.length!=4||!tailnetIp(p[1])||!p[2].matches("[A-Za-z0-9_-]{43}")||!p[3].matches("[a-f0-9]{64}")){
                bridgeStatus.setText("Tailnet 配對碼格式不正確。");return;
            }
            auth=p[2];ep="https://"+p[1]+":8768";pin=p[3];
        } else if(!t.matches("[A-Za-z0-9_-]{43}")){bridgeStatus.setText("配對碼格式不正確。");return;}
        sessionToken=auth;sessionEndpoint=ep;sessionPin=pin;token.setText("");armed=true;armUntil=SystemClock.elapsedRealtime()+600000;generation++;usedIds.clear();
        armButton.setText("停止私人橋接");bridgeStatus.setText("私人橋接開啟，等候指令。");poll();
    }
    private void stopBridge(String why){
        if(!armed)return;
        boolean revoke=pairedMode&&!sessionToken.isEmpty();
        final String auth=sessionToken,ep=sessionEndpoint,pin=sessionPin;
        armed=false;pairedMode=false;generation++;sessionToken="";sessionEndpoint=ENDPOINT;sessionPin="";usedIds.clear();
        if(revoke&&!network.isShutdown())network.submit(()->{try{request("/session/revoke",auth,"{}",ep,pin);}catch(Exception ignored){}});
        if(armButton!=null)armButton.setText("啟用私人橋接");
        if(bridgeStatus!=null)bridgeStatus.setText(why);
    }
    private static final String PAIR_ALIAS="phonebridge-phone-pair-v1";
    private static final byte[] PAIR_AAD="phonebridge-phone-pair-v1".getBytes(StandardCharsets.US_ASCII);
    static boolean validRemembered(String record){
        if(record==null)return false;
        String[] p=record.split(":",-1);
        return p.length==4&&"PAIR1".equals(p[0])&&tailnetIp(p[1])&&p[2].matches("[A-Za-z0-9_-]{43}")&&p[3].matches("[a-f0-9]{64}");
    }
    private static javax.crypto.SecretKey pairKey(boolean create)throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(!ks.containsAlias(PAIR_ALIAS)){
            if(!create)throw new GeneralSecurityException("pair missing");
            javax.crypto.KeyGenerator kg=javax.crypto.KeyGenerator.getInstance(android.security.keystore.KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            kg.init(new android.security.keystore.KeyGenParameterSpec.Builder(PAIR_ALIAS,android.security.keystore.KeyProperties.PURPOSE_ENCRYPT|android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());return kg.generateKey();
        }
        return (javax.crypto.SecretKey)ks.getKey(PAIR_ALIAS,null);
    }
    private String readRemembered(){return readSavedPair(this);}
    static String readSavedPair(Context context){
        try{
            String record=context.getSharedPreferences("private_pair",MODE_PRIVATE).getString("record","");
            if(record.isEmpty())return null;
            String[] p=record.split("\\.",-1);if(p.length!=2)return null;
            byte[] iv=android.util.Base64.decode(p[0],android.util.Base64.NO_WRAP);
            byte[] ciphertext=android.util.Base64.decode(p[1],android.util.Base64.NO_WRAP);
            javax.crypto.Cipher cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE,pairKey(false),new javax.crypto.spec.GCMParameterSpec(128,iv));
            cipher.updateAAD(PAIR_AAD);String result=new String(cipher.doFinal(ciphertext),StandardCharsets.UTF_8);
            return validRemembered(result)?result:null;
        }catch(Exception e){return null;}
    }
    private void rememberPair(){
        if(!resumed||!unlocked())return;
        if(TripModeService.active){bridgeStatus.setText("請先停止免提行程。");return;}
        String code=clean(token.getText().toString());
        if(!validRemembered(code)){bridgeStatus.setText("請輸入有效 PAIR1 一次配對碼。");return;}
        stopBridge("已停止舊連線");
        try{
            javax.crypto.Cipher cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,pairKey(true));cipher.updateAAD(PAIR_AAD);
            String rec=android.util.Base64.encodeToString(cipher.getIV(),android.util.Base64.NO_WRAP)+"."+android.util.Base64.encodeToString(cipher.doFinal(code.getBytes(StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);
            if(!getSharedPreferences("private_pair",MODE_PRIVATE).edit().putString("record",rec).commit())throw new IOException("storage failed");
            hideKeyboard();token.setText("");pairStatus.setText("已安全儲存一次配對");bridgeStatus.setText("之後每程只需揀時間並撳啟用。");
        }catch(Exception e){bridgeStatus.setText("配對儲存失敗，未啟用。");}
    }
    private void forgetPair(){
        new android.app.AlertDialog.Builder(this).setTitle("解除本機配對？")
          .setMessage("會停止連線並刪除本機配對；日後需重新明確配對。")
          .setNegativeButton("取消",null).setPositiveButton("解除配對",(d,w)->{
              stopBridge("已停止連線");stopService(new Intent(this,TripModeService.class));try{
                  getSharedPreferences("private_pair",MODE_PRIVATE).edit().clear().commit();KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);ks.deleteEntry(PAIR_ALIAS);
              }catch(Exception ignored){}
              token.setText("");pairStatus.setText("未儲存一次配對");bridgeStatus.setText("已解除本機配對。");
          }).show();
    }
    static String proof(String secret,String challenge,int minutes)throws Exception{
        javax.crypto.Mac mac=javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(StandardCharsets.US_ASCII),"HmacSHA256"));
        byte[] sig=mac.doFinal(("PAIR1|"+challenge+"|"+minutes).getBytes(StandardCharsets.US_ASCII));
        StringBuilder hex=new StringBuilder();for(byte b:sig)hex.append(String.format(Locale.ROOT,"%02x",b&255));return hex.toString();
    }
    private void startPairedSession(String code){
        if(!validRemembered(code)||!resumed||!unlocked())return;
        int[] duration={10,30,60};final int minutes=duration[durationPicker.getSelectedItemPosition()];
        String[] p=code.split(":",-1);
        final String ep="https://"+p[1]+":8768",pin=p[3],secret=p[2];
        armed=true;pairedMode=true;armUntil=SystemClock.elapsedRealtime()+minutes*60000L;generation++;usedIds.clear();sessionToken="";sessionEndpoint=ep;sessionPin=pin;
        final int g=generation;
        armButton.setText("停止私人橋接");bridgeStatus.setText("安全握手中（手機及電腦須在線）…");
        network.submit(()->{
            String gotToken=null;long expiry=0;
            try{
                JSONObject challenge=new JSONObject(request("/challenge","",null,ep,pin));String nonce=challenge.optString("challenge");
                if(!nonce.matches("[a-f0-9]{32}")||challenge.optLong("expires")<=System.currentTimeMillis())throw new IOException("invalid challenge");
                String body=new JSONObject().put("challenge",nonce).put("minutes",minutes).put("proof",proof(secret,nonce,minutes)).toString();
                JSONObject session=new JSONObject(request("/session","",body,ep,pin));
                gotToken=session.optString("session");expiry=session.optLong("expires");
                if(!gotToken.matches("[A-Za-z0-9_-]{43}")||expiry<=System.currentTimeMillis())throw new IOException("invalid session");
            }catch(Exception e){gotToken=null;}
            final String auth=gotToken;final long expires=expiry;
            ui.post(()->{
                if(g!=generation||!armed||!resumed||!unlocked()){
                    if(auth!=null&&!network.isShutdown())network.submit(()->{try{request("/session/revoke",auth,"{}",ep,pin);}catch(Exception ignored){}});
                    return;
                }
                if(auth==null){stopBridge("安全握手失敗。請先在電腦開始行程再重試。");return;}
                sessionToken=auth;armUntil=SystemClock.elapsedRealtime()+Math.min(minutes*60000L,Math.max(0,expires-System.currentTimeMillis()));bridgeStatus.setText("已安全啟用；等候指令。");poll();
            });
        });
    }
    private static boolean tailnetIp(String input){
        if(!input.matches("[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}"))return false;
        String[] p=input.split("\\.");
        try{
            int[] a=new int[4];for(int i=0;i<4;i++){a[i]=Integer.parseInt(p[i]);if(a[i]>255||!p[i].equals(Integer.toString(a[i])))return false;}
            return a[0]==100&&a[1]>=64&&a[1]<=127;
        }catch(NumberFormatException e){return false;}
    }
    private static SSLSocketFactory pinnedTls(final String pin)throws Exception{
        final byte[] expected=new byte[32];
        for(int i=0;i<32;i++) expected[i]=(byte)Integer.parseInt(pin.substring(i*2,i*2+2),16);
        X509TrustManager tm=new X509TrustManager(){
            public java.security.cert.X509Certificate[] getAcceptedIssuers(){return new java.security.cert.X509Certificate[0];}
            public void checkClientTrusted(java.security.cert.X509Certificate[] chain,String kind)throws CertificateException{throw new CertificateException("client trust unavailable");}
            public void checkServerTrusted(java.security.cert.X509Certificate[] chain,String kind)throws CertificateException{
                if(chain==null||chain.length!=1)throw new CertificateException("unexpected certificate chain");
                chain[0].checkValidity();
                try{if(!MessageDigest.isEqual(expected,MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded())))throw new CertificateException("certificate pin mismatch");}
                catch(GeneralSecurityException e){throw new CertificateException("TLS verification failed",e);}
            }
        };
        SSLContext ssl=SSLContext.getInstance("TLS");ssl.init(null,new TrustManager[]{tm},null);return ssl.getSocketFactory();
    }
    static String request(String path,String auth,String body,String endpoint,String pin)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(endpoint+path).openConnection(Proxy.NO_PROXY);
        if(!pin.isEmpty()){
            if(!(c instanceof HttpsURLConnection))throw new IOException("TLS required");
            ((HttpsURLConnection)c).setSSLSocketFactory(pinnedTls(pin));
            // Keep platform hostname verifier; cert SAN must match the paired numeric IP.
        }
        try{
            c.setConnectTimeout(1500);c.setReadTimeout(1500);c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Authorization","Bearer "+auth);
            if(body!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream o=c.getOutputStream()){o.write(body.getBytes(StandardCharsets.UTF_8));}}
            int code=c.getResponseCode();if(code!=200)throw new IOException("status "+code);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[1024];int n;while((n=in.read(b))!=-1){if(out.size()+n>4096)throw new IOException("response too large");out.write(b,0,n);}return out.toString("UTF-8");
            }
        }finally{c.disconnect();}
    }
    private void poll(){
        if(!armed||!resumed||!unlocked()||SystemClock.elapsedRealtime()>=armUntil){stopBridge("已停止（逾時或畫面不在前景）");return;}
        if(polling){ui.postDelayed(this::poll,500);return;}
        final int g=generation;final String auth=sessionToken,ep=sessionEndpoint,pin=sessionPin;polling=true;
        network.submit(()->{
            JSONObject result=null;String err=null;
            try{result=new JSONObject(request("/poll",auth,null,ep,pin));}catch(Exception e){err=e.getMessage();}
            final JSONObject got=result;final String error=err;
            ui.post(()->{
                polling=false;if(g!=generation||!armed)return;
                if(!resumed||!unlocked()||SystemClock.elapsedRealtime()>=armUntil){stopBridge("已停止（逾時或畫面不在前景）");return;}
                if(error!=null){bridgeStatus.setText("未連到私人橋接，等候中。");}
                else if(got!=null&&got.has("id")){
                    String id=got.optString("id"),act=got.optString("action"),arg=got.optString("arg");
                    long expires=got.optLong("expires",0),now=System.currentTimeMillis();
                    boolean ok=false;
                    if(id.matches("[a-f0-9]{32}")&&!usedIds.contains(id)&&expires>=now&&expires<=now+45000&&valid(act,arg)){
                        usedIds.add(id);ok=dispatch(act,arg);
                    }
                    final String ack=id;final boolean handled=ok;
                    network.submit(()->{try{request("/ack",auth,new JSONObject().put("id",ack).put("accepted",handled).toString(),ep,pin);}catch(Exception ignored){}});
                    if(armed)bridgeStatus.setText(ok?"已安全執行":"已拒絕過期／不支援指令");
                }else bridgeStatus.setText("已連線（"+(pin.isEmpty()?"USB":"Tailnet TLS")+"）· 等候指令");
                if(armed)ui.postDelayed(this::poll,1000);
            });
        });
    }
}
