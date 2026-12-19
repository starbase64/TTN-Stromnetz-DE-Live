package de.ttn.akkumonitor;

import android.os.ParcelFileDescriptor;
import java.io.*;
import java.util.concurrent.TimeUnit;

/** Shizuku user service. The only supported operation is a read-only battery dump. */
public class StatsReader extends IStatsReader.Stub {
    public void destroy(){ System.exit(0); }
    public boolean snapshot(ParcelFileDescriptor output){
        Process process = null;
        try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(output)) {
            process = new ProcessBuilder("/system/bin/dumpsys", "-t", "15", "batterystats", "--charged")
                .redirectErrorStream(true).start();
            try(InputStream in = process.getInputStream()){
                byte[] buffer = new byte[16384];
                int n;
                while((n=in.read(buffer))!=-1) out.write(buffer,0,n);
            }
            return process.waitFor(2, TimeUnit.SECONDS) && process.exitValue()==0;
        } catch(Exception e){return false;}
        finally {if(process!=null)process.destroy();}
    }
}
