package de.ttn.akkumonitor;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

final class StandbyStats {
    String epoch;
    double discharge=Double.NaN, ambient=Double.NaN;
    long awake=-1;
    final Map<String,Long> locks=new HashMap<>();
    private static final Pattern DURATION=Pattern.compile("(\\d+)\\s*(ms|h|m|s)\\b");
    static long millis(String s){
        Matcher m=DURATION.matcher(s); long sum=0;boolean found=false;
        while(m.find()){found=true;String unit=m.group(2);sum+=Long.parseLong(m.group(1))*(unit.equals("h")?3600000:unit.equals("m")?60000:unit.equals("s")?1000:1);}
        return found?sum:-1;
    }
    static StandbyStats read(File f)throws IOException{
        StandbyStats s=new StandbyStats();boolean locks=false,global=false;
        Pattern lock=Pattern.compile("Wake lock (\\S+ .+?): (.+?) \\(.*");
        try(BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(f),StandardCharsets.UTF_8))){
            String line;while((line=r.readLine())!=null){
                String t=line.trim();
                if(t.startsWith("Start clock time:"))s.epoch=t.substring(t.indexOf(':')+1).trim();
                if(t.startsWith("Time on battery screen off:") && t.contains("realtime,"))s.awake=millis(t.substring(t.indexOf("realtime,")+9));
                if(t.startsWith("Screen off discharge:"))s.discharge=number(t);
                if(t.equals("Global"))global=true;
                if(t.startsWith("(")||t.startsWith("UID "))global=false;
                if(global && t.startsWith("ambient_display:"))s.ambient=number(t);
                if(locks && !t.startsWith("Wake lock "))locks=false;
                if(locks){Matcher m=lock.matcher(t);if(m.matches()){long ms=millis(m.group(2));if(ms>=0)s.locks.put(m.group(1),ms);}}
                if(t.equals("All partial wake locks:"))locks=true;
            }
        }
        if(s.epoch==null || s.awake<0)throw new IOException("Incomplete battery statistics");
        return s;
    }
    static double number(String text){
        Matcher m=Pattern.compile(":\\s*([0-9]+(?:[.,][0-9]+)?)").matcher(text);
        return m.find()?Double.parseDouble(m.group(1).replace(',','.')):Double.NaN;
    }
    static String summary(StandbyStats a,StandbyStats b,long start,long end,boolean de)throws IOException{
        if(!a.epoch.equals(b.epoch)||b.awake<a.awake||b.discharge<a.discharge||end<=start)throw new IOException("Counters reset");
        Locale loc=de?Locale.GERMANY:Locale.US;
        StringBuilder text=new StringBuilder(Instant.ofEpochMilli(start)+" – "+Instant.ofEpochMilli(end)+" (UTC)\n");
        text.append(String.format(loc,de?"Display aus: %.1f Min. Davon war das System %.1f Min. wach.":"Screen off: %.1f min. The system was awake for %.1f min.",(end-start)/60000d,(b.awake-a.awake)/60000d));
        if(Double.isFinite(b.discharge-a.discharge))text.append(String.format(loc,de?"\nDer Akku hat in dieser Zeit %.1f mAh abgegeben.":"\nThe battery supplied %.1f mAh during this time.",b.discharge-a.discharge));
        if(b.ambient>=a.ambient)text.append(String.format(loc,de?"\nAndroid schätzt den Anteil des Always-on-Displays auf %.1f mAh.":"\nAndroid estimates %.1f mAh for the always-on display.",b.ambient-a.ambient));
        List<Map.Entry<String,Long>> delta=new ArrayList<>();
        for(Map.Entry<String,Long> item:b.locks.entrySet()){
            long diff=item.getValue()-a.locks.getOrDefault(item.getKey(),0L);
            if(diff>0)delta.add(new AbstractMap.SimpleEntry<>(item.getKey(),diff));
        }
        delta.sort((x,y)->Long.compare(y.getValue(),x.getValue()));
        if(!delta.isEmpty()){
            text.append(de?"\nDiese Dienste haben das Einschlafen zeitweise verhindert:":"\nThese services temporarily kept the device awake:");
            for(int i=0;i<Math.min(3,delta.size());i++)text.append(String.format(loc,"\n• %s · %.1f min",delta.get(i).getKey(),delta.get(i).getValue()/60000d));
            text.append(de?"\nDie Zeiten können sich überschneiden. Daraus lässt sich der Stromverbrauch einer einzelnen App nicht berechnen.":"\nTimes may overlap. They do not measure an individual app’s energy use.");
        }
        return text.toString();
    }
}
