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
    int mode,mask=1;boolean de;
    final String[] fields={"ma","level","temp","volts","(ma*volts/1000.0)"},units={"mA","%","°C","V","W"};
    final int[] colors={0xffffc068,0xff57e7c7,0xffff95a8,0xff80b8ff,0xffc6a5ff};
    final Button[] toggles=new Button[5];
    String selectedUnits(){ArrayList<String> names=new ArrayList<>();for(int i=0;i<5;i++)if((mask&(1<<i))!=0)names.add(units[i]);return String.join(" · ",names);}
    Graph graph;TextView caption,reading;Sampler.Log log;
    String tr(String d,String e){return de?d:e;}
    int dp(int v){return Math.round(getResources().getDisplayMetrics().density*v);}
    String stamp(long time,boolean seconds){
        return Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(de?(seconds?"dd.MM.yyyy HH:mm:ss":"dd.MM.yy HH:mm"):(seconds?"yyyy-MM-dd HH:mm:ss":"yy-MM-dd HH:mm")));
    }
    protected void onCreate(Bundle b){
        super.onCreate(b);de=getResources().getConfiguration().getLocales().get(0).getLanguage().equals("de");
        mode=getIntent().getBooleanExtra("charge",false)?1:-1;try{mask=Integer.parseInt(getIntent().getStringExtra("metric"));}catch(Exception ignored){}
        if(b!=null)mask=b.getInt("mask",mask);if(mask<1||mask>31)mask=1;
        worker.setRemoveOnCancelPolicy(true);log=new Sampler.Log(this);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(BG);
        if(Build.VERSION.SDK_INT>=35){getWindow().setDecorFitsSystemWindows(false);root.setOnApplyWindowInsetsListener((v,i)->{Insets s=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(s.left,s.top,s.right,s.bottom);return i;});}
        setContentView(root);HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout controls=new LinearLayout(this);scroll.addView(controls);root.addView(scroll);
        button(controls,"‹ "+tr("Zurück","Back"),()->finish());button(controls,"24 h",()->preset(0));button(controls,tr("Monat","Month"),()->preset(1));button(controls,tr("3 Monate","3 months"),()->preset(3));button(controls,tr("Jahr","Year"),()->preset(12));button(controls,tr("Datum","Date"),this::pickDate);
        button(controls,"−",()->zoom(2,.5));button(controls,"+",()->zoom(.5,.5));button(controls,"◀",()->shift(-1));button(controls,"▶",()->shift(1));
        LinearLayout series=new LinearLayout(this);root.addView(series);
        for(int i=0;i<5;i++){final int index=i;
            button(series,units[i],()->{int next=mask^(1<<index);if(next!=0){mask=next;styleMetrics();load();}});
            toggles[i]=(Button)series.getChildAt(i);
        }
        styleMetrics();caption=label(root);graph=new Graph(this);root.addView(graph,new LinearLayout.LayoutParams(-1,0,1));reading=label(root);
        if(b==null)preset(0);else{low=b.getLong("lo");high=b.getLong("hi");left=b.getLong("l");right=b.getLong("r");selection=b.getLong("s",-1);load();}
    }
    void styleMetrics(){for(int i=0;i<5;i++){
        boolean enabled=(mask&(1<<i))!=0;Button btn=toggles[i];btn.setSelected(enabled);btn.setTextColor(enabled?colors[i]:MUTED);
        btn.setBackgroundColor(enabled?0xff25444c:0xff15232c);btn.setText((enabled?"✓ ":"")+units[i]);
    }}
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
        caption.setText((mode==1?tr("Laden","Charging"):tr("Entladen","Discharging"))+" · "+selectedUnits()+(Integer.bitCount(mask)>1?tr(" · eigene Skalen"," · separate scales"):"")+"     "+stamp(a,false)+" – "+stamp(b,false));
        reading.setText(tr("Lade Messdaten …","Loading readings …"));graph.invalidate();
        final boolean needBounds=!graph.bounds;final long baseLeft=low,baseRight=high;
        pending=worker.schedule(()->{
            ArrayList<double[]> list=new ArrayList<>();long bucket=Math.max(10000,(b-a)/480);
            StringBuilder aggregates=new StringBuilder(),extrema=new StringBuilder();
            for(String field:fields){
                aggregates.append(",min(").append(field).append("),max(").append(field).append("),avg(").append(field).append(")");
                if(extrema.length()>0)extrema.append(',');
                extrema.append("min(").append(field).append("),max(").append(field).append(")");
            }
            String sql="SELECT min(t),max(t)"+aggregates+" FROM samples WHERE t>=? AND t<? AND mode=? GROUP BY t/"+bucket+" ORDER BY min(t)";
            try(Cursor c=log.getReadableDatabase().rawQuery(sql,new String[]{""+a,""+b,""+mode})){
                while(c.moveToNext()){double[] q=new double[c.getColumnCount()];for(int i=0;i<q.length;i++)q[i]=c.isNull(i)?Double.NaN:c.getDouble(i);list.add(q);}
            }
            double[] lows=new double[5],highs=new double[5];Arrays.fill(lows,Double.POSITIVE_INFINITY);Arrays.fill(highs,Double.NEGATIVE_INFINITY);
            if(needBounds){
                if(a==baseLeft&&b==baseRight){for(double[] q:list)for(int i=0;i<5;i++){int j=2+3*i;if(Double.isFinite(q[j])){lows[i]=Math.min(lows[i],q[j]);highs[i]=Math.max(highs[i],q[j+1]);}}}
                else try(Cursor c=log.getReadableDatabase().rawQuery("SELECT "+extrema+" FROM samples WHERE t>=? AND t<? AND mode=?",new String[]{""+baseLeft,""+baseRight,""+mode})){
                    if(c.moveToFirst())for(int i=0;i<5;i++)if(!c.isNull(2*i)){lows[i]=c.getDouble(2*i);highs[i]=c.getDouble(2*i+1);}
                }
            }
            runOnUiThread(()->{if(isDestroyed()||epoch!=id)return;
                if(needBounds){for(int i=0;i<5;i++){
                    if(!Double.isFinite(lows[i])){lows[i]=Double.NaN;highs[i]=Double.NaN;continue;}
                    double pad=lows[i]==highs[i]?1:(highs[i]-lows[i])*.04;lows[i]-=pad;highs[i]+=pad;
                }graph.lower=lows;graph.upper=highs;graph.bounds=true;}
                graph.points=list;graph.bucket=bucket;graph.invalidate();reading.setText(list.isEmpty()?tr("Keine Messpunkte im Zeitraum","No readings in this period"):tr("Wischen: Zeitraum verschieben · Tippen: Messlinie setzen und am Strich ziehen","Swipe to pan · Tap to place the cursor, then drag its line"));if(selection>=0)select(selection);});
        },70,TimeUnit.MILLISECONDS);
    }
    void select(long time){
        long seq=++marker,id=epoch,a=left,b=right;if(lookup!=null)lookup.cancel(false);
        if(graph.points.isEmpty())return;
        final int selectedMask=mask;
        lookup=worker.schedule(()->{
            long nearest=-1;String value="";SQLiteDatabase db=log.getReadableDatabase();
            for(boolean before:new boolean[]{true,false}){
                StringJoiner filter=new StringJoiner(" OR ");for(int i=0;i<5;i++)if((selectedMask&(1<<i))!=0)filter.add(fields[i]+" IS NOT NULL");
                String cond=before?"t<=? ORDER BY t DESC":"t>=? ORDER BY t ASC";
                try(Cursor c=db.rawQuery("SELECT t,"+String.join(",",fields)+" FROM samples WHERE mode=? AND ("+filter+") AND t>=? AND t<? AND "+cond+" LIMIT 1",new String[]{""+mode,""+a,""+b,""+time})){
                    if(c.moveToFirst()&&(nearest<0||Math.abs(c.getLong(0)-time)<Math.abs(nearest-time))){nearest=c.getLong(0);StringJoiner vals=new StringJoiner("  ·  ");for(int i=0;i<5;i++)if((selectedMask&(1<<i))!=0)vals.add((c.isNull(i+1)?"—":String.format(Locale.getDefault(),"%.2f",c.getDouble(i+1)))+" "+units[i]);value=vals.toString();}
                }
            }
            final long t=nearest;final String val=value;
            runOnUiThread(()->{if(isDestroyed()||id!=epoch||seq!=marker||t<0)return;selection=t;reading.setText(stamp(t,true)+"    "+val);graph.invalidate();});
        },12,TimeUnit.MILLISECONDS);
    }
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("mask",mask);b.putLong("lo",low);b.putLong("hi",high);b.putLong("l",left);b.putLong("r",right);b.putLong("s",selection);}
    protected void onDestroy(){epoch++;marker++;if(pending!=null)pending.cancel(false);if(lookup!=null)lookup.cancel(false);worker.execute(()->log.close());worker.shutdown();super.onDestroy();}
    class Graph extends View{
        ArrayList<double[]> points=new ArrayList<>();long bucket;Paint p=new Paint(1);ScaleGestureDetector scale;boolean pinched;
        double[] lower=new double[5],upper=new double[5];boolean bounds;
        Graph(Context c){super(c);scale=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            public boolean onScale(ScaleGestureDetector d){zoom(1/d.getScaleFactor(),fraction(d.getFocusX()));return true;}
        });}
        double fraction(float x){return Math.max(0,Math.min(1,(x-dp(56))/Math.max(1f,getWidth()-dp(66))));}
        float x(double t){return dp(56)+(float)((t-left)/(right-left))*(getWidth()-dp(66));}
        float y(double v,double lo,double hi){return dp(10)+(float)((hi-v)/(hi-lo))*(getHeight()-dp(38));}
        protected void onDraw(Canvas c){
            int primary=Integer.numberOfTrailingZeros(mask);boolean multi=Integer.bitCount(mask)>1;
            double lo=multi?0:lower[primary],hi=multi?100:upper[primary];
            float x0=dp(56),x1=getWidth()-dp(10),top=dp(10),bottom=getHeight()-dp(28);
            if(x1<=x0||bottom<=top)return;
            p.setTextSize(dp(11));p.setStrokeWidth(dp(1));p.setTextAlign(Paint.Align.RIGHT);
            for(int i=0;i<4;i++){double v=lo+(hi-lo)*i/3;float h=bottom-(bottom-top)*i/3;
                p.setColor(0xff31495a);c.drawLine(x0,h,x1,h,p);
                p.setColor(MUTED);c.drawText(bounds&&Double.isFinite(v)?(multi?Math.round(v)+"%":String.format(Locale.getDefault(),"%.2f",v)):"—",x0-dp(5),h+dp(3),p);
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
            for(int i=0;i<5;i++){
                if((mask&(1<<i))==0||!bounds||!Double.isFinite(lower[i]))continue;
                int j=2+3*i;p.setColor(colors[i]);float px=0,py=0;double previous=-1;
                for(double[] q:points){
                    if(!Double.isFinite(q[j+2])){previous=-1;continue;}
                    float xx=x((q[0]+q[1])/2),yy=y(q[j+2],lower[i],upper[i]);
                    c.drawLine(xx,y(q[j],lower[i],upper[i]),xx,y(q[j+1],lower[i],upper[i]),p);c.drawCircle(xx,yy,dp(1),p);
                    if(previous>=0&&q[0]-previous<Math.max(1200000,bucket*2))c.drawLine(px,py,xx,yy,p);
                    px=xx;py=yy;previous=q[1];
                }
            }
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