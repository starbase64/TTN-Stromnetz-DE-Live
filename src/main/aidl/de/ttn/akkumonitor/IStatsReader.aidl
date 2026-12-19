package de.ttn.akkumonitor;
import android.os.ParcelFileDescriptor;
interface IStatsReader {
    void destroy() = 16777114;
    boolean snapshot(in ParcelFileDescriptor output) = 1;
}
