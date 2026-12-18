package de.ttn.akku;

import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.provider.Settings;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;

public class Main extends Activity {
    LinearLayout page,root; boolean busy=false; JSONArray history; int selected=0;
    int ink,accent,background,surface; boolean german,dark,refreshPending;
    String tr(String english,String deutsch){return german?deutsch:english;}
    final Handler timer=new Handler(Looper.getMainLooper());
    TextView live;
    final Runnable tick=new Runnable(){public void run(){updateLive();timer.postDelayed(this,5000);}};
    public void onCreate(Bundle b){android.content.res.Configuration config=getResources().getConfiguration();
        german="de".equals(config.getLocales().get(0).getLanguage());
        dark=true;
        setTheme(dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(b);
        ink=0xfff1f7fc;accent=0xff57e7c7;
        background=0xff08121c;surface=0xff112130;
        getWindow().setNavigationBarColor(dark?background:0xff183c36);
        try{history=new JSONArray(getPreferences(0).getString("reports","[]"));}catch(Exception e){history=new JSONArray();}
        selected=b==null?0:Math.min(b.getInt("selected"),Math.max(0,history.length()-1)); draw();
        if(b==null)receiveShare(getIntent());
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);
        if(busy)refreshPending=true;else recreate();
    }
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("selected",selected);}
    protected void onResume(){super.onResume();tick.run();}
    protected void onPause(){timer.removeCallbacks(tick);super.onPause();}
    int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
    TextView label(String t,int size){TextView v=new TextView(this);v.setText(t);v.setTextColor(ink);v.setTextSize(size);v.setPadding(0,dp(5),0,dp(5));page.addView(v);return v;}
    void title(String t){TextView v=label(t,21);v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);v.setPadding(0,dp(21),0,dp(4));}
    void styleButton(Button b,int color){
        android.graphics.drawable.GradientDrawable shape=new android.graphics.drawable.GradientDrawable();
        shape.setColor(color);shape.setCornerRadius(dp(12));
        b.setBackgroundTintList(null);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x3357e7c7),shape,null));
        b.setStateListAnimator(null);b.setElevation(0);b.setMinHeight(dp(44));b.setMinimumHeight(dp(44));
    }
    Button actionButton(){
        Button b=new Button(this);b.setTextColor(accent);b.setAllCaps(false);styleButton(b,0xff19423f);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(4);lp.bottomMargin=dp(4);b.setLayoutParams(lp);
        return b;
    }
    void button(String t,Runnable action){Button b=actionButton();b.setText(t);b.setAllCaps(false);b.setTextColor(accent);page.addView(b);b.setEnabled(!busy);b.setOnClickListener(v->action.run());}
    String fmt(double n){return String.format(german?Locale.GERMANY:Locale.ENGLISH,"%.2f",n);}
    void card(String heading) {
        page=new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16),dp(10),dp(16),dp(12));
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
        bg.setColor(surface);bg.setCornerRadius(dp(18));page.setBackground(bg);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(12);
        root.addView(page,lp);
        TextView header=label(heading,20);header.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);header.setTextColor(accent);
    }
    String durationText(double h){
        if(h<0)return tr("not reported","nicht angegeben");
        if(h>0&&h*60<1)return tr("less than a minute","unter einer Minute");
        long minutes=Math.round(h*60);
        return (minutes>=60?minutes/60+tr(" hr "," Std. "):"")+(minutes%60)+tr(" min"," Min.");
    }
    String componentName(String id){
        switch(id.toLowerCase(Locale.ROOT)){
            case "cpu":return tr("processor","Prozessor");case "screen":return tr("display","Display");case "wifi":return tr("Wi-Fi","WLAN");
            case "mobile_radio":case "mobile radio":case "cell":return tr("mobile network","Mobilfunk");
            case "idle":return tr("standby","Bereitschaft");case "bluetooth":return "Bluetooth";
            case "ambient_display":return tr("always-on display","Always-on-Display");case "camera":return tr("camera","Kamera");
            case "gps":case "gnss":return tr("location","Standortbestimmung");default:return id;
        }
    }
    String appName(String pkg){
        if(pkg.isEmpty())return tr("an unidentified service","ein nicht näher bezeichneter Dienst");
        if(pkg.contains(","))return tr("several apps grouped together","mehrere gemeinsam erfasste Apps");
        try{return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg,0)).toString();}
        catch(android.content.pm.PackageManager.NameNotFoundException e){return pkg;}
    }
    void updateLive(){
        if(live==null)return;
        Intent i=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if(i==null)return;
        int temp=i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Integer.MIN_VALUE);
        int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,100);
        int status=getSystemService(PowerManager.class).getCurrentThermalStatus();
        String[] states={"normal",tr("slightly elevated","leicht erhöht"),tr("moderately elevated","mäßig erhöht"),tr("high","stark erhöht"),tr("critical","kritisch"),tr("emergency","Notfall"),tr("shutdown","Abschaltung")};
        live.setText(tr("Charge level: ","Ladestand: ")+(level>=0&&scale>0?Math.round(level*100f/scale)+" %":"–")+tr("\nBattery temperature: ","\nAkkutemperatur: ")+(temp==Integer.MIN_VALUE?"–":fmt(temp/10.)+" °C")+tr("\nDevice thermal status: ","\nWärmebelastung des Geräts: ")+(status>=0&&status<states.length?states[status]:tr("unknown","unbekannt")));
    }
    void openDeveloperOptions(){
        int enabled=-1;
        try{enabled=Settings.Global.getInt(getContentResolver(),Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,-1);}
        catch(SecurityException ignored){}
        if(enabled!=0){
            try{startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));return;}
            catch(ActivityNotFoundException|SecurityException ignored){}
        }
        String maker=(Build.MANUFACTURER+" "+Build.BRAND).toLowerCase(Locale.ROOT);
        String path;
        if(maker.contains("samsung"))path=tr("Settings → About phone → Software information → Build number","Einstellungen → Telefoninfo → Softwareinformationen → Buildnummer");
        else if(maker.contains("xiaomi")||maker.contains("redmi")||maker.contains("poco"))path=tr("Settings → About phone → OS version or MIUI version (sometimes under Detailed info and specs)","Einstellungen → Über das Telefon → OS-Version oder MIUI-Version (ggf. unter Detaillierte Informationen und Spezifikationen)");
        else path=tr("Settings → About phone → Build number. On some devices, look under Software information.","Einstellungen → Über das Telefon → Buildnummer. Bei manchen Geräten steht sie unter Softwareinformationen.");
        String instructions=path+tr("\n\nTap the version entry seven times, then enter your device PIN if Android asks. Return to AkkuCheck and tap Open Developer options again.","\n\nTippe siebenmal auf diesen Eintrag. Falls Android danach fragt, bestätige mit deiner Geräte-PIN. Kehre zu AkkuCheck zurück und tippe erneut auf „Entwickleroptionen öffnen“.");
        new AlertDialog.Builder(this).setTitle(tr("Enable Developer options","Entwickleroptionen aktivieren")).setMessage(instructions)
            .setNegativeButton(tr("Close","Schließen"),null)
            .setPositiveButton(tr("About phone","Telefoninfo öffnen"),(dialog,which)->{
                try{startActivity(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS));}
                catch(ActivityNotFoundException|SecurityException e){Toast.makeText(this,path,Toast.LENGTH_LONG).show();}
            }).show();
    }
    void draw(){
        ScrollView scroll=new ScrollView(this);page=new LinearLayout(this);page.setOrientation(1);page.setPadding(dp(20),dp(16),dp(20),dp(28));
        scroll.setBackgroundColor(background);root=page;scroll.addView(root);getWindow().setStatusBarColor(dark?background:0xff006861);LinearLayout layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout nav=new LinearLayout(this);
        nav.setBackgroundColor(0xff101f2c);nav.setPadding(dp(8),dp(8),dp(8),dp(8));
        String[] tabs=german?new String[]{"Übersicht","Verlauf","Fehlerberichte","Ereignis-Log"}:new String[]{"Overview","History","Bug reports","Event log"};
        for(int i=0;i<tabs.length;i++){
            int index=i;
            Button tab=new Button(this);
            tab.setText(tabs[i]);tab.setAllCaps(false);tab.setTextSize(12);
            tab.setEnabled(!busy);tab.setSelected(i==2);
            styleButton(tab,i==2?0xff17443f:0x00000000);tab.setPadding(dp(2),0,dp(2),0);tab.setTextColor(i==2?accent:0xff9eb3c6);
            nav.addView(tab,new LinearLayout.LayoutParams(0,-2,1));
            if(i!=2)tab.setOnClickListener(v->{
                Intent target=new Intent(this,de.ttn.akkumonitor.Dashboard.class);
                target.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
                target.putExtra("events",index==3);target.putExtra("history",index==1);startActivity(target);finish();
            });
        }
        layout.addView(nav);layout.setBackgroundColor(background);if(Build.VERSION.SDK_INT>=35)getWindow().setDecorFitsSystemWindows(false);setContentView(layout);
        if(Build.VERSION.SDK_INT>=35)layout.setOnApplyWindowInsetsListener((v,in)->{
            android.graphics.Insets bars=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return in;
        });
        label("TTN AkkuMonitor "+de.ttn.akkumonitor.BuildConfig.VERSION_NAME,26).setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        timelineCard(history.optJSONObject(selected));
        card(tr("Your phone right now","Jetzt auf deinem Handy"));live=label("",16);updateLive();
        card(tr("Analyze a report","Bericht auswerten"));button(busy?tr("Analyzing report …","Bericht wird ausgewertet …"):tr("Open bug report","Fehlerbericht öffnen"),()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i,1);
        });
        button(tr("Open Developer options","Entwickleroptionen öffnen"),this::openDeveloperOptions);
        label(tr("Select Take bug report there, then share the finished report with TTN AkkuMonitor.","Wähle dort „Fehlerbericht erstellen“ und teile den fertigen Bericht mit TTN AkkuMonitor."),15);
        if(history.length()==0){
            title(tr("Your first report","Erste Auswertung"));label(tr("Open an Android bug report ZIP or a batterystats text file. Analysis runs on your phone.","Öffne einen Android-Fehlerbericht als ZIP oder einen batterystats-Text. Die Analyse läuft auf deinem Handy."),16);
            label(tr("In Developer options, select “Take bug report”. When the notification appears, share the report with TTN AkkuMonitor.","Einen Bericht erstellst du in den Entwickleroptionen unter „Fehlerbericht erstellen“. Warte auf die Benachrichtigung und wähle beim Teilen TTN AkkuMonitor."),15);return;
        }
        try{
            JSONObject r=history.getJSONObject(selected);
            if(history.length()>1)button(tr("Choose a saved report","Gespeicherte Auswertung wählen"),()->choose(false));
            card(tr("Your usage during this report","Deine Nutzung im Bericht"));label(tr("Imported on ","Importiert am ")+reportDate(r),14);
            double h=r.getDouble("hours"),screen=r.getDouble("screen"),drain=r.getDouble("drain");
            label(tr("Time on battery: ","Zeit ohne Ladegerät: ")+durationText(h),18);
            label(tr("Screen-on time: ","Davon mit eingeschaltetem Display: ")+durationText(screen),16);
            if(h>0 && screen>=0 && screen<=h)label(tr("The screen was on for about ","In rund ")+Math.round(100*screen/h)+tr("% of that time."," % dieser Zeit war das Display eingeschaltet."),16);
            if(drain>=0)label(tr("Android estimates that your phone used ","Android schätzt den Verbrauch für diesen Zeitraum auf ")+Math.round(drain)+tr(" mAh during this period. This measures charge used. It cannot tell you how much charge your battery can hold when full."," mAh. Das ist die verbrauchte Ladung. Wie viel dein Akku voll geladen speichern kann, lässt sich daraus nicht ablesen."),16);
            double awake=r.optDouble("awake",-1);
            card(tr("Awake or asleep?","Wach oder im Systemschlaf?"));
            if(awake>=0 && awake<=h){
                label(tr("System awake: ","System wach: ")+durationText(awake),16);
                label(tr("System asleep: ","Im Systemschlaf: ")+durationText(h-awake),16);
                label(tr("The processor can stay awake with the screen off, for example to play music.","Auch bei ausgeschaltetem Display kann der Prozessor wach bleiben, zum Beispiel für die Musikwiedergabe."),15);
            }else label(tr("Awake time is unavailable in this analysis. For older imports, try opening the original report again.","Diese Auswertung enthält keine Wachzeit. Bei älteren Importen kannst du den Originalbericht erneut öffnen."),15);
            if(r.optInt("screenCount",-1)>=0)label(tr("Screen activations: ","Display eingeschaltet: ")+r.optInt("screenCount")+tr(" times"," Mal"),15);
            button(tr("Share summary","Kurzfassung teilen"),()->{
                Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain");
                send.putExtra(Intent.EXTRA_TEXT,summary(r));startActivity(Intent.createChooser(send,tr("Share summary","Kurzfassung teilen")));
            });
            if(history.length()>1)button(tr("Compare two reports","Zwei Berichte vergleichen"),()->choose(true));
            card(tr("What used the battery?","Was hat Akku verbraucht?"));
            JSONObject usage=r.getJSONObject("users"), parts=r.getJSONObject("components");
            String component=highest(parts),top=highest(usage);
            if(component!=null)label(tr("The device feature that used the most charge was ","Unter den erfassten Gerätefunktionen entfällt der größte Verbrauch auf ")+componentName(component)+" ("+Math.round(parts.optDouble(component))+" mAh).",16);
            if(top!=null)label(tr("Among apps and services, the largest consumer was ","Bei den Apps und Diensten liegt ")+appName(r.getJSONObject("names").optString(top))+tr(" ("," vorne (")+Math.round(usage.optDouble(top))+" mAh).",16);
            if(component==null&&top==null)label(tr("This report does not identify what used the battery.","Dieser Bericht schlüsselt den Verbrauch nicht nach Verursachern auf."),16);
            else label(tr("Apps use device features such as the processor and display, so their figures can overlap. High usage can be normal for an app you used often.","Apps nutzen Gerätefunktionen wie Prozessor und Display. Ihre Werte können sich deshalb überschneiden. Ein hoher Wert kann bei häufiger Nutzung normal sein."),15);
            graphs(r);
            card(tr("Breakdown","Einzelwerte"));
            LinearLayout panel=page;
            Button toggle=actionButton();toggle.setText(tr("Show technical details","Technische Details anzeigen"));toggle.setAllCaps(false);panel.addView(toggle);
            LinearLayout details=new LinearLayout(this);details.setOrientation(1);panel.addView(details);page=details;
            label(r.getString("name"),14);
            rows(r,"components",tr("Device features","Gerätefunktionen"),"mAh",false);
            rows(r,"users",tr("Apps and system services","Apps und Systemdienste"),"mAh",true);
            label(tr("A wake lock keeps the processor awake for a task. These times can overlap.","Ein Wakelock hält den Prozessor für eine Aufgabe wach. Die Zeiten können sich überschneiden."),15);
            rows(r,"wakes",tr("Time kept awake","Wachhaltezeiten"),"h",false);
            details.setVisibility(View.GONE);page=panel;
            toggle.setOnClickListener(v->{boolean open=details.getVisibility()==View.GONE;details.setVisibility(open?View.VISIBLE:View.GONE);toggle.setText(open?tr("Hide details","Details ausblenden"):tr("Show technical details","Technische Details anzeigen"));});
            button(tr("Open battery settings","Akku-Einstellungen öffnen"),()->startActivity(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)));
            button(tr("Delete saved report","Gespeicherte Auswertung löschen"),()->new AlertDialog.Builder(this).setMessage(tr("Delete this report?","Diese Auswertung löschen?")).setNegativeButton(tr("Cancel","Abbrechen"),null).setPositiveButton(tr("Delete","Löschen"),(a,b)->{history.remove(selected);selected=0;save();draw();}).show());
        }catch(JSONException e){label(tr("Unable to read this report.","Auswertung unlesbar."),16);}
    }
    String highest(JSONObject values){
        String best=null;double max=0;Iterator<String> it=values.keys();
        while(it.hasNext()){String k=it.next();double v=values.optDouble(k);if(v>max){best=k;max=v;}}
        return best;
    }
    String unit(double n,String u){return n<0?tr("not reported","keine Angabe"):fmt(n)+" "+u;}
    void rows(JSONObject r,String key,String heading,String u,boolean apps)throws JSONException{
        title(heading);JSONObject values=r.getJSONObject(key),names=r.getJSONObject("names");
        List<String> keys=new ArrayList<>();values.keys().forEachRemaining(keys::add);
        keys.sort((a,b)->Double.compare(values.optDouble(b),values.optDouble(a)));
        if(keys.isEmpty()){label(tr("No data in this report.","Keine Angaben in diesem Bericht."),15);return;}
        for(String id:keys.subList(0,Math.min(keys.size(),15))){
            String pkg=names.optString(id,"");String name=apps?(pkg.isEmpty()?"UID "+id:pkg):id;
            if(key.equals("wakes")&&id.contains(" · ")){String owner=id.substring(0,id.indexOf(" · "));name=names.optString(owner,"UID "+owner)+id.substring(owner.length());}
            if(apps&&!pkg.isEmpty())name=appName(pkg);
            if(key.equals("components"))name=componentName(id);
            TextView v=label(name+"   "+(u.equals("h")?durationText(values.getDouble(id)):fmt(values.getDouble(id))+" "+u),15);
            if(apps&&!pkg.isEmpty()&&!pkg.contains(",")){v.setTextColor(accent);v.setOnClickListener(w->{try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+pkg)));}catch(Exception e){Toast.makeText(this,tr("App settings are unavailable.","App-Einstellungen nicht verfügbar."),0).show();}});}
        }
    }
    void choose(boolean compare){
        List<Integer> ids=new ArrayList<>();List<String> labels=new ArrayList<>();
        for(int i=0;i<history.length();i++){if(compare&&i==selected)continue;JSONObject r=history.optJSONObject(i);ids.add(i);labels.add(r.optString("name")+" · "+reportDate(r));}
        new AlertDialog.Builder(this).setTitle(compare?tr("Choose a report to compare against","Referenzbericht wählen"):tr("Choose a report","Auswertung wählen")).setItems(labels.toArray(new String[0]),(d,n)->{
            int id=ids.get(n);if(!compare){selected=id;draw();return;}
            JSONObject a=history.optJSONObject(id),b=history.optJSONObject(selected);
            new AlertDialog.Builder(this).setTitle(tr("Battery usage comparison","Verbrauch im Vergleich")).setMessage(night(a,b)+"\n\n"+tr("Reference report · ","Vergleichsbericht · ")+reportDate(a)+"\n"+metric(a)+tr("\n\nSelected report · ","\n\nAusgewählter Bericht · ")+reportDate(b)+"\n"+metric(b)+tr("\n\nFor a meaningful comparison, choose separate periods with similar phone usage.","\n\nVergleiche möglichst ähnliche Nutzung und getrennte Messzeiträume.")).setPositiveButton(tr("Close","Schließen"),null).show();
        }).show();
    }
    void bar(String caption,double value,double maximum){
        if(value<0||maximum<=0||value>maximum)return;
        label(caption,15);
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);bar.setProgress((int)Math.round(1000*value/maximum));
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        page.addView(bar,-1,dp(9));
    }
    void graphs(JSONObject r) throws JSONException{
        card(tr("Battery charts","Akku-Diagramme"));
        double total=r.optDouble("hours",-1),awake=r.optDouble("awake",-1),screen=r.optDouble("screen",-1);
        if(total>0){
            label(tr("Time as a share of the battery period","Zeitanteile am gesamten Akkubetrieb"),17);
            bar(tr("Screen on · ","Display an · ")+durationText(screen),screen,total);
            if(awake>=0&&awake<=total){
                bar(tr("System awake · ","System wach · ")+durationText(awake),awake,total);
                bar(tr("System asleep · ","Systemschlaf · ")+durationText(total-awake),total-awake,total);
            }
        }
        JSONObject parts=r.getJSONObject("components");List<String> ids=new ArrayList<>();
        parts.keys().forEachRemaining(ids::add);ids.sort((a,b)->Double.compare(parts.optDouble(b),parts.optDouble(a)));
        if(!ids.isEmpty()&&parts.optDouble(ids.get(0))>0){
            label(tr("Largest device consumers (mAh)","Größte Verbraucher nach Gerätefunktion (mAh)"),17);
            for(String id:ids.subList(0,Math.min(5,ids.size())))bar(componentName(id)+" · "+fmt(parts.optDouble(id))+" mAh",parts.optDouble(id),parts.optDouble(ids.get(0)));
        }

        button(tr("Export report as CSV","Bericht als CSV exportieren"),()->{
            Intent create=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/csv").putExtra(Intent.EXTRA_TITLE,"AkkuCheck.csv");
            startActivityForResult(create,2);
        });
    }
    void timelineCard(JSONObject report){
        card(tr("Battery level · select interval","Akkukurve · Zeitraum auswählen"));
        JSONArray points=report==null?null:report.optJSONArray("levels");
        if(points!=null&&points.length()>=2){
            try{
                if(points.getJSONArray(points.length()-1).getLong(0)>points.getJSONArray(0).getLong(0)){
                    timeline(report,points);return;
                }
            }catch(JSONException ignored){}
        }
        label(report==null?tr("Open a bug report to view your battery timeline.","Öffne einen Fehlerbericht, um deinen Akkuverlauf zu sehen."):
            tr("This analysis has fewer than two usable readings at different times. Open the original Android bug report ZIP. Usage totals alone cannot show when the level changed.","Diese Auswertung enthält weniger als zwei nutzbare Akkustände zu unterschiedlichen Zeiten. Öffne die ursprüngliche Android-Fehlerbericht-ZIP. Aus Summenwerten allein lässt sich der zeitliche Verlauf nicht ablesen."),15);
        LinearLayout host=page;
        Button demo=actionButton();demo.setAllCaps(false);demo.setText(tr("Try an example curve","Beispielkurve ausprobieren"));host.addView(demo);
        demo.setOnClickListener(v->{
            LinearLayout previous=page;page=host;
            try{
                JSONObject example=new JSONObject();
                example.put("phases",new JSONArray("[[0,0,0],[3600000,1,0],[7200000,0,0],[10800000,0,1]]"));
                demo.setVisibility(View.GONE);
                label(tr("Example · simulated readings","Beispiel · simulierte Messwerte"),17);
                timeline(example,new JSONArray("[[0,82],[3600000,80],[7200000,73],[10800000,72],[14400000,88]]"));
            }catch(JSONException e){throw new IllegalStateException(e);}finally{page=previous;}
        });
    }
    void timeline(JSONObject r,JSONArray points)throws JSONException{
        final long[] times=new long[points.length()];final int[] values=new int[times.length];
        for(int i=0;i<times.length;i++){JSONArray pair=points.getJSONArray(i);times[i]=pair.getLong(0);values[i]=pair.getInt(1);}
        long span=times[times.length-1]-times[0];if(span<=0)return;
        JSONArray events=r.optJSONArray("phases");
        final int[] pick={-1,-1};
        TextView selection=label(tr("Tap the start and end of an interval.","Tippe Anfang und Ende eines Zeitraums an."),15);
        View plot=new View(this){
            @Override public boolean onTouchEvent(android.view.MotionEvent e){
                if(e.getAction()==android.view.MotionEvent.ACTION_UP){
                    performClick();
                    long target=times[0]+Math.round(span*(double)(e.getX()-dp(48))/Math.max(1,getWidth()-dp(56)));
                    int at=Arrays.binarySearch(times,target);
                    if(at<0){at=Math.min(times.length-1,-at-1);if(at>0&&Math.abs(times[at-1]-target)<Math.abs(times[at]-target))at--;}
                    if(pick[0]<0||pick[1]>=0){pick[0]=at;pick[1]=-1;
                        selection.setText(tr("Start: ","Start: ")+stamp(r,times[at])+" · "+values[at]+" %"+tr(" — now tap the end."," – tippe jetzt auf das Ende."));
                    }else{
                        pick[1]=at;int a=Math.min(at,pick[0]),b=Math.max(at,pick[0]);int difference=values[b]-values[a];
                        selection.setText(stamp(r,times[a])+" → "+stamp(r,times[b])+" · "+durationText((times[b]-times[a])/3600000.)+"\n"+values[a]+" % → "+values[b]+" % ("+(difference>0?"+":"")+difference+tr(" percentage points)"," Prozentpunkte)"));
                    }
                    invalidate();
                }
                return true;
            }
            @Override public boolean performClick(){super.performClick();return true;}
            final android.graphics.Paint pen=new android.graphics.Paint(1);
            protected void onDraw(android.graphics.Canvas c){
                float top=dp(12),height=getHeight()-dp(83),left=dp(48),width=getWidth()-left-dp(8);
                pen.setTextSize(dp(12));pen.setStrokeWidth(dp(1));
                for(int v=0;v<=100;v+=50){float y=top+height*(1-v/100f);pen.setColor(ink);c.drawText(v+" %",0,y+dp(4),pen);pen.setAlpha(55);c.drawLine(left,y,left+width,y,pen);}
                pen.setColor(accent);pen.setStrokeWidth(dp(2));
                float x=left,y=top+height*(1-values[0]/100f);
                for(int i=1;i<times.length;i++){float nx=left+width*((times[i]-times[0])/(float)span),ny=top+height*(1-values[i]/100f);c.drawLine(x,y,nx,ny,pen);x=nx;y=ny;}
                for(int track=1;track<=2;track++){
                    float yBand=top+height+dp(track==1?22:47);
                    pen.setColor(ink);pen.setTextSize(dp(10));c.drawText(track==1?tr("Screen","Display"):tr("Power","Strom"),0,yBand+dp(4),pen);
                    pen.setColor(dark?0xff707070:0xff989898);c.drawLine(left,yBand,left+width,yBand,pen);
                    if(events!=null)for(int j=0;j<events.length();j++){
                        JSONArray row=events.optJSONArray(j);int state=row.optInt(track,-1);if(state<0)continue;
                        float x1=left+width*((row.optLong(0)-times[0])/(float)span);
                        float x2=j+1<events.length()?left+width*((events.optJSONArray(j+1).optLong(0)-times[0])/(float)span):left+width;
                        pen.setColor(state==1?accent:(dark?0xff526361:0xffcbd6d3));c.drawRect(x1,yBand-dp(5),x2,yBand+dp(5),pen);
                    }
                }
                for(int index:pick)if(index>=0){
                    float marker=left+width*((times[index]-times[0])/(float)span);pen.setColor(ink);c.drawLine(marker,top,marker,getHeight()-dp(12),pen);
                }
            }
        };
        page.addView(plot,-1,dp(218));
        label((r.optString("origin").isEmpty()?tr("Time since history began","Zeit seit Beginn des Verlaufs"):tr("Report time","Berichtszeit"))+": "+stamp(r,times[0])+" → "+stamp(r,times[times.length-1]),14);
        label(events==null||events.length()==0?tr("No display or power events saved. For older imports, reopen the original report.","Keine Display- oder Stromereignisse gespeichert. Bei älteren Importen öffne den Originalbericht erneut."):tr("Colored bar: screen on / power connected. Pale bar: off / disconnected. Thin line: unknown.","Farbiger Balken: Display an / Strom angeschlossen. Blasser Balken: aus / getrennt. Dünne Linie: unbekannt."),14);
        label(values[0]+" % → "+values[values.length-1]+" % · "+durationText(span/3600000.),15);
    }
    String stamp(JSONObject r,long ms){
        if(!r.optString("origin").isEmpty())try{
            java.time.format.DateTimeFormatter input=java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss");
            return java.time.LocalDateTime.parse(r.optString("origin"),input).plusSeconds(ms/1000).format(java.time.format.DateTimeFormatter.ofPattern(german?"dd.MM. HH:mm:ss":"MMM d HH:mm:ss",german?Locale.GERMANY:Locale.ENGLISH));
        }catch(java.time.DateTimeException ignored){}
        long s=ms/1000;return String.format(Locale.ROOT,"%d:%02d:%02d",s/3600,(s/60)%60,s%60);}
    void exportCsv(Uri uri,JSONObject report){
        if(report==null)return;
        new Thread(()->{
            try(OutputStream stream=getContentResolver().openOutputStream(uri,"wt")){
                if(stream==null)throw new IOException();
                try(Writer w=new OutputStreamWriter(stream,"UTF-8")){
                    w.write("\ufeffelapsed_ms,battery_percent,screen_on,power_connected,battery_hours,screen_hours,awake_hours,estimated_mAh\r\n");
                    w.write(",,,,");
                    String[] metrics={"hours","screen","awake","drain"};
                    for(int i=0;i<metrics.length;i++){if(i>0)w.write(",");double n=report.optDouble(metrics[i],-1);if(n>=0)w.write(Double.toString(n));}w.write("\r\n");
                    TreeMap<Long,Integer> readings=new TreeMap<>();TreeMap<Long,JSONArray> states=new TreeMap<>();
                    JSONArray points=report.optJSONArray("levels"),phases=report.optJSONArray("phases");
                    if(points!=null)for(int i=0;i<points.length();i++){JSONArray a=points.getJSONArray(i);readings.put(a.getLong(0),a.getInt(1));}
                    if(phases!=null)for(int i=0;i<phases.length();i++){JSONArray a=phases.getJSONArray(i);states.put(a.getLong(0),a);}
                    TreeSet<Long> times=new TreeSet<>(readings.keySet());times.addAll(states.keySet());
                    for(long time:times){
                        Map.Entry<Long,JSONArray> entry=states.floorEntry(time);
                        w.write(time+","+ (readings.containsKey(time)?readings.get(time):""));
                        for(int k=1;k<=2;k++){int state=entry==null?-1:entry.getValue().optInt(k,-1);w.write(","+(state<0?"":Integer.toString(state)));}
                        w.write(",,,,\r\n");
                    }
                }
                runOnUiThread(()->Toast.makeText(this,tr("CSV saved","CSV gespeichert"),Toast.LENGTH_SHORT).show());
            }catch(Exception e){runOnUiThread(()->Toast.makeText(this,tr("CSV export failed","CSV-Export fehlgeschlagen"),Toast.LENGTH_LONG).show());}
        }).start();
    }
    String summary(JSONObject r){
        StringBuilder text=new StringBuilder("TTN AkkuMonitor");
        double hours=r.optDouble("hours",-1),awake=r.optDouble("awake",-1);
        text.append(tr("\nTime on battery: ","\nZeit ohne Ladegerät: ")).append(durationText(hours));
        text.append(tr("\nScreen on: ","\nDisplay an: ")).append(durationText(r.optDouble("screen",-1)));
        if(awake>=0&&awake<=hours)text.append(tr("\nSystem asleep: ","\nIm Systemschlaf: ")).append(durationText(hours-awake));
        if(r.optDouble("drain",-1)>=0)text.append(tr("\nEstimated charge used: ","\nGeschätzter Verbrauch: ")).append(Math.round(r.optDouble("drain"))).append(" mAh");
        return text.toString();
    }
    String night(JSONObject a,JSONObject b){
        long first=a.optLong("measured",-1),last=b.optLong("measured",-1);
        int start=a.optInt("level",-1),end=b.optInt("level",-1);
        if(first<=0||last<=0||first==last||start<0||end<0)return tr("Overnight comparison unavailable. Both reports need different capture times and recorded charge levels.","Nachtvergleich nicht verfügbar. Beide Berichte benötigen unterschiedliche Aufnahmezeiten und einen erfassten Akkustand.");
        if(first>last)return night(b,a);
        java.text.DateFormat format=java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT,german?Locale.GERMANY:Locale.ENGLISH);
        return tr("Charge level comparison","Nachtvergleich · Akkustand")+"\n"+format.format(new Date(first))+" · "+start+" % → "+format.format(new Date(last))+" · "+end+" %\n"+durationText((last-first)/3600000.)+tr(" apart. Change: "," Abstand. Änderung: ")+(end>start?"+":"")+(end-start)+tr(" percentage points. Use reports from the same phone and time zone. Charging between readings affects the result."," Prozentpunkte. Vergleiche dasselbe Handy in derselben Zeitzone. Zwischenzeitliches Laden beeinflusst die Differenz.");
    }
    String metric(JSONObject r){double h=r.optDouble("hours"),s=r.optDouble("screen"),d=r.optDouble("drain");return tr("Charge used per hour: ","Verbrauch pro Stunde: ")+unit(h>0&&d>=0?d/h:-1,"mAh")+tr("\nShare of time with screen on: ","\nAnteil mit aktivem Display: ")+unit(h>0&&s>=0?s/h*100:-1,"%");}
    String reportDate(JSONObject r){
        String original=r.optString("date");
        try{
            Date date=new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.GERMANY).parse(original);
            return java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT,german?Locale.GERMANY:Locale.ENGLISH).format(date);
        }catch(java.text.ParseException e){return original;}
    }
    void save(){getPreferences(0).edit().putString("reports",history.toString()).apply();}
    void receiveShare(Intent intent){
        String action=intent.getAction();
        if(!Intent.ACTION_SEND.equals(action)&&!Intent.ACTION_SEND_MULTIPLE.equals(action))return;
        LinkedHashSet<Uri> files=new LinkedHashSet<>();
        Object streams=intent.getExtras()==null?null:intent.getExtras().get(Intent.EXTRA_STREAM);
        if(streams instanceof Uri)files.add((Uri)streams);
        if(streams instanceof List)for(Object item:(List<?>)streams)if(item instanceof Uri)files.add((Uri)item);
        ClipData clips=intent.getClipData();
        if(clips!=null)for(int i=0;i<clips.getItemCount();i++)files.add(clips.getItemAt(i).getUri());
        files.removeIf(u->u==null||!"content".equals(u.getScheme()));
        Uri best=null;int rank=-1;
        for(Uri file:files){
            String name=displayName(file).toLowerCase(Locale.ROOT);
            String mime=getContentResolver().getType(file);
            int score;
            if(name.endsWith(".zip")||(mime!=null&&(mime.contains("zip")||mime.contains("bugreport"))))score=3;
            else if(name.endsWith(".txt")||"text/plain".equals(mime))score=1;
            else if(files.size()==1&&(mime==null||"application/octet-stream".equals(mime)))score=0;
            else continue;
            if(score>rank){rank=score;best=file;}
        }
        if(best!=null)startImport(best,true);
        else new AlertDialog.Builder(this).setMessage(tr("The shared content contains no readable report file.","Keine lesbare Berichtsdatei in der Freigabe gefunden.")).setPositiveButton("OK",null).show();
    }
    String displayName(Uri uri){
        try(android.database.Cursor c=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst()&&!c.isNull(0))return c.getString(0);
        }catch(RuntimeException ignored){}
        return tr("Bug report","Fehlerbericht");
    }
    void saveDownload(File source,String name,boolean zip)throws IOException{
        android.content.ContentValues meta=new android.content.ContentValues();
        name=new File(name).getName().replaceAll("[\\p{Cntrl}/]","_");
        String ext=zip?".zip":".txt";
        if(!name.toLowerCase(Locale.ROOT).endsWith(ext))name+=ext;
        meta.put("_display_name",name);
        meta.put("mime_type",zip?"application/zip":"text/plain");
        meta.put("relative_path",Environment.DIRECTORY_DOWNLOADS+"/");
        meta.put("is_pending",1);
        ContentResolver resolver=getContentResolver();
        Uri dest=resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,meta);
        if(dest==null)throw new IOException(tr("Downloads is unavailable.","Downloads nicht verfügbar."));
        boolean done=false;
        try{
            try(InputStream in=new FileInputStream(source);OutputStream out=resolver.openOutputStream(dest)){
                if(out==null)throw new IOException(tr("Could not save to Downloads.","Speichern in Downloads fehlgeschlagen."));
                byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
            }
            meta.clear();meta.put("is_pending",0);
            if(resolver.update(dest,meta,null,null)!=1)throw new IOException(tr("Could not finish saving the file.","Datei konnte nicht freigegeben werden."));
            done=true;
        }finally{if(!done)resolver.delete(dest,null,null);}
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request==2){if(result==RESULT_OK&&data!=null&&data.getData()!=null)exportCsv(data.getData(),history.optJSONObject(selected));return;}if(request!=1||result!=RESULT_OK||data==null||data.getData()==null||busy)return;
        startImport(data.getData(),false);
    }
    void startImport(Uri uri,boolean shared){
        busy=true;setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LOCKED);draw();
        new Thread(()->{
            try{
                JSONObject r=readUri(uri,shared);
                runOnUiThread(()->{if(isDestroyed())return;JSONArray next=new JSONArray();next.put(r);for(int i=0;i<Math.min(11,history.length());i++)next.put(history.opt(i));history=next;selected=0;if(shared&&Build.VERSION.SDK_INT>=29)Toast.makeText(this,tr("Bug report saved to Downloads","Fehlerbericht in Downloads gespeichert"),Toast.LENGTH_LONG).show();save();endImport();});
            }catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;endImport();new AlertDialog.Builder(this).setTitle(tr("Import failed","Import fehlgeschlagen")).setMessage(e instanceof Report.MissingStats?tr("No readable Android battery statistics found. Choose a full bug report or a batterystats text file.","Keine lesbare Android-Akkustatistik gefunden. Bitte den vollständigen Fehlerbericht oder einen batterystats-Text auswählen."):e.getLocalizedMessage()).setPositiveButton("OK",null).show();});}
        }).start();
    }
    void endImport(){busy=false;setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);if(refreshPending)recreate();else draw();}
    JSONObject readUri(Uri uri,boolean shared)throws Exception{
        String name=displayName(uri);
        File file=File.createTempFile("import",".tmp",getCacheDir());
        try{
            try(InputStream input=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(file)){
                if(input==null)throw new IOException(tr("Cannot read this file.","Datei nicht lesbar."));byte[] buf=new byte[65536];long total=0;int n;while((n=input.read(buf))!=-1){if((total+=n)>400L*1024*1024)throw new IOException(tr("File exceeds 400 MiB.","Datei größer als 400 MiB."));out.write(buf,0,n);}
            }
            boolean zip;try(InputStream in=new FileInputStream(file)){zip=in.read()=='P'&&in.read()=='K';}
            if(shared&&Build.VERSION.SDK_INT>=29)saveDownload(file,name,zip);
            Report report;
            if(zip)report=Report.readArchive(file,false,new long[]{2*Report.FILE_LIMIT});
            else try(Reader in=new InputStreamReader(new FileInputStream(file),"UTF-8")){report=Report.read(in);}
            JSONObject r=new JSONObject();r.put("name",name);r.put("date",new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.GERMANY).format(new Date()));JSONArray levels=new JSONArray();for(long[] pair:report.levels)levels.put(new JSONArray().put(pair[0]).put(pair[1]));r.put("levels",levels);r.put("origin",report.origin);JSONArray phases=new JSONArray();for(long[] phase:report.phases)phases.put(new JSONArray().put(phase[0]).put(phase[1]).put(phase[2]));r.put("phases",phases);r.put("awake",report.awake);r.put("screenCount",report.screenCount);r.put("measured",report.measured);r.put("level",report.level);r.put("hours",report.hours);r.put("screen",report.screen);r.put("drain",report.drain);
            r.put("components",new JSONObject(report.components));r.put("users",new JSONObject(report.users));r.put("wakes",new JSONObject(report.wakes));r.put("names",new JSONObject(report.names));return r;
        }finally{file.delete();}
    }
}
