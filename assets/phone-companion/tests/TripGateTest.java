package com.phonebridge.phonecompanion;
public final class TripGateTest {
    private static int count;
    private static void check(boolean result,String text){if(!result)throw new AssertionError(text);count++;}
    public static void main(String[] args){
        TripGate g=new TripGate(10,1000);
        check(g.allowed(1001,true,true,true,true,true),"healthy explicit trip");
        check(!g.allowed(1001,false,true,true,true,true),"locked");
        check(!g.allowed(1001,true,false,true,true,true),"screen off");
        check(!g.allowed(1001,true,true,false,true,true),"overlay permission revoked");
        check(!g.allowed(1001,true,true,true,false,true),"notifications disabled");
        check(!g.allowed(1001,true,true,true,true,false),"invisible overlay");
        check(!g.allowed(601000,true,true,true,true,true),"trip expiry");
        String id="aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
        check(g.claim(id,2000,1000,1001,true,true,true,true,true),"fresh command");
        check(!g.claim(id,2000,1000,1001,true,true,true,true,true),"duplicate command");
        check(!g.claim("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",999,1000,1001,true,true,true,true,true),"expired command");
        check(!g.claim("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",50000,1000,1001,true,true,true,true,true),"overlong command TTL");
        check(TripGate.valid("navigate","British Museum, London"),"navigation preview");
        check(!TripGate.valid("navigate","https://bad.invalid"),"URL injection");
        check(!TripGate.valid("navigate","bad\n\ncommand"),"control chars");
        check(TripGate.valid("open","calculator"),"allowlisted app");
        check(!TripGate.valid("open","com.bank"),"non-allowlisted app");
        check(TripGate.valid("dial","+441234567890"),"dial UI");
        check(!TripGate.valid("dial","*123#"),"USSD denied");
        check(!TripGate.valid("shell","cmd"),"no shell");
        check(TripGate.valid("open","parked"),"parked app");
        check(TripGate.valid("settings","bluetooth"),"fixed settings page");
        check(!TripGate.valid("settings","security"),"security settings denied");
        check(TripGate.valid("volume","50"),"volume range");
        check(!TripGate.valid("volume","101"),"overrange");
        check(!TripGate.valid("volume","01"),"noncanonical");
        check(TripGate.valid("media","pause"),"media pause");
        check(!TripGate.valid("media","record"),"record denied");
        g.stop();check(!g.allowed(1001,true,true,true,true,true),"explicit stop");
        boolean invalid=false;try{new TripGate(120,1000);}catch(IllegalArgumentException e){invalid=true;}check(invalid,"duration capped");
        System.out.println(count+" TripGate assertions passed (pure Java; no Android phone operation)");
    }
}
