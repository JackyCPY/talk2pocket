package com.phonebridge.phonecompanion;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.content.pm.PackageInstaller;
import java.util.UUID;

/** In-memory, one-at-a-time, user-tapped offer; no persistence or silent install. */
final class InstallOffers {
    static final int NOTICE=81;
    private static final String CHANNEL="phonebridge_install_offers";
    static final class Job {
        final InstallRequest request;final String token=UUID.randomUUID().toString();
        final long deadline=SystemClock.elapsedRealtime()+300000L;
        volatile int session=-1;
        Job(InstallRequest r){request=r;}
    }
    private static volatile Job current;
    private static volatile String success="";
    static boolean unlocked(Context c){
        KeyguardManager k=c.getSystemService(KeyguardManager.class);PowerManager p=c.getSystemService(PowerManager.class);
        return k!=null&&p!=null&&p.isInteractive()&&!k.isKeyguardLocked()&&!k.isDeviceLocked();
    }
    static boolean valid(Context c,Job j){return j!=null&&current==j&&TripModeService.active&&unlocked(c)&&SystemClock.elapsedRealtime()<j.deadline;}
    static Job get(Context c,String token){Job j=current;return valid(c,j)&&j.token.equals(token)?j:null;}
    static synchronized boolean offer(Context c,String arg){
        InstallRequest r=InstallRequest.parse(arg);if(r==null||!TripModeService.active||!unlocked(c)||!TripModeService.permissions(c))return false;
        if(valid(c,current))return false;
        cancel(c);success="";
        NotificationManager n=c.getSystemService(NotificationManager.class);if(n==null||!n.areNotificationsEnabled())return false;
        n.createNotificationChannel(new NotificationChannel(CHANNEL,"APK 安裝請求",NotificationManager.IMPORTANCE_HIGH));
        if(n.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE)return false;
        Job j=new Job(r);current=j;
        Intent i=new Intent(c,ApkInstallActivity.class).setData(Uri.parse("talk2pocket-install://offer/"+j.token)).putExtra("token",j.token);
        PendingIntent tap=PendingIntent.getActivity(c,81,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        n.notify(NOTICE,new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("Dot：請確認安裝 App")
            .setContentText(r.asset+" · 點此核對並準備安裝").setStyle(new Notification.BigTextStyle().bigText(r.repo+" / "+r.asset+"\n只會在你確認後安裝；5分鐘有效。"))
            .setContentIntent(tap).setAutoCancel(true).setTimeoutAfter(300000L).build());
        return true;
    }
    static synchronized void cancel(Context c){
        Job j=current;current=null;
        if(j!=null&&j.session>=0)try{c.getPackageManager().getPackageInstaller().abandonSession(j.session);}catch(RuntimeException ignored){}
        NotificationManager n=c.getSystemService(NotificationManager.class);if(n!=null)n.cancel(NOTICE);
    }
    static synchronized void cancelIf(Context c,Job j){if(current==j)cancel(c);}
    static synchronized void expire(Context c){Job j=current;if(j!=null&&!valid(c,j))cancel(c);}
    static synchronized void finish(Context c,Job j,boolean ok){
        if(current!=j)return;
        current=null;j.session=-1;if(ok)success=j.request.raw;
        NotificationManager n=c.getSystemService(NotificationManager.class);if(n!=null){n.cancel(NOTICE);n.notify(NOTICE,new Notification.Builder(c,CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(ok?"APK 安裝成功":"APK 安裝未完成").setContentText(j.request.asset).setAutoCancel(true).setTimeoutAfter(120000L).build());}
    }
    static boolean confirmed(String arg){return InstallRequest.parse(arg)!=null&&arg.equals(success);}
}
