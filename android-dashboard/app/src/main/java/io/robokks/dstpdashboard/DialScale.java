package io.robokks.dstpdashboard;
final class DialScale {
 static final float START=135f,SWEEP=270f;
 private DialScale(){}
 static double fraction(double value,double min,double max){
  if(!Double.isFinite(value)||!Double.isFinite(min)||!Double.isFinite(max)||!(max>min)||!Double.isFinite(max-min))throw new IllegalArgumentException("Invalid dial range");
  if(value<=min)return 0;if(value>=max)return 1;return (value-min)/(max-min);
 }
 static double angle(double value,double min,double max){return START+SWEEP*fraction(value,min,max);}
 static boolean outside(double value,double min,double max){return value<min||value>max;}
}
