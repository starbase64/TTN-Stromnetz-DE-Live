package de.ttn.akkumonitor;
import android.app.*;
import android.content.*;
import android.os.*;
public class WidgetLive extends Service {
    static void enable(Context c,boolean enabled){
        c.getSharedPreferences("widget_live",0).edit().putBoolean("enabled",enabled).apply();
        if(enabled)ensure(c);else c.stopService(new Intent(c,WidgetLive.class));
    }
    static void ensure(Context c){
        if(!Widgets.installed(c)||!c.getSharedPreferences("widget_live",0).getBoolean("enabled",true))return;
        try{c.startForegroundService(new Intent(c,WidgetLive.class));}
        catch(IllegalStateException restricted){android.util.Log.i("TTNWidgets","Will resume on the next foreground entry",restricted);}
    }
    final Handler timer=new Handler(Looper.getMainLooper());
    final Runnable tick=new Runnable(){public void run(){
        if(!Widgets.installed(WidgetLive.this)){stopSelf();return;}
        if(getSystemService(PowerManager.class).isInteractive()){
            Widgets.refresh(WidgetLive.this);timer.postDelayed(this,5000);
        }
    }};
    final BroadcastReceiver changes=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
        if(Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())){BatteryRing.refreshIfChanged(c,i);return;}
        if(Intent.ACTION_POWER_DISCONNECTED.equals(i.getAction()))Widgets.unplugged(c);
        timer.removeCallbacks(tick);Widgets.refresh(c);if(getSystemService(PowerManager.class).isInteractive())timer.postDelayed(tick,5000);
    }};
    public void onCreate(){super.onCreate();NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("widgets","TTN Widgets",NotificationManager.IMPORTANCE_LOW));
        startForeground(61,new Notification.Builder(this,"widgets").setSmallIcon(R.drawable.logo).setContentTitle("TTN AkkuMonitor").setContentText(Widgets.de(this)?"Widget-Livewerte aktiv":"Live widget readings active").setOngoing(true).setContentIntent(Widgets.open(this)).build());
        IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_ON);filter.addAction(Intent.ACTION_SCREEN_OFF);filter.addAction(Intent.ACTION_POWER_CONNECTED);filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);registerReceiver(changes,filter);timer.post(tick);
    }
    public int onStartCommand(Intent i,int flags,int id){return START_STICKY;}
    public void onDestroy(){timer.removeCallbacks(tick);unregisterReceiver(changes);super.onDestroy();}
    public IBinder onBind(Intent i){return null;}
}
