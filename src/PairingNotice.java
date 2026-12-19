package de.ttn.akkumonitor;

import android.app.*;
import android.content.*;
import android.os.*;
import java.util.UUID;
import io.github.muntashirakon.adb.android.AdbMdns;

/** Short-lived, explicitly started by the setup screen. Codes stay in memory. */
public class PairingNotice extends Service {
    static final String CHANNEL="pair-code-v1";
    static final int SERVICE=1270, REPLY=1271;
    final Handler main=new Handler(Looper.getMainLooper());
    final String token=UUID.randomUUID().toString();
    AdbMdns discovery;
    boolean active,working;
    volatile boolean ended;
    String tr(String d,String e){return Widgets.de(this)?d:e;}
    NotificationManager nm(){return getSystemService(NotificationManager.class);}
    static void channels(Context c){
        NotificationManager n=c.getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel(CHANNEL,Widgets.de(c)?"WLAN-Kopplungscode":"Wireless pairing code",NotificationManager.IMPORTANCE_HIGH));
    }
    PendingIntent event(String action,boolean mutable){
        int flag=mutable?(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0):PendingIntent.FLAG_IMMUTABLE;
        Intent intent=new Intent(this,PairingNotice.class).setAction(action).setData(android.net.Uri.parse("ttn-pair://session/"+token));
        return PendingIntent.getService(this,0,intent,PendingIntent.FLAG_UPDATE_CURRENT|flag);
    }
    Notification notice(String text,boolean input){
        Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.logo)
            .setContentTitle("TTN AkkuMonitor").setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text))
            .setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(input).setOnlyAlertOnce(true);
        if(input){
            String label=tr("Code eingeben","Enter code");
            RemoteInput reply=new RemoteInput.Builder("code").setLabel(label).build();
            b.addAction(new Notification.Action.Builder(null,label,event("reply",true)).addRemoteInput(reply).build());
            b.addAction(new Notification.Action.Builder(null,tr("Abbrechen","Cancel"),event("cancel",false)).build());
        }
        return b.build();
    }
    void stopSearch(){if(discovery!=null){try{discovery.stop();}catch(RuntimeException ignored){}discovery=null;}}
    public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null){stopSelf();return START_NOT_STICKY;}
        if("begin".equals(intent.getAction())){
            if(active)return START_NOT_STICKY;
            active=true;channels(this);nm().cancel(REPLY);
            startForeground(SERVICE,notice(tr("Öffne in Android das Fenster mit dem Kopplungscode.","Open the pairing-code dialog in Android."),true));
            main.postDelayed(()->{if(!working)stopSelf();},120000);
            discovery=new AdbMdns(this,AdbMdns.SERVICE_TYPE_TLS_PAIRING,(address,port)->main.post(()->{
                if(ended||working)return;
                if(port>0)nm().notify(REPLY,notice(tr("Kopplungscode sichtbar? Gib ihn hier ein.","Pairing code visible? Enter it here."),true));
                else nm().cancel(REPLY);
            }));
            try{discovery.start();}catch(RuntimeException ignored){}
            return START_NOT_STICKY;
        }
        if(!active||intent.getData()==null||!token.equals(intent.getData().getLastPathSegment())){
            if(!active)stopSelf();return START_NOT_STICKY;
        }
        if(working)return START_NOT_STICKY;
        if("cancel".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        if(!"reply".equals(intent.getAction()))return START_NOT_STICKY;
        Bundle results=RemoteInput.getResultsFromIntent(intent);
        String code=results==null?"":results.getCharSequence("code","").toString().trim();
        if(!code.matches("[0-9]{6}")){
            nm().notify(REPLY,notice(tr("Bitte genau sechs Ziffern eingeben.","Enter exactly six digits."),true));return START_NOT_STICKY;
        }
        if(!AccessSetup.pairing.compareAndSet(false,true)){stopSelf();return START_NOT_STICKY;}
        working=true;stopSearch();nm().cancel(REPLY);
        nm().notify(SERVICE,notice(tr("Kopplung und Lesetest laufen …","Pairing and testing access …"),false));
        new Thread(()->{
            boolean granted=false,read=false;
            try(LocalPairing client=new LocalPairing()){
                client.authorizeAutomatically(this,code);
            }catch(Exception|LinkageError ignored){}
            try{
                granted=Standby.hasDump(this);
                if(granted)read=AccessSetup.probe(this);
            }finally{AccessSetup.pairing.set(false);}
            final String feedback=!granted?tr("Kopplung fehlgeschlagen. Einrichtung mit neuem Code wiederholen.","Pairing failed. Restart setup with a fresh code."):
                read?tr("Direktzugriff erfolgreich geprüft.","Direct read test passed."):tr("Freigabe erteilt. Lesetest fehlgeschlagen. Details im Ereignis-Log.","Permission granted. Read test failed. See the event log.");
            main.post(()->{
                if(ended)return;
                Notification n=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.logo).setContentTitle("TTN AkkuMonitor").setContentText(feedback)
                    .setStyle(new Notification.BigTextStyle().bigText(feedback)).setContentIntent(PendingIntent.getActivity(this,127,new Intent(this,Dashboard.class).putExtra("events",true),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).setAutoCancel(true).build();
                nm().notify(1272,n);stopSelf();
            });
        },"pair-from-notification").start();
        return START_NOT_STICKY;
    }
    public void onTimeout(int startId){stopSelf();}
    public void onDestroy(){ended=true;main.removeCallbacksAndMessages(null);stopSearch();nm().cancel(REPLY);stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
    public IBinder onBind(Intent intent){return null;}
}
