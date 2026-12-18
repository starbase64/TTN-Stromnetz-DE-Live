package de.ttn.akkumonitor;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

final class HistoryCsv {
    // Limit each read so SQLite's cursor window never needs to hold the full history.
    static final String QUERY="SELECT t,level,ma,temp,mode,volts,charge,avg_ma,display,interactive,idle,saver,plugged FROM samples WHERE t>=? AND t<=? ORDER BY t LIMIT 2048";
    static long write(Context context,Uri target,long from,long until,boolean de)throws IOException{
        long count=0,next=from;
        try(Sampler.Log log=new Sampler.Log(context);
            OutputStream out=context.getContentResolver().openOutputStream(target,"wt")){
            if(out==null)throw new IOException("Cannot open destination");
            SQLiteDatabase db=log.getReadableDatabase();
            try(BufferedWriter writer=new BufferedWriter(new OutputStreamWriter(out,StandardCharsets.UTF_8),65536)){
                writer.write('\ufeff');
                String sep=de?";":",";
                writer.write(de?"Zeit_UTC;Akkustand_Prozent;Strom_mA;Temperatur_C;Modus;Spannung_V;Leistung_W;Restladung_mAh;Mittlerer_Strom_mA;Displayzustand;Interaktiv;Geraet_Doze;Energiesparen;Stromquelle_Code":
                    "Time_UTC,Level_percent,Current_mA,Temperature_C,Mode,Voltage_V,Power_W,Remaining_mAh,Average_current_mA,Display_state,Interactive,Device_idle,Power_save,Plug_type_code");
                writer.write("\r\n");
                while(next<=until){
                    int batch=0;
                    try(Cursor c=db.rawQuery(QUERY,new String[]{Long.toString(next),Long.toString(until)})){
                        while(c.moveToNext()){
                            long time=c.getLong(0);int mode=c.getInt(4);
                            writer.write(Instant.ofEpochMilli(time).toString());
                            for(int col=1;col<=3;col++){writer.write(sep);if(!c.isNull(col))writer.write(number(c.getDouble(col),de));}
                            writer.write(sep);writer.write(mode>0?(de?"Laden":"Charging"):mode<0?(de?"Entladen":"Discharging"):(de?"Neutral":"Neutral"));
                            writer.write(sep);if(!c.isNull(5))writer.write(number(c.getDouble(5),de));
                            writer.write(sep);if(!c.isNull(5)&&!c.isNull(2))writer.write(number(c.getDouble(5)*c.getDouble(2)/1000.0,de));
                            for(int col=6;col<=12;col++){
                                writer.write(sep);
                                if(!c.isNull(col))writer.write(col<8?number(c.getDouble(col),de):c.getString(col));
                            }
                            writer.write("\r\n");next=time+1;batch++;count++;
                        }
                    }
                    if(batch<2048)break;
                }
            }
        }
        return count;
    }
    static String number(double value,boolean de){
        String s=BigDecimal.valueOf(value).setScale(6,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        return de?s.replace('.',','):s;
    }
}
