package com.phonebridge.phonecompanion;
import java.util.HashSet;
import java.util.Set;

/** Pure state/allowlist logic. Android service rechecks actual device state immediately before use. */
final class TripGate {
    private final long deadlineElapsed;
    private final Set<String> claimed=new HashSet<>();
    private boolean stopped;
    TripGate(int minutes,long elapsedNow){
        if(minutes!=10&&minutes!=30&&minutes!=60)throw new IllegalArgumentException("duration");
        deadlineElapsed=elapsedNow+minutes*60000L;
    }
    long remaining(long elapsedNow){return Math.max(0,deadlineElapsed-elapsedNow);}
    boolean allowed(long elapsedNow,boolean unlocked,boolean screenOn,boolean permission,boolean notification,boolean overlayVisible){
        return !stopped&&elapsedNow<deadlineElapsed&&unlocked&&screenOn&&permission&&notification&&overlayVisible;
    }
    boolean claim(String id,long expires,long wallNow,long elapsedNow,boolean unlocked,boolean screenOn,boolean permission,boolean notification,boolean overlayVisible){
        if(!allowed(elapsedNow,unlocked,screenOn,permission,notification,overlayVisible)||id==null||!id.matches("[a-f0-9]{32}")||expires<=wallNow||expires>wallNow+45000||claimed.size()>=1000)return false;
        return claimed.add(id);
    }
    void stop(){stopped=true;}
    static boolean valid(String action,String arg){
        if(arg==null)return false;
        if("install".equals(action)||"install-status".equals(action))return InstallRequest.parse(arg)!=null;
        if("navigate".equals(action))return !arg.trim().isEmpty()&&arg.length()<=200&&!arg.chars().anyMatch(c->c<32||c==127)&&!arg.contains("://");
        if("open".equals(action))return java.util.Arrays.asList("maps","chatgpt","calculator","clock","camera","parked").contains(arg);
        if("dial".equals(action))return arg.matches("\\+?[0-9]{3,18}");
        if("settings".equals(action))return java.util.Arrays.asList("wifi","bluetooth","sound","display").contains(arg);
        if("volume".equals(action))return arg.matches("(?:0|[1-9][0-9]?|100)");
        if("media".equals(action))return java.util.Arrays.asList("play","pause","next","previous").contains(arg);
        return false;
    }
}
