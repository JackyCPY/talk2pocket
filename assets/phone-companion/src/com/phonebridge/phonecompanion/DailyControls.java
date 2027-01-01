package com.phonebridge.phonecompanion;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.provider.Settings;
import android.view.KeyEvent;
/** Fixed, local actions only. No arbitrary intent, shell, private data, or permission edits. */
final class DailyControls {
    static Intent settings(String arg){
        switch(arg){
            case "wifi":return new Intent(Settings.ACTION_WIFI_SETTINGS);
            case "bluetooth":return new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
            case "sound":return new Intent(Settings.ACTION_SOUND_SETTINGS);
            case "display":return new Intent(Settings.ACTION_DISPLAY_SETTINGS);
            default:return null;
        }
    }
    static boolean apply(Context c,String action,String arg){
        if(!TripGate.valid(action,arg))return false;
        AudioManager a=(AudioManager)c.getSystemService(Context.AUDIO_SERVICE);
        if(a==null)return false;
        try {
            if("volume".equals(action)){
                int max=a.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                if(max<=0)return false;
                int target=Math.round(max*Integer.parseInt(arg)/100f);
                a.setStreamVolume(AudioManager.STREAM_MUSIC,target,AudioManager.FLAG_SHOW_UI);
                return a.getStreamVolume(AudioManager.STREAM_MUSIC)==target;
            }
            if("media".equals(action)){
                int key;
                switch(arg){
                    case "play":key=KeyEvent.KEYCODE_MEDIA_PLAY;break;
                    case "pause":key=KeyEvent.KEYCODE_MEDIA_PAUSE;break;
                    case "next":key=KeyEvent.KEYCODE_MEDIA_NEXT;break;
                    case "previous":key=KeyEvent.KEYCODE_MEDIA_PREVIOUS;break;
                    default:return false;
                }
                a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,key));
                a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,key));
                return true; // dispatch receipt only, not confirmation of playback
            }
        }catch(RuntimeException e){return false;}
        return false;
    }
}
