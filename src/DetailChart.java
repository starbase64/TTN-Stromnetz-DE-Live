package de.ttn.akkumonitor;

import android.app.*;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

/** A bounded overview query per viewport; cursor readouts always use original samples. */
public class DetailChart extends Activity {
    static final long DAY=86400000L, MIN=60000L;
    static final int TEXT=0xfff1f7fc,MUTED=0xffa7becf,BG=0xff08121c;
    final ScheduledThreadPoolExecutor worker=new ScheduledThreadPoolExecutor(1);
    ScheduledFuture<?> pending,lookup;
    long low,high,left,right,selection=-1,epoch,marker;
    int mode,color;String field,unit;boolean de;
    Graph graph;TextView caption,reading;Sampler.Log log;
    String tr(String d,String e){return de?d:e;}
    int dp(int v){return Math.round(getResources().getDisplayMetrics().density*v);}
    String stamp(long time,boolean seconds){
        return Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(de?(seconds?"dd.MM.yyyy HH:mm:ss":"dd.MM.yy HH:mm"):(seconds?"yyyy-MM-dd HH:mm:ss":"yy-MM-dd HH:mm")));
    }
    protected void onCreate(Bundle b){
        super.onCreate(b);de=getResources().getConfiguration().getLocales().get(0).getLanguage().equals("de");
        mode=getIntent().getBooleanExtra("charge",false)?1:-1;color=mode==1?0xff57e7c7:0xffffc068;
        String m=getIntent().getStringExtra("metric");field="1".equals(m)?"level":"3".equals(m)?"temp":"ma";unit=field.equals("level")?"%":field.equals("temp")?"°C":"mA";
        worker.setRemoveOnCancelPolicy(true);log=new Sampler.Log(this);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(BG);
        if(Build.VERSION.SDK_INT>=35){getWindow().setDecorFitsSystemWindows(false);root.setOnApplyWindowInsetsListener((v,i)->{Insets s=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(s.left,s.top,s.right,s.bottom);return i;});}
        setContentView(root);HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout controls=new LinearLayout(this);scroll.addView(controls);root.addView(scroll);
        button(controls,"‹ "+tr("Zurück","Back"),()->finish());button(controls,"24 h",()->preset(0));button(controls,tr("Monat","Month"),()->preset(1));button(controls,tr("3 Monate","3 months"),()->preset(3));button(controls,tr("Jahr","Year"),()->preset(12));button(controls,tr("Datum","Date"),this::pickDate);
        button(controls,"−",()->zoom(2,.5));button(controls,"+",()->zoom(.5,.5));button(controls,"◀",()->shift(-1));button(controls,"▶",()->shift(1));
        caption=label(root);graph=new Graph(this);root.addView(graph,new LinearLayout.LayoutParams(-1,0,1));reading=label(root);
        if(b==null)preset(0);else{low=b.getLong("lo");high=b.getLong("hi");left=b.getLong("l");right=b.getLong("r");selection=b.getLong("s",-1);load();}
    }
    void button(LinearLayout row,String name,Runnable action){Button b=new Button(this);b.setAllCaps(false);b.setTextSize(13);b.setTextColor(TEXT);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(9),0,dp(9),0);b.setText(name);b.setBackgroundColor(0xff19423f);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(40));lp.rightMargin=dp(3);row.addView(b,lp);b.setOnClickListener(v->action.run());}
    TextView label(LinearLayout r){TextView v=new TextView(this);v.setTextColor(TEXT);v.setTextSize(13);v.setPadding(dp(10),dp(3),dp(6),dp(3));r.addView(v);return v;}
    void preset(int months){ZonedDateTime now=ZonedDateTime.now();long end=now.toInstant().toEpochMilli();range(months==0?end-DAY:now.minusMonths(months).toInstant().toEpochMilli(),end);}
    void pickDate(){LocalDate initial=Instant.ofEpochMilli(right-1).atZone(ZoneId.systemDefault()).toLocalDate();DatePickerDialog picker=new DatePickerDialog(this,(v,y,m,d)->{
        LocalDate date=LocalDate.of(y,m+1,d);ZoneId z=ZoneId.systemDefault();range(date.atStartOfDay(z).toInstant().toEpochMilli(),date.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli());},initial.getYear(),initial.getMonthValue()-1,initial.getDayOfMonth());
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());picker.getDatePicker().setMinDate(System.currentTimeMillis()-366*DAY);picker.show();}
    void range(long a,long b){graph.points.clear();graph.bounds=false;low=left=a;high=right=b;selection=-1;load();}
    void window(long start,long span){long l=Math.max(low,Math.min(high-span,start));if(l==left&&right==l+span)return;left=l;right=l+span;selection=-1;load();}
    void zoom(double factor,double at){long old=right-left,n=Math.min(high-low,Math.max(MIN,Math.round(old*factor)));window(left+Math.round((old-n)*at),n);}
    void shift(int direction){long span=right-left;window(left+direction*span/2,span);}
    void load(){
        long id=++epoch,a=left,b=right;marker++;if(lookup!=null)lookup.cancel(false);if(pending!=null)pending.cancel(false);
        caption.setText((mode==1?tr("Laden","Charging"):tr("Entladen","Discharging"))+" · "+unit+"     "+stamp(a,false)+" – "+stamp(b,false));
        reading.setText(tr("Lade Messdaten …","Loading readings …"));graph.invalidate();
        final boolean needBounds=!graph.bounds;final long baseLeft=low,baseRight=high;
        pending=worker.schedule(()->{
            ArrayList<double[]> list=new ArrayList<>();long bucket=Math.max(10000,(b-a)/480);
            String sql="SELECT min(t),max(t),min("+field+"),max("+field+"),avg("+field+") FROM samples WHERE t>=? AND t<? AND mode=? AND "+field+" IS NOT NULL GROUP BY t/"+bucket+" ORDER BY min(t)";
            try(Cursor c=log.getReadableDatabase().rawQuery(sql,new String[]{""+a,""+b,""+mode})){while(c.moveToNext())list.add(new double[]{c.getLong(0),c.getLong(1),c.getDouble(2),c.getDouble(3),c.getDouble(4)});}
            double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
            if(needBounds){
                if(a==baseLeft&&b==baseRight){for(double[] q:list){min=Math.min(min,q[2]);max=Math.max(max,q[3]);}}
                else try(Cursor c=log.getReadableDatabase().rawQuery("SELECT min("+field+"),max("+field+") FROM samples WHERE t>=? AND t<? AND mode=?",new String[]{""+baseLeft,""+baseRight,""+mode})){
                    if(c.moveToFirst()&&!c.isNull(0)){min=c.getDouble(0);max=c.getDouble(1);}
                }
            }
            final double lower=min,upper=max;
            runOnUiThread(()->{if(isDestroyed()||epoch!=id)return;
                if(needBounds&&Double.isFinite(lower)&&Double.isFinite(upper)){
                    double pad=lower==upper?1:(upper-lower)*.04;
                    graph.yMin=lower-pad;graph.yMax=upper+pad;graph.bounds=true;
                }
                graph.points=list;graph.bucket=bucket;graph.invalidate();reading.setText(list.isEmpty()?tr("Keine Messpunkte im Zeitraum","No readings in this period"):tr("Wischen: Zeitraum verschieben · Tippen: Messlinie setzen und am Strich ziehen","Swipe to pan · Tap to place the cursor, then drag its line"));if(selection>=0)select(selection);});
        },70,TimeUnit.MILLISECONDS);
    }
    void select(long time){
        long seq=++marker,id=epoch,a=left,b=right;if(lookup!=null)lookup.cancel(false);
        if(graph.points.isEmpty())return;
        lookup=worker.schedule(()->{
            long nearest=-1;double value=0;SQLiteDatabase db=log.getReadableDatabase();
            for(boolean before:new boolean[]{true,false}){
                String cond=before?"t<=? ORDER BY t DESC":"t>=? ORDER BY t ASC";
                try(Cursor c=db.rawQuery("SELECT t,"+field+" FROM samples WHERE mode=? AND "+field+" IS NOT NULL AND t>=? AND t<? AND "+cond+" LIMIT 1",new String[]{""+mode,""+a,""+b,""+time})){
                    if(c.moveToFirst()&&(nearest<0||Math.abs(c.getLong(0)-time)<Math.abs(nearest-time))){nearest=c.getLong(0);value=c.getDouble(1);}
                }
            }
            final long t=nearest;final double val=value;
            runOnUiThread(()->{if(isDestroyed()||id!=epoch||seq!=marker||t<0)return;selection=t;reading.setText(stamp(t,true)+"    "+String.format(de?Locale.GERMANY:Locale.US,"%.2f %s",val,unit));graph.invalidate();});
        },12,TimeUnit.MILLISECONDS);
    }
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putLong("lo",low);b.putLong("hi",high);b.putLong("l",left);b.putLong("r",right);b.putLong("s",selection);}
    protected void onDestroy(){epoch++;marker++;if(pending!=null)pending.cancel(false);if(lookup!=null)lookup.cancel(false);worker.execute(()->log.close());worker.shutdown();super.onDestroy();}
    class Graph extends View{
        ArrayList<double[]> points=new ArrayList<>();long bucket;Paint p=new Paint(1);ScaleGestureDetector scale;boolean pinched;
        double yMin=0,yMax=1;boolean bounds;
        Graph(Context c){super(c);scale=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            public boolean onScale(ScaleGestureDetector d){zoom(1/d.getScaleFactor(),fraction(d.getFocusX()));return true;}
        });}
        double fraction(float x){return Math.max(0,Math.min(1,(x-dp(56))/Math.max(1f,getWidth()-dp(66))));}
        float x(double t){return dp(56)+(float)((t-left)/(right-left))*(getWidth()-dp(66));}
        float y(double v,double lo,double hi){return dp(10)+(float)((hi-v)/(hi-lo))*(getHeight()-dp(38));}
        protected void onDraw(Canvas c){
            double lo=yMin,hi=yMax;
            float x0=dp(56),x1=getWidth()-dp(10),top=dp(10),bottom=getHeight()-dp(28);
            if(x1<=x0||bottom<=top)return;
            p.setTextSize(dp(11));p.setStrokeWidth(dp(1));p.setTextAlign(Paint.Align.RIGHT);
            for(int i=0;i<4;i++){double v=lo+(hi-lo)*i/3;float h=y(v,lo,hi);
                p.setColor(0xff31495a);c.drawLine(x0,h,x1,h,p);
                p.setColor(MUTED);c.drawText(bounds?String.format(Locale.getDefault(),"%.1f",v):"—",x0-dp(5),h+dp(3),p);
            }
            p.setColor(MUTED);c.drawLine(x0,top,x0,bottom,p);c.drawLine(x0,bottom,x1,bottom,p);
            long span=right-left;
            String pattern=span<=10*MIN?"HH:mm:ss":span<=DAY?"HH:mm":span<=3*DAY?"dd.MM HH:mm":"dd.MM.yy";
            DateTimeFormatter ticks=DateTimeFormatter.ofPattern(pattern).withZone(ZoneId.systemDefault());
            int divisions=Math.max(1,Math.min(5,(int)((x1-x0)/(p.measureText(ticks.format(Instant.ofEpochMilli(left)))+dp(24)))));
            for(int i=0;i<=divisions;i++){
                long t=left+span*i/divisions;float xx=x(t);
                p.setTextAlign(i==0?Paint.Align.LEFT:i==divisions?Paint.Align.RIGHT:Paint.Align.CENTER);
                c.drawLine(xx,bottom,xx,bottom+dp(4),p);
                c.drawText(ticks.format(Instant.ofEpochMilli(t)),xx,bottom+dp(18),p);
            }
            c.save();c.clipRect(x0,top,x1,bottom);
            p.setColor(color);float px=0,py=0;double previous=-1;
            for(double[] q:points){float xx=x((q[0]+q[1])/2),yy=y(q[4],lo,hi);c.drawLine(xx,y(q[2],lo,hi),xx,y(q[3],lo,hi),p);c.drawCircle(xx,yy,dp(1),p);if(previous>=0&&q[0]-previous<Math.max(1200000,bucket*2))c.drawLine(px,py,xx,yy,p);px=xx;py=yy;previous=q[1];}
            if(selection>=0){p.setColor(TEXT);float xx=x(selection);c.drawLine(xx,top,xx,bottom,p);}
            c.restore();
        }
        float downX;long downLeft,downSpan;boolean dragging,cursorDrag;
        public boolean onTouchEvent(MotionEvent event){
            int action=event.getActionMasked();float touchX=event.getX();
            if(action==MotionEvent.ACTION_DOWN){
                pinched=false;dragging=false;downX=touchX;downLeft=left;downSpan=right-left;
                cursorDrag=selection>=0&&Math.abs(touchX-x(selection))<=dp(16);
            }
            if(event.getPointerCount()>1)pinched=true;
            scale.onTouchEvent(event);
            if(pinched||action==MotionEvent.ACTION_CANCEL)return true;
            if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
                float distance=touchX-downX;
                if(Math.abs(distance)>ViewConfiguration.get(getContext()).getScaledTouchSlop())dragging=true;
                if(dragging&&!cursorDrag){
                    int plotWidth=Math.max(1,getWidth()-dp(66));
                    long offset=Math.round((double)distance*downSpan/plotWidth);
                    window(downLeft-offset,downSpan);
                }else if(dragging||action==MotionEvent.ACTION_UP){
                    select(left+Math.round(fraction(touchX)*(right-left)));
                }
            }
            return true;
        }
    }
}