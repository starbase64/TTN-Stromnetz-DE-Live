package de.ttn.akkumonitor;

import de.ttn.ui.AppInfo;
import rikka.shizuku.Shizuku;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.hardware.*;
import android.hardware.camera2.*;
import android.os.*;
import android.net.Uri;
import android.util.DisplayMetrics;
import android.webkit.*;
import android.widget.Toast;
import org.json.*;
import java.util.*;
import java.net.*;
import java.io.*;

public class Dashboard extends Activity {
    private WebView web;
    private AccessSetup accessSetup;
    void refreshAccess(){if(ready && !isDestroyed())web.evaluateJavascript("refreshEvents()",null);}
    private Sampler.Log log;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private boolean de,ready,active,checking;
    private long lastSave,lastHistory;
    private String tr(String d,String e){return de?d:e;}
    public void onCreate(Bundle b){
        super.onCreate(b);getSystemService(NotificationManager.class).cancel(Updated.NOTICE);accessSetup=new AccessSetup(this);
        if(b!=null){csvStart=b.getLong("csvStart");csvEnd=b.getLong("csvEnd");}
        de=getResources().getConfiguration().getLocales().get(0).getLanguage().equals("de");
        getWindow().setStatusBarColor(0xff08121c);getWindow().setNavigationBarColor(0xff101f2c);
        if(Build.VERSION.SDK_INT>=35)getWindow().setDecorFitsSystemWindows(false);
        Shizuku.addRequestPermissionResultListener(standbyPermission);
        log=new Sampler.Log(this);web=new WebView(this);web.setBackgroundColor(0xff08121c);android.widget.FrameLayout frame=new android.widget.FrameLayout(this);frame.setBackgroundColor(0xff08121c);frame.addView(web);setContentView(frame);
        if(Build.VERSION.SDK_INT>=35)frame.setOnApplyWindowInsetsListener((v,in)->{
            android.graphics.Insets bars=in.getInsets(WindowInsetsTypes.bars());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return in;
        });
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setSupportZoom(false);web.getSettings().setBuiltInZoomControls(false);web.getSettings().setDisplayZoomControls(false);
        web.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){
                if("reports".equals(req.getUrl().getScheme()))startActivity(new Intent(Dashboard.this,de.ttn.akku.Main.class));
                else if("widgetsettings".equals(req.getUrl().getScheme()))widgetSettings();
                else if("chart".equals(req.getUrl().getScheme())){
                    Uri u=req.getUrl();getIntent().putExtra("history",true);
                    startActivity(new Intent(Dashboard.this,DetailChart.class).putExtra("charge","charge".equals(u.getHost())).putExtra("metric",u.getQueryParameter("metric")));
                }else if("eventlog".equals(req.getUrl().getScheme()))eventAction(req.getUrl());
                else if("csv".equals(req.getUrl().getScheme()))chooseCsv();
                else if("appinfo".equals(req.getUrl().getScheme()))de.ttn.ui.AppInfo.show(Dashboard.this,"https://github.com/starbase64/TTN-Stromnetz-DE-Live/tree/akku-standby-diagnose",Dashboard.this::checkUpdate);return true;
            }
            public void onPageFinished(WebView w,String url){
                ready=true;web.evaluateJavascript("init("+de+","+hardware()+","+JSONObject.quote(BuildConfig.VERSION_NAME)+");tab("+getIntent().getBooleanExtra("history",false)+");"+(getIntent().getBooleanExtra("events",false)?"openEvents()":""),null);
                timer.removeCallbacks(tick);if(active)tick.run();
            }
        });
        web.loadUrl("file:///android_asset/index.html");
        JobScheduler jobs=getSystemService(JobScheduler.class);
        if(jobs.getPendingJob(73)==null)jobs.schedule(new JobInfo.Builder(73,new ComponentName(this,Sampler.class)).setPeriodic(900000).build());
    }
    static class WindowInsetsTypes{static int bars(){return android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout();}}
    protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);
        if(ready)web.evaluateJavascript(intent.getBooleanExtra("events",false)?"openEvents()":"tab("+intent.getBooleanExtra("history",false)+")",null);
    }
    public void onResume(){super.onResume();getSystemService(NotificationManager.class).cancel(Updated.NOTICE);WidgetLive.ensure(this);Widgets.refresh(this);active=true;lastHistory=0;if(ready){tick.run();refreshAccess();}}
    public void onPause(){active=false;timer.removeCallbacks(tick);super.onPause();}
    public void onDestroy(){Shizuku.removeRequestPermissionResultListener(standbyPermission);timer.removeCallbacks(tick);log.close();web.destroy();super.onDestroy();}
    String num(Double n,int digits,String unit){return n==null?"—":String.format(de?Locale.GERMANY:Locale.US,"%."+digits+"f %s",n,unit);}
    void row(JSONArray list,String label,Object val){list.put(new JSONArray().put(label).put(val==null?"—":val.toString()));}
    private long nextUsbRead;
    private JSONArray usbCache;
    JSONArray usbRows(){
        long now=SystemClock.elapsedRealtime();
        if(usbCache!=null&&now<nextUsbRead)return usbCache;
        nextUsbRead=now+5000;
        JSONArray list=new JSONArray();
        android.hardware.usb.UsbManager manager=getSystemService(android.hardware.usb.UsbManager.class);
        if(manager==null||!getPackageManager().hasSystemFeature(PackageManager.FEATURE_USB_HOST)){
            row(list,"USB-Host",tr("Nicht verfügbar","Unavailable"));
        }else try{
            for(android.hardware.usb.UsbDevice d:new TreeMap<>(manager.getDeviceList()).values()){
                String id=String.format(Locale.ROOT,"%04X:%04X",d.getVendorId(),d.getProductId());
                String name=d.getProductName();
                row(list,tr("Gerät","Device"),name==null?id:name+" · "+id);
                if(d.getConfigurationCount()==0)row(list,tr("Maximalstrom","Maximum current"),"—");
                for(int n=0;n<d.getConfigurationCount();n++){
                    android.hardware.usb.UsbConfiguration cfg=d.getConfiguration(n);
                    row(list,tr("Maximalstrom · Konfig. ","Maximum current · config ")+cfg.getId(),cfg.getMaxPower()+" mA");
                }
            }
            if(list.length()==0)row(list,"USB-Host",tr("Kein Gerät von Android gemeldet","No device reported by Android"));
        }catch(RuntimeException error){row(list,"USB-Host",tr("Gerätedaten nicht verfügbar","Device details unavailable"));}
        return usbCache=list;
    }
    JSONObject hardware(){
        JSONObject o=new JSONObject();JSONArray sys=new JSONArray(),sensors=new JSONArray(),features=new JSONArray(),cams=new JSONArray();
        row(sys,tr("Hersteller","Manufacturer"),Build.MANUFACTURER);row(sys,tr("Modell","Model"),Build.MODEL);row(sys,"Android",Build.VERSION.RELEASE+" · API "+Build.VERSION.SDK_INT);
        row(sys,tr("Sicherheitspatch","Security patch"),Build.VERSION.SECURITY_PATCH);
        row(sys,"SoC",Build.VERSION.SDK_INT>=31?Build.SOC_MANUFACTURER+" "+Build.SOC_MODEL:Build.HARDWARE);
        row(sys,"CPU / ABI",Runtime.getRuntime().availableProcessors()+" × · "+String.join(", ",Build.SUPPORTED_ABIS));
        DisplayMetrics dm=getResources().getDisplayMetrics();android.view.Display display=getWindowManager().getDefaultDisplay();android.view.Display.Mode m=display.getMode();
        row(sys,"Display",m.getPhysicalWidth()+" × "+m.getPhysicalHeight()+" · "+num((double)m.getRefreshRate(),1,"Hz"));row(sys,"DPI",dm.densityDpi);
        for(Sensor s:getSystemService(SensorManager.class).getSensorList(Sensor.TYPE_ALL))row(sensors,s.getName(),s.getVendor());
        for(FeatureInfo item:getPackageManager().getSystemAvailableFeatures())if(item.name!=null&&item.name.startsWith("android.hardware."))features.put(item.name.substring(17));
        CameraManager cm=getSystemService(CameraManager.class);
        try{for(String id:cm.getCameraIdList()){
            CameraCharacteristics c=cm.getCameraCharacteristics(id);android.util.Size size=c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE);
            Integer face=c.get(CameraCharacteristics.LENS_FACING);
            row(cams,"ID "+id,(Integer.valueOf(0).equals(face)?"Front":Integer.valueOf(1).equals(face)?tr("Rückseite","Rear"):tr("Extern","External"))+(size==null?"":" · "+size.getWidth()+" × "+size.getHeight()));
        }}catch(Exception ignored){}
        try{o.put("sys",sys).put("sensors",sensors).put("features",features).put("cams",cams);}catch(JSONException ignored){}
        return o;
    }
    final Runnable tick=new Runnable(){public void run(){
        if(!active||!ready)return;
        Sampler.Reading r=Sampler.read(Dashboard.this);
        if(r!=null)try{
            long now=System.currentTimeMillis();boolean save=now-lastSave>=10000||lastSave==0;
            if(save){EventLog.get(Dashboard.this).record(r,"sample");log.save(r);lastSave=now;}
            JSONArray rows=new JSONArray();JSONObject o=new JSONObject();
            o.put("level",r.level).put("current",num(r.ma,0,"mA")).put("power",num(r.ma==null||r.volts==null?null:r.ma*r.volts/1000,2,"W"));
            String[] status=de?new String[]{"—","—","Lädt","Entlädt","Lädt nicht","Voll"}:new String[]{"—","—","Charging","Discharging","Not charging","Full"};
            o.put("status",status[Math.max(0,Math.min(5,r.status))]);
            row(rows,tr("Stromquelle (Messung)","Current reading source"),r.rawCurrent==Integer.MIN_VALUE?"—":"BatteryManager · "+r.rawCurrent+(r.milliampProfile&&Math.abs((long)r.rawCurrent)<20000?" mA":" µA"));
            row(rows,tr("Akkuspannung","Battery voltage"),num(r.volts,3,"V"));
            row(rows,tr("Akkustrom (netto)","Battery current (net)"),num(r.ma==null?null:r.ma/1000.0,3,"A"));
            row(rows,tr("Akkuleistung (netto)","Battery power (net)"),num(r.volts==null||r.ma==null?null:r.volts*r.ma/1000.0,2,"W"));
            if(r.i.getIntExtra("plugged",0)>0){
                int microV=r.i.getIntExtra("max_charging_voltage",-1);
                int microA=r.i.getIntExtra("max_charging_current",-1);
                if(microV>0)row(rows,tr("Ladequelle · max. Spannung","Source · max voltage"),num(microV/1000000.0,2,"V"));
                if(microA>0)row(rows,tr("Ladequelle · max. Strom","Source · max current"),num(microA/1000000.0,3,"A"));
                if(microV>0&&microA>0)row(rows,tr("Ladequelle · rechnerisches Maximum","Source · calculated maximum"),num((microV/1000000.0)*(microA/1000000.0),2,"W"));
            }
            row(rows,tr("Temperatur","Temperature"),num(r.temp,1,"°C"));row(rows,tr("Mittlerer Strom (System)","Average current (system)"),num(r.avg,0,"mA"));row(rows,tr("Restladung","Remaining charge"),num(r.charge,0,"mAh"));
            row(rows,tr("Technologie","Technology"),r.i.getStringExtra("technology"));
            int plug=r.i.getIntExtra("plugged",0);row(rows,tr("Stromquelle","Power source"),plug==0?tr("Akku","Battery"):plug==1?"AC":plug==2?"USB":plug==4?tr("Kabellos","Wireless"):plug==8?"Dock":"—");
            String[] health=de?new String[]{"—","—","Gut","Überhitzt","Defekt","Überspannung","Fehler","Kalt"}:new String[]{"—","—","Good","Overheated","Dead","Overvoltage","Failure","Cold"};
            int h=r.i.getIntExtra("health",0);row(rows,tr("Akkuzustand","Battery health"),h>=0&&h<health.length?health[h]:"—");
            if(Build.VERSION.SDK_INT>=34&&r.i.hasExtra(BatteryManager.EXTRA_CYCLE_COUNT))row(rows,tr("Ladezyklen","Cycle count"),r.i.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT,0));
            if(Build.VERSION.SDK_INT>=28){long ms=getSystemService(BatteryManager.class).computeChargeTimeRemaining();if(ms>0)row(rows,tr("Bis vollständig geladen","Time until full"),Math.max(1,ms/60000)+" min");}
            ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();getSystemService(ActivityManager.class).getMemoryInfo(mem);
            StatFs fs=new StatFs(getFilesDir().getPath());JSONArray live=new JSONArray();
            row(live,tr("RAM frei / gesamt","RAM available / total"),gib(mem.availMem)+" / "+gib(mem.totalMem));
            row(live,tr("Speicher frei / gesamt","Storage available / total"),gib(fs.getAvailableBytes())+" / "+gib(fs.getTotalBytes()));
            o.put("rows",rows).put("live",live).put("usb",usbRows());web.evaluateJavascript("update("+o+")",null);
            if(lastHistory==0||now-lastHistory>=10000){lastHistory=now;history(now);}
        }catch(JSONException ignored){}
        timer.postDelayed(this,2000);
    }};
    String gib(long n){return num(n/1073741824.0,1,"GiB");}
    void history(long now){
        JSONArray points=new JSONArray();
        try(Cursor c=log.getReadableDatabase().rawQuery("SELECT (t/60000)*60000,avg(level),avg(ma),avg(temp),mode,avg(volts),avg(ma*volts/1000.0) FROM samples WHERE t>=? GROUP BY t/60000,mode ORDER BY min(t)",new String[]{Long.toString(now-7L*86400000)})){
            while(c.moveToNext()){JSONArray p=new JSONArray();for(int i=0;i<7;i++)p.put(c.isNull(i)?JSONObject.NULL:c.getDouble(i));points.put(p);}
        }
        web.evaluateJavascript("historyData("+points+")",null);
    }
    void widgetSettings(){
        new AlertDialog.Builder(this).setTitle("Widgets").setItems(de?new String[]{"Livewerte aktivieren (alle 5 Sekunden)","Livewerte beenden","Nutzungszugriff für Displayzeit"}:new String[]{"Enable live readings (every 5 seconds)","Stop live readings","Usage access for screen time"},(d,i)->{
            if(i==2){try{startActivity(new Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS));}catch(ActivityNotFoundException ignored){}}
            else if(i==1)WidgetLive.enable(this,false);
            else if(Widgets.installed(this))WidgetLive.enable(this,true);
            else Toast.makeText(this,tr("Zuerst ein Widget platzieren","Place a widget first"),Toast.LENGTH_LONG).show();
        }).show();
    }
    private long csvStart,csvEnd;
    private static final int SAVE_HISTORY=93;
    protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);b.putLong("csvStart",csvStart);b.putLong("csvEnd",csvEnd);
    }
    private JSONArray activityCache;private long activityTime;
    private final Shizuku.OnRequestPermissionResultListener standbyPermission=(code,result)->{
        if(code!=146)return;
        if(result==PackageManager.PERMISSION_GRANTED)startForegroundService(new Intent(this,Standby.class));
        else Toast.makeText(this,tr("Freigabe für die Standby-Diagnose fehlt.","Standby diagnostics permission denied."),Toast.LENGTH_LONG).show();
    };
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(code,permissions,grants);
        if(code==227 && grants.length>0){
            if(grants[0]==PackageManager.PERMISSION_GRANTED)accessSetup.noticeSetup();
            else accessSetup.form(false);
        }
    }
    void toggleStandby(){
        if(Standby.running){stopService(new Intent(this,Standby.class));return;}
        new AlertDialog.Builder(this).setTitle(tr("Standby-Diagnose","Standby diagnostics"))
            .setItems(new String[]{tr("Direkt über Android lesen","Read directly from Android"),"Shizuku"},(dialog,item)->{
                if(item==1){startShizukuStandby();return;}
                if(Standby.hasDump(this))directSetup();else accessSetup.setup();
            }).show();
    }
    void directSetup(){
        String grant="adb shell pm grant "+getPackageName()+" android.permission.DUMP";
        boolean granted=Standby.hasDump(this);
        String explanation=granted?tr("Die ADB-Freigabe ist vorhanden. Beim Start prüft die App mit einer echten Messung, ob Android das Lesen erlaubt.","The ADB grant is present. Starting diagnostics checks access with a real reading."):
            tr("Am Computer die Android SDK Platform-Tools öffnen. USB-Debugging am Handy einschalten, per USB verbinden und die Bestätigung am Handy annehmen. Im Terminal aus dem Platform-Tools-Ordner ausführen (unter Windows PowerShell bei Bedarf .\\adb statt adb). Kehre danach zum Statusmonitor zurück.","On a computer open Android SDK Platform-Tools. Enable USB debugging, connect by USB and accept the prompt on the phone. Run this in the platform-tools folder (in Windows PowerShell use .\\adb if needed), then return to the status monitor.")+"\n\n"+grant;
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(tr("Direkter Lesezugriff","Direct read access")).setMessage(explanation+"\n\n"+tr("Die App liest den Android-Akkubericht lokal. Falls dein Gerät zusätzlich Nutzungszugriff verlangt, kannst du ihn hier erlauben.","The app reads the Android battery report locally. If your device also requires usage access, you can enable it here."))
            .setNegativeButton(android.R.string.cancel,null)
            .setNeutralButton(tr("Nutzungszugriff","Usage access"),(d,w)->{
                try{startActivity(new Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS));}
                catch(ActivityNotFoundException e){Toast.makeText(this,tr("Einstellung nicht verfügbar","Setting unavailable"),Toast.LENGTH_LONG).show();}
            });
        if(granted)dialog.setPositiveButton(tr("Starten","Start"),(d,w)->startForegroundService(new Intent(this,Standby.class).putExtra(Standby.DIRECT,true)));
        else dialog.setPositiveButton(tr("Befehl kopieren","Copy command"),(d,w)->getSystemService(android.content.ClipboardManager.class).setPrimaryClip(android.content.ClipData.newPlainText("ADB",grant)));
        dialog.show();
    }
    void startShizukuStandby(){
        try{
            if(!Shizuku.pingBinder())throw new IllegalStateException();
            if(Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED)startForegroundService(new Intent(this,Standby.class));
            else Shizuku.requestPermission(146);
        }catch(RuntimeException e){Toast.makeText(this,tr("Öffne Shizuku und starte den Dienst über WLAN-Debugging.","Open Shizuku and start its service using wireless debugging."),Toast.LENGTH_LONG).show();}
    }
    void eventAction(Uri u){
        String action=u.getHost();EventLog events=EventLog.get(this);
        if("access-setup".equals(action)){accessSetup.setup();return;}
        if("access-usage".equals(action)){accessSetup.usage();return;}
        if("access-test".equals(action)){accessSetup.test();return;}
        if("access-wireless".equals(action)){accessSetup.wireless();return;}
        if("standby".equals(action)){toggleStandby();web.postDelayed(()->{if(!isDestroyed())web.evaluateJavascript("refreshEvents()",null);},500);return;}
        if("bundle".equals(action)){
            Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE,"TTN-Diagnose-"+java.time.LocalDate.now()+".zip");
            try{startActivityForResult(save,95);}catch(ActivityNotFoundException e){Toast.makeText(this,tr("Kein Dateidialog verfügbar","File picker unavailable"),Toast.LENGTH_LONG).show();}return;
        }
        if("watch".equals(action)){
            SharedPreferences p=DrainWatch.prefs(this);boolean on=p.getBoolean("enabled",true);
            new AlertDialog.Builder(this).setTitle(tr("Verbrauchswarnungen","Drain alerts")).setItems(new String[]{
                on?tr("Warnungen ausschalten","Disable alerts"):tr("Warnungen einschalten","Enable alerts"),
                tr("Benachrichtigungen erlauben","Allow notifications"),
                p.getBoolean("apps",false)?tr("App-Aktivität ausschalten","Disable app activity"):tr("App-Aktivität einbeziehen","Include app activity")
            },(d,i)->{
                if(i==0)p.edit().putBoolean("enabled",!on).apply();
                if(i==1){
                    if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},172);
                    else startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));
                }
                if(i==2){boolean track=!p.getBoolean("apps",false);p.edit().putBoolean("apps",track).apply();activityCache=null;
                    if(track&&!DrainWatch.access(this))try{startActivity(new Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS));}catch(ActivityNotFoundException ignored){}
                }
                web.evaluateJavascript("refreshEvents()",null);
            }).show();return;
        }
        if("export".equals(action)){
            Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/csv").putExtra(Intent.EXTRA_TITLE,"TTN-Ereignislog-"+java.time.LocalDate.now()+".csv");
            try{startActivityForResult(save,94);}catch(ActivityNotFoundException e){Toast.makeText(this,tr("Kein Dateidialog verfügbar","File picker unavailable"),Toast.LENGTH_SHORT).show();}return;
        }
        if("session".equals(action)){
            if(Diagnosis.running)stopService(new Intent(this,Diagnosis.class));else startForegroundService(new Intent(this,Diagnosis.class));
            web.postDelayed(()->{if(!isDestroyed())web.evaluateJavascript("refreshEvents()",null);},400);return;
        }
        if("mark".equals(action))events.record(Sampler.read(this),"user.external_power_connected");
        long before=0;try{before=Long.parseLong(u.getQueryParameter("before"));}catch(NumberFormatException ignored){}
        try{JSONObject page=events.page(before,de);page.put("running",Diagnosis.running).put("access",accessSetup.state());
            SharedPreferences standby=Standby.prefs(this);
            page.put("standby",Standby.running).put("standbyStatus",standby.getString("status","")).put("standbyResult",standby.getString(de?"de":"en",""));
            boolean tracking=DrainWatch.prefs(this).getBoolean("apps",false);
            boolean allowed=tracking&&DrainWatch.access(this);
            long now=System.currentTimeMillis();
            if(allowed&&(activityCache==null||now-activityTime>=60000)){activityCache=DrainWatch.apps(this,now-30*60000L,now);activityTime=now;}
            page.put("tracking",tracking).put("usageAllowed",allowed).put("apps",allowed?activityCache:new JSONArray());web.evaluateJavascript("showEvents("+page+")",null);}
        catch(JSONException e){Toast.makeText(this,tr("Log nicht lesbar","Could not read log"),Toast.LENGTH_SHORT).show();}
    }
    void chooseCsv(){
        String[] options=de?new String[]{"Letzte 24 Stunden","Letzte 7 Tage","Letzte 30 Tage","Gesamter gespeicherter Verlauf"}:
            new String[]{"Last 24 hours","Last 7 days","Last 30 days","All stored history"};
        new AlertDialog.Builder(this).setTitle(tr("Zeitraum für CSV","CSV period")).setItems(options,(dialog,index)->{
            csvEnd=System.currentTimeMillis();csvStart=csvEnd-new int[]{1,7,30,366}[index]*86400000L;
            Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/csv").putExtra(Intent.EXTRA_TITLE,"TTN-AkkuMonitor-"+java.time.LocalDate.now()+".csv");
            try{startActivityForResult(save,SAVE_HISTORY);}catch(ActivityNotFoundException e){
                Toast.makeText(this,tr("Kein Dateidialog verfügbar","File picker unavailable"),Toast.LENGTH_LONG).show();
            }
        }).show();
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==95 && result==RESULT_OK && data!=null && data.getData()!=null){
            Uri target=data.getData();new Thread(()->{
                String message;
                try{DiagnosisBundle.write(this,target,de);message=tr("Diagnosepaket gespeichert","Diagnostic package saved");}
                catch(Exception e){message=tr("ZIP-Export fehlgeschlagen. Bitte erneut versuchen.","ZIP export failed. Please try again.");}
                final String msg=message;runOnUiThread(()->Toast.makeText(this,msg,Toast.LENGTH_LONG).show());
            },"diagnosis-zip").start();return;
        }
        if(request==94){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null){
                Uri file=data.getData();new Thread(()->{
                    String message;try{message=EventLog.get(this).export(file)+tr(" Logeinträge exportiert"," log entries exported");}
                    catch(Exception e){message=tr("CSV-Export unvollständig","CSV export incomplete");}
                    String msg=message;runOnUiThread(()->Toast.makeText(getApplicationContext(),msg,Toast.LENGTH_LONG).show());
                },"event-csv").start();
            }return;
        }
        if(request!=SAVE_HISTORY||result!=RESULT_OK||data==null||data.getData()==null)return;
        final long from=csvStart,to=csvEnd;final Uri target=data.getData();
        Toast.makeText(this,tr("CSV-Export läuft …","Exporting CSV …"),Toast.LENGTH_SHORT).show();
        new Thread(()->{
            String message;
            try{
                long count=HistoryCsv.write(getApplicationContext(),target,from,to,de);
                message=count+tr(" Messpunkte exportiert"," readings exported");
            }catch(Exception e){message=tr("CSV-Export unvollständig. Bitte erneut exportieren.","CSV export incomplete. Please export again.");}
            final String feedback=message;
            runOnUiThread(()->Toast.makeText(getApplicationContext(),feedback,Toast.LENGTH_LONG).show());
        },"battery-csv").start();
    }
    private static final String RELEASES="https://github.com/starbase64/TTN-Stromnetz-DE-Live/releases";
    private static final String RELEASE_API="https://api.github.com/repos/starbase64/TTN-Stromnetz-DE-Live/releases";
    private String fetchUpdateData(String url)throws Exception{
        HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();
        try{
            conn.setConnectTimeout(8000);conn.setReadTimeout(8000);conn.setUseCaches(false);
            conn.setRequestProperty("User-Agent","TTN-AkkuMonitor/"+BuildConfig.VERSION_NAME);
            conn.setRequestProperty("Cache-Control","no-cache");
            int status=conn.getResponseCode();
            if(status!=200)throw new IOException("HTTP "+status);
            try(Scanner sc=new Scanner(conn.getInputStream(),"UTF-8")){return sc.useDelimiter("\\A").next();}
        }finally{conn.disconnect();}
    }
    private JSONObject publishedVersion()throws Exception{
        String best=null,url=null;
        for(int page=1;;page++){
            JSONArray releases=new JSONArray(fetchUpdateData(RELEASE_API+"?per_page=30&page="+page+"&check="+System.currentTimeMillis()));
            for(int i=0;i<releases.length();i++){
                JSONObject release=releases.getJSONObject(i);
                String tag=release.optString("tag_name");
                if(release.optBoolean("draft")||release.optBoolean("prerelease")||!tag.matches("akku-v[0-9]+(\\.[0-9]+)+"))continue;
                String name=tag.substring(6),apk="TTN-AkkuMonitor-"+name+".apk";
                JSONArray assets=release.getJSONArray("assets");
                for(int j=0;j<assets.length();j++){
                    JSONObject asset=assets.getJSONObject(j);
                    if(!apk.equals(asset.optString("name"))||!"uploaded".equals(asset.optString("state")))continue;
                    if(best!=null && ReleaseOrder.compare(name,best)<=0)continue;
                    String download=asset.getString("browser_download_url");
                    if(!download.equals(RELEASES+"/download/"+tag+"/"+apk))throw new IOException("Unexpected asset URL");
                    best=name;url=download;
                }
            }
            if(releases.length()<30)break;
        }
        if(best==null)throw new IOException("Release missing");
        JSONObject v=new JSONObject(fetchUpdateData("https://raw.githubusercontent.com/starbase64/TTN-Stromnetz-DE-Live/akku-v"+best+"/version.json"));
        if(!best.equals(v.getString("name"))||v.getInt("code")<=0)throw new IOException("Release metadata");
        return v.put("download",url);
    }
    private void openReleaseLink(String url){
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(ActivityNotFoundException e){
            getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("GitHub",url));
            Toast.makeText(this,tr("Kein Browser verfügbar. Link kopiert.","No browser available. Link copied."),Toast.LENGTH_LONG).show();
        }
    }
    void checkUpdate(){
        if(checking)return;checking=true;
        Toast.makeText(this,tr("Suche nach veröffentlichten Updates …","Checking published releases …"),Toast.LENGTH_SHORT).show();
        new Thread(()->{
            JSONObject found=null;String error="";
            try{found=publishedVersion();}catch(Exception e){error=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}
            final JSONObject release=found;final String reason=error;
            runOnUiThread(()->{
                checking=false;if(isFinishing()||isDestroyed())return;
                String latest=release==null?"":release.optString("name");
                boolean newer=release!=null&&release.optInt("code")>BuildConfig.VERSION_CODE;
                String message=tr("Installiert: ","Installed: ")+BuildConfig.VERSION_NAME;
                message+=release==null?"\n"+tr("Abruf fehlgeschlagen: ","Check failed: ")+reason:"\n"+tr("Auf GitHub: ","On GitHub: ")+latest;
                AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(newer?tr("Update verfügbar","Update available"):release==null?tr("Updateprüfung fehlgeschlagen","Update check failed"):tr("Version ist aktuell","Version is up to date")).setMessage(message);
                if(release!=null && release.optInt("code")<BuildConfig.VERSION_CODE){
                    dialog.setTitle(tr("Installierte Version ist neuer","Installed version is newer")).setPositiveButton(android.R.string.ok,null);
                }else if(release!=null){

                    android.widget.LinearLayout body=new android.widget.LinearLayout(this);
                    body.setOrientation(android.widget.LinearLayout.VERTICAL);
                    int pad=Math.round(20*getResources().getDisplayMetrics().density);
                    body.setPadding(pad,pad/2,pad,pad/2);
                    android.widget.Button download=new android.widget.Button(this);
                    download.setAllCaps(false);
                    download.setText(tr("Herunterladen und installieren","Download and install")+" · "+latest);
                    download.setTextColor(0xff08121c);
                    android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
                    bg.setColor(0xff57e7c7);bg.setCornerRadius(pad*.6f);download.setBackground(bg);
                    body.addView(download);
                    android.widget.TextView link=new android.widget.TextView(this);
                    link.setText("TTN-AkkuMonitor-"+latest+".apk");link.setTextSize(15);
                    link.setPaintFlags(link.getPaintFlags()|android.graphics.Paint.UNDERLINE_TEXT_FLAG);
                    link.setTextColor(0xff57e7c7);link.setGravity(android.view.Gravity.CENTER);
                    link.setPadding(0,pad/2,0,pad/2);body.addView(link);
                    AlertDialog shown=dialog.setView(body).setNegativeButton(tr("Schließen","Close"),null).create();
                    android.view.View.OnClickListener install=v->{
                        shown.dismiss();
                        startActivity(new Intent(this,UpdateInstall.class).putExtra("version",latest).putExtra("code",release.optInt("code")));
                    };
                    download.setOnClickListener(install);link.setOnClickListener(install);shown.show();return;
                }else dialog.setPositiveButton("GitHub",(d,w)->openReleaseLink(RELEASES+"?q=akku-v")).setNegativeButton(android.R.string.cancel,null);
                dialog.show();
            });
        },"release-check").start();
    }
}