package io.robokks.dstpdashboard;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
final class Logos {
 static final int CTX=0x3e9;
 static class Frame {final int type,flags,src,dst;final byte[] data;Frame(int t,int f,int s,int d,byte[] p){type=t;flags=f;src=s;dst=d;data=p;}}
 static byte[] bytes(String s){return s.getBytes(StandardCharsets.ISO_8859_1);}
 static byte[] hex(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(2*i,2*i+2),16);return b;}
 static byte[] ints(int... values){ByteBuffer b=Dstp.le(values.length*4);for(int v:values)b.putInt(v);return b.array();}
 static byte[] concat(byte[]... parts){int n=0;for(byte[] p:parts)n=Math.addExact(n,p.length);ByteBuffer b=ByteBuffer.allocate(n);for(byte[] p:parts)b.put(p);return b.array();}
 static byte[] string(String s){byte[] b=bytes(s);return concat(ints(b.length),b);}
 static byte[] encode(int t,int f,int s,int d,byte[] p){return ByteBuffer.allocate(14+p.length).put((byte)'C').put((byte)'7').putInt(p.length).putShort((short)f).put((byte)t).put((byte)1).putShort((short)s).putShort((short)d).put(p).array();}
 static Frame read(InputStream in)throws IOException{DataInputStream d=new DataInputStream(in);byte[] h=new byte[14];d.readFully(h);ByteBuffer b=ByteBuffer.wrap(h);if(b.get()!='C'||b.get()!='7')throw new IOException("Invalid C7 magic");int n=b.getInt();if(n<0||n>Dstp.MAX)throw new IOException("Invalid C7 size");int f=Short.toUnsignedInt(b.getShort()),t=Byte.toUnsignedInt(b.get());if(b.get()!=1)throw new IOException("C7 version");int src=Short.toUnsignedInt(b.getShort()),dst=Short.toUnsignedInt(b.getShort());byte[] p=new byte[n];d.readFully(p);return new Frame(t,f,src,dst,p);}
 static void send(OutputStream o,int t,int flags,int src,int dst,byte[] data)throws IOException{o.write(encode(t,flags,src,dst,data));o.flush();}
 static void send(OutputStream o,int t,byte[] data)throws IOException{send(o,t,0,CTX,CTX,data);}
 static Frame expect(InputStream in,int type)throws IOException{for(int i=0;i<64;i++){Frame f=read(in);if(f.type==type)return f;if(f.type!=0xdf||f.data.length!=0)throw new IOException("Expected "+Integer.toHexString(type)+", got "+Integer.toHexString(f.type));}throw new IOException("Too many keepalives");}
 static void ok(Frame f)throws IOException{if(f.data.length<4||Dstp.wrap(f.data).getInt()!=0)throw new IOException("NI service refused");}
 static void handshake(InputStream in,OutputStream out,int src,int dst,String service,byte[] tail)throws IOException{
  send(out,0xe0,0,src,0,new byte[0]);expect(in,0xe1);send(out,0xdf,1,src,dst,hex("d00700000a000000"));send(out,0xe3,0,src,dst,concat(string(service),tail));expect(in,0xdf);ok(expect(in,0xe4));
 }
 static Object pspValue(byte[] p){ByteBuffer b=Dstp.wrap(p);Dstp.skip(b,4);int n=b.getInt();if(n<4||n!=b.remaining())throw new IllegalArgumentException("Record length");int kind=b.getInt();switch(kind&65535){case 3:if(b.remaining()!=8)throw new IllegalArgumentException("Number length");return b.getDouble();case 2:if(b.remaining()<1)throw new IllegalArgumentException("Boolean length");return b.get()!=0;case 0x1005:int m=Dstp.bounded(b.getInt(),b.remaining());byte[] s=new byte[m];b.get(s);return new String(s,StandardCharsets.ISO_8859_1);case 0x100f:return Dstp.value(new Dstp.Type(0x405),b,0,false,new int[]{100000});case 0x1013:int len=b.getInt();if(len<6||len-4!=b.remaining())throw new IllegalArgumentException("Variant length");Dstp.Type t=Dstp.type(b,0);return Dstp.value(t,b,0,false,new int[]{100000});default:throw new IllegalArgumentException("Unsupported PSP encoding "+Integer.toHexString(kind));}}
 static int listingPort(byte[] data,String context)throws IOException{byte[] key=string("NW_STREAMS");String wanted=context.isEmpty()?"__NI_DEFAULT_STREAM_LISTENER_NAME__":context;Integer first=null;for(int i=4;i+key.length<=data.length;i++){boolean match=true;for(int k=0;k<key.length;k++)if(data[i+k]!=key[k]){match=false;break;}if(!match)continue;try{ByteBuffer b=Dstp.wrap(data);String name=null;for(int back=4;back<=259&&i-back>=0;back++){int j=i-back;if(b.getInt(j)==back-4){name=new String(data,j+4,back-4,StandardCharsets.ISO_8859_1);break;}}b.position(i+key.length);for(int k=0;k<2;k++)Dstp.skip(b,b.getInt());int p=b.position()+4;int port=Short.toUnsignedInt(ByteBuffer.wrap(data).getShort(p));if(port==0||name==null)continue;if(first==null)first=port;if(name.equalsIgnoreCase(wanted))return port;}catch(RuntimeException ignored){}}
 if(context.isEmpty()&&first!=null)return first;throw new IOException("Network Streams context not advertised: "+wanted);}
}
