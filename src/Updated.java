package de.ttn.akkumonitor;
import android.content.*;
public class Updated extends BroadcastReceiver {
    public void onReceive(Context c,Intent i){
        if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())){Widgets.refresh(c);WidgetLive.ensure(c);}
    }
}