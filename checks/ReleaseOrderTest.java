package de.ttn.akkumonitor;
import java.util.Collections;
import java.util.Arrays;
public class ReleaseOrderTest {
    public static void main(String[] args){
        for(String[] versions:new String[][]{{"1.9","1.14","1.16","1.15","1.10"},{"1.16","1.15","1.9","1.14"}}){
            String latest=Collections.max(Arrays.asList(versions),ReleaseOrder::compare);
            if(!latest.equals("1.16")||ReleaseOrder.compare("1.9","1.14")>=0)throw new AssertionError(latest);
        }
    }
}