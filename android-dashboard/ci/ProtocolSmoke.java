package io.robokks.dstpdashboard;
import java.io.*;
import java.net.*;
import java.util.*;
public class ProtocolSmoke {
 static int passed;
 static void eq(Object a,Object b){if(!Objects.equals(a,b))throw new AssertionError("expected "+a+" got "+b);passed++;}
 static void bad(Runnable r){try{r.run();}catch(IllegalArgumentException e){passed++;return;}throw new AssertionError("expected invalid binding");}
 static byte[] hex(String s){s=s.replace(" ","");byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(2*i,i*2+2),16);return b;}
 static byte[] push(String tag,int type,byte[] data){byte[] item=Dstp.str(tag);return Dstp.packet(new int[]{3,9,type},Dstp.le(4+item.length+data.length).putInt(6).put(item).put(data).array());}
 static byte[] array(String tag,int type,int count,byte[] data){byte[] item=Dstp.str(tag);int n=8+6+6+14+4+item.length+4+data.length;return Dstp.le(n).putInt(n).putShort((short)0x0801).putShort((short)3).putInt(6).putShort((short)0x0300).putInt(6).putShort((short)0x0900).putInt(14).putShort((short)0x0800).putShort((short)1).putInt(6).put((byte)(type>>8)).put((byte)type).putInt(6).put(item).putInt(count).put(data).array();}
 public static void main(String[] args)throws Exception{
  eq(true,Arrays.equals(hex("1c000000 01080200 06000000 0003 06000000 0003 01000000 03000000"),Dstp.hello(1)));
  byte[] open=Dstp.open("speed");eq(3,Dstp.wrap(open).getInt(open.length-4));
  eq(1.5,Binding.select(Dstp.decode(push("a",0x204,Dstp.le(8).putDouble(1.5).array())).value,-1,"Numeric"));
  eq("Run",Binding.select(Dstp.decode(push("b",9,Dstp.str("Run"))).value,-1,"Text"));
  eq(true,Binding.select(Dstp.decode(push("c",0x201,new byte[]{(byte)255,0})).value,-1,"LED"));
  Object dbl=Dstp.decode(array("d",0x204,2,Dstp.le(16).putDouble(1500).putDouble(320.5).array())).value;
  eq(1500.0,Binding.select(dbl,0,"Numeric"));eq(320.5,Binding.select(dbl,1,"Gauge"));eq(dbl,Binding.select(dbl,-1,"Array"));
  byte[] a=Dstp.str("A"),b=Dstp.str("B");
  Object strings=Dstp.decode(array("e",9,2,Dstp.le(a.length+b.length).put(a).put(b).array())).value;
  eq("B",Binding.select(strings,1,"Text"));
  Object bool=Dstp.decode(array("f",0x201,3,new byte[]{(byte)255,0,(byte)255,0})).value;
  eq(false,Binding.select(bool,1,"LED"));eq(true,Binding.select(bool,2,"LED"));
  bad(()->Binding.select(dbl,2,"Numeric"));bad(()->Binding.select(true,0,"LED"));bad(()->Binding.select(strings,0,"LED"));bad(()->Binding.select(bool,-1,"LED"));bad(()->Binding.select(Collections.emptyList(),0,"Text"));
  Dstp.Message captured=Dstp.decode(hex("58000000 01080300 06000000 0003 06000000 0009 0e000000 0008 0200 06000000 0003 06000000 0e000000 74797065735f6933326172723264 02000000 03000000 01000000 04000000 02000000 05000000 03000000 06000000"));
  eq(null,captured.error);eq(Arrays.asList(1,2,3,4,5,6),captured.value);
  eq(true,Arrays.equals(open,Dstp.readFrame(new ByteArrayInputStream(open){public synchronized int read(byte[] x,int o,int n){return super.read(x,o,Math.min(1,n));}})));
  try{Dstp.readFrame(new ByteArrayInputStream(hex("ffffff7f")));throw new AssertionError("oversized frame");}catch(IOException expected){passed++;}
  try(ServerSocket server=new ServerSocket(0)){
   Thread peer=new Thread(()->{try(Socket s=server.accept()){InputStream in=s.getInputStream();OutputStream out=s.getOutputStream();Dstp.readFrame(in);Dstp.readFrame(in);out.write(Dstp.hello(9));out.flush();
    for(String tag:Arrays.asList("speed","status")){byte[] o=Dstp.readFrame(in);if(Dstp.wrap(o).getInt(o.length-4)!=3)throw new IOException("Not mode 3");byte[] item=Dstp.str(tag);out.write(Dstp.packet(new int[]{3,9,3},Dstp.le(8+item.length).putInt(12).put(item).putInt(3).array()));out.write(tag.equals("speed")?array(tag,0x204,2,Dstp.le(16).putDouble(123.5).putDouble(7).array()):array(tag,0x201,2,new byte[]{(byte)255,0}));out.flush();}Thread.sleep(3000);}catch(Exception ignored){}});
   peer.setDaemon(true);peer.start();try(Session c=new Session()){c.start("127.0.0.1",server.getLocalPort(),new LinkedHashSet<>(Arrays.asList("speed","status")));long end=System.nanoTime()+2500000000L;while(c.samples.size()<2&&System.nanoTime()<end)Thread.sleep(20);eq(2,c.samples.size());eq(2,c.ack.size());eq(123.5,Binding.select(c.samples.get("speed").value,0,"Numeric"));eq(false,Binding.select(c.samples.get("status").value,1,"LED"));}
  }
  eq(135.0,DialScale.angle(0,0,3000));eq(270.0,DialScale.angle(1500,0,3000));eq(405.0,DialScale.angle(3000,0,3000));eq(135.0,DialScale.angle(-5,0,3000));eq(405.0,DialScale.angle(5000,0,3000));eq(270.0,DialScale.angle(0,-100,100));eq(true,DialScale.outside(5000,0,3000));eq(false,DialScale.outside(3000,0,3000));bad(()->DialScale.angle(0,10,10));
  eq(3,LayoutRules.clamp(0,3,12));eq(12,LayoutRules.clamp(14,3,12));eq(6,LayoutRules.minHeight("Gauge"));
  eq(Arrays.asList(true,false),Binding.select(Arrays.asList(true,false),-1,"Boolean matrix"));eq(Arrays.asList("A","B"),Binding.select(Arrays.asList("A","B"),-1,"Table"));bad(()->Binding.select(Arrays.asList(1,2,3),-1,"XY"));eq(Arrays.asList(1,2,3,4),Binding.select(Arrays.asList(1,2,3,4),-1,"XY"));
  Monitor mon=new Monitor();mon.evaluate("a","Speed",3100.0,0,3000);eq("HIGH",mon.active.get("a").state);mon.ackAll();eq(true,mon.active.get("a").ack);mon.evaluate("a","Speed",100.0,0,3000);eq(0,mon.active.size());eq("CLEARED",mon.events.get(mon.events.size()-1).state);mon.evaluate("b","Fault",null,0,1);eq("DATA UNAVAILABLE",mon.active.get("b").state);
  List<CsvLog.Channel> channels=CsvLog.parse("MotorData[0]\nStatus[1]\nTestInfo\nMotorData[0]");eq(3,channels.size());eq("MotorData",channels.get(0).tag);eq(0,channels.get(0).index);eq(-1,channels.get(2).index);eq(false,CsvLog.select(Arrays.asList(true,false),1));bad(()->CsvLog.select(Arrays.asList(1),2));bad(()->CsvLog.parse("Tag[-1]"));eq("\"a,b\"",CsvLog.field("a,b"));eq("\"'=1+1\"",CsvLog.field("=1+1"));eq("[1,true,\"A\"]",CsvLog.json(Arrays.asList(1,true,"A")));
  ByteArrayOutputStream csv=new ByteArrayOutputStream();CsvLog log=new CsvLog(csv,channels);eq(true,log.offer(Arrays.asList("2026-11-27T00:00:00Z",1500,"LIVE",false,"LIVE","Test 1","LIVE")));log.stop();long deadline=System.currentTimeMillis()+3000;while(!log.done&&System.currentTimeMillis()<deadline)Thread.sleep(10);eq(true,log.done);eq(null,log.error);eq(1L,log.written);eq(true,csv.toString("UTF-8").contains("MotorData[0]_Quality"));eq(true,csv.toString("UTF-8").contains("1500"));
  System.out.println("PASS: "+passed+" checks");
 }
}
