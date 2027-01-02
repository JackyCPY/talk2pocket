package com.phonebridge.phonecompanion;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.lang.ref.WeakReference;
import javax.net.ssl.HttpsURLConnection;

/** A handset notification tap is required even to download. Android always owns final consent. */
public final class ApkInstallActivity extends Activity {
    private static WeakReference<ApkInstallActivity> visible=new WeakReference<>(null);
    private InstallOffers.Job job;
    private volatile boolean resumed=false,done=false,committing=false;
    private boolean external=false;
    private volatile File verified;
    private TextView status;private Button permission;
    private final Handler ui=new Handler(Looper.getMainLooper());
    @Override public void onCreate(Bundle b){
        super.onCreate(b);job=InstallOffers.get(this,getIntent().getStringExtra("token"));
        if(job==null){finish();return;}
        visible=new WeakReference<>(this);InstallRequest r=job.request;
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(28,28,28,28);
        TextView title=new TextView(this);title.setText("確認 APK 安裝");title.setTextSize(24);layout.addView(title);
        TextView details=new TextView(this);details.setText("來源：github.com/"+r.repo+"\n版本："+r.tag+"\n檔案："+r.asset+"\n套件："+r.pkg+"\n大小："+r.size+" bytes\nSHA-256："+r.sha+"\n簽章："+r.cert+"\n\n核對後只會打開 Android 原生安裝確認。唔會自動撳 Install。\n");details.setTextIsSelectable(true);layout.addView(details);
        status=new TextView(this);status.setText("已收到你撳通知嘅確認，正在下載並核對…");layout.addView(status);
        permission=new Button(this);permission.setText("設定：允許此來源安裝 App");permission.setVisibility(View.GONE);permission.setFilterTouchesWhenObscured(true);permission.setOnClickListener(v->{
            if(!InstallOffers.valid(this,job)||verified==null){abort("請求已失效");return;}
            try{external=true;startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}catch(RuntimeException e){external=false;status.setText("Android 不允許由此來源安裝。請保持原本保護設定。");}
        });layout.addView(permission);
        Button cancel=new Button(this);cancel.setText("取消（唔安裝）");cancel.setOnClickListener(v->abort("已取消"));layout.addView(cancel);
        ScrollView scroll=new ScrollView(this);scroll.addView(layout);setContentView(scroll);
        ui.postDelayed(()->{if(!done&&!InstallOffers.valid(this,job))abort("安裝請求已過期或連線停止");},300000L);
        new Thread(this::fetch,"apk-offer-download").start();
    }
    @Override protected void onResume(){super.onResume();resumed=true;external=false;if(job!=null&&verified!=null&&!committing)advance();}
    @Override protected void onPause(){resumed=false;super.onPause();}
    @Override protected void onStop(){super.onStop();if(!external&&!done&&!isChangingConfigurations())abort("已離開安裝畫面");}
    @Override public void onBackPressed(){abort("已取消");}
    @Override protected void onDestroy(){if(!done&&job!=null&&!isChangingConfigurations()){InstallOffers.cancelIf(this,job);done=true;}cleanup();if(visible.get()==this)visible.clear();ui.removeCallbacksAndMessages(null);super.onDestroy();}
    private void cleanup(){File f=verified;verified=null;if(f!=null)f.delete();}
    private void abort(String text){if(done)return;done=true;if(job!=null)InstallOffers.cancelIf(this,job);cleanup();Toast.makeText(this,text,Toast.LENGTH_LONG).show();finish();}
    private static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format(java.util.Locale.ROOT,"%02x",x&255));return s.toString();}
    private void requireValid() throws IOException{if(done||!InstallOffers.valid(this,job))throw new IOException("expired_or_stopped");}
    private static boolean assetHost(URL u){String h=u.getHost();return "https".equals(u.getProtocol())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&("release-assets.githubusercontent.com".equals(h)||"objects.githubusercontent.com".equals(h));}
    private void fetch(){File file=null;HttpsURLConnection c=null;boolean keep=false;
        try{
            InstallRequest r=job.request;file=File.createTempFile("approved-", ".apk",getCacheDir());URL u=new URL(r.url());
            for(int i=0;i<5;i++){
                requireValid();c=(HttpsURLConnection)u.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(12000);c.setRequestProperty("User-Agent","Talk2Pocket-APK/0.8");
                int code=c.getResponseCode();
                if(code>=300&&code<400){String next=c.getHeaderField("Location");c.disconnect();c=null;if(next==null)throw new IOException("missing redirect");URL redirected=new URL(u,next);if(!assetHost(redirected))throw new IOException("untrusted redirect");u=redirected;continue;}
                if(code!=200)throw new IOException("download HTTP "+code);break;
            }
            if(c==null||c.getResponseCode()!=200)throw new IOException("redirect limit");
            long declared=c.getContentLengthLong();if(declared>=0&&declared!=r.size)throw new IOException("size mismatch");
            MessageDigest md=MessageDigest.getInstance("SHA-256");long total=0;byte[] buffer=new byte[32768];
            try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(file)){
                int count;while((count=in.read(buffer))!=-1){requireValid();total+=count;if(total>r.size||total>InstallRequest.MAX_BYTES)throw new IOException("size limit");md.update(buffer,0,count);out.write(buffer,0,count);}
            }
            requireValid();if(total!=r.size||!hex(md.digest()).equals(r.sha))throw new IOException("SHA-256 mismatch");
            PackageInfo info=getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
            if(info==null||!r.pkg.equals(info.packageName)||r.version!=info.getLongVersionCode()||info.signingInfo==null)throw new IOException("package/version mismatch");
            Signature[] signers=info.signingInfo.getApkContentsSigners();if(signers==null||signers.length!=1||!hex(MessageDigest.getInstance("SHA-256").digest(signers[0].toByteArray())).equals(r.cert))throw new IOException("signer mismatch");
            requireValid();verified=file;keep=true;ui.post(()->{if(!done){status.setText("來源、大小、SHA-256、版本及簽章一致。即將交由 Android 安裝器確認。");advance();}});
        }catch(Exception e){ui.post(()->abort("下載或校驗未成功；沒有安裝。"));}
        finally{if(c!=null)c.disconnect();if(!keep&&file!=null)file.delete();}
    }
    private void advance(){
        if(done||committing||verified==null||!resumed)return;
        if(!InstallOffers.valid(this,job)){abort("請求已失效");return;}
        if(!getPackageManager().canRequestPackageInstalls()){permission.setVisibility(View.VISIBLE);status.setText("首次安裝：請本人允許此來源，返回後 Android 仍會要求 Install。唔想開權限可取消。");return;}
        permission.setVisibility(View.GONE);committing=true;status.setText("等候 Android 原生安裝確認…");
        new Thread(this::stage,"apk-offer-stage").start();
    }
    private void stage(){PackageInstaller installer=getPackageManager().getPackageInstaller();int id=-1;
        try{
            requireValid();if(!resumed)throw new IOException("not visible");
            PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(job.request.pkg);params.setSize(job.request.size);
            if(Build.VERSION.SDK_INT>=31)params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
            id=installer.createSession(params);job.session=id;requireValid();
            try(PackageInstaller.Session session=installer.openSession(id)){
                try(InputStream in=new FileInputStream(verified);OutputStream out=session.openWrite("base.apk",0,job.request.size)){
                byte[] buffer=new byte[32768];int n;while((n=in.read(buffer))!=-1){requireValid();out.write(buffer,0,n);}session.fsync(out); }
                // No automatic runtime permission grants. User will receive the OS confirmation.
                requireValid();if(!resumed)throw new IOException("not visible");
                Intent result=new Intent(this,ApkInstallReceiver.class).setData(Uri.parse("talk2pocket-install://result/"+job.token)).putExtra("token",job.token);
                int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0);
                session.commit(PendingIntent.getBroadcast(this,id,result,flags).getIntentSender());
            }
        }catch(Exception e){if(id>=0)try{installer.abandonSession(id);}catch(RuntimeException ignored){}ui.post(()->abort("Android 未能準備安裝；沒有安裝。"));}
        finally{cleanup();}
    }
    static void onInstallerResult(Context c,Intent in){
        InstallOffers.Job j=InstallOffers.get(c,in.getStringExtra("token"));if(j==null||in.getIntExtra(PackageInstaller.EXTRA_SESSION_ID,-1)!=j.session)return;
        int code=in.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
        ApkInstallActivity a=visible.get();
        if(code==PackageInstaller.STATUS_PENDING_USER_ACTION){
            Intent prompt=Build.VERSION.SDK_INT>=33?in.getParcelableExtra(Intent.EXTRA_INTENT,Intent.class):in.getParcelableExtra(Intent.EXTRA_INTENT);
            if(a==null||a.job!=j||!a.resumed||a.done||prompt==null){InstallOffers.cancel(c);return;}
            try{a.external=true;a.startActivity(prompt);}catch(RuntimeException e){a.external=false;a.abort("Android 原生確認未能開啟");}
            return;
        }
        boolean ok=code==PackageInstaller.STATUS_SUCCESS;InstallOffers.finish(c,j,ok);
        if(a!=null&&a.job==j){a.done=true;a.cleanup();Toast.makeText(a,ok?"已確認安裝成功":"未安裝／已取消",Toast.LENGTH_LONG).show();a.finish();}
    }
}
