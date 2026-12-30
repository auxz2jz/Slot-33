package com.edgar.printerlab;
import java.util.*;
/** Bounded in-memory history of complete acknowledged samples in Celsius; never changes heater settings. */
final class TemperatureHistory {
 static final int LIMIT=120;
 static final class Sample {
  final long timeMs; final double nozzle,bed;
  Sample(long t,double n,double b){timeMs=t;nozzle=n;bed=b;}
 }
 private final ArrayList<Sample> samples=new ArrayList<>();
 private long lastSeen;
 boolean add(long time,Telemetry t){
  if(t==null||!t.complete||time<=lastSeen||time<=0)return false;
  double a,b;
  try{a=Double.parseDouble(t.nozzle);b=Double.parseDouble(t.bed);}catch(Exception e){return false;}
  if(!Double.isFinite(a)||!Double.isFinite(b)||a< -50||a>400||b< -50||b>200)return false;
  lastSeen=time;samples.add(new Sample(time,a,b));if(samples.size()>LIMIT)samples.remove(0);return true;
 }
 List<Sample> points(){return Collections.unmodifiableList(samples);}
 void clear(){samples.clear();} // keep lastSeen, so a stale last snapshot isn't replayed
 void resetTarget(){clear();lastSeen=0;}
 double min(boolean bed){double r=Double.POSITIVE_INFINITY;for(Sample s:samples)r=Math.min(r,bed?s.bed:s.nozzle);return r;}
 double max(boolean bed){double r=Double.NEGATIVE_INFINITY;for(Sample s:samples)r=Math.max(r,bed?s.bed:s.nozzle);return r;}
}
