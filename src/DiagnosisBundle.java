package de.ttn.akkumonitor;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.util.zip.*;

final class DiagnosisBundle {
    static void write(Context c,Uri target,boolean de)throws Exception{
        File csv=File.createTempFile("diagnosis-", ".csv",c.getCacheDir());
        try(OutputStream out=c.getContentResolver().openOutputStream(target,"wt")){
            if(out==null)throw new IOException();
            try(ZipOutputStream zip=new ZipOutputStream(out)){
                synchronized(Standby.ARCHIVE){
                    try(ZipInputStream saved=new ZipInputStream(new FileInputStream(Standby.archive(c)))){
                        ZipEntry e;byte[] buffer=new byte[16384];
                        while((e=saved.getNextEntry())!=null){
                            zip.putNextEntry(new ZipEntry(e.getName()));int n;
                            while((n=saved.read(buffer))!=-1)zip.write(buffer,0,n);
                            zip.closeEntry();
                        }
                    }
                }
                EventLog.get(c).export(Uri.fromFile(csv));Standby.add(zip,"events.csv",csv);
                HistoryCsv.write(c,Uri.fromFile(csv),0,System.currentTimeMillis(),de);Standby.add(zip,"history.csv",csv);
            }
        }finally{csv.delete();}
    }
}
