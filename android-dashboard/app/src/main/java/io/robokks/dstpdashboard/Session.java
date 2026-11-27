package io.robokks.dstpdashboard;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

final class Session implements AutoCloseable {
 static class Sample {final Object value;final String error;final long time;Sample(Object v,String e){value=v;error=e;time=System.nanoTime()/1000000;}}
 final Map<String,Sample> samples=new ConcurrentHashMap<>();
 final Set<String> ack=ConcurrentHashMap.newKeySet();
 volatile String status="Disconnected";volatile boolean running;volatile Socket socket;
 private Thread worker;
 synchronized void start(String host,int port,Set<String> items){start(host,port,items,new NativeProtocols.Config(NativeProtocols.DSTP,"","","","",""));}
 synchronized void start(String host,int port,Set<String> items,NativeProtocols.Config config){
  if(running)throw new IllegalStateException("Already started");running=true;
  worker=new Thread(()->loop(host,port,new LinkedHashSet<>(items),config),"dstp-reader");worker.start();
 }
 private void loop(String host,int port,Set<String> items,NativeProtocols.Config config){
  while(running){samples.clear();ack.clear();status="Connecting";
   try{if(config.protocol.equals(NativeProtocols.PSP)){NativeProtocols.psp(this,host,port,items,config);}else if(config.protocol.equals(NativeProtocols.STREAM)){NativeProtocols.streams(this,host,port,items,config);}else try(Socket s=new Socket()){
    socket=s;if(!running)break;s.connect(new InetSocketAddress(host,port),5000);s.setSoTimeout(5000);s.setTcpNoDelay(true);
    InputStream in=new BufferedInputStream(s.getInputStream());OutputStream out=s.getOutputStream();
    out.write(Dstp.hello(1));out.write(Dstp.hello(2));out.flush();
    if(Dstp.decode(Dstp.readFrame(in)).op!=9)throw new IOException("Hello rejected");
    for(String item:items)out.write(Dstp.open(item));out.flush();status="Subscribed / awaiting data";s.setSoTimeout(0);
    while(running){Dstp.Message m=Dstp.decode(Dstp.readFrame(in));
     if(!items.contains(m.item))continue;
     if(m.op==12)ack.add(m.item);
     if(m.op==51)samples.put(m.item,new Sample(null,"Access denied"));
     if(m.op==6)samples.put(m.item,new Sample(m.value,m.error));
     if(!ack.isEmpty())status="Connected ("+ack.size()+"/"+items.size()+")";
    }
   }}catch(Exception e){status="Retry: "+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());samples.clear();ack.clear();}
   finally{socket=null;}
   if(running)try{Thread.sleep(2000);}catch(InterruptedException e){break;}
  }status="Disconnected";samples.clear();ack.clear();
 }
 public synchronized void close(){running=false;Socket s=socket;if(s!=null)try{s.close();}catch(IOException ignored){}if(worker!=null)worker.interrupt();}
}
