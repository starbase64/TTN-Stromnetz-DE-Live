package de.ttn.akkumonitor;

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
    private Sampler.Log log;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private boolean de,ready,active,checking;
    private long lastSave,lastHistory;
    private String tr(String d,String e){return de?d:e;}
    public void onCreate(Bundle b){
        super.onCreate(b);
        de=getResources().getConfiguration().getLocales().get(0).getLanguage().equals("de");
        getWindow().setStatusBarColor(0xff08121c);getWindow().setNavigationBarColor(0xff101f2c);
        if(Build.VERSION.SDK_INT>=35)getWindow().setDecorFitsSystemWindows(false);
        log=new Sampler.Log(this);web=new WebView(this);web.setBackgroundColor(0xff08121c);android.widget.FrameLayout frame=new android.widget.FrameLayout(this);frame.setBackgroundColor(0xff08121c);frame.addView(web);setContentView(frame);
        if(Build.VERSION.SDK_INT>=35)frame.setOnApplyWindowInsetsListener((v,in)->{
            android.graphics.Insets bars=in.getInsets(WindowInsetsTypes.bars());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return in;
        });
        web.getSettings().setJavaScriptEnabled(true);
        web.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){
                if("reports".equals(req.getUrl().getScheme()))startActivity(new Intent(Dashboard.this,de.ttn.akku.Main.class));
                else if("widgetsettings".equals(req.getUrl().getScheme()))widgetSettings();
                else if("update".equals(req.getUrl().getScheme()))checkUpdate();return true;
            }
            public void onPageFinished(WebView w,String url){
                ready=true;web.evaluateJavascript("init("+de+","+hardware()+","+JSONObject.quote(BuildConfig.VERSION_NAME)+");tab("+getIntent().getBooleanExtra("history",false)+")",null);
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
        if(ready)web.evaluateJavascript("tab("+intent.getBooleanExtra("history",false)+")",null);
    }
    public void onResume(){super.onResume();Widgets.refresh(this);active=true;lastHistory=0;if(ready)tick.run();}
    public void onPause(){active=false;timer.removeCallbacks(tick);super.onPause();}
    public void onDestroy(){timer.removeCallbacks(tick);log.close();web.destroy();super.onDestroy();}
    String num(Double n,int digits,String unit){return n==null?"—":String.format(de?Locale.GERMANY:Locale.US,"%."+digits+"f %s",n,unit);}
    void row(JSONArray list,String label,Object val){list.put(new JSONArray().put(label).put(val==null?"—":val.toString()));}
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
            if(save){log.save(r);lastSave=now;}
            JSONArray rows=new JSONArray();JSONObject o=new JSONObject();
            o.put("level",r.level).put("current",num(r.ma,0,"mA")).put("power",num(r.ma==null||r.volts==null?null:r.ma*r.volts/1000,2,"W"));
            String[] status=de?new String[]{"—","—","Lädt","Entlädt","Lädt nicht","Voll"}:new String[]{"—","—","Charging","Discharging","Not charging","Full"};
            o.put("status",status[Math.max(0,Math.min(5,r.status))]);
            row(rows,tr("Stromquelle (Messung)","Current reading source"),r.rawCurrent==Integer.MIN_VALUE?"—":"BatteryManager · "+r.rawCurrent+(r.milliampProfile&&Math.abs((long)r.rawCurrent)<20000?" mA":" µA"));
            row(rows,tr("Spannung","Voltage"),num(r.volts,3,"V"));row(rows,tr("Temperatur","Temperature"),num(r.temp,1,"°C"));row(rows,tr("Mittlerer Strom (System)","Average current (system)"),num(r.avg,0,"mA"));row(rows,tr("Restladung","Remaining charge"),num(r.charge,0,"mAh"));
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
            o.put("rows",rows).put("live",live);web.evaluateJavascript("update("+o+")",null);
            if(lastHistory==0||now-lastHistory>=10000){lastHistory=now;history(now);}
        }catch(JSONException ignored){}
        timer.postDelayed(this,2000);
    }};
    String gib(long n){return num(n/1073741824.0,1,"GiB");}
    void history(long now){
        JSONArray points=new JSONArray();
        try(Cursor c=log.getReadableDatabase().rawQuery("SELECT (t/60000)*60000,avg(level),avg(ma),avg(temp),mode FROM samples WHERE t>=? GROUP BY t/60000,mode ORDER BY min(t)",new String[]{Long.toString(now-7L*86400000)})){
            while(c.moveToNext()){JSONArray p=new JSONArray();for(int i=0;i<5;i++)p.put(c.isNull(i)?JSONObject.NULL:c.getDouble(i));points.put(p);}
        }
        web.evaluateJavascript("historyData("+points+")",null);
    }
    void widgetSettings(){
        new AlertDialog.Builder(this).setTitle("Widgets").setItems(de?new String[]{"Livewerte aktivieren (alle 5 Sekunden)","Livewerte beenden","Nutzungszugriff für Displayzeit"}:new String[]{"Enable live readings (every 5 seconds)","Stop live readings","Usage access for screen time"},(d,i)->{
            if(i==2){try{startActivity(new Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS));}catch(ActivityNotFoundException ignored){}}
            else if(i==1)stopService(new Intent(this,WidgetLive.class));
            else if(Widgets.installed(this))startForegroundService(new Intent(this,WidgetLive.class));
            else Toast.makeText(this,tr("Zuerst ein Widget platzieren","Place a widget first"),Toast.LENGTH_LONG).show();
        }).show();
    }
    void checkUpdate(){
        if(checking)return;checking=true;
        new Thread(()->{
            String version=null;int code=-1;HttpURLConnection conn=null;
            try{conn=(HttpURLConnection)new URL("https://raw.githubusercontent.com/starbase64/TTN-Stromnetz-DE-Live/akku-monitor/version.json").openConnection();
                conn.setConnectTimeout(8000);conn.setReadTimeout(8000);conn.setUseCaches(false);
                try(Scanner sc=new Scanner(conn.getInputStream(),"UTF-8")){JSONObject o=new JSONObject(sc.useDelimiter("\\A").next());version=o.getString("name");if(version.matches("[0-9]+(\\.[0-9]+)+"))code=o.getInt("code");}
            }catch(Exception ignored){}finally{if(conn!=null)conn.disconnect();}
            final String ver=version;final int available=code;
            runOnUiThread(()->{checking=false;if(isFinishing()||isDestroyed())return;
                int installed;try{installed=getPackageManager().getPackageInfo(getPackageName(),0).versionCode;}catch(Exception e){installed=-1;}
                if(available>installed&&available>0)new AlertDialog.Builder(this).setTitle("TTN AkkuMonitor "+ver).setPositiveButton("Download",(d,w)->{
                    try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/starbase64/TTN-Stromnetz-DE-Live/releases/tag/akku-v"+ver)));}catch(ActivityNotFoundException ignored){}
                }).setNegativeButton(android.R.string.cancel,null).show();
                else Toast.makeText(this,available<0?tr("Updateprüfung fehlgeschlagen","Update check failed"):tr("Version ist aktuell","Version is up to date"),Toast.LENGTH_LONG).show();
            });
        }).start();
    }
}