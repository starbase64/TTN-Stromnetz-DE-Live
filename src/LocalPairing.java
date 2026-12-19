package de.ttn.akkumonitor;

import android.content.Context;
import android.os.Build;
import android.sun.security.x509.*;
import java.math.BigInteger;
import java.net.*;
import java.security.*;
import java.security.cert.Certificate;
import java.util.Date;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ArrayBlockingQueue;
import io.github.muntashirakon.adb.android.AdbMdns;
import io.github.muntashirakon.adb.AbsAdbConnectionManager;
import io.github.muntashirakon.adb.AdbStream;

/** Single-use ADB identity. No credentials or pairing codes are persisted. */
final class LocalPairing extends AbsAdbConnectionManager {
    private final PrivateKey key;
    private final Certificate cert;

    LocalPairing() throws Exception {
        setApi(Build.VERSION.SDK_INT);
        setTimeout(12,TimeUnit.SECONDS);
        KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair=generator.generateKeyPair();
        key=pair.getPrivate();
        X500Name name=new X500Name("CN=TTN AkkuMonitor");
        X509CertInfo info=new X509CertInfo();
        info.set("version",new CertificateVersion(2));
        info.set("serialNumber",new CertificateSerialNumber(new BigInteger(96,new SecureRandom()).add(BigInteger.ONE)));
        info.set("algorithmID",new CertificateAlgorithmId(AlgorithmId.get("SHA256withRSA")));
        info.set("subject",new CertificateSubjectName(name));
        info.set("issuer",new CertificateIssuerName(name));
        info.set("key",new CertificateX509Key(pair.getPublic()));
        long now=System.currentTimeMillis();
        info.set("validity",new CertificateValidity(new Date(now-60000),new Date(now+86400000)));
        X509CertImpl signed=new X509CertImpl(info);
        signed.sign(key,"SHA256withRSA");
        cert=signed;
    }
    protected PrivateKey getPrivateKey(){return key;}
    protected Certificate getCertificate(){return cert;}
    protected String getDeviceName(){return "TTN AkkuMonitor";}

    static InetAddress localAddress(String input)throws Exception{
        if(!android.util.Patterns.IP_ADDRESS.matcher(input).matches())throw new IllegalArgumentException();
        InetAddress address=InetAddress.getByName(input);
        if(address.isAnyLocalAddress()||NetworkInterface.getByInetAddress(address)==null)throw new IllegalArgumentException();
        return address;
    }
    static int port(String input){
        int value=Integer.parseInt(input);
        if(value<1||value>65535)throw new IllegalArgumentException();
        return value;
    }
    void authorize(Context c,String host,int pairing,int connection,String code)throws Exception{
        if(!pair(host,pairing,code)||!connect(host,connection))throw new java.io.IOException();
        grantAndVerify(c);
    }

    private static InetSocketAddress discover(Context context,String type)throws Exception{
        ArrayBlockingQueue<InetSocketAddress> found=new ArrayBlockingQueue<>(1);
        AdbMdns search=new AdbMdns(context,type,(address,port)->{
            if(address==null||port<1||port>65535)return;
            try{
                if(!address.isAnyLocalAddress() && NetworkInterface.getByInetAddress(address)!=null)
                    found.offer(new InetSocketAddress(address,port));
            }catch(SocketException ignored){}
        });
        try{
            search.start();
            InetSocketAddress endpoint=found.poll(12,TimeUnit.SECONDS);
            if(endpoint==null)throw new java.io.IOException();
            return endpoint;
        }finally{search.stop();}
    }

    void authorizeAutomatically(Context c,String code)throws Exception{
        // Resolve sequentially: older Android NSD implementations allow only one
        // outstanding resolve, and pairing and connection use different endpoints.
        InetSocketAddress pairing=discover(c,AdbMdns.SERVICE_TYPE_TLS_PAIRING);
        if(!pair(pairing.getAddress().getHostAddress(),pairing.getPort(),code))throw new java.io.IOException();
        InetSocketAddress connection=discover(c,AdbMdns.SERVICE_TYPE_TLS_CONNECT);
        if(!connect(connection.getAddress().getHostAddress(),connection.getPort()))throw new java.io.IOException();
        grantAndVerify(c);
    }

    private void grantAndVerify(Context c)throws Exception{
        // This screen only grants the declared diagnostic permission to this app.
        try(AdbStream stream=openStream("shell:pm grant "+c.getPackageName()+" android.permission.DUMP")){
            long until=android.os.SystemClock.elapsedRealtime()+12000;
            while(!Standby.hasDump(c)&&android.os.SystemClock.elapsedRealtime()<until){
                Thread.sleep(150);
            }
            if(!Standby.hasDump(c))throw new java.io.IOException();
        }
    }
}
