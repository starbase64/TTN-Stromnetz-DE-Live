package de.ttn.akkumonitor;

import android.app.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.*;
import java.util.zip.*;
import rikka.shizuku.Shizuku;

public class Standby extends Service {
    static volatile boolean running;
    static final Object ARCHIVE=new Object();
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    volatile IStatsReader reader;
    volatile int generation;
    long start;
    File first;
    Shizuku.UserServiceArgs args;
    boolean bound,registered,started;
    volatile boolean directReady;
    boolean direct;
    static final String DIRECT="direct";
    static boolean hasDump(Context c){
        return c.checkSelfPermission(android.Manifest.permission.DUMP)==android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
    static File archive(Context c){return new File(c.getFilesDir(),"standby-last.zip");}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("standby",0);}
    void status(String de,String en){prefs(this).edit().putString("status",Widgets.de(this)?de:en).apply();}
    final ServiceConnection connection=new ServiceConnection(){
        public void onServiceConnected(ComponentName n,IBinder b){
            reader=IStatsReader.Stub.asInterface(b);
            status("Bereit. Die Messung beginnt beim nächsten Ausschalten des Displays im Akkubetrieb.","Ready. Recording begins next time the screen turns off on battery.");
        }
        public void onServiceDisconnected(ComponentName n){generation++;reader=null;status("Shizuku getrennt. Bitte erneut starten.","Shizuku disconnected. Start again.");stopSelf();}
    };
    public void onCreate(){
        super.onCreate();running=true;
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("standby","Standby",NotificationManager.IMPORTANCE_LOW));
        startForeground(66,new Notification.Builder(this,"standby").setSmallIcon(R.drawable.logo).setContentTitle("TTN AkkuMonitor").setContentText(Widgets.de(this)?"Standby-Diagnose aktiv":"Standby diagnostics active").setOngoing(true).setContentIntent(Widgets.open(this)).build());
    }
    public int onStartCommand(Intent intent,int flags,int id){
        if(started)return START_NOT_STICKY;
        started=true;
        direct=intent!=null && intent.getBooleanExtra(DIRECT,false);
        try{
            first=File.createTempFile("standby-", ".txt",getCacheDir());
            if(direct){
                if(!hasDump(this))throw new SecurityException();
                status("Direkten Lesezugriff prüfen …","Checking direct read access …");
                worker.execute(this::checkDirect);
            }else{
                args=new Shizuku.UserServiceArgs(new ComponentName(this,StatsReader.class)).processNameSuffix("stats").daemon(false).version(BuildConfig.VERSION_CODE);
                status("Verbinde mit Shizuku …","Connecting to Shizuku …");
                Shizuku.bindUserService(args,connection);bound=true;
            }
            IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);f.addAction(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_POWER_CONNECTED);f.addAction(Intent.ACTION_POWER_DISCONNECTED);
            registerReceiver(edges,f);registered=true;
        }catch(Exception e){if(direct)directError();else status("Shizuku nicht erreichbar. Start und Freigabe prüfen.","Shizuku unavailable. Check service and permission.");stopSelf();}
        return START_NOT_STICKY;
    }
    void directError(){
        status("Direktzugriff fehlgeschlagen. Prüfe DUMP-Freigabe und Nutzungszugriff. Alternativ ist Shizuku verfügbar.","Direct read failed. Check the DUMP grant and usage access, or select Shizuku.");
    }
    void checkDirect(){
        try{
            try(FileOutputStream out=new FileOutputStream(first)){
                if(!StatsReader.writeSnapshot(out))throw new IOException();
            }
            StandbyStats.read(first);
            AccessSetup.result(this,true,true);
            status("Direktzugriff geprüft. Warte auf die nächste Displaypause im Akkubetrieb.","Direct access verified. Waiting for the next screen-off period on battery.");
            directReady=true;
        }catch(Exception e){AccessSetup.result(this,false,true);directError();stopSelf();}
    }
    final BroadcastReceiver edges=new BroadcastReceiver(){
        public void onReceive(Context c,Intent intent){
            String action=intent.getAction();
            if(Intent.ACTION_POWER_CONNECTED.equals(action)||Intent.ACTION_POWER_DISCONNECTED.equals(action)){
                generation++;status("Stromquelle gewechselt. Warte auf die nächste Displaypause.","Power source changed. Waiting for the next screen-off period.");return;
            }
            boolean off=Intent.ACTION_SCREEN_OFF.equals(action);
            if(off)generation++;
            Intent battery=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if(battery==null||battery.getIntExtra(BatteryManager.EXTRA_PLUGGED,-1)!=0)return;
            IStatsReader remote=reader;
            if((direct && !directReady)||(!direct && remote==null))return;
            int seq=generation;long when=System.currentTimeMillis();
            worker.execute(()->measure(off,seq,when,remote));
        }
    };
    int firstGeneration=-1;
    void measure(boolean off,int seq,long when,IStatsReader remote){
        if(seq!=generation||(!off&&firstGeneration!=seq))return;
        File last=null,temp=null;
        try{
            File target=off?first:(last=File.createTempFile("standby-end", ".txt",getCacheDir()));
            if(direct){
                try(FileOutputStream out=new FileOutputStream(target)){
                    if(!StatsReader.writeSnapshot(out))throw new IOException();
                }
            }else try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(target,ParcelFileDescriptor.MODE_WRITE_ONLY|ParcelFileDescriptor.MODE_TRUNCATE)){
                if(!remote.snapshot(fd))throw new IOException();
            }
            StandbyStats current=StandbyStats.read(target);
            AccessSetup.result(this,true,direct);
            if(seq!=generation)return;
            if(off){
                firstGeneration=seq;start=when;status("Startwert gespeichert. Warte auf das Einschalten.","Baseline saved. Waiting for screen on.");return;
            }
            StandbyStats base=StandbyStats.read(first);
            String de=StandbyStats.summary(base,current,start,when,true),en=StandbyStats.summary(base,current,start,when,false);
            temp=File.createTempFile("standby-pack", ".zip",getFilesDir());
            try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(temp))){
                add(zip,"batterystats-start.txt",first);add(zip,"batterystats-end.txt",last);
                zip.putNextEntry(new ZipEntry("standby.txt"));zip.write((Widgets.de(this)?de:en).getBytes("UTF-8"));zip.closeEntry();
            }
            synchronized(ARCHIVE){
                if(seq!=generation)return;
                Files.move(temp.toPath(),archive(this).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                prefs(this).edit().putString("de",de).putString("en",en).apply();
            }
            status("Displaypause ausgewertet.","Screen-off period analysed.");
        }catch(Exception e){if(seq==generation)status("Messung unvollständig oder Zähler neu gestartet. Warte auf die nächste Displaypause.","Incomplete reading or counters reset. Waiting for the next screen-off period.");}
        finally{if(!off)firstGeneration=-1;if(last!=null)last.delete();if(temp!=null)temp.delete();}
    }
    static void add(ZipOutputStream z,String name,File file)throws IOException{
        z.putNextEntry(new ZipEntry(name));Files.copy(file.toPath(),z);z.closeEntry();
    }
    public void onDestroy(){
        running=false;generation++;if(registered)unregisterReceiver(edges);
        if(bound)try{Shizuku.unbindUserService(args,connection,true);}catch(RuntimeException ignored){}
        worker.execute(()->{if(first!=null)first.delete();});worker.shutdown();super.onDestroy();
    }
    public IBinder onBind(Intent i){return null;}
}
