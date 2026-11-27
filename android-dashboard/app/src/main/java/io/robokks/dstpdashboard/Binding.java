package io.robokks.dstpdashboard;
import java.util.*;
final class Binding {
 static Object select(Object raw,int index,String kind){
  Object v=raw;
  if(index>=0){if(!(raw instanceof List))throw new IllegalArgumentException("Index requires array");List<?> a=(List<?>)raw;if(index>=a.size())throw new IllegalArgumentException("Index out of range ("+a.size()+")");v=a.get(index);}
  if(v instanceof List){
   if(index>=0||!arrayKind(kind))throw new IllegalArgumentException("Select an array index");
   for(Object o:(List<?>)v){if(kind.equals("Table"))continue;if(kind.equals("Boolean matrix")&&o instanceof Boolean)continue;if(kind.equals("Boolean matrix")||!(o instanceof Number))throw new IllegalArgumentException("Array element type mismatch");}if(kind.equals("XY")&&((List<?>)v).size()%2!=0)throw new IllegalArgumentException("XY requires interleaved x,y pairs");return v;
  }
  if(arrayKind(kind)&&!kind.equals("Trend"))throw new IllegalArgumentException("Array required");
  if((kind.equals("LED")||kind.equals("Status"))&&!(v instanceof Boolean))throw new IllegalArgumentException("Boolean required");
  if(kind.equals("Text")&&!(v instanceof String))throw new IllegalArgumentException("String required");
  if(numericKind(kind)&&(!(v instanceof Number)||!Double.isFinite(((Number)v).doubleValue())))throw new IllegalArgumentException("Finite number required");
  return v;
 }
 static boolean arrayKind(String k){return Arrays.asList("Array","Trend","Table","Boolean matrix","XY","Donut","Waveform").contains(k);}
 static boolean numericKind(String k){return !Arrays.asList("LED","Status","Text","Table","Boolean matrix","Section").contains(k);}
 static Object demo(String k,double min,double max,double f){double mid=min+f*(max-min);if(k.equals("LED")||k.equals("Status"))return f>.5;if(k.equals("Text"))return "Test running";if(k.equals("Boolean matrix"))return Arrays.asList(true,false,f>.5);if(k.equals("Table"))return Arrays.asList("Test 001","Running","4th gear");if(k.equals("XY"))return Arrays.asList(min,min,mid,mid,max,min);if(k.equals("Donut"))return Arrays.asList(25.0,35.0,40.0);if(k.equals("Array")||k.equals("Waveform"))return Arrays.asList(min,mid,max,mid,min);return mid;}
 static String describe(Object v){if(v instanceof List){List<?> a=(List<?>)v;return (a.isEmpty()?"Array":describe(a.get(0))+" array")+" ["+a.size()+"]";}return v instanceof Boolean?"Boolean":v instanceof String?"String":v instanceof Double?"DBL":v instanceof Number?"Numeric":"Unknown";}
 static String preview(Object v){if(v instanceof List){List<?> a=(List<?>)v;StringBuilder b=new StringBuilder();for(int i=0;i<Math.min(6,a.size());i++){if(i>0)b.append(" • ");b.append(i).append(": ").append(shortValue(a.get(i)));}if(a.size()>6)b.append(" …");return b.toString();}return shortValue(v);}
 static String shortValue(Object v){if(v instanceof List)return describe(v);String s=String.valueOf(v);return s.length()>48?s.substring(0,48)+"…":s;}
}
