package de.ttn.akkumonitor;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;

public class Updated extends BroadcastReceiver {
    static final int NOTICE=125;
    public void onReceive(Context c,Intent i){
        if(!Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction()))return;
        finishDownload(c);
        Widgets.refresh(c);WidgetLive.ensure(c);
    }
    private void finishDownload(Context c){
        SharedPreferences p=c.getSharedPreferences("update-install",0);
        long id=p.getLong("id",0);
        int target=p.getInt("code",0);
        if(id<=0||target>BuildConfig.VERSION_CODE)return;
        long age=System.currentTimeMillis()-p.getLong("launchTime",0);
        p.edit().clear().apply();
        try{c.getSystemService(DownloadManager.class).remove(id);}catch(RuntimeException ignored){}
        if(target!=BuildConfig.VERSION_CODE||age<0||age>86400000L)return;
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(!nm.areNotificationsEnabled())return;
        nm.createNotificationChannel(new NotificationChannel("updates","App-Updates",NotificationManager.IMPORTANCE_DEFAULT));
        nm.notify(NOTICE,new Notification.Builder(c,"updates").setSmallIcon(R.drawable.logo)
            .setContentTitle("TTN AkkuMonitor "+BuildConfig.VERSION_NAME)
            .setContentText(Widgets.de(c)?"Update installiert. Tippen zum Öffnen.":"Update installed. Tap to open.")
            .setContentIntent(Widgets.open(c)).setAutoCancel(true).build());
    }
}
