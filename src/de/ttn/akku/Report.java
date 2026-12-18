package de.ttn.akku;
import java.io.*;
import java.util.*;
import java.util.regex.*;

public class Report {
    static class MissingStats extends IOException {}
    public double awake=-1; public int screenCount=-1, level=-1; public long measured=-1;
    public double hours=-1, screen=-1, drain=-1;
    public final Map<String,Double> users=new LinkedHashMap<>(), components=new LinkedHashMap<>(), wakes=new LinkedHashMap<>();
    public final Map<String,String> names=new HashMap<>();
    private static final Pattern DURATION=Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(ms|d|h|m|s)\\b");
    private static final Pattern POWER=Pattern.compile("(?i)^Uid\\s+(\\w+):\\s*([0-9.]+)");
    private static final Pattern COMPONENT=Pattern.compile("^([a-z][a-zA-Z _-]*):\\s*([0-9.]+)(?:\\s|$)");
    private static final Pattern DRAIN=Pattern.compile("(?i)Computed drain:\\s*([0-9.]+)");
    private static final Pattern WAKE=Pattern.compile("(?i)^Wake lock (.{1,180}?):\\s*(.*?)\\s+partial\\b");
    private static final Pattern UID=Pattern.compile("^(u\\d+[asi]\\d+|\\d+):$");
    private static final Pattern PACKAGE=Pattern.compile("^Package \\[([\\w.]+)\\]");
    private static final Pattern ID=Pattern.compile("^(?:userId|appId)=(\\d+)");
    static final Pattern UPTIME=Pattern.compile("realtime,\\s*(.*?)\\s*\\([^)]*\\)\\s*uptime");
    static final Pattern COUNT=Pattern.compile("\\)\\s*(\\d+)x(?:,|$)");
    static final Pattern SNAPSHOT=Pattern.compile("^== dumpstate: (\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2})(?: |$)");
    static final Pattern LEVEL=Pattern.compile("^level: (\\d{1,3})$");
    static double duration(String s){
        Matcher m=DURATION.matcher(s.split("[,(]",2)[0]); double h=0;boolean found=false;
        while(m.find()){found=true;String u=m.group(2);h+=Double.parseDouble(m.group(1))*(u.equals("d")?24:u.equals("h")?1:u.equals("m")?1./60:u.equals("s")?1./3600:1./3600000);}
        return found?h:-1;
    }
    static String uid(String id){
        if(!id.matches("u\\d+a\\d+"))return id;
        String[] parts=id.substring(1).split("a");return Long.toString(Long.parseLong(parts[0])*100000+10000+Long.parseLong(parts[1]));
    }
    private void name(String id,String pkg){
        String old=names.get(id);
        if(old==null)names.put(id,pkg);
        else if(!Arrays.asList(old.split(", ")).contains(pkg)&&old.length()<250)names.put(id,old+", "+pkg);
    }
    static final long FILE_LIMIT=400L*1024*1024;
    static List<java.util.zip.ZipEntry> candidates(java.util.zip.ZipFile zip)throws IOException{
        java.util.zip.ZipEntry pointer=zip.getEntry("main_entry.txt");
        if(pointer==null)pointer=zip.getEntry("main-entry.txt");
        String target="";
        if(pointer!=null&&pointer.getSize()>0&&pointer.getSize()<=1024){
            try(DataInputStream in=new DataInputStream(zip.getInputStream(pointer))){
                byte[] bytes=new byte[(int)pointer.getSize()];in.readFully(bytes);
                target=new String(bytes,"UTF-8").trim();
            }
        }
        final String preferred=target;
        List<java.util.zip.ZipEntry> files=new ArrayList<>();
        Enumeration<? extends java.util.zip.ZipEntry> entries=zip.entries();
        while(entries.hasMoreElements()){
            java.util.zip.ZipEntry e=entries.nextElement();
            if(!e.isDirectory()&&e.getSize()>0&&priority(e,preferred)>0)files.add(e);
        }
        files.sort((a,b)->Integer.compare(priority(b,preferred),priority(a,preferred)));
        return files;
    }
    static int priority(java.util.zip.ZipEntry entry,String preferred){
        String path=entry.getName().toLowerCase(Locale.ROOT);
        String base=path.substring(path.lastIndexOf('/')+1);
        if(base.endsWith(".txt")&&entry.getName().equals(preferred))return 10;
        if(base.contains("dumpstate_log"))return 0;
        if((base.startsWith("bugreport")&&base.endsWith(".txt"))||base.equals("dumpstate.txt"))return 6;
        if(base.contains("batterystats")&&base.endsWith(".txt"))return 4;
        if(base.endsWith(".zip"))return base.contains("bugreport")?3:1;
        return 0;
    }
    static java.util.zip.ZipEntry findEntry(java.util.zip.ZipFile zip)throws IOException{
        List<java.util.zip.ZipEntry> list=candidates(zip);return list.isEmpty()?null:list.get(0);
    }
    static Report readArchive(File file,boolean inner,long[] remaining)throws IOException{
        try(java.util.zip.ZipFile zip=new java.util.zip.ZipFile(file)){
            for(java.util.zip.ZipEntry entry:candidates(zip)){
                boolean nested=entry.getName().toLowerCase(Locale.ROOT).endsWith(".zip");
                if((nested&&inner)||entry.getSize()>FILE_LIMIT||entry.getSize()>remaining[0])continue;
                remaining[0]-=entry.getSize();
                try(InputStream input=zip.getInputStream(entry)){
                    if(!nested)return read(new InputStreamReader(input,"UTF-8"));
                    File tmp=File.createTempFile("nested",".zip",file.getParentFile());
                    try{
                        try(OutputStream out=new FileOutputStream(tmp)){
                            byte[] buf=new byte[65536];int n;long written=0;
                            while((n=input.read(buf))!=-1){written+=n;if(written>entry.getSize())throw new java.util.zip.ZipException();out.write(buf,0,n);}
                        }
                        return readArchive(tmp,true,remaining);
                    }finally{tmp.delete();}
                }catch(MissingStats|java.util.zip.ZipException ignored){/* Try the next candidate. */}
            }
        }
        throw new MissingStats();
    }
    // History timestamps are offsets from the start of this history section.
    final List<long[]> levels=new ArrayList<>();
    static final Pattern SAMPLE=Pattern.compile("^([+]?[0-9dhms.]+)\\s+\\(\\d+\\)\\s+(\\d{1,3})(?:\\s|$)");
    static final Pattern OFFSET=Pattern.compile("(\\d+)(ms|d|h|m|s)");
    final List<long[]> phases=new ArrayList<>();
    int display=-1,plug=-1;
    String origin="";
    static final Pattern ORIGIN=Pattern.compile("^0 \\(\\d+\\) RESET:TIME: (\\d{4}-\\d{2}-\\d{2}-\\d{2}-\\d{2}-\\d{2})$");
    static final Pattern STATE=Pattern.compile("(?:^|\\s)([+-]screen|[+-]plugged|plug=(?:none|ac|usb|wireless|dock))(?!\\S)");
    void sample(String time,int level,String line){
        if(level>100)return;
        long ms=0; int end=0;
        String t=time.startsWith("+")?time.substring(1):time;
        if(!t.equals("0")){
            Matcher m=OFFSET.matcher(t);
            while(m.find()){
                if(m.start()!=end)return;
                String u=m.group(2);
                ms+=Long.parseLong(m.group(1))*(u.equals("d")?86400000L:u.equals("h")?3600000L:u.equals("m")?60000L:u.equals("s")?1000L:1L);
                end=m.end();
            }
            if(end!=t.length())return;
        }
        if(!levels.isEmpty()&&ms<levels.get(levels.size()-1)[0])return;
        int previousDisplay=display,previousPlug=plug;
        Matcher state=STATE.matcher(line);
        while(state.find()){
            String value=state.group(1);
            if(value.endsWith("screen"))display=value.startsWith("+")?1:0;
            else plug=value.equals("-plugged")||value.equals("plug=none")?0:1;
        }
        if(display!=previousDisplay||plug!=previousPlug){
            if(phases.size()<4096){
                if(!phases.isEmpty()&&phases.get(phases.size()-1)[0]==ms)phases.remove(phases.size()-1);
                phases.add(new long[]{ms,display,plug});
            }else if(phases.size()==4096)phases.add(new long[]{ms,-1,-1});
        }
        if(!levels.isEmpty()){
            long[] last=levels.get(levels.size()-1);
            if(ms==last[0]){last[1]=level;return;}
            else if(levels.size()>1&&last[1]==level&&levels.get(levels.size()-2)[1]==level){last[0]=ms;return;}
        }
        if(levels.size()>=1024)for(int i=levels.size()-2;i>0;i-=2)levels.remove(i);
        levels.add(new long[]{ms,level});
    }
    public static Report read(Reader reader)throws IOException {
        Report r=new Report(); BufferedReader in=new BufferedReader(reader,65536);
        boolean global=true;boolean active=true, power=false, chosen=false;String owner=null,pkg=null,line;
        boolean historySection=false;
        boolean batteryService=false,batteryState=false;int rawLevel=-1,scale=-1;
        while((line=in.readLine())!=null){
            if(line.length()>12000)continue;
            String s=line.trim();Matcher m;
            if(s.startsWith("Battery History (")||s.equals("Battery History:")){historySection=true;r.levels.clear();r.phases.clear();r.display=r.plug=-1;r.origin="";continue;}
            if(historySection){
                if(s.isEmpty()||s.startsWith("Statistics since")||s.startsWith("DUMP OF SERVICE")||s.startsWith("Per-PID"))historySection=false;
                else if((m=ORIGIN.matcher(s)).matches())r.origin=m.group(1);
                else if(s.contains(" TIME: ")||s.contains(" RESET:TIME: "))r.origin="";
                else if((m=SAMPLE.matcher(s)).find()&&m.group(1).length()<32){
                    try{r.sample(m.group(1),Integer.parseInt(m.group(2)),s);}catch(NumberFormatException ignored){}
                }
            }
            if(r.measured<0&&(m=SNAPSHOT.matcher(s)).find()){
                try{r.measured=java.time.LocalDateTime.parse(m.group(1).replace(' ','T')).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();}catch(java.time.DateTimeException ignored){}
            }
            if(s.startsWith("DUMP OF SERVICE ")||s.startsWith("------")){batteryService=s.equals("DUMP OF SERVICE battery:");batteryState=false;}
            if(batteryService&&s.equals("Current Battery Service state:"))batteryState=true;
            if(batteryState&&(m=LEVEL.matcher(s)).matches())rawLevel=Integer.parseInt(m.group(1));
            if(batteryState&&s.matches("scale: [0-9]{1,3}"))scale=Integer.parseInt(s.substring(7));
            if((m=PACKAGE.matcher(s)).find())pkg=m.group(1);
            else if(pkg!=null&&(m=ID.matcher(s)).find()){r.name(m.group(1),pkg);pkg=null;}
            if(s.startsWith("Statistics since last charge:")||s.startsWith("Statistics since last full charge:")){
                if(!chosen){r.awake=-1;r.screenCount=-1;r.hours=-1;r.screen=-1;r.drain=-1;r.users.clear();r.components.clear();r.wakes.clear();}
                active=!chosen;chosen=true;power=false;owner=null;continue;
            }
            if(s.startsWith("Statistics since ")||s.startsWith("DUMP OF SERVICE ")||s.startsWith("------ DUMPSYS")){
                active=!chosen;power=false;owner=null;continue;
            }
            if(!active)continue;
            if(s.startsWith("Time on battery:")&&r.hours<0){r.hours=duration(s.substring(16));if((m=UPTIME.matcher(s)).find()){double awake=duration(m.group(1));if(awake<=r.hours)r.awake=awake;}}
            if(s.startsWith("Screen on:")&&r.screen<0){r.screen=duration(s.substring(10));if((m=COUNT.matcher(s)).find())try{r.screenCount=Integer.parseInt(m.group(1));}catch(NumberFormatException ignored){}}
            if(s.startsWith("Estimated power use (mAh)")){power=true;global=true;owner=null;continue;}
            if(power){
                if(s.startsWith("(on battery"))global=false;
                if((m=DRAIN.matcher(s)).find())r.drain=Double.parseDouble(m.group(1));
                else if((m=POWER.matcher(s)).find())r.users.put(uid(m.group(1)),Double.parseDouble(m.group(2)));
                else if(global&&(m=COMPONENT.matcher(s)).find())r.components.put(m.group(1),Double.parseDouble(m.group(2)));
                else if(s.isEmpty()||UID.matcher(s).matches()||s.startsWith("All partial wake locks"))power=false;
            }
            if((m=UID.matcher(s)).matches())owner=uid(m.group(1));
            if(owner!=null&&(m=WAKE.matcher(s)).find()){
                double h=duration(m.group(2));if(h>0&&r.wakes.size()<5000)r.wakes.put(owner+" · "+m.group(1),h);
            }
        }
        if(r.hours<0&&r.drain<0&&r.users.isEmpty()&&r.components.isEmpty()&&r.wakes.isEmpty())throw new MissingStats();
        if(scale>0&&rawLevel>=0&&rawLevel<=scale)r.level=(int)Math.round(100.0*rawLevel/scale);
        return r;
    }
}
