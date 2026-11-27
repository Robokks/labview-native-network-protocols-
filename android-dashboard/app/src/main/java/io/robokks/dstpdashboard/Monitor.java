package io.robokks.dstpdashboard;
import java.util.*;
final class Monitor {
 static final class Event {final String id,title,state;final long time;boolean ack;Event(String id,String title,String state){this(id,title,state,System.currentTimeMillis());}Event(String id,String title,String state,long time){this.id=id;this.title=title;this.state=state;this.time=time;}}
 long revision=0;void clearHistory(){events.clear();revision++;}
 final Map<String,Event> active=new LinkedHashMap<>();final List<Event> events=new ArrayList<>();
 void add(Event e){revision++;events.add(e);if(events.size()>500)events.remove(0);}
 void evaluate(String id,String title,Object v,double min,double max){
  String state=v==null?"DATA UNAVAILABLE":v instanceof Boolean?(Boolean)v?"BOOLEAN TRUE":null:v instanceof Number?((Number)v).doubleValue()<min?"LOW":((Number)v).doubleValue()>max?"HIGH":null:null;
  Event old=active.get(id);if(state==null){if(old!=null){active.remove(id);add(new Event(id,title,"CLEARED"));}}else if(old==null||!old.state.equals(state)){Event e=new Event(id,title,state);active.put(id,e);add(e);}
 }
 void ackAll(){for(Event e:active.values())if(!e.ack){e.ack=true;add(new Event(e.id,e.title,"ACKNOWLEDGED"));}}
 void retain(Set<String> ids){active.keySet().retainAll(ids);}
}
