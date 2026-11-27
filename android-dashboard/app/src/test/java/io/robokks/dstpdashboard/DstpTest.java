package io.robokks.dstpdashboard;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.net.*;
import java.util.*;
public class DstpTest {
 static byte[] hex(String s){s=s.replace(" ","");byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(2*i,2*i+2),16);return b;}
 @Test public void hello(){assertArrayEquals(hex("1c000000 01080200 06000000 0003 06000000 0003 01000000 03000000"),Dstp.hello(1));}
 @Test public void readOnly(){byte[] b=Dstp.open("wave1");assertEquals(3,Dstp.wrap(b).getInt(b.length-4));assertEquals(b.length,Dstp.wrap(b).getInt());}
 @Test public void array2dCapture(){Dstp.Message m=Dstp.decode(hex("58000000 01080300 06000000 0003 06000000 0009 0e000000 0008 0200 06000000 0003 06000000 0e000000 74797065735f6933326172723264 02000000 03000000 01000000 04000000 02000000 05000000 03000000 06000000"));assertEquals("types_i32arr2d",m.item);assertNull(m.error);assertEquals(Arrays.asList(1,2,3,4,5,6),m.value);}
 @Test public void attrCapture(){Dstp.Message m=Dstp.decode(hex("56000000 01080300 06000000 0003 06000000 0009 24000000 0240 1c000000 0340 0e000000 0009 04000000 756e6974 0009 01000000 5600 0204 06000000 0d000000 74797065735f76617261747472 00 000000000000 0440"));assertNull(m.error);assertEquals(2.5,(Double)m.value,0);}
 @Test(expected=IOException.class) public void excessiveFrame()throws Exception{Dstp.readFrame(new ByteArrayInputStream(hex("ffffff7f")));}
 @Test public void partialRead()throws Exception{byte[] a=Dstp.hello(9);InputStream in=new ByteArrayInputStream(a){@Override public synchronized int read(byte[] b,int off,int len){return super.read(b,off,Math.min(1,len));}};assertArrayEquals(a,Dstp.readFrame(in));}
 @Test public void fakeServer()throws Exception{
  try(ServerSocket server=new ServerSocket(0)){
   Thread peer=new Thread(()->{try(Socket s=server.accept()){InputStream in=s.getInputStream();OutputStream out=s.getOutputStream();Dstp.readFrame(in);Dstp.readFrame(in);out.write(Dstp.hello(9));byte[] open=Dstp.readFrame(in);if(Dstp.wrap(open).getInt(open.length-4)!=3)return;byte[] item=Dstp.str("speed");out.write(Dstp.packet(new int[]{3,9,3},Dstp.le(8+item.length).putInt(12).put(item).putInt(3).array()));out.write(Dstp.packet(new int[]{3,9,0x204},Dstp.le(12+item.length).putInt(6).put(item).putDouble(123.5).array()));out.flush();Thread.sleep(3000);}catch(Exception ignored){}});
   peer.setDaemon(true);peer.start();try(Session client=new Session()){client.start("127.0.0.1",server.getLocalPort(),Collections.singleton("speed"));long end=System.currentTimeMillis()+2500;while(!client.samples.containsKey("speed")&&System.currentTimeMillis()<end)Thread.sleep(20);assertTrue(client.ack.contains("speed"));assertNotNull(client.samples.get("speed"));assertEquals(123.5,(Double)client.samples.get("speed").value,0);}
  }
 }
}
