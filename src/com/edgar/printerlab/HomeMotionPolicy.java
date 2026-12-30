package com.edgar.printerlab;

/** Home-relative pilot envelope for the specifically tested stock Adventurer 3 Pro.
 * Nominal build volume is NOT calibrated mechanical travel. No coordinate reset. */
final class HomeMotionPolicy {
 static final double LIMIT=110, EPS=0.03, SWITCH_ZONE=1;
 static boolean usableHome(XYTrialSequence.HomeFrame home){
  if(home==null)return false;
  for(double n:home.raw())if(!Double.isFinite(n)||Math.abs(n)>170)return false;
  return true;
 }
 static boolean knownFlags(Telemetry t){
  if(t==null)return false;
  for(String axis:new String[]{"X","Y","Z"})if(Protocol.axisEndstopValue(t,axis)<0)return false;
  return true;
 }
 static boolean homingPreflight(Telemetry t){
  return XYTrialSequence.idle(t,false)&&knownFlags(t);
 }
 static boolean currentSafe(XYTrialSequence.HomeFrame home,Telemetry t){
  if(!usableHome(home)||!knownFlags(t))return false;
  double[] p=home.relative(t);
  if(p==null)return false;
  String[] axes={"X","Y","Z"};
  for(int i=0;i<3;i++){
   if(!Double.isFinite(p[i])||p[i]<-EPS||p[i]>LIMIT+EPS)return false;
   if(Protocol.axisEndstopActive(t,axes[i])&&p[i]>SWITCH_ZONE)return false;
  }
  return true;
 }
 static String whyBlocked(Protocol.Operation op,XYTrialSequence.HomeFrame home,Telemetry t,double amount){
  if(!usableHome(home))return "Capture a valid physical Home first.";
  if(!currentSafe(home,t))return "Position or endstop inconsistent with captured Home and the 0–110 mm pilot envelope. Home again.";
  int i=XYTrialSequence.axisIndex(op);
  double p=home.relative(t)[i], target=target(op,home,t,amount), h=home.raw()[i];
  double n=i==1?target-h:h-target;
  double inward=i==1?XYTrialSequence.delta(op,amount):-XYTrialSequence.delta(op,amount);
  if(inward<0&&Protocol.axisEndstopActive(t,XYTrialSequence.axis(op)))return "Home switch active; only movement away from Home is allowed.";
  if(n<-0.00051||n>LIMIT+0.00051)return "Requested movement crosses Home or the provisional 110 mm limit. Choose the opposite direction or a shorter step.";
  if(p<0&&inward<0)return "At Home boundary; move away only.";
  return "";
 }
 static double target(Protocol.Operation op,XYTrialSequence.HomeFrame home,Telemetry t,double amount){
  int i=XYTrialSequence.axisIndex(op);
  double h=home.raw()[i], raw=AxisMapping.position(t)[i]+XYTrialSequence.delta(op,amount);
  // Quantize toward the permitted interior, never outward past the captured Home.
  double r=XYTrialSequence.rounded(raw);
  double relative=i==1?r-h:h-r;
  if(relative<0&&relative>=-0.00051)r=i==1?Math.ceil(h*1000)/1000:Math.floor(h*1000)/1000;
  if(relative>LIMIT&&relative<=LIMIT+0.00051)r=i==1?Math.floor((h+LIMIT)*1000)/1000:Math.ceil((h-LIMIT)*1000)/1000;
  return r;
 }
 static String details(Protocol.Operation op,XYTrialSequence.HomeFrame h,Telemetry t,double amount){
  return "Home-relative pilot; raw Home="+(h==null?"unknown":h.rawText())+"; relative="+(h==null||t==null?"unknown":h.display(t))+"; step="+amount+"; "+(t==null?"no reading":XYTrialSequence.whyBlocked(op,h,t,false,amount));
 }
}
