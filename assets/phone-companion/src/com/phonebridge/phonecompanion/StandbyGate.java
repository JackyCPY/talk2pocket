package com.phonebridge.phonecompanion;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Enforces an explicit in-process opt-in, no queued work across lock/screen-off,
 * and a short, monotonic authentication session. No Android state is assumed. */
final class StandbyGate {
    private boolean stopped, suspended=true;
    private long generation, unlockedSince;
    private final Map<String,Long> seen=new HashMap<>();
    static boolean continueAfterTaskRemoval(boolean active,boolean standby,boolean optedIn,boolean permission){
        // Continue only an already-running, explicitly opted-in standby service.
        // No scheduling, restart or resurrection is permitted.
        return active&&standby&&optedIn&&permission;
    }
    long generation(){return generation;}
    boolean suspended(){return suspended;}
    void suspend(){if(!suspended){suspended=true;generation++;}}
    void resume(long wall){if(suspended&&!stopped){suspended=false;generation++;unlockedSince=wall;}}
    void stop(){stopped=true;suspend();}
    boolean allowed(boolean unlocked,boolean screenOn,boolean permission,boolean notification){
        return !stopped&&!suspended&&unlocked&&screenOn&&permission&&notification;
    }
    boolean claim(String id,long issued,long expires,long now,long elapsed,long sessionDeadline,long gen,
                  boolean unlocked,boolean screenOn,boolean permission,boolean notification){
        if(!allowed(unlocked,screenOn,permission,notification)||gen!=generation||elapsed>=sessionDeadline||
          id==null||!id.matches("[a-f0-9]{32}")||issued<unlockedSince||issued>now+2000||
          expires<=now||expires>now+45000||expires<=issued||expires-issued>45000)return false;
        Iterator<Map.Entry<String,Long>> it=seen.entrySet().iterator();
        while(it.hasNext())if(it.next().getValue()<=now)it.remove();
        if(seen.containsKey(id)||seen.size()>=1000)return false;
        seen.put(id,expires);return true;
    }
}
