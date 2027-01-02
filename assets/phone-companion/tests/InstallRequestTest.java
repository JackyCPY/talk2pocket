package com.phonebridge.phonecompanion;
public final class InstallRequestTest {
    public static void main(String[] args){
        String valid="7788dev/PandaTv|v1.2.24|Panda-Android-1.2.23.apk|4299942|"+new String(new char[64]).replace('\0','a')+"|app.panda.mobile|23|"+new String(new char[64]).replace('\0','b');
        if(InstallRequest.parse(valid)==null||!TripGate.valid("install",valid)||!TripGate.valid("install-status",valid))throw new AssertionError("valid descriptor");
        String[] bad={valid.replace("7788dev/PandaTv","https://evil.example/a"),valid.replace("v1.2.24","../v1"),valid.replace("Panda-Android-1.2.23.apk","a.exe"),valid.replace("4299942","999999999"),valid.replace("app.panda.mobile","com.phonebridge.phonecompanion"),valid.replace("app.panda.mobile","com.android.settings"),valid.replace("|23|","|0|"),valid+"|extra"};
        for(String a:bad)if(InstallRequest.parse(a)!=null||TripGate.valid("install",a))throw new AssertionError("bad descriptor accepted");
        System.out.println("11 install descriptor assertions passed");
    }
}
