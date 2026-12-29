package com.edgar.printerlab;

import java.util.Locale;

/** Screen reported coordinates only. Thresholds are diagnostic filters, NOT travel limits. */
final class AxisMapping {
 static final double STABILITY=0.15, MIN_CHANGE=0.2, MAX_TEST_CHANGE=25.0;
 static double[] position(Telemetry t){
  if(t==null)return null;
  try{
   double[] p={Double.parseDouble(t.x),Double.parseDouble(t.y),Double.parseDouble(t.z)};
   for(double v:p)if(!Double.isFinite(v)||Math.abs(v)>=500)return null;
   return p;
  }catch(NumberFormatException e){return null;}
 }
 static boolean suitable(Telemetry t){
  return ControlPolicy.monitorSnapshot(t,true)&&t.idleByteCounter&&t.currentFileKnown&&t.currentFileEmpty&&position(t)!=null;
 }
 static double[] delta(double[] a,double[] b){
  return new double[]{b[0]-a[0],b[1]-a[1],b[2]-a[2]};
 }
 static String format(double[] p){
  return p==null?"unavailable":String.format(Locale.US,"X %+.3f  Y %+.3f  Z %+.3f mm",p[0],p[1],p[2]);
 }
 static String validate(Telemetry a,Telemetry b,double[] previous,int axis){
  if(!suitable(a)||!suitable(b))return "Missing idle/no-file evidence or suspicious reported position. Stop and inspect; retry only when stationary.";
  double[] x=position(a),y=position(b);
  for(double d:delta(x,y))if(Math.abs(d)>STABILITY)return "Two samples disagree. Wait until stopped, then capture again.";
  if(axis<0)return "OK";
  if(previous==null||axis>2)return "Baseline missing. Restart.";
  double[] changes=delta(previous,y);
  for(int i=0;i<3;i++)if(i!=axis&&Math.abs(changes[i])>STABILITY)return "Other reported axis changed. Restart from a fresh stationary baseline.";
  if(Math.abs(changes[axis])<MIN_CHANGE)return "No clear change on selected axis. Check physical movement and capture again.";
  if(Math.abs(changes[axis])>MAX_TEST_CHANGE)return "Reported change too large for this small-step test. Restart. This is not a travel limit.";
  return "OK";
 }
}
