package io.robokks.dstpdashboard;
import java.util.*;
final class Binding {
 static Object select(Object raw,int index,String kind){
  Object v=raw;
  if(index>=0){if(!(raw instanceof List))throw new IllegalArgumentException("Index requires array");List<?> a=(List<?>)raw;if(index>=a.size())throw new IllegalArgumentException("Index out of range ("+a.size()+")");v=a.get(index);}
  if(v instanceof List){
   if(index>=0||!(kind.equals("Array")||kind.equals("Trend")))throw new IllegalArgumentException("Select an array index");
   for(Object o:(List<?>)v)if(!(o instanceof Number))throw new IllegalArgumentException("Numeric array required");return v;
  }
  if(kind.equals("Array"))throw new IllegalArgumentException("Array required");
  if(kind.equals("LED")&&!(v instanceof Boolean))throw new IllegalArgumentException("Boolean required");
  if(kind.equals("Text")&&!(v instanceof String))throw new IllegalArgumentException("String required");
  if(!kind.equals("LED")&&!kind.equals("Text")&&(!(v instanceof Number)||!Double.isFinite(((Number)v).doubleValue())))throw new IllegalArgumentException("Finite number required");
  return v;
 }
 static String describe(Object v){if(v instanceof List){List<?> a=(List<?>)v;return (a.isEmpty()?"Array":describe(a.get(0))+" array")+" ["+a.size()+"]";}return v instanceof Boolean?"Boolean":v instanceof String?"String":v instanceof Double?"DBL":v instanceof Number?"Numeric":"Unknown";}
 static String preview(Object v){if(v instanceof List){List<?> a=(List<?>)v;StringBuilder b=new StringBuilder();for(int i=0;i<Math.min(6,a.size());i++){if(i>0)b.append(" • ");b.append(i).append(": ").append(shortValue(a.get(i)));}if(a.size()>6)b.append(" …");return b.toString();}return shortValue(v);}
 static String shortValue(Object v){if(v instanceof List)return describe(v);String s=String.valueOf(v);return s.length()>48?s.substring(0,48)+"…":s;}
}
