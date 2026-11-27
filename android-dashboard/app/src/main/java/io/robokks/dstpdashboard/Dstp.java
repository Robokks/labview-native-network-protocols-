package io.robokks.dstpdashboard;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Dstp {
 static final int MAX=4194304, I32=3, STR=9, CLUSTER=0x108, ARRAY=8;
 static ByteBuffer le(int n){return ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN);}
 static ByteBuffer wrap(byte[] a){return ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN);}
 static byte[] str(String s){
  if(!StandardCharsets.ISO_8859_1.newEncoder().canEncode(s))throw new IllegalArgumentException("Item must be Latin-1");
  byte[] a=s.getBytes(StandardCharsets.ISO_8859_1);return le(4+a.length+(a.length&1)).putInt(a.length).put(a).array();
 }
 static byte[] packet(int[] types,byte[] data){
  int n=8+6*types.length+data.length;ByteBuffer b=le(n);
  b.putInt(n).put((byte)1).put((byte)8).putShort((short)types.length);
  for(int t:types)b.putInt(6).put((byte)(t>>8)).put((byte)t);
  return b.put(data).array();
 }
 static byte[] hello(int op){return packet(new int[]{I32,I32},le(8).putInt(op).putInt(3).array());}
 static byte[] open(String item){byte[] a=str(item);return packet(new int[]{I32,STR,I32},le(8+a.length).putInt(4).put(a).putInt(3).array());}
 static byte[] readFrame(InputStream in)throws IOException{
  DataInputStream d=new DataInputStream(in);byte[] h=new byte[4];d.readFully(h);
  int n=wrap(h).getInt();if(n<8||n>MAX)throw new IOException("Invalid frame length "+n);
  byte[] a=new byte[n];System.arraycopy(h,0,a,0,4);d.readFully(a,4,n-4);return a;
 }
 static int bounded(int n,int max){if(n<0||n>max)throw new IllegalArgumentException("Invalid length");return n;}
 static int code(ByteBuffer b){return (Byte.toUnsignedInt(b.get())<<8)|Byte.toUnsignedInt(b.get());}
 static void skip(ByteBuffer b,int n){bounded(n,b.remaining());b.position(b.position()+n);}
 static ByteBuffer sub(ByteBuffer b,int n){bounded(n,b.remaining());ByteBuffer s=b.slice().order(ByteOrder.LITTLE_ENDIAN);s.limit(n);skip(b,n);return s;}
 static String string(ByteBuffer b){int n=bounded(b.getInt(),b.remaining());byte[] a=new byte[n];b.get(a);skip(b,n&1);return new String(a,StandardCharsets.ISO_8859_1);}
 static class Type {int c,dim;boolean attr;List<Type> kids=new ArrayList<>();Type(int c){this.c=c;}}
 static Type type(ByteBuffer b,int depth){
  if(depth>12)throw new IllegalArgumentException("Nesting");int c=code(b);boolean attr=false;
  while(c==0x240){int n=b.getInt();if(n<4)throw new IllegalArgumentException("Attribute length");skip(b,n-4);attr=true;c=code(b);}
  Type t=new Type(c);t.attr=attr;
  if(c==ARRAY||c==CLUSTER){int n=Short.toUnsignedInt(b.getShort());
   if(c==ARRAY){t.dim=bounded(n,8);if(n==0)throw new IllegalArgumentException("Zero dimensions");n=1;}else bounded(n,256);
   for(int i=0;i<n;i++){int len=b.getInt();if(len<6)throw new IllegalArgumentException("Descriptor");ByteBuffer s=sub(b,len-4);t.kids.add(type(s,depth+1));if(s.hasRemaining())throw new IllegalArgumentException("Descriptor trailing bytes");}
  }return t;
 }
 static Object value(Type t,ByteBuffer b,int depth,boolean packed,int[] budget){
  if(depth>12||--budget[0]<0)throw new IllegalArgumentException("Value budget");
  switch(t.c){
   case 1:{byte v=b.get();if(!packed)skip(b,1);return v;}
   case 0x101:{int v=Byte.toUnsignedInt(b.get());if(!packed)skip(b,1);return v;}
   case 0x201:{boolean v=b.get()!=0;if(!packed)skip(b,1);return v;}
   case 2:return b.getShort();
   case 0x102:return Short.toUnsignedInt(b.getShort());
   case I32:return b.getInt();
   case 0x103:return Integer.toUnsignedLong(b.getInt());
   case 4:return b.getLong();
   case 0x104:return new java.math.BigInteger(Long.toUnsignedString(b.getLong()));
   case 0x203:return b.getFloat();
   case 0x204:return b.getDouble();
   case STR:return string(b);
   case 0x405:{long f=b.getLong(),s=b.getLong();return s-2082844800.0+Double.parseDouble(Long.toUnsignedString(f))/18446744073709551616.0;}
   case CLUSTER:{List<Object>a=new ArrayList<>();for(Type k:t.kids)a.add(value(k,b,depth+1,false,budget));if(t.attr&&t.kids.size()==5&&t.kids.get(0).c==0x405&&t.kids.get(2).c==ARRAY&&t.kids.get(4).c==0x209)return a.get(2);return a;}
   case ARRAY:{int n=1;int[] dims=new int[t.dim];for(int i=0;i<dims.length;i++){dims[i]=bounded(b.getInt(),65536);n=bounded(Math.multiplyExact(n,dims[i]),65536);}
    Type e=t.kids.get(0);boolean p=e.c==1||e.c==0x101||e.c==0x201;List<Object>a=new ArrayList<>(n);
    for(int i=0;i<n;i++)a.add(value(e,b,depth+1,p,budget));if(p)skip(b,n&1);
    if(dims.length==1)return a;
    List<Object> out=new ArrayList<>(n);for(int i=0;i<n;i++){int rest=i,idx=0,stride=1;int[] pos=new int[dims.length];for(int j=dims.length-1;j>=0;j--){pos[j]=rest%dims[j];rest/=dims[j];}for(int j=0;j<dims.length;j++){idx+=pos[j]*stride;stride*=dims[j];}out.add(a.get(idx));}return out;
   }
   case 0x209:{int n=b.getInt();if(n<6)throw new IllegalArgumentException("Variant");ByteBuffer s=sub(b,n-4);Type inner=type(s,depth+1);if(inner.c==0x503)return null;return value(inner,s,depth+1,false,budget);}
   default:throw new IllegalArgumentException(String.format("Unsupported type %04x",t.c));
  }
 }
 static class Message {final int op;final String item;final Object value;final String error;Message(int o,String i,Object v,String e){op=o;item=i;value=v;error=e;}}
 static Message decode(byte[] a){
  ByteBuffer b=wrap(a);if(b.getInt()!=a.length||code(b)!=CLUSTER)throw new IllegalArgumentException("Not DSTP cluster");
  int n=bounded(Short.toUnsignedInt(b.getShort()),256);if(n==0)throw new IllegalArgumentException("Empty cluster");
  ByteBuffer[] fields=new ByteBuffer[n];for(int i=0;i<n;i++){int len=b.getInt();if(len<6)throw new IllegalArgumentException("Field length");fields[i]=sub(b,len-4);}
  if(code(fields[0])!=I32)throw new IllegalArgumentException("Missing opcode");int op=b.getInt();String item="";
  if(op==6||op==12||op==51||op==56){if(n<2||code(fields[1])!=STR)throw new IllegalArgumentException("Missing item");item=string(b);}
  if(op==6){try{if(n!=3)throw new IllegalArgumentException("Value field");Object v=value(type(fields[2],0),b,0,false,new int[]{100000});if(b.hasRemaining())throw new IllegalArgumentException("Trailing data");return new Message(op,item,v,null);}catch(RuntimeException e){return new Message(op,item,null,e.toString());}}
  if(op==9){if(n!=2||code(fields[1])!=I32||b.getInt()!=3)throw new IllegalArgumentException("Version mismatch");}
  return new Message(op,item,null,null);
 }
}
