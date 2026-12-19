package de.ttn.akkumonitor;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.InputType;
import android.widget.*;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;
import rikka.shizuku.Shizuku;

final class AccessSetup {
    final Dashboard ui;
    final Context app;
    static final AtomicBoolean pairing=new AtomicBoolean(), testing=new AtomicBoolean();
    AccessSetup(Dashboard activity){ui=activity;app=activity.getApplicationContext();}
    String tr(String de,String en){return Widgets.de(app)?de:en;}
    boolean alive(){return !ui.isDestroyed()&&!ui.isFinishing();}
    void refresh(){if(alive())ui.refreshAccess();}
    void message(String body){
        if(alive())new AlertDialog.Builder(ui).setTitle(tr("Diagnosezugriff","Diagnostic access")).setMessage(body).setPositiveButton(android.R.string.ok,null).show();
    }
    void open(Intent intent,Intent fallback){
        try{ui.startActivity(intent);}catch(ActivityNotFoundException|SecurityException e){
            if(fallback!=null)open(fallback,null);
            else message(tr("Diese Einstellung ist auf deinem Gerät nur über die Systemeinstellungen erreichbar.","Open this setting manually in system settings."));
        }
    }
    void usage(){
        open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS,Uri.parse("package:"+app.getPackageName())),new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
    }
    void device(){open(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),new Intent(Settings.ACTION_SETTINGS));}
    void wireless(){
        open(new Intent("android.settings.WIRELESS_DEBUGGING_SETTINGS"),new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
    }
    JSONObject state()throws JSONException{
        int dev=setting(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED);
        int wifi=setting("adb_wifi_enabled");
        int shizuku=0;
        try{if(Shizuku.pingBinder())shizuku=Shizuku.checkSelfPermission()==android.content.pm.PackageManager.PERMISSION_GRANTED?2:1;}
        catch(RuntimeException ignored){}
        android.content.SharedPreferences prefs=Standby.prefs(app);
        return new JSONObject().put("dev",dev).put("wifi",wifi).put("supported",Build.VERSION.SDK_INT>=30)
            .put("dump",Standby.hasDump(app)).put("usage",DrainWatch.access(app)).put("shizuku",shizuku)
            .put("detail",prefs.getString("readDetail","")).put("testAt",prefs.getLong("readAt",0)).put("testOk",prefs.getBoolean("readOk",false))
            .put("testDirect",prefs.getBoolean("readDirect",true)).put("testing",testing.get()).put("pairing",pairing.get());
    }
    int setting(String key){
        try{return Settings.Global.getInt(app.getContentResolver(),key,-1);}catch(SecurityException e){return -1;}
    }
    static void result(Context c,boolean success,boolean direct){
        Standby.prefs(c).edit().putLong("readAt",System.currentTimeMillis()).putBoolean("readOk",success).putBoolean("readDirect",direct).remove("readDetail").remove("readError").apply();
    }
    void test(){
        if(!Standby.hasDump(app)){setup();return;}
        if(!testing.compareAndSet(false,true))return;
        refresh();
        new Thread(()->{
            boolean ok=probe(app);
            testing.set(false);
            ui.runOnUiThread(()->{
                refresh();if(!alive()||ok)return;
                String reason=Standby.prefs(app).getString("readError","");
                String text=reason.isEmpty()?tr("Android hat keine Fehlerzeile geliefert.","Android returned no error line."):reason;
                new AlertDialog.Builder(ui).setTitle(tr("Lesetest · technische Details","Read test · technical details"))
                    .setMessage(text)
                    .setPositiveButton(android.R.string.ok,null)
                    .setNeutralButton(tr("Meldung kopieren","Copy message"),(d,w)->ui.getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("TTN AkkuMonitor",text))).show();
            });
        },"standby-access-test").start();
    }
    static boolean probe(Context app){
        File file=null;boolean success=false;String detail="",reason="";
        try{
            file=File.createTempFile("access-test-", ".txt",app.getCacheDir());
            boolean finished;
            try(FileOutputStream out=new FileOutputStream(file)){finished=StatsReader.collect(out);}
            try{StandbyStats.read(file);success=finished;if(!finished)detail="io";}
            catch(IOException e){detail=file.length()==0?"empty":"format";reason=e.toString();}
            if(!success){
                try(BufferedReader r=new BufferedReader(new FileReader(file))){
                    String line;
                    while((line=r.readLine())!=null){
                        String lower=line.toLowerCase(java.util.Locale.ROOT);
                        if(lower.contains("permission")||lower.contains("denied")||lower.contains("securityexception"))detail="denied";
                        else if(lower.contains("service")&&lower.contains("find"))detail="service";
                        else continue;
                        reason=line.trim();break;
                    }
                }
            }
        }catch(Exception e){detail="io";reason=e.toString();}
        finally{if(file!=null)file.delete();}
        Standby.prefs(app).edit().putLong("readAt",System.currentTimeMillis()).putBoolean("readOk",success)
            .putBoolean("readDirect",true).putString("readDetail",detail).putString("readError",reason.substring(0,Math.min(reason.length(),640))).apply();
        return success;
    }
    void noticeSetup(){
        if(Build.VERSION.SDK_INT>=33 && app.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            ui.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},227);
            return;
        }
        PairingNotice.channels(app);
        NotificationManager n=app.getSystemService(NotificationManager.class);
        if(!n.areNotificationsEnabled()||n.getNotificationChannel(PairingNotice.CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE){
            new AlertDialog.Builder(ui).setMessage(tr("Erlaube Benachrichtigungen für die Code-Eingabe oder nutze den geteilten Bildschirm.","Allow notifications to enter the code, or use split screen."))
                .setPositiveButton(tr("Einstellungen","Settings"),(d,w)->open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,app.getPackageName()),null))
                .setNeutralButton(tr("Geteilter Bildschirm","Split screen"),(d,w)->form(false)).show();return;
        }
        new AlertDialog.Builder(ui).setTitle(tr("Code per Benachrichtigung","Enter code from notification"))
            .setMessage(tr("Aktiviere WLAN-Debugging und öffne „Gerät über einen Kopplungscode koppeln“. Lass das Fenster offen. Ziehe die Benachrichtigungen herunter und tippe bei TTN AkkuMonitor auf „Code eingeben“.","Enable Wireless debugging and tap Pair device with pairing code. Leave that dialog open. Pull down notifications and tap Enter code on TTN AkkuMonitor."))
            .setPositiveButton(tr("WLAN-Debugging öffnen","Open wireless debugging"),(d,w)->{
                ui.startForegroundService(new Intent(ui,PairingNotice.class).setAction("begin"));wireless();
            }).setNegativeButton(android.R.string.cancel,null).show();
    }
    void setup(){
        if(Build.VERSION.SDK_INT<30){ui.directSetup();return;}
        if(pairing.get())return;
        String[] items={tr("1 · Geräteinformationen öffnen","1 · Open device information"),tr("2 · Code per Benachrichtigung eingeben","2 · Enter code from notification"),
            tr("Alternativ: geteilter Bildschirm","Alternative: split screen"),tr("Alternativ: Freigabe am Computer","Alternative: grant using a computer")};
        new AlertDialog.Builder(ui).setTitle(tr("Einrichtung auf diesem Handy","Set up on this phone"))
            .setItems(items,(d,i)->{
                if(i==0)new AlertDialog.Builder(ui).setMessage(tr("Tippe unter Geräteinformationen (bei Samsung unter Softwareinformationen) siebenmal auf Buildnummer. Bestätige die Geräte-PIN, falls Android fragt. Kehre anschließend hierher zurück.","In device information (Software information on Samsung), tap Build number seven times. Confirm your device PIN if prompted, then return here."))
                    .setPositiveButton(tr("Geräteinformationen","Device information"),(a,b)->device()).setNegativeButton(android.R.string.cancel,null).show();
                if(i==1)noticeSetup();
                if(i==2)form(false);
                if(i==3)ui.directSetup();
            }).setNegativeButton(android.R.string.cancel,null).show();
    }
    EditText field(LinearLayout layout,String hint,int type){
        EditText e=new EditText(ui);e.setSingleLine();e.setInputType(type);e.setHint(hint);layout.addView(e);return e;
    }
    void form(boolean manual){
        ScrollView scroll=new ScrollView(ui);LinearLayout box=new LinearLayout(ui);box.setOrientation(1);int pad=(int)(20*ui.getResources().getDisplayMetrics().density);box.setPadding(pad,0,pad,0);scroll.addView(box);
        TextView help=new TextView(ui);help.setText(manual?tr("Übernimm IP und Verbindungsport von der Hauptseite „Debugging über WLAN“. Tippe dort auf „Gerät über einen Kopplungscode koppeln“. Im neuen Fenster stehen Kopplungsport und Code. Mit „Koppeln“ erlaubst du dieser App, einmalig den Android-Akkubericht freizugeben.","Enter the IP and connection port from the Wireless debugging page. Tap Pair device with pairing code. Its dialog shows the pairing port and code. Pair authorizes this app to grant itself battery report access once."):tr("Lass das Android-Codefenster im geteilten Bildschirm offen. Gib den sechsstelligen Code ein. AkkuMonitor sucht IP und Ports dieses Handys und richtet den Lesezugriff ein.","Keep the Android pairing dialog open in split screen. Enter its six-digit code. AkkuMonitor finds this phone’s address and ports and sets up read access."));box.addView(help);
        EditText host=field(box,tr("IP-Adresse dieses Handys","This phone’s IP address"),InputType.TYPE_CLASS_TEXT);
        EditText connection=field(box,tr("Verbindungsport (Hauptseite)","Connection port (main page)"),InputType.TYPE_CLASS_NUMBER);
        EditText port=field(box,tr("Kopplungsport (Codefenster)","Pairing port (code dialog)"),InputType.TYPE_CLASS_NUMBER);
        if(!manual){host.setVisibility(android.view.View.GONE);connection.setVisibility(android.view.View.GONE);port.setVisibility(android.view.View.GONE);}
        EditText code=field(box,tr("Sechsstelliger Code","Six-digit code"),InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        AlertDialog dialog=new AlertDialog.Builder(ui).setTitle(tr("Dieses Handy koppeln","Pair this phone")).setView(scroll).setPositiveButton(tr("Koppeln","Pair"),null).setNegativeButton(android.R.string.cancel,null).create();
        dialog.setButton(AlertDialog.BUTTON_NEUTRAL,manual?tr("Automatisch","Automatic"):tr("Manuell","Manual"),(android.content.DialogInterface.OnClickListener)(d,w)->form(!manual));
        dialog.setOnShowListener(ignore->dialog.getButton(-1).setOnClickListener(v->{
            String ip=host.getText().toString().trim(),pin=code.getText().toString().trim();int cp=0,pp=0;
            if(manual){
            try{LocalPairing.localAddress(ip);}catch(Exception e){host.setError(tr("IP-Adresse dieses Handys verwenden","Use this phone’s own IP address"));return;}
            try{cp=LocalPairing.port(connection.getText().toString());}catch(Exception e){connection.setError("1–65535");return;}
            try{pp=LocalPairing.port(port.getText().toString());if(pp==cp)throw new IllegalArgumentException();}catch(Exception e){port.setError(tr("Port aus dem Codefenster verwenden","Use the port from the code dialog"));return;}
            }
            final int connectPort=cp,pairPort=pp;
            if(!pin.matches("[0-9]{6}")){code.setError(tr("Sechs Ziffern eingeben","Enter six digits"));return;}
            if(!pairing.compareAndSet(false,true))return;
            dialog.dismiss();refresh();
            new Thread(()->{
                try(LocalPairing client=new LocalPairing()){if(manual)client.authorize(app,ip,pairPort,connectPort,pin);else client.authorizeAutomatically(app,pin);}
                catch(Exception|LinkageError ignored){}finally{pairing.set(false);}
                ui.runOnUiThread(()->{if(!alive())return;refresh();
                    if(Standby.hasDump(app))test();
                    else if(!manual)new AlertDialog.Builder(ui).setTitle(tr("Kopplung nicht abgeschlossen","Pairing incomplete"))
                        .setMessage(tr("Öffne einen neuen Kopplungscode und lass das Android-Codefenster offen. Falls dein WLAN die automatische Erkennung verhindert, kannst du die Adressen manuell eingeben.","Open a new pairing code and keep the Android dialog open. If discovery is unavailable on your network, you can enter the endpoints manually."))
                        .setPositiveButton(tr("Erneut versuchen","Retry"),(d,w)->form(false))
                        .setNeutralButton(tr("Manuell","Manual"),(d,w)->form(true)).setNegativeButton(android.R.string.cancel,null).show();
                    else message(tr("Keine Freigabe erhalten. Prüfe beide Ports, öffne einen neuen Kopplungscode und versuche es erneut. Bei Gerätesperren kannst du den Computer-Weg versuchen.","Permission was not granted. Check both ports, open a fresh pairing code and retry. If your device restricts pairing, try the computer option."));
                });
            },"local-adb-setup").start();
        }));dialog.show();
    }
}
