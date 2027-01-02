package com.phonebridge.phonecompanion;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.TextView;
import org.json.JSONObject;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.*;

/** Explicitly started, visible, bounded trip; no boot receiver, no sticky restart or microphone. */
public final class TripModeService extends Service {
    static final String ACTION_START="com.phonebridge.phonecompanion.START_VISIBLE_TRIP";
    static final String ACTION_STOP="com.phonebridge.phonecompanion.STOP_VISIBLE_TRIP";
    private static final String CHANNEL="phonebridge_trip_visible";
    private static final int NOTIF=40;
    static volatile boolean active=false;
    private boolean standby=false,keepAfterRecents=false,cleaning=false,overlayReady=false,networkBusy=false,pendingDispatch=false,balBlocked=false,everConnected=false,screenReceiver=false;
    private long nextNetwork=0,nextNotice=0,sessionDeadline=0;
    private int failures=0,minutes=10;
    private String endpoint="",pin="",secret="",sessionToken="";
    private TripGate gate;
    private StandbyGate standbyGate;
    private WindowManager wm;
    private TextView chip;
    private StrictMode.VmPolicy oldPolicy;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService net=Executors.newSingleThreadExecutor();
    private final BroadcastReceiver screenOff=new BroadcastReceiver(){
        public void onReceive(Context c,Intent in){
            if(Intent.ACTION_SCREEN_OFF.equals(in.getAction())){
                if(standby)suspendStandby();else end("螢幕已熄");
            } else if(standby&&Intent.ACTION_USER_PRESENT.equals(in.getAction())&&unlocked()&&screenOn())resumeStandby();
        }
    };
    @Override public android.os.IBinder onBind(Intent i){return null;}
    static boolean permissions(Context c){
        NotificationManager n=c.getSystemService(NotificationManager.class);
        return Settings.canDrawOverlays(c)&&n!=null&&n.areNotificationsEnabled()&&
            (Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED);
    }
    private boolean unlocked(){
        KeyguardManager k=getSystemService(KeyguardManager.class);return k!=null&&!k.isKeyguardLocked()&&!k.isDeviceLocked();
    }
    private boolean screenOn(){PowerManager p=getSystemService(PowerManager.class);return p!=null&&p.isInteractive();}
    private boolean overlayVisible(){return overlayReady&&chip!=null&&chip.isAttachedToWindow()&&chip.isShown()&&chip.getWindowVisibility()==View.VISIBLE;}
    private boolean allowed(){
        NotificationManager n=getSystemService(NotificationManager.class);
        boolean notices=permissions(this)&&n!=null&&n.areNotificationsEnabled()&&n.getNotificationChannel(CHANNEL)!=null&&n.getNotificationChannel(CHANNEL).getImportance()!=NotificationManager.IMPORTANCE_NONE;
        if(standby)return active&&standbyGate!=null&&standbyGate.allowed(unlocked(),screenOn(),Settings.canDrawOverlays(this),notices);
        return active&&gate!=null&&gate.allowed(SystemClock.elapsedRealtime(),unlocked(),screenOn(),Settings.canDrawOverlays(this),notices,overlayVisible());
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null||ACTION_STOP.equals(intent.getAction())){end("已停止");return START_NOT_STICKY;}
        if(!ACTION_START.equals(intent.getAction())||active||cleaning){if(!active)stopSelf();return START_NOT_STICKY;}
        standby=intent.getBooleanExtra("standby",false);
        keepAfterRecents=standby&&intent.getBooleanExtra("keepAfterRecents",false);
        minutes=standby?10:intent.getIntExtra("minutes",0);
        String pair=MainActivity.readSavedPair(this);
        if((minutes!=10&&minutes!=30&&minutes!=60)||pair==null||!MainActivity.validRemembered(pair)||!permissions(this)||!unlocked()||!screenOn()){stopSelf();return START_NOT_STICKY;}
        String[] parts=pair.split(":",-1);endpoint="https://"+parts[1]+":8768";pin=parts[3];secret=parts[2];
        if(standby){standbyGate=new StandbyGate();standbyGate.resume(System.currentTimeMillis());}
        else gate=new TripGate(minutes,SystemClock.elapsedRealtime());
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);
            NotificationChannel channel=new NotificationChannel(CHANNEL,"Private 免提示警",NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("只在本人明確開啟免提行程時顯示，可立即停止。");nm.createNotificationChannel(channel);
            if(nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE){stopSelf();return START_NOT_STICKY;}
            if(Build.VERSION.SDK_INT>=34)startForeground(NOTIF,notice("等候 Dot 指令"),ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(NOTIF,notice("等候 Dot 指令"));
            if(!standby){
            wm=getSystemService(WindowManager.class);
            chip=new TextView(this){
                @Override protected void onWindowVisibilityChanged(int visibility){
                    super.onWindowVisibilityChanged(visibility);
                    if(active&&overlayReady&&!cleaning&&visibility!=View.VISIBLE)ui.post(()->end("浮窗已隱藏"));
                }
            };
            chip.setTextColor(Color.WHITE);chip.setTextSize(13);chip.setPadding(dp(12),dp(8),dp(12),dp(8));
            chip.setContentDescription("Private 免提行程；請經通知停止");chip.setText("Private · 免提");
            GradientDrawable bg=new GradientDrawable();bg.setColor(Color.rgb(17,65,76));bg.setCornerRadius(dp(18));chip.setBackground(bg);
            chip.setFilterTouchesWhenObscured(true);
            WindowManager.LayoutParams p=new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,PixelFormat.TRANSLUCENT);
            p.alpha=0.65f;p.gravity=Gravity.TOP|Gravity.END;p.x=dp(10);p.y=dp(72);
            wm.addView(chip,p);overlayReady=true;
            }
            IntentFilter screenFilter=new IntentFilter(Intent.ACTION_SCREEN_OFF);screenFilter.addAction(Intent.ACTION_USER_PRESENT);
            if(Build.VERSION.SDK_INT>=33)registerReceiver(screenOff,screenFilter,Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(screenOff,screenFilter);
            screenReceiver=true;
            if(Build.VERSION.SDK_INT>=36){
                oldPolicy=StrictMode.getVmPolicy();
                StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder(oldPolicy).detectBlockedBackgroundActivityLaunch()
                    .penaltyListener(r->ui.post(r),v->{if(v.getClass().getSimpleName().contains("BackgroundActivity"))balBlocked=true;}).build());
            }
            active=true;ui.postDelayed(this::tick,500);
        }catch(Exception ex){end("Android 未允許免提行程");}
        return START_NOT_STICKY;
    }
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private Notification notice(String status){
        Intent stop=new Intent(this,TripModeService.class).setAction(ACTION_STOP);
        PendingIntent stopPi=PendingIntent.getService(this,1,stop,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent openPi=PendingIntent.getActivity(this,2,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(standby?"Private · 長期待命啟用":"Private · 免提行程啟用")
            .setContentText(status+" · 點停止可立即取消").setContentIntent(openPi).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(null,"停止",stopPi).build()).build();
    }
    private void clearSession(){
        String old=sessionToken;sessionToken="";sessionDeadline=0;failures=0;nextNetwork=0;
        revokeAsync(old,endpoint,pin);
    }
    private void suspendStandby(){
        if(!standby||standbyGate==null||standbyGate.suspended())return;
        InstallOffers.cancel(this);standbyGate.suspend();clearSession();nextNotice=0;
        getSystemService(NotificationManager.class).notify(NOTIF,notice("鎖屏／熄屏：已暫停，舊指令不執行"));
    }
    private void resumeStandby(){
        if(!standby||standbyGate==null||!standbyGate.suspended())return;
        standbyGate.resume(System.currentTimeMillis());nextNetwork=0;nextNotice=0;
    }
    private void tick(){
        InstallOffers.expire(this);
        if(standby){
            NotificationManager nm=getSystemService(NotificationManager.class);
            if(!permissions(this)||nm.getNotificationChannel(CHANNEL)==null||nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE){end("權限已取消");return;}
            if(!screenOn()||!unlocked()){suspendStandby();ui.postDelayed(this::tick,2000);return;}
            resumeStandby();
        }
        if(!allowed()){end("到期或權限取消");return;}
        long now=SystemClock.elapsedRealtime();
        if(!sessionToken.isEmpty()&&now>=sessionDeadline){if(standby)clearSession();else{end("行程已到期");return;}}
        if(now>=nextNotice){
            if(!standby&&chip!=null){
                long remain=Math.max(0,gate.remaining(now)/1000);
                chip.setText(String.format(Locale.ROOT,"Private %02d:%02d",remain/60,remain%60));
            }
            NotificationManager nm=getSystemService(NotificationManager.class);
            if(nm.getNotificationChannel(CHANNEL)==null||nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE){end("通知已停用");return;}
            nm.notify(NOTIF,notice(standby?"待命：只接受新明確指令":everConnected?"私人連線已啟用":"等待 Dot 指令"));nextNotice=now+10000;
        }
        if(!networkBusy&&!pendingDispatch&&now>=nextNetwork)work();
        ui.postDelayed(this::tick,500);
    }
    private void work(){
        if(!allowed())return;
        networkBusy=true;final String auth=sessionToken,ep=endpoint,p=pin,s=secret;
        final long gen=standby?standbyGate.generation():0;
        if(auth.isEmpty()){
            net.submit(()->{
                String got=null;long exp=0;
                try{
                    JSONObject c=new JSONObject(MainActivity.request("/challenge","",null,ep,p));String nonce=c.optString("challenge");
                    if(!nonce.matches("[a-f0-9]{32}")||c.optLong("expires")<=System.currentTimeMillis())throw new IOException("bad challenge");
                    String body=new JSONObject().put("challenge",nonce).put("minutes",minutes).put("proof",MainActivity.proof(s,nonce,minutes)).toString();
                    JSONObject session=new JSONObject(MainActivity.request("/session","",body,ep,p));got=session.optString("session");exp=session.optLong("expires");
                    if(!got.matches("[A-Za-z0-9_-]{43}")||exp<=System.currentTimeMillis())throw new IOException("invalid session");
                }catch(Exception ignored){got=null;}
                final String result=got;final long expiry=exp;
                if(!active&&result!=null){revoke(result,ep,p);return;}
                ui.post(()->{
                    networkBusy=false;
                    if(!allowed()||(standby&&gen!=standbyGate.generation())){if(result!=null)revokeAsync(result,ep,p);return;}
                    if(result==null){
                        // Only BEFORE initial session: retry bounded while owner explicitly armed.
                        failures=Math.min(failures+1,4);nextNetwork=SystemClock.elapsedRealtime()+Math.min(8000,500L<<failures);
                    }else{
                        sessionToken=result;if(!standby)secret="";everConnected=true;failures=0;
                        sessionDeadline=SystemClock.elapsedRealtime()+Math.min(minutes*60000L,Math.max(0,expiry-System.currentTimeMillis()));nextNetwork=0;
                    }
                });
            });
        }else{
            net.submit(()->{
                JSONObject box=null;String error=null;
                try{box=new JSONObject(MainActivity.request("/poll",auth,null,ep,p));}catch(Exception ex){error=ex.getMessage();}
                final JSONObject result=box;final String err=error;
                ui.post(()->{
                    networkBusy=false;if(!allowed()||(standby&&gen!=standbyGate.generation()))return;
                    if(err!=null){
                        boolean revoked=err.contains("status 401")||err.contains("status 403")||err.contains("status 410");
                        if(standby&&(revoked||++failures>=2)){clearSession();nextNetwork=SystemClock.elapsedRealtime()+1000;return;}
                        if(!standby&&(revoked||++failures>=3)){end("私人連線已結束");return;}
                        nextNetwork=SystemClock.elapsedRealtime()+2000;return;
                    }
                    failures=0;nextNetwork=SystemClock.elapsedRealtime()+1000;
                    if(result!=null&&result.has("id"))handle(result,auth,ep,p,gen);
                });
            });
        }
    }
    private void handle(JSONObject b,String auth,String ep,String p,long gen){
        String id=b.optString("id"),action=b.optString("action"),arg=b.optString("arg");
        long exp=b.optLong("expires"),now=System.currentTimeMillis();
        boolean claimed=standby?standbyGate.claim(id,b.optLong("issued_at"),exp,now,SystemClock.elapsedRealtime(),sessionDeadline,gen,unlocked(),screenOn(),Settings.canDrawOverlays(this),permissions(this)):
            gate.claim(id,exp,now,SystemClock.elapsedRealtime(),unlocked(),screenOn(),Settings.canDrawOverlays(this),permissions(this),overlayVisible());
        boolean ok=claimed&&TripGate.valid(action,arg)&&allowed();
        if(!ok){ack(id,false,auth,ep,p);return;}
        balBlocked=false;pendingDispatch=true;
        boolean requested=dispatch(action,arg);
        ui.postDelayed(()->{
            pendingDispatch=false;
            // This is dispatch acceptance, NOT evidence of the target window or completed navigation.
            ack(id,requested&&!balBlocked&&allowed()&&(!standby||gen==standbyGate.generation()),auth,ep,p);
        },700);
    }
    private void ack(String id,boolean accepted,String auth,String ep,String p){
        if(!id.matches("[a-f0-9]{32}")||net.isShutdown())return;
        net.submit(()->{try{MainActivity.request("/ack",auth,new JSONObject().put("id",id).put("accepted",accepted).toString(),ep,p);}catch(Exception ignored){}});
    }
    private boolean dispatch(String action,String arg){
        if(!allowed()||!TripGate.valid(action,arg))return false;
        if("install".equals(action))return standby&&InstallOffers.offer(this,arg);
        if("install-status".equals(action))return standby&&InstallOffers.confirmed(arg);
        Intent in=null;
        if("navigate".equals(action))in=new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.google.com/maps/dir/?api=1&travelmode=driving&destination="+Uri.encode(arg))).setPackage("com.google.android.apps.maps");
        else if("dial".equals(action))in=new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",arg,null));
        else if("open".equals(action))for(String pkg:MainActivity.APPS.get(arg)){in=getPackageManager().getLaunchIntentForPackage(pkg);if(in!=null)break;}
        else if("settings".equals(action))in=DailyControls.settings(arg);
        else if("volume".equals(action)||"media".equals(action))return allowed()&&DailyControls.apply(this,action,arg);
        if(in==null)return false;
        // Recheck immediately before direct activity launch. No lock-screen flags or user-gesture simulation.
        if(!allowed())return false;
        try{in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(in);return true;}
        catch(RuntimeException e){return false;}
    }
    private void revoke(String auth,String ep,String p){try{MainActivity.request("/session/revoke",auth,"{}",ep,p);}catch(Exception ignored){}}
    private void revokeAsync(String auth,String ep,String p){if(!auth.isEmpty()&&!net.isShutdown())net.submit(()->revoke(auth,ep,p));}
    private void end(String why){
        if(cleaning)return;
        cleaning=true;InstallOffers.cancel(this);active=false;if(gate!=null)gate.stop();if(standbyGate!=null)standbyGate.stop();ui.removeCallbacksAndMessages(null);
        final String auth=sessionToken,ep=endpoint,p=pin;sessionToken="";secret="";revokeAsync(auth,ep,p);
        if(chip!=null&&wm!=null){try{wm.removeViewImmediate(chip);}catch(Exception ignored){}chip=null;}
        if(screenReceiver){try{unregisterReceiver(screenOff);}catch(Exception ignored){}screenReceiver=false;}
        if(oldPolicy!=null){StrictMode.setVmPolicy(oldPolicy);oldPolicy=null;}
        stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    @Override public void onTaskRemoved(Intent rootIntent){
        // Android calls this only while our existing started service survives.
        // No startForegroundService, alarm, job, boot receiver, or sticky restart.
        if(!StandbyGate.continueAfterTaskRemoval(active,standby,keepAfterRecents,permissions(this)))end("最近使用程式已關閉");
        else if(!screenOn()||!unlocked())suspendStandby();
        super.onTaskRemoved(rootIntent);
    }
    @Override public void onTimeout(int startId,int fgsType){end("Android 行程到期");}
    @Override public void onDestroy(){end("已停止");net.shutdown();super.onDestroy();}
}
