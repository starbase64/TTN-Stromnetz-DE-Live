package de.ttn.akkumonitor;

import java.math.BigInteger;

final class ReleaseOrder {
    static int compare(String a,String b){
        String[] x=a.split("\\."),y=b.split("\\.");
        for(int i=0;i<Math.max(x.length,y.length);i++){
            BigInteger left=i<x.length?new BigInteger(x[i]):BigInteger.ZERO;
            BigInteger right=i<y.length?new BigInteger(y[i]):BigInteger.ZERO;
            int order=left.compareTo(right);
            if(order!=0)return order;
        }
        return 0;
    }
}