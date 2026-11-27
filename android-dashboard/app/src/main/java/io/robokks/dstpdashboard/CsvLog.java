package io.robokks.dstpdashboard;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
final class CsvLog {
 static final class Channel {final String tag;final int index;Channel(String t,int i){tag=t;index=i;}String name(){return tag+(index>=0?"["+index+"]":"");}}
 static List<Channel> parse(String spec){LinkedHashMap<String,Channel> out=new LinkedHashMap<>();Pattern p=Pattern.compile("^(.+)\\[([0-9]+)\\]$");for(String raw:spec.split("\\r?\\n")){String s=raw.trim();if(s.isEmpty())continue;Matcher m=p.matcher(s);String tag=s;int ix=-1;if(m.matches()){tag=m.group(1);ix=Integer.parseInt(m.group(2));if(ix>65535)throw new IllegalArgumentException("Index too large");}else if(s.endsWith("]"))throw new IllegalArgumentException("Invalid index");if(tag.length()>512||tag.isEmpty())throw new IllegalArgumentException("Tag");Channel c=new Channel(tag,ix);out.put(c.name(),c);if(out.size()>300)throw new IllegalArgumentException("Maximum 300 channels");}if(out.isEmpty())throw new IllegalArgumentException("Select channels");return new ArrayList<>(out.values());}
 static Object select(Object v,int index){if(index<0)return v;if(!(v instanceof List)||index>=((List<?>)v).size())throw new IllegalArgumentException("Invalid index");return ((List<?>)v).get(index);}
 static String json(Object v){if(v==null)return "null";if(v instanceof List){StringBuilder b=new StringBuilder("[");for(Object x:(List<?>)v){if(b.length()>1)b.append(',');b.append(json(x));}return b.append(']').toString();}if(v instanceof Boolean)return v.toString();if(v instanceof Number){return Double.isFinite(((Number)v).doubleValue())?v.toString():"null";}StringBuilder b=new StringBuilder("\"");for(char c:v.toString().toCharArray()){switch(c){case '\\':b.append("\\\\");break;case '"':b.append("\\\"");break;case '\n':b.append("\\n");break;case '\r':b.append("\\r");break;case '\t':b.append("\\t");break;default:if(c<32)b.append(String.format(Locale.US,"\\u%04x",(int)c));else b.append(c);}}return b.append('"').toString();}
 static String field(Object v){if(v==null)return "";String s=v instanceof List?json(v):v.toString();if(v instanceof String){String t=s.trim();if(!t.isEmpty()&&"=+-@".indexOf(t.charAt(0))>=0)s="'"+s;}return "\""+s.replace("\"","\"\"")+"\"";}
 static String line(List<?> values){StringBuilder b=new StringBuilder();for(int i=0;i<values.size();i++){if(i>0)b.append(',');b.append(field(values.get(i)));}return b.append("\r\n").toString();}
 private final BlockingQueue<List<Object>> queue=new ArrayBlockingQueue<>(64);volatile boolean accepting=true,done=false;volatile String error;volatile long written;private final Thread worker;
 CsvLog(OutputStream out,List<Channel> channels){List<Object> header=new ArrayList<>();header.add("Timestamp_UTC");for(Channel c:channels){header.add(c.name());header.add(c.name()+"_Quality");}worker=new Thread(()->{try(BufferedWriter w=new BufferedWriter(new OutputStreamWriter(out,StandardCharsets.UTF_8))){w.write(line(header));while(accepting||!queue.isEmpty()){List<Object> r=queue.poll(200,TimeUnit.MILLISECONDS);if(r!=null){w.write(line(r));written++;}w.flush();}}catch(Exception e){error=e.toString();accepting=false;}finally{done=true;accepting=false;}},"csv-writer");worker.start();}
 synchronized boolean offer(List<Object> row){if(!accepting)return false;if(queue.offer(new ArrayList<>(row)))return true;error="Writer queue full";accepting=false;return false;}
 synchronized void stop(){accepting=false;}
 int pending(){return queue.size();}
}
