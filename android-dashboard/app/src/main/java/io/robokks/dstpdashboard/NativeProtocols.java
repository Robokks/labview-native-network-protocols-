package io.robokks.dstpdashboard;
import java.io.*;
import java.net.*;
import java.nio.*;
import java.util.*;
final class NativeProtocols {
 static final String DSTP="DataSocket",PSP="Shared Variables",STREAM="Network Streams";
 static class Config{final String protocol,library,machine,context,localContext,urlHost;Config(String p,String l,String m,String c,String lc,String h){protocol=p;library=l;machine=m;context=c;localContext=lc;urlHost=h;}}
 static Socket connect(Session owner,String host,int port,int timeout)throws IOException{Socket s=new Socket();owner.socket=s;try{if(!owner.running)throw new IOException("Stopped");s.connect(new InetSocketAddress(host,port),timeout);s.setSoTimeout(timeout);s.setTcpNoDelay(true);return s;}catch(IOException e){s.close();throw e;}}
 static void psp(Session owner,String host,int port,Set<String> items,Config cfg)throws IOException{
  IOException last=null;for(int p=port==0?59110:port;p<=(port==0?59120:port)&&owner.running;p++){try(Socket s=connect(owner,host,p,port==0?1800:5000)){InputStream in=new BufferedInputStream(s.getInputStream());OutputStream out=s.getOutputStream();Logos.handshake(in,out,0x42a,0x3eb,cfg.library+"/PROCESS",Logos.hex("e90301"));Logos.send(out,0xe3,1,0x42a,0x3eb,Logos.concat(Logos.string("TaggerCtrlEnv/CONTROLENV_REALTIME"),Logos.hex("ea03021c0000002900000008000000284e6f626f6479296461164f65006300")));Logos.ok(Logos.expect(in,0xe4));
  owner.status="PSP connected : "+p;Map<Integer,String> keys=new LinkedHashMap<>();int id=0;String machine=cfg.machine.isEmpty()?host.toUpperCase(Locale.ROOT):cfg.machine;
  for(String tag:items){keys.put(++id,tag);String path="\\\\"+machine+"\\"+cfg.library+"\\"+tag;Logos.send(out,1,0,0x3ea,0x3ea,Logos.concat(Logos.ints(id),Logos.string(path),Logos.hex("0c0000000000")));}
  s.setSoTimeout(0);while(owner.running){Logos.Frame f=Logos.read(in);if(f.data.length<4)continue;ByteBuffer b=Dstp.wrap(f.data);int k=b.getInt();String tag=keys.get(k);if(tag==null)continue;if(f.type==0x65&&b.remaining()>=4){int handle=b.getInt();Logos.send(out,2,0,0x3ea,0x3ea,Dstp.le(10).putInt(handle).putInt(k).putShort((short)0x84).array());owner.ack.add(tag);}else if(f.type==0x68&&f.flags==8){try{owner.samples.put(tag,new Session.Sample(Logos.pspValue(f.data),null));}catch(RuntimeException e){owner.samples.put(tag,new Session.Sample(null,e.getMessage()));}}else if(f.type==0x6a){owner.ack.remove(tag);owner.samples.put(tag,new Session.Sample(null,"Variable closed"));}owner.status="PSP ("+owner.ack.size()+"/"+items.size()+") : "+p;}return;
  }catch(IOException e){last=e;if(!owner.ack.isEmpty())throw e;}}
  throw last!=null?last:new IOException("No Shared Variable Engine");
 }
 static int locate(Session owner,String host,String context)throws IOException{try(Socket s=connect(owner,host,2343,5000)){InputStream in=new BufferedInputStream(s.getInputStream());OutputStream out=s.getOutputStream();Logos.handshake(in,out,0x3f8,0x3f0,"LogosClassifieds/CLASSADS",Logos.hex("e90301"));Logos.send(out,0xdd,Logos.hex("fd020304"));Logos.send(out,0xdd,Logos.hex("1800"));for(int i=0;i<64;i++){Logos.Frame f=Logos.read(in);try{return Logos.listingPort(f.data,context);}catch(IOException ignored){}}throw new IOException("No locator entry");}}
 static class Link{final String key;final StreamType type;final int handle;final byte[] id=new byte[8];byte[] peer;int peerHandle;Link(String key,StreamType type,int handle){this.key=key;this.type=type;this.handle=handle;new java.security.SecureRandom().nextBytes(id);}byte[] handles(){return Logos.ints(handle,peerHandle);}}
 static String url(String host,String context,String endpoint){if(endpoint.startsWith("ni.dex://"))return endpoint;return "ni.dex://"+host+(context.isEmpty()?"":":"+context)+"/"+(endpoint.startsWith("/")?endpoint.substring(1):endpoint);}
 static void streams(Session owner,String host,int port,Set<String> items,Config cfg)throws IOException{
  int p=port==0?locate(owner,host,cfg.context):port;try(Socket s=connect(owner,host,p,5000)){InputStream in=new BufferedInputStream(s.getInputStream());OutputStream out=s.getOutputStream();String service=(cfg.context.isEmpty()?"__NI_DEFAULT_STREAM_LISTENER_NAME__":cfg.context.toLowerCase(Locale.ROOT))+"/NW_STREAMS";Logos.handshake(in,out,0x3f9,0x3fa,service,Logos.hex("e90302"));
   Map<Integer,Link> byHandle=new LinkedHashMap<>();Map<String,Link> byId=new HashMap<>();Set<String> endpoints=new HashSet<>();int count=0;String h=cfg.urlHost.isEmpty()?host:cfg.urlHost;String lc=cfg.localContext.isEmpty()?cfg.context:cfg.localContext;
   for(String key:items){try{StreamType t=StreamType.parse(key);if(!endpoints.add(t.endpoint))throw new IllegalArgumentException("Use one type per stream endpoint");Link l=new Link(key,t,0x600001+count++);byHandle.put(l.handle,l);byId.put(Arrays.toString(l.id),l);String remote=url(h,cfg.context,t.endpoint),local=url(h,lc,"AndroidReader_"+Integer.toHexString(l.handle));Logos.send(out,1,Logos.concat(l.id,Logos.ints(l.handle),Logos.string(remote),Logos.string(local),t.tail(100)));}catch(IllegalArgumentException e){owner.samples.put(key,new Session.Sample(null,e.getMessage()));}}
   if(byHandle.isEmpty())throw new IOException("No valid stream endpoints");owner.status="Streams awaiting links : "+p;s.setSoTimeout(0);
   while(owner.running){Logos.Frame f=Logos.read(in);byte[] d=f.data;ByteBuffer b=Dstp.wrap(d);Link l=null;
    if(f.type==2&&d.length>=28){l=byId.get(Arrays.toString(Arrays.copyOfRange(d,8,16)));if(l==null)continue;l.peer=Arrays.copyOfRange(d,0,8);l.peerHandle=b.getInt(16);int buffer=b.getInt(24);if(buffer<1||buffer>100000)throw new IOException("Invalid stream buffer");Logos.send(out,3,Logos.concat(l.id,l.handles(),new byte[]{1}));Logos.send(out,5,Logos.concat(l.id,l.handles(),Logos.ints(buffer,0)));owner.ack.add(l.key);}
    else if(f.type==9&&d.length>=16){l=byId.get(Arrays.toString(Arrays.copyOfRange(d,0,8)));if(l!=null)owner.samples.put(l.key,new Session.Sample(null,"Link refused: "+b.getInt(12)));}
    else if(f.type==6&&d.length>=12){l=byHandle.get(b.getInt(4));if(l==null||l.peer==null||b.getInt(0)!=l.peerHandle)continue;int n=b.getInt(8);if(n<1||n>65536)throw new IOException("Invalid element count");Logos.send(out,7,Logos.concat(l.handles(),Logos.ints(n)));b.position(12);try{Object latest=null;for(int i=0;i<n;i++)latest=l.type.decode(b);if(b.hasRemaining())throw new IllegalArgumentException("Trailing frame data");owner.samples.put(l.key,new Session.Sample(latest,null));}catch(RuntimeException e){owner.samples.put(l.key,new Session.Sample(null,e.getMessage()));}Logos.send(out,8,Logos.concat(l.handles(),Logos.ints(n)));}
    else if(f.type==10&&d.length>=12){l=byId.get(Arrays.toString(Arrays.copyOfRange(d,0,8)));if(l!=null){Logos.send(out,11,Arrays.copyOf(d,12));owner.ack.remove(l.key);owner.samples.put(l.key,new Session.Sample(null,"Writer closed"));throw new IOException("Stream closed");}}
    owner.status="Streams ("+owner.ack.size()+"/"+items.size()+") : "+p;
   }
  }
 }
}
