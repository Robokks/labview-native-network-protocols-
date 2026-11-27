package io.robokks.dstpdashboard;
final class LayoutRules {
 private LayoutRules(){}
 static int clamp(int n,int min,int max){return Math.max(min,Math.min(max,n));}
 static int minHeight(String k){return k.equals("Section")?3:k.equals("Gauge")||k.equals("Ring")||k.equals("Tank")||k.equals("Thermometer")?6:4;}
}
