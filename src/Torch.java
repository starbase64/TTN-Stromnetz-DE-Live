package de.ttn.akkumonitor;

import android.content.*;
import android.hardware.camera2.*;
import android.os.*;
import android.widget.Toast;

public class Torch extends BroadcastReceiver {
    public void onReceive(Context c,Intent intent){
        CameraManager manager=c.getSystemService(CameraManager.class);
        String back=null;
        try{
            for(String id:manager.getCameraIdList()){
                CameraCharacteristics info=manager.getCameraCharacteristics(id);
                if(Boolean.TRUE.equals(info.get(CameraCharacteristics.FLASH_INFO_AVAILABLE)) &&
                   Integer.valueOf(CameraCharacteristics.LENS_FACING_BACK).equals(info.get(CameraCharacteristics.LENS_FACING))){back=id;break;}
            }
        }catch(Exception ignored){}
        if(back==null){unavailable(c);return;}
        final String target=back;
        PendingResult result=goAsync();
        Handler handler=new Handler(Looper.getMainLooper());
        class Switch extends CameraManager.TorchCallback implements Runnable{
            boolean done;
            void finish(boolean ok){
                if(done)return;done=true;handler.removeCallbacks(this);
                manager.unregisterTorchCallback(this);
                if(!ok)unavailable(c);result.finish();
            }
            public void onTorchModeChanged(String id,boolean on){
                if(done||!id.equals(target))return;
                try{manager.setTorchMode(id,!on);finish(true);}catch(Exception e){finish(false);}
            }
            public void onTorchModeUnavailable(String id){if(id.equals(target))finish(false);}
            public void run(){finish(false);}
        }
        Switch callback=new Switch();
        try{manager.registerTorchCallback(callback,handler);handler.postDelayed(callback,2200);}
        catch(Exception e){unavailable(c);result.finish();}
    }
    static void unavailable(Context c){Toast.makeText(c,Widgets.de(c)?"Taschenlampe nicht verfügbar":"Flashlight unavailable",Toast.LENGTH_SHORT).show();}
}