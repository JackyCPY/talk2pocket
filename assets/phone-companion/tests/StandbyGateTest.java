package com.phonebridge.phonecompanion;
public final class StandbyGateTest {
    static int count;
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);count++;}
    static String id(String c){return String.join("",java.util.Collections.nCopies(32,c));}
    static boolean claim(StandbyGate g,String id,long issue,long exp,long now,long elapsed,long gen){
        return g.claim(id,issue,exp,now,elapsed,2000,gen,true,true,true,true);
    }
    public static void main(String[] args){
        StandbyGate g=new StandbyGate();
        check(!g.allowed(true,true,true,true),"initial suspended");
        g.resume(1000);long a=g.generation();
        check(g.allowed(true,true,true,true),"explicit arm");
        check(!g.allowed(false,true,true,true),"keyguard");
        check(!g.allowed(true,false,true,true),"screen off");
        check(!g.allowed(true,true,false,true),"overlay grant revoked");
        check(!g.allowed(true,true,true,false),"notice denied");
        check(claim(g,id("a"),1001,2000,1100,100,a),"fresh command");
        check(!claim(g,id("a"),1001,2000,1100,100,a),"replay");
        g.suspend();check(!g.allowed(true,true,true,true),"suspended");
        g.resume(1500);long b=g.generation();
        check(a!=b,"new generation after lock");
        check(!claim(g,id("b"),1501,2000,1600,100,a),"in-flight previous generation");
        check(!claim(g,id("b"),1100,2000,1600,100,b),"pre-unlock command");
        check(!claim(g,id("b"),1501,1599,1600,100,b),"expired command");
        check(!claim(g,id("b"),1501,80000,1600,100,b),"excess TTL");
        check(!claim(g,id("b"),1501,3000,1600,2000,b),"session expiry");
        check(claim(g,id("b"),1501,2000,1600,100,b),"new unlocked command");
        g.stop();g.resume(2000);check(!g.allowed(true,true,true,true),"stop is final");
        check(StandbyGate.continueAfterTaskRemoval(true,true,true,true),"explicit continuation");
        check(!StandbyGate.continueAfterTaskRemoval(false,true,true,true),"no restart from stopped service");
        check(!StandbyGate.continueAfterTaskRemoval(true,false,true,true),"timed service stops");
        check(!StandbyGate.continueAfterTaskRemoval(true,true,false,true),"no opt-in");
        check(!StandbyGate.continueAfterTaskRemoval(true,true,true,false),"permission revoked");
        System.out.println(count+" StandbyGate assertions passed");
    }
}
