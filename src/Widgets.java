package de.ttn.akkumonitor;

import android.app.*;
import android.app.usage.*;
import android.appwidget.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.widget.RemoteViews;
import java.util.*;

public class Widgets extends AppWidgetProvider {
    public static class Dark extends Widgets {}
    public static class Clear extends Widgets {}
    public static class Level extends Widgets {}
    public static class Light extends Widgets {}
    public static class Voltage extends Widgets {}
    public static class Current extends Widgets {}
    public static class Temperature extends Widgets {}
    public static class WideDark extends Widgets {}
    public static class WideClear extends Widgets {}
    public static class WideLight extends Widgets {}
    public static class Overview extends Widgets {}
    static final Class<?>[] providers={Dark.class,Clear.class,Level.class,Light.class,Voltage.class,Current.class,Temperature.class,WideDark.class,WideClear.class,WideLight.class,Overview.class};
    static boolean de(Context c){return "de".equals(c.getResources().getConfiguration().getLocales().get(0).getLanguage());}
    static boolean installed(Context c){
        AppWidgetManager m=AppWidgetManager.getInstance(c);
        for(Class<?> p:providers)if(m.getAppWidgetIds(new ComponentName(c,p)).length>0)return true;
        return false;
    }
    static PendingIntent open(Context c){return PendingIntent.getActivity(c,0,new Intent(c,Dashboard.class).setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    public void onUpdate(Context c,AppWidgetManager m,int[] ids){refresh(c);WidgetLive.ensure(c);}
    public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle options){refresh(c);}
    public void onDisabled(Context c){if(!installed(c))c.stopService(new Intent(c,WidgetLive.class));}
    static void unplugged(Context c){long now=System.currentTimeMillis();c.getSharedPreferences("widget_cycle",0).edit().putLong("start",now).putLong("end",0).putBoolean("plug",false).putBoolean("partial",false).apply();}
    static long cacheStart,cacheUntil,cacheAt,cacheScreen;
    static long screen(Context c,long start,long until){
        if(Build.VERSION.SDK_INT<28||start<=0||until<start)return -1;
        AppOpsManager op=c.getSystemService(AppOpsManager.class);
        if(op.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),c.getPackageName())!=AppOpsManager.MODE_ALLOWED)return -1;
        if(start==cacheStart&&Math.abs(until-cacheUntil)<60000&&SystemClock.elapsedRealtime()-cacheAt<60000)return cacheScreen;
        if(until-start>6L*86400000)return -1;
        UsageEvents events=c.getSystemService(UsageStatsManager.class).queryEvents(Math.max(0,start-86400000),until);
        if(events==null)return -1;
        UsageEvents.Event e=new UsageEvents.Event();long on=-1,total=0;boolean known=false;
        while(events.hasNextEvent()){events.getNextEvent(e);long t=e.getTimeStamp();int kind=e.getEventType();
            if(kind==UsageEvents.Event.SCREEN_INTERACTIVE){if(on<0)on=Math.max(start,t);known=true;}
            else if(kind==UsageEvents.Event.SCREEN_NON_INTERACTIVE||kind==UsageEvents.Event.DEVICE_SHUTDOWN||kind==UsageEvents.Event.DEVICE_STARTUP){
                if(on>=0&&t>on)total+=t-on;
                else if(!known&&t>start&&kind==UsageEvents.Event.SCREEN_NON_INTERACTIVE)total+=t-start;
                on=-1;known=true;
            }
        }
        if(on>=0)total+=Math.max(0,until-on);
        cacheStart=start;cacheUntil=until;cacheAt=SystemClock.elapsedRealtime();return cacheScreen=known?total:-1;
    }
    static String duration(long ms){if(ms<0)return "—";long min=ms/60000;return (min/60)+" h "+(min%60)+" min";}
    static String number(Double n,int digits,String unit){return n==null||!Double.isFinite(n)?"—":String.format(Locale.getDefault(),"%."+digits+"f %s",n,unit);}
    static class Data{
        String ma,watt,level,temp,volt,eta,run,screen,status,time,etaLabel;
        Data(Context c,Sampler.Reading r,boolean detailed){
            boolean german=de(c),plug=r.i.getIntExtra("plugged",0)!=0;
            ma=number(r.ma,0,"mA");watt=number(r.volts==null||r.ma==null?null:r.volts*r.ma/1000,2,"W");
            level=r.level<0?"—":number(r.level,0,"%");temp=number(r.temp,1,"°C");volt=number(r.volts,2,"V");
            status=r.status==5?(german?"Voll":"Full"):r.status==2?(german?"Lädt":"Charging"):r.status==3?(german?"Entlädt":"Discharging"):(german?"Bereit":"Idle");
            time=new java.text.SimpleDateFormat("HH:mm:ss",Locale.getDefault()).format(new Date());
            long now=System.currentTimeMillis();
            SharedPreferences p=c.getSharedPreferences("widget_cycle",0);
            long start=p.getLong("start",0),end=p.getLong("end",0);
            boolean old=p.getBoolean("plug",plug),partial=p.getBoolean("partial",true);
            if(!plug&&(old||start==0||start>now)){start=now;end=0;partial=true;}
            if(plug&&!old&&start>0)end=now;
            if(!p.contains("plug")||old!=plug||start!=p.getLong("start",0)||end!=p.getLong("end",0))
                p.edit().putBoolean("plug",plug).putLong("start",start).putLong("end",end).putBoolean("partial",partial).apply();
            if(!detailed)return;
            long till=plug?end:now;
            run=start>0&&till>=start?(partial?"≈ ":"")+duration(till-start):"—";
            long display=till>=start?screen(c,start,till):-1;
            // Count only short intervals between real observations; never fill a background gap.
            long elapsed=SystemClock.elapsedRealtime();
            long previous=p.getLong("screenTick",-1);
            boolean same=start>0&&p.getLong("screenCycle",-1)==start;
            long observed=same?p.getLong("screenObserved",0):0;
            boolean measured=same&&p.getBoolean("screenMeasured",false);
            if(!plug&&same&&previous>=0&&elapsed>=previous&&elapsed-previous<=12000){
                if(p.getBoolean("wasInteractive",false))observed+=elapsed-previous;
                measured=true;
            }
            p.edit().putLong("screenTick",elapsed).putLong("screenCycle",start)
                .putLong("screenObserved",observed).putBoolean("screenMeasured",measured)
                .putBoolean("wasInteractive",!plug&&c.getSystemService(PowerManager.class).isInteractive()).apply();
            screen=display>=0?(partial?"≈ ":"")+duration(display):
                measured?"≥ "+duration(observed):start==0?(german?"Nach Abziehen":"After unplug"):
                (german?"Zugriff / Live aktivieren":"Enable access / live");
            etaLabel=plug?(german?"Bis 100 %":"Until full"):(german?"Restlaufzeit":"Time left");
            long ms=-1;
            if(plug&&r.level>=100)ms=0;
            else if(plug&&Build.VERSION.SDK_INT>=28)ms=c.getSystemService(BatteryManager.class).computeChargeTimeRemaining();
            if(ms<0&&r.charge!=null&&r.charge>0&&r.level>0){
                Double rate=r.avg;
                if(rate==null||(plug?rate<=0:rate>=0))rate=r.ma;
                if(rate!=null&&(plug?rate>0:rate<0)){
                    double remaining=plug?r.charge*(100/r.level-1):r.charge;
                    double estimate=3600000*remaining/Math.abs(rate);
                    if(estimate>=0&&estimate<365L*86400000)ms=(long)estimate;
                }
            }
            eta=ms<0?"—":ms==0?"0 min":"≈ "+duration(ms);
        }
    }
    static void refresh(Context c){
        if(!installed(c))return;Sampler.Reading reading=Sampler.read(c);if(reading==null)return;
        AppWidgetManager m=AppWidgetManager.getInstance(c);Data data=new Data(c,reading,m.getAppWidgetIds(new ComponentName(c,Overview.class)).length>0);
        for(Class<?> p:providers)for(int id:m.getAppWidgetIds(new ComponentName(c,p))){
            Bundle b=m.getAppWidgetOptions(id);boolean landscape=c.getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
            int w=b.getInt(landscape?AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH:AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
            int h=b.getInt(landscape?AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT:AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
            String type=p.getSimpleName();
            if(w<=0)w=p==Overview.class?240:type.startsWith("Wide")?120:60;
            if(h<=0)h=p==Overview.class?130:60;
            RemoteViews v=new RemoteViews(c.getPackageName(),p==Overview.class?R.layout.widget_overview:R.layout.widget);
            Face face=new Face(c,Math.min(w,750),Math.min(h,750),type);
            String description=face.draw(data);v.setImageViewBitmap(R.id.face,face.bitmap);v.setContentDescription(R.id.face,description);
            if(p==Overview.class){
                v.setOnClickPendingIntent(R.id.app_half,open(c));
                v.setContentDescription(R.id.app_half,(de(c)?"App öffnen. ":"Open app. ")+description);
                v.setContentDescription(R.id.torch_half,de(c)?"Taschenlampe umschalten":"Toggle flashlight");
                v.setOnClickPendingIntent(R.id.torch_half,PendingIntent.getBroadcast(c,62,new Intent(c,Torch.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
            }else v.setOnClickPendingIntent(R.id.face,open(c));m.updateAppWidget(id,v);
        }
    }
    static class Face{
        final Bitmap bitmap; final Canvas canvas;final Paint paint=new Paint(3);final String kind;final float w,h;final boolean german;
        int mint,ink,muted;
        Face(Context c,int width,int height,String type){
            w=Math.max(24,width);h=Math.max(24,height);kind=type;german=de(c);
            float density=Math.min(c.getResources().getDisplayMetrics().density,Math.min(2f,420/Math.max(w,h)));
            bitmap=Bitmap.createBitmap(Math.max(1,Math.round(w*density)),Math.max(1,Math.round(h*density)),Bitmap.Config.ARGB_8888);
            canvas=new Canvas(bitmap);canvas.scale(bitmap.getWidth()/w,bitmap.getHeight()/h);
            boolean light=kind.contains("Light"),clear=kind.contains("Clear");
            mint=light?0xff09655f:0xff57e7c7;ink=light?0xff102534:0xfff1f7fc;muted=light?0xff365853:0xffbed1da;
            paint.setColor(clear?0x00000000:light?0xffedf8f5:0xff112130);canvas.drawRoundRect(1,1,w-1,h-1,12,12,paint);
            if(clear)paint.setShadowLayer(1.8f,0,1,0xff08121c);
        }
        void line(String s,float x,float mid,float width,float size,int color,boolean bold){
            paint.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);paint.setTextSize(size);float measured=paint.measureText(s);
            if(measured>width&&measured>0)paint.setTextSize(size*width/measured);
            paint.setColor(color);canvas.drawText(s,x,mid-(paint.ascent()+paint.descent())/2,paint);
        }
        String draw(Data d){
            float pad=Math.min(10,w*.07f),inner=w-2*pad;
            if(kind.equals("Overview")){
                String[] labels={german?"Akkustrom":"Current",german?"Akkuleistung":"Power",d.etaLabel,german?"Seit Laden":"Since charge",german?"Displayzeit":"Screen time",german?"Akkutemperatur":"Battery temp"};
                String[] values={d.ma,d.watt,d.eta,d.run,d.screen,d.temp};
                int cols=2,rows=3;
                float head=Math.min(25,h*.17f),rh=(h-head-4)/rows,cw=inner/cols;
                paint.setColor(0xff386463);canvas.drawRect(w/2-.65f,4,w/2+.65f,h-4,paint);
                line("TTN · "+d.time,pad,head*.52f,cw-3,Math.min(14,head*.64f),mint,true);
                line(german?"Taschenlampe":"Flashlight",w/2+pad,head*.52f,cw-3,Math.min(14,head*.64f),0xffffc068,true);
                for(int i=0;i<6;i++){
                    float x=pad+(i%cols)*w/2,top=head+(i/cols)*rh;
                    line(labels[i],x,top+rh*.23f,cw-3,Math.min(19,rh*.32f),muted,false);
                    line(values[i],x,top+rh*.69f,cw-3,Math.min(36,rh*.52f),ink,true);
                }
                StringBuilder desc=new StringBuilder();for(int i=0;i<6;i++)desc.append(labels[i]).append(' ').append(values[i]).append(". ");return desc.toString();
            }
            String label=null,value=null;
            switch(kind){case "Level":label=german?"Füllstand":"Level";value=d.level;break;case "Current":label=german?"Strom":"Current";value=d.ma;break;case "Voltage":label=german?"Spannung":"Voltage";value=d.volt;break;case "Temperature":label=german?"Temperatur":"Temperature";value=d.temp;break;}
            if(label!=null){line(label,pad,h*.30f,inner,Math.min(14,h*.22f),muted,false);line(value,pad,h*.66f,inner,Math.min(26,h*.39f),mint,true);return label+" "+value;}
            line(d.ma,pad,h*.22f,inner,Math.min(24,h*.32f),mint,true);
            line(d.status,pad,h*.55f,inner,Math.min(16,h*.24f),ink,false);
            line(d.level+" · "+d.temp,pad,h*.81f,inner,Math.min(14,h*.22f),muted,false);
            return d.ma+" · "+d.status+" · "+d.level+" · "+d.temp;
        }
    }
}