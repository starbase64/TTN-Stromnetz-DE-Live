package de.ttn.akkumonitor;

import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import android.os.*;
import android.net.Uri;
import org.json.*;
import java.time.Instant;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class EventLog extends SQLiteOpenHelper {
    private static EventLog instance;
    static synchronized EventLog get(Context c){
        if(instance==null){instance=new EventLog(c.getApplicationContext());instance.setWriteAheadLoggingEnabled(true);}
        return instance;
    }
    private final Context app;
    private EventLog(Context c){super(c,"events.db",null,1);app=c;}
    public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE entries(id INTEGER PRIMARY KEY,t INTEGER NOT NULL,kind TEXT NOT NULL,signature TEXT NOT NULL,raw TEXT NOT NULL)");
        db.execSQL("CREATE INDEX event_time ON entries(t)");
    }
    public void onUpgrade(SQLiteDatabase db,int old,int next){}
    synchronized void record(Sampler.Reading r,String action){
        if(r==null)return;
        long now=System.currentTimeMillis();
        PowerManager power=app.getSystemService(PowerManager.class);
        int plug=r.i.getIntExtra("plugged",-1),health=r.i.getIntExtra("health",-1);
        int thermal=Build.VERSION.SDK_INT>=29?power.getCurrentThermalStatus():-1;
        boolean screen=power.isInteractive(),saver=power.isPowerSaveMode();
        String sig=plug+"/"+r.status+"/"+health+"/"+thermal+"/"+screen+"/"+saver+"/"+(r.ma==null?"?":r.ma<-30?"-":r.ma>30?"+":"0");
        SQLiteDatabase db=getWritableDatabase();
        if(action.equals("sample")){
            try(Cursor c=db.rawQuery("SELECT t,signature FROM entries ORDER BY id DESC LIMIT 1",null)){
                if(c.moveToFirst()&&c.getString(1).equals(sig)&&now>=c.getLong(0)&&now-c.getLong(0)<30000)return;
            }
        }
        try{
            JSONObject raw=new JSONObject().put("time_utc",Instant.ofEpochMilli(now).toString()).put("event",action)
                .put("plugged",plug).put("status",r.status).put("health",health).put("thermal_status",thermal)
                .put("charge_mAh",r.charge).put("avg_current_mA",r.avg).put("display_state",r.display).put("device_idle",r.idle)
                .put("interactive",screen).put("power_save",saver).put("level_pct",r.level)
                .put("current_raw",r.rawCurrent==Integer.MIN_VALUE?JSONObject.NULL:r.rawCurrent)
                .put("current_mA",r.ma==null?JSONObject.NULL:r.ma).put("battery_voltage_mV",r.i.hasExtra("voltage")?r.i.getIntExtra("voltage",0):JSONObject.NULL)
                .put("temperature_deciC",r.i.hasExtra("temperature")?r.i.getIntExtra("temperature",0):JSONObject.NULL);
            ContentValues v=new ContentValues();v.put("t",now);v.put("kind",action);v.put("signature",sig);v.put("raw",raw.toString());
            db.insertOrThrow("entries",null,v);db.delete("entries","t<?",new String[]{""+(now-366L*86400000)});
            JSONObject warning=DrainWatch.assess(app,db,now);
            if(warning!=null){
                v.put("kind","drain.warning");v.put("raw",warning.toString());db.insertOrThrow("entries",null,v);
                DrainWatch.prefs(app).edit().putLong("alert",now).putString("lastWarning",warning.toString()).apply();
                DrainWatch.notify(app,warning);
            }
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
    JSONObject page(long before,boolean de)throws JSONException{
        SQLiteDatabase db=getReadableDatabase();JSONArray lines=new JSONArray(),notes=new JSONArray();long last=0;boolean more=false;
        try(Cursor c=db.rawQuery("SELECT id,raw FROM entries WHERE id<? ORDER BY id DESC LIMIT 51",new String[]{""+(before>0?before:Long.MAX_VALUE)})){
            while(c.moveToNext()){if(lines.length()==50){more=true;break;}last=c.getLong(0);lines.put(c.getString(1));}
        }
        long now=System.currentTimeMillis(),latest=0,previous=0,oldestDrain=0;int lastPlug=-1,edges=0,count=0;
        boolean drain=true;
        try(Cursor c=db.rawQuery("SELECT t,raw FROM entries WHERE kind!='drain.warning' AND t BETWEEN ? AND ? ORDER BY t DESC,id DESC",new String[]{""+(now-300000),""+now})){
            while(c.moveToNext()){
                long t=c.getLong(0);JSONObject j=new JSONObject(c.getString(1));int plug=j.optInt("plugged",-1);
                if(count++==0){latest=t;
                    if(now-t<=90000){
                        int health=j.optInt("health");if(health==3||health==7||health==5||health==4||health==6){
                            String[] h=de?new String[]{"","","","Überhitzung","Akkudefekt","Überspannung","Akkufehler","Kälte"}:new String[]{"","","","overheating","dead battery","overvoltage","battery failure","cold battery"};
                            notes.put((de?"Android meldet: ":"Android reports: ")+h[health]+".");
                        }
                        if(j.optInt("thermal_status")>=3)notes.put(de?"Android meldet starke thermische Belastung.":"Android reports severe thermal stress.");
                    }
                }
                if(previous>0&&previous-t<=90000&&plug>=0&&lastPlug>=0&&(plug==0)!=(lastPlug==0))edges++;
                if(plug<=0||j.optDouble("current_mA",0)>=-30||(previous>0&&previous-t>45000))drain=false;
                if(drain)oldestDrain=t;
                previous=t;lastPlug=plug;
            }
        }
        if(latest==0||now-latest>90000){notes=new JSONArray();notes.put(de?"Keine aktuelle Messung für eine Diagnose.":"No recent reading for diagnosis.");}
        else{
            if(oldestDrain>0&&latest-oldestDrain>=120000)notes.put(de?"Externe Stromquelle erkannt. Der Akku hat bei jeder Messung seit mindestens zwei Minuten Strom abgegeben.":"External power detected. The battery supplied current at every reading for at least two minutes.");
            if(edges>=3)notes.put(de?"Die externe Versorgung wechselte in fünf Minuten mindestens dreimal zwischen verbunden und getrennt.":"External power changed between connected and disconnected at least three times in five minutes.");
            if(notes.length()==0)notes.put(de?"Die aktuellen Messungen zeigen keine der überwachten Auffälligkeiten.":"Current readings show none of the monitored conditions.");
        }
        String stored=DrainWatch.prefs(app).getString("lastWarning","");
        String warning="";
        if(!stored.isEmpty()){
            JSONObject j=new JSONObject(stored);
            warning=j.getString("time_utc")+" · "+DrainWatch.description(j,de);
            JSONArray packages=j.optJSONArray("usage_events");
            if(packages!=null&&packages.length()>0)warning+=(de?" · Zeitgleich aktive Apps: ":" · Apps active during this period: ")+packages.join(", ").replace("\"","");
        }
        return new JSONObject().put("watching",DrainWatch.prefs(app).getBoolean("enabled",true)).put("lastWarning",warning).put("lines",lines).put("notes",notes).put("before",more?last:0);
    }
    long export(Uri target)throws Exception{
        SQLiteDatabase db=getReadableDatabase();long max=android.database.DatabaseUtils.longForQuery(db,"SELECT COALESCE(MAX(id),0) FROM entries",null),id=0,count=0;
        try(OutputStream out=app.getContentResolver().openOutputStream(target,"wt")){
            if(out==null)throw new IOException("Cannot open destination");
            try(BufferedWriter w=new BufferedWriter(new OutputStreamWriter(out,StandardCharsets.UTF_8))){
                w.write("\ufeffid;time_utc;event;plugged;status;health;thermal_status;interactive;power_save;level_pct;current_raw;current_mA;battery_voltage_mV;temperature_deciC;raw_json\r\n");
                String[] keys={"time_utc","event","plugged","status","health","thermal_status","interactive","power_save","level_pct","current_raw","current_mA","battery_voltage_mV","temperature_deciC"};
                while(id<max){long prior=id;
                    try(Cursor c=db.rawQuery("SELECT id,raw FROM entries WHERE id>? AND id<=? ORDER BY id LIMIT 512",new String[]{""+id,""+max})){
                        while(c.moveToNext()){id=c.getLong(0);String raw=c.getString(1);JSONObject j=new JSONObject(raw);w.write(Long.toString(id));
                            for(String k:keys){w.write(';');if(!j.isNull(k))w.write(j.getString(k));}
                            w.write(";\""+raw.replace("\"","\"\"")+"\"\r\n");count++;
                        }
                    }if(id==prior)break;
                }
            }
        }return count;
    }
}
