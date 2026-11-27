package io.robokks.dstpdashboard;
import java.io.*;
import java.net.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
public class NativeSmoke {
 static int passed;
 static void eq(Object a,Object b){if(!Objects.equals(a,b))throw new AssertionError("Expected "+a+" got "+b);passed++;}
 static void check(boolean b){eq(true,b);}
 static byte[] sized(byte[] b){return Logos.concat(Logos.ints(b.length+4),b);}
 static byte[] psp(int id,int kind,byte[] data){return Logos.concat(Logos.ints(id,data.length+4,kind),data);}
 static void handshake(InputStream in,OutputStream out)throws Exception{eq(0xe0,Logos.read(in).type);Logos.send(out,0xe1,new byte[0]);eq(0xdf,Logos.read(in).type);eq(0xe3,Logos.read(in).type);Logos.send(out,0xdf,new byte[0]);Logos.send(out,0xe4,Logos.ints(0));}
 interface Peer {void run(Socket s)throws Exception;}
 static Thread peer(ServerSocket server,Peer body,AtomicReference<Throwable> error){Thread t=new Thread(()->{try(Socket s=server.accept()){s.setSoTimeout(5000);body.run(s);}catch(Throwable e){error.set(e);}});t.setDaemon(true);t.start();return t;}
 static void waitSamples(Session c,int n)throws Exception{long end=System.nanoTime()+5000000000L;while(c.samples.size()<n&&System.nanoTime()<end)Thread.sleep(10);eq(n,c.samples.size());}
 public static void main(String[] args)throws Exception{
  byte[] f=Logos.encode(0x68,8,0x3ea,0x3ea,new byte[]{1,2,3});Logos.Frame fr=Logos.read(new ByteArrayInputStream(f));eq(0x68,fr.type);eq(8,fr.flags);check(Arrays.equals(new byte[]{1,2,3},fr.data));
  eq(1.25,Logos.pspValue(psp(1,3,Dstp.le(8).putDouble(1.25).array())));eq(true,Logos.pspValue(psp(1,2,new byte[]{1})));eq("Test",Logos.pspValue(psp(1,0x1005,Logos.string("Test"))));
  byte[] desc=StreamType.parse("a|DBL_ARRAY").td();byte[] variant=Logos.concat(Arrays.copyOfRange(desc,4,desc.length),Logos.ints(2),Dstp.le(16).putDouble(1).putDouble(2).array());eq(Arrays.asList(1.0,2.0),Logos.pspValue(psp(1,0x1013,sized(variant))));
  eq(2.0,StreamType.parse("a").decode(Dstp.wrap(Dstp.le(8).putDouble(2).array())));eq(Arrays.asList(1.0,2.0),StreamType.parse("a|DBL_ARRAY").decode(Dstp.wrap(sized(Dstp.le(16).putDouble(1).putDouble(2).array()))));eq("A",StreamType.parse("a|STRING").decode(Dstp.wrap(sized(Dstp.str("A")))));eq(true,StreamType.parse("a|BOOLEAN").decode(Dstp.wrap(sized(new byte[]{(byte)255,0}))));eq(Arrays.asList(true,false),StreamType.parse("a|BOOLEAN_ARRAY").decode(Dstp.wrap(sized(Logos.concat(Logos.ints(2),new byte[]{(byte)255,0})))));eq(Arrays.asList("A","B"),StreamType.parse("a|STRING_ARRAY").decode(Dstp.wrap(sized(Logos.concat(Logos.ints(2),Dstp.str("A"),Dstp.str("B"))))));
  byte[] listing=Logos.concat(Logos.string("rt"),Logos.string("NW_STREAMS"),Logos.string("NI"),Logos.string("1.1.0.0"),new byte[]{0,0,0,0,(byte)0xe6,0x40});eq(58944,Logos.listingPort(listing,"RT"));
  AtomicReference<Throwable> error=new AtomicReference<>();
  try(ServerSocket server=new ServerSocket(0);Session c=new Session()){Thread t=peer(server,s->{InputStream in=s.getInputStream();OutputStream out=s.getOutputStream();handshake(in,out);eq(0xe3,Logos.read(in).type);Logos.send(out,0xe4,Logos.ints(0));for(int id=1;id<=2;id++){Logos.Frame open=Logos.read(in);eq(1,open.type);eq(id,Dstp.wrap(open.data).getInt());}for(int id=1;id<=2;id++){Logos.send(out,0x65,Logos.ints(id,100+id));Logos.Frame sub=Logos.read(in);eq(2,sub.type);eq(id,Dstp.wrap(sub.data).getInt(4));Logos.send(out,0x68,8,0x3ea,0x3ea,psp(id,3,Dstp.le(8).putDouble(id*10).array()));}Thread.sleep(500);},error);c.start("127.0.0.1",server.getLocalPort(),new LinkedHashSet<>(Arrays.asList("Speed","Torque")),new NativeProtocols.Config(NativeProtocols.PSP,"Test","PC","","",""));waitSamples(c,2);eq(10.0,c.samples.get("Speed").value);eq(20.0,c.samples.get("Torque").value);eq(2,c.ack.size());t.join(2000);if(error.get()!=null)throw new AssertionError(error.get());}
  error.set(null);try(ServerSocket server=new ServerSocket(0);Session c=new Session()){Thread t=peer(server,s->{InputStream in=s.getInputStream();OutputStream out=s.getOutputStream();handshake(in,out);Logos.Frame open=Logos.read(in);eq(1,open.type);byte[] id=Arrays.copyOf(open.data,8);int h=Dstp.wrap(open.data).getInt(8);int ph=0x700001;Logos.send(out,2,Logos.concat(new byte[8],id,Logos.ints(ph,0,100)));eq(3,Logos.read(in).type);eq(5,Logos.read(in).type);Logos.send(out,6,Logos.concat(Logos.ints(ph,h,1),sized(Dstp.le(16).putDouble(12).putDouble(34).array())));eq(7,Logos.read(in).type);eq(8,Logos.read(in).type);Thread.sleep(500);},error);c.start("127.0.0.1",server.getLocalPort(),Collections.singleton("writer|DBL_ARRAY"),new NativeProtocols.Config(NativeProtocols.STREAM,"","","","",""));waitSamples(c,1);eq(Arrays.asList(12.0,34.0),c.samples.get("writer|DBL_ARRAY").value);check(c.ack.contains("writer|DBL_ARRAY"));t.join(2000);if(error.get()!=null)throw new AssertionError(error.get());}
  System.out.println("PASS: "+passed+" native protocol checks");
 }
}
