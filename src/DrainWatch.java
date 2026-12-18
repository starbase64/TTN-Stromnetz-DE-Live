package de.ttn.akkumonitor;
import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.*;
import android.database.sqlite.SQLiteDatabase;
import android.os.*;
import org.json.*;
import java.util.*;

final class DrainWatch {
 static final long MIN=60000L;
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("drain_watch",0);}
 static boolean access(Context c){return c.getSystemService(AppOpsManager.class).checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),c.getPackageName())==AppOpsManager.MODE_ALLOWED;}
 static JSONArray apps(Context c,long from,long now){
    JSONArray out=new JSONArray();
    if(!prefs(c).getBoolean("apps",false)||!access(c))return out;
    Set<String> seen=new LinkedHashSet<>();Map<String,String> active=new HashMap<>();
    try{
        UsageEvents events=c.getSystemService(UsageStatsManager.class).queryEvents(from-86400000L,now+1);
        if(events==null)return out;
        UsageEvents.Event e=new UsageEvents.Event();
        while(events.hasNextEvent()){
            events.getNextEvent(e);int type=e.getEventType();String pkg=e.getPackageName();boolean inside=e.getTimeStamp()>=from;
            if(type==UsageEvents.Event.DEVICE_SHUTDOWN||type==UsageEvents.Event.DEVICE_STARTUP){active.clear();continue;}
            if(pkg==null||pkg.equals(c.getPackageName()))continue;
            String key=pkg+"/"+e.getClassName();
            if(type==UsageEvents.Event.FOREGROUND_SERVICE_START){active.put(key,pkg);if(inside)seen.add(pkg+" · FGS");}
            else if(type==UsageEvents.Event.FOREGROUND_SERVICE_STOP){active.remove(key);if(inside)seen.add(pkg+" · FGS");}
            else if(inside&&(type==UsageEvents.Event.MOVE_TO_FOREGROUND||type==UsageEvents.Event.MOVE_TO_BACKGROUND))seen.add(pkg+" · UI");
        }
        for(String pkg:active.values())seen.add(pkg+" · FGS");
        for(String item:seen)out.put(item);
    }catch(SecurityException ignored){}
    return out;
 }
 static JSONObject assess(Context c,SQLiteDatabase db,long now)throws JSONException{
    SharedPreferences p=prefs(c);
    if(!p.getBoolean("enabled",true)||now-p.getLong("checked",0)<MIN)return null;
    p.edit().putLong("checked",now).apply();
    double first=-1,last=-1;long start=0,prev=0,maxGap=0;boolean idle=true;int count=0;
    try(Cursor cur=db.rawQuery("SELECT t,raw FROM entries WHERE t>=? AND t<=? AND kind!='drain.warning' ORDER BY t,id",new String[]{""+(now-55*MIN),""+now})){
        while(cur.moveToNext()){
            long t=cur.getLong(0);JSONObject j=new JSONObject(cur.getString(1));
            if(j.optInt("plugged",-1)!=0||j.optDouble("level_pct",-1)<0){count=0;continue;}
            if(count==0||t-prev>25*MIN){start=t;first=j.getDouble("level_pct");idle=true;count=0;maxGap=0;}
            if(count>0)maxGap=Math.max(maxGap,t-prev);
            last=j.getDouble("level_pct");idle&=!j.optBoolean("interactive",true);prev=t;count++;
        }
    }
    long elapsed=prev-start;
    if(count<3||elapsed<30*MIN||now-prev>MIN)return null;
    double drop=first-last,rate=drop*60*MIN/elapsed;
    if(drop<2||rate<(idle?4:10)||now-p.getLong("alert",0)<60*MIN)return null;
    return new JSONObject().put("event","drain.warning").put("time_utc",java.time.Instant.ofEpochMilli(now)).put("window_start",start)
        .put("window_end",prev).put("sample_count",count).put("max_gap_ms",maxGap).put("start_pct",first).put("end_pct",last)
        .put("drop_pct_points",drop).put("rate_pct_points_per_hour",rate).put("all_samples_screen_off",idle).put("usage_events",apps(c,start,now));
 }
 static String description(JSONObject j,boolean de){
    String text=String.format(de?Locale.GERMANY:Locale.US,de?"Erhöhter Akkuverbrauch: %.1f Prozentpunkte verloren (%.1f pro Stunde).":"High battery drain: %.1f percentage points lost (%.1f per hour).",j.optDouble("drop_pct_points"),j.optDouble("rate_pct_points_per_hour"));
    if(!j.has("window_end"))return text;
    java.text.DateFormat clock=java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT,de?Locale.GERMANY:Locale.US);
    return text+" "+clock.format(new Date(j.optLong("window_start")))+"–"+clock.format(new Date(j.optLong("window_end")))
        +String.format(de?Locale.GERMANY:Locale.US,de?" · %.0f → %.0f %% · %d Messpunkte · größte Lücke %.1f min":" · %.0f → %.0f %% · %d samples · longest gap %.1f min",
            j.optDouble("start_pct"),j.optDouble("end_pct"),j.optInt("sample_count"),j.optLong("max_gap_ms")/60000.0)
        +(j.optBoolean("all_samples_screen_off")?(de?" · bei allen Messungen nicht interaktiv":" · non-interactive at every sample"):"");
 }
 static void notify(Context c,JSONObject j){
    if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
    NotificationManager nm=c.getSystemService(NotificationManager.class);
    nm.createNotificationChannel(new NotificationChannel("drain","TTN AkkuMonitor · Verbrauch",NotificationManager.IMPORTANCE_DEFAULT));
    Intent open=new Intent(c,Dashboard.class).putExtra("events",true).setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
    Notification n=new Notification.Builder(c,"drain").setSmallIcon(R.drawable.logo).setContentTitle("TTN AkkuMonitor")
        .setContentText(description(j,Widgets.de(c))).setStyle(new Notification.BigTextStyle().bigText(description(j,Widgets.de(c))))
        .setAutoCancel(true).setContentIntent(PendingIntent.getActivity(c,172,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).build();
    try{nm.notify(172,n);}catch(SecurityException ignored){}
 }
}
