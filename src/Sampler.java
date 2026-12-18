package de.ttn.akkumonitor;
import android.app.job.*;
import android.content.*;
import android.database.sqlite.*;
import android.os.*;
import android.database.Cursor;

public class Sampler extends JobService {
    static class Log extends SQLiteOpenHelper {
        Log(Context c){super(c,"battery.db",null,3);}
        public void onCreate(SQLiteDatabase db){db.execSQL("CREATE TABLE samples(t INTEGER PRIMARY KEY, level REAL, ma REAL, temp REAL, mode INTEGER, volts REAL, charge REAL, avg_ma REAL, display TEXT, interactive INTEGER, idle INTEGER, saver INTEGER, plugged INTEGER)");}
        public void onUpgrade(SQLiteDatabase db,int old,int next){if(old<2)db.execSQL("ALTER TABLE samples ADD COLUMN volts REAL");
            if(old<3)for(String column:new String[]{"charge REAL","avg_ma REAL","display TEXT","interactive INTEGER","idle INTEGER","saver INTEGER","plugged INTEGER"})
                db.execSQL("ALTER TABLE samples ADD COLUMN "+column);
        }
        void save(Reading r){
            if(r==null||r.level<0)return;
            SQLiteDatabase db=getWritableDatabase();
            long now=System.currentTimeMillis();
            ContentValues v=new ContentValues();
            v.put("t",now/10000*10000);v.put("level",r.level);v.put("mode",r.mode);
            if(r.ma!=null)v.put("ma",r.ma);
            if(r.volts!=null)v.put("volts",r.volts);
            v.put("charge",r.charge);v.put("avg_ma",r.avg);v.put("display",r.display);
            v.put("interactive",r.interactive);v.put("idle",r.idle);v.put("saver",r.saver);
            if(r.i.hasExtra("plugged"))v.put("plugged",r.i.getIntExtra("plugged",0));
            if(r.temp!=null)v.put("temp",r.temp);
            db.insertWithOnConflict("samples",null,v,SQLiteDatabase.CONFLICT_REPLACE);
            db.delete("samples","t<?",new String[]{Long.toString(now-366L*86400000)});
        }
    }
    static class Reading {
        Intent i; double level; Double ma,temp,volts,avg,charge;int mode,status,rawCurrent; boolean milliampProfile;
        String display;
        boolean interactive,idle,saver;
        Reading(Context c,Intent intent){
            i=intent;int scale=i.getIntExtra("scale",0),raw=i.getIntExtra("level",-1);
            level=scale>0&&raw>=0?100.0*raw/scale:-1;
            BatteryManager bm=c.getSystemService(BatteryManager.class);
            PowerManager power=c.getSystemService(PowerManager.class);
            interactive=power.isInteractive();idle=power.isDeviceIdleMode();saver=power.isPowerSaveMode();
            android.view.Display panel=c.getSystemService(android.hardware.display.DisplayManager.class).getDisplay(android.view.Display.DEFAULT_DISPLAY);
            if(panel!=null)switch(panel.getState()){
                case android.view.Display.STATE_OFF: display="OFF";break;
                case android.view.Display.STATE_ON: display="ON";break;
                case android.view.Display.STATE_DOZE: display="DOZE";break;
                case android.view.Display.STATE_DOZE_SUSPEND: display="DOZE_SUSPEND";break;
                default: display="UNKNOWN";
            }
            rawCurrent=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            milliampProfile="samsung".equalsIgnoreCase(Build.MANUFACTURER)
                &&"SM-S928B".equalsIgnoreCase(Build.MODEL)&&"CP2A.260605.016".equals(Build.ID);
            ma=current(rawCurrent);
            avg=current(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE));
            charge=property(bm,BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
            temp=i.hasExtra("temperature")?i.getIntExtra("temperature",0)/10.0:null;
            int mv=i.getIntExtra("voltage",0);volts=mv>0?mv/1000.0:null;
            status=i.getIntExtra("status",1);
            mode=ma!=null&&ma!=0?(ma>0?1:-1):status==2?1:status==3?-1:0;
        }
        Double current(int raw){
            if(raw==Integer.MIN_VALUE)return null;
            return milliampProfile&&Math.abs((long)raw)<20000?(double)raw:raw/1000.0;
        }
        Double property(BatteryManager bm,int id){
            int n=bm.getIntProperty(id);return n==Integer.MIN_VALUE?null:n/1000.0;
        }
    }
    static Reading read(Context c){
        Intent i=c.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return i==null?null:new Reading(c,i);
    }
    public boolean onStartJob(JobParameters p){try(Log log=new Log(this)){Reading r=read(this);log.save(r);EventLog.get(this).record(r,"sample");Widgets.refresh(this);}return false;}
    public boolean onStopJob(JobParameters p){return false;}
}
