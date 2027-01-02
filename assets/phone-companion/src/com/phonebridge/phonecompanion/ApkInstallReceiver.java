package com.phonebridge.phonecompanion;

import android.content.*;

/** Only the explicit, mutable system PackageInstaller callback can enter here. */
public final class ApkInstallReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){ApkInstallActivity.onInstallerResult(context,intent);}
}
