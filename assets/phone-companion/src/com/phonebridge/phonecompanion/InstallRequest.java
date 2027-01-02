package com.phonebridge.phonecompanion;

/** Non-executable, bounded metadata. The APK is fetched only after a handset tap. */
final class InstallRequest {
    static final long MAX_BYTES = 100L * 1024 * 1024;
    final String raw,repo,tag,asset,sha,pkg,cert;
    final long size,version;
    private InstallRequest(String raw,String[] x,long size,long version){
        this.raw=raw;repo=x[0];tag=x[1];asset=x[2];this.size=size;sha=x[4];pkg=x[5];this.version=version;cert=x[7];
    }
    static InstallRequest parse(String raw){
        if(raw==null||raw.length()>700)return null;
        String[] x=raw.split("\\|",-1);if(x.length!=8)return null;
        if(!x[0].matches("[A-Za-z0-9][A-Za-z0-9_-]{0,38}/[A-Za-z0-9][A-Za-z0-9_.-]{0,99}")||
           !x[1].matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,99}")||
           !x[2].matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,119}\\.apk")||
           !x[3].matches("[1-9][0-9]{0,8}")||!x[4].matches("[a-f0-9]{64}")||
           !x[5].matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")||x[5].length()>150||
           !x[6].matches("[1-9][0-9]{0,9}")||!x[7].matches("[a-f0-9]{64}"))return null;
        String p=x[5].toLowerCase(java.util.Locale.ROOT);
        if(p.equals("com.phonebridge.phonecompanion")||p.contains("talk2pocket")||p.startsWith("android.")||p.startsWith("com.android.")||p.startsWith("com.google.android.")||p.startsWith("com.samsung.")||p.startsWith("com.sec."))return null;
        try{long s=Long.parseLong(x[3]),v=Long.parseLong(x[6]);if(s>MAX_BYTES||v>2147483647L)return null;return new InstallRequest(raw,x,s,v);}catch(NumberFormatException e){return null;}
    }
    String url(){return "https://github.com/"+repo+"/releases/download/"+tag+"/"+asset;}
}
