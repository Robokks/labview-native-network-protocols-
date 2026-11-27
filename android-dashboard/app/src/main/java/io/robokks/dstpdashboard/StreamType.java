package io.robokks.dstpdashboard;
import java.nio.*;
import java.util.*;
final class StreamType {
 static final String[] NAMES={"DBL","STRING","BOOLEAN","DBL_ARRAY","STRING_ARRAY","BOOLEAN_ARRAY","I32","I32_ARRAY","SGL","SGL_ARRAY","VARIANT"};
 final String endpoint;final int code;final boolean array,fixed;final int width;
 StreamType(String endpoint,int code,boolean array,int width,boolean fixed){this.endpoint=endpoint;this.code=code;this.array=array;this.width=width;this.fixed=fixed;}
 static StreamType parse(String spec){int p=spec.lastIndexOf('|');String ep=p<0?spec:spec.substring(0,p);String name=p<0?"DBL":spec.substring(p+1).toUpperCase(Locale.ROOT);boolean a=name.endsWith("_ARRAY");String t=a?name.substring(0,name.length()-6):name;int c,w;switch(t){case "DBL":c=0x204;w=8;break;case "I32":c=3;w=4;break;case "SGL":c=0x203;w=4;break;case "STRING":c=9;w=0;break;case "BOOLEAN":c=0x201;w=0;break;case "VARIANT":c=0x209;w=0;break;default:throw new IllegalArgumentException("Unknown stream type: "+name);}if(ep.trim().isEmpty()||ep.contains("|")||(a&&c==0x209))throw new IllegalArgumentException("Invalid stream endpoint/type");return new StreamType(ep,c,a,w,w>0);}
 byte[] td(){byte[] scalar=Dstp.le(6).putInt(6).put((byte)(code>>8)).put((byte)code).array();return array?Dstp.le(14).putInt(14).putShort((short)0x0800).putShort((short)1).put(scalar).array():scalar;}
 byte[] tail(int buffer){byte[] td=td();return Logos.concat(Logos.ints(td.length),td,Logos.ints(buffer,buffer,1),fixed?Logos.hex("030132029603af"):Logos.hex("010132"));}
 Object decode(ByteBuffer b){if(fixed&&!array)return Dstp.value(new Dstp.Type(code),b,0,false,new int[]{100000});int len=b.getInt();if(len<4)throw new IllegalArgumentException("Element length");ByteBuffer p=Dstp.sub(b,len-4);Object v;
 if(array&&fixed){if(p.remaining()%width!=0)throw new IllegalArgumentException("Numeric array length");int count=Dstp.bounded(p.remaining()/width,65536);List<Object> out=new ArrayList<>(count);for(int i=0;i<count;i++)out.add(Dstp.value(new Dstp.Type(code),p,0,false,new int[]{1}));v=out;}
 else{Dstp.Type t=new Dstp.Type(code);if(array){t=new Dstp.Type(Dstp.ARRAY);t.dim=1;t.kids.add(new Dstp.Type(code));}v=Dstp.value(t,p,0,false,new int[]{100000});}
 if(p.hasRemaining())throw new IllegalArgumentException("Trailing stream data");return v;}
}
