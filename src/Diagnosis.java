package de.ttn.akkumonitor;
import android.app.*;
import android.content.*;
import android.os.*;

public class Diagnosis extends Service {
    static boolean running;
    final Handler timer=new Handler(Looper.getMainLooper());
    Sampler.Log history;
    void capture(String kind){
        Sampler.Reading reading=Sampler.read(this);
        history.save(reading);
        EventLog.get(this).record(reading,kind);
    }
    final Runnable tick=new Runnable(){public void run(){capture("sample");timer.postDelayed(this,10000);}};
    final BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){capture(i.getAction());}};
    public void onCreate(){super.onCreate();history=new Sampler.Log(this);
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("diagnosis","TTN Diagnose",NotificationManager.IMPORTANCE_LOW));
        startForeground(64,new Notification.Builder(this,"diagnosis").setSmallIcon(R.drawable.logo).setContentTitle("TTN AkkuMonitor").setContentText(Widgets.de(this)?"Ereignis-Diagnose läuft":"Event monitoring active").setOngoing(true).setContentIntent(Widgets.open(this)).build());
        IntentFilter filter=new IntentFilter(Intent.ACTION_POWER_CONNECTED);filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
        filter.addAction(Intent.ACTION_SCREEN_ON);filter.addAction(Intent.ACTION_SCREEN_OFF);filter.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        registerReceiver(receiver,filter);running=true;capture("diagnosis.start");timer.post(tick);
    }
    public int onStartCommand(Intent i,int flags,int id){return START_STICKY;}
    public void onDestroy(){running=false;unregisterReceiver(receiver);timer.removeCallbacks(tick);capture("diagnosis.stop");history.close();super.onDestroy();}
    public IBinder onBind(Intent i){return null;}
}
