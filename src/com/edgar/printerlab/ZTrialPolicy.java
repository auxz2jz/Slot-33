package com.edgar.printerlab;

import java.util.Locale;

/** Model-specific, supervised Z characterization. Not a general Z travel limit or machine origin. */
final class ZTrialPolicy {
 static final double HOME_Z=152.801,HOME_TOL=1,DOWN_START=98,UP_START=103,SETUP_TOL=2,MAX_RAW_WORD=60;
 static double startDistance(Protocol.Operation op){return op==Protocol.Operation.JOG_Z_DOWN?DOWN_START:UP_START;}
 static boolean knownHome(XYTrialSequence.HomeFrame h){return h!=null&&Math.abs(h.raw()[2]-HOME_Z)<=HOME_TOL;}
 static double target(Protocol.Operation op,double raw){return XYTrialSequence.rounded(raw+XYTrialSequence.delta(op,5));}
 static double relativeFallback(double raw,double word){return raw+word;}
 static long upClearance(double word){return (long)Math.ceil(word+40);}
 static String fmt(double v){return String.format(Locale.US,"%.3f",v);}
 static String whyBlocked(Protocol.Operation op,XYTrialSequence.HomeFrame h,Telemetry t,double amount){
  if(!XYTrialSequence.vertical(op)||amount!=5)return "Only the two supervised 5 mm Z tests are supported.";
  if(!knownHome(h))return "Z test requires the observed stock homed frame (raw Z 152.801 ±1 mm); recapture physical Home. No coordinate reset.";
  double[] p=AxisMapping.position(t),n=h.relative(t);
  if(p==null||n==null)return "Z position unknown.";
  double start=startDistance(op),word=target(op,p[2]),fallback=relativeFallback(p[2],word);
  if(Math.abs(n[0]-75)>5||Math.abs(n[1]-75)>5)return "Z-only setup: park X/Y within 5 mm of the displayed center targets using the touchscreen.";
  if(Math.abs(n[2]-start)>SETUP_TOL+1e-6)return "Z-only setup: use touchscreen raw Z "+fmt(h.raw()[2]-start)+" ±2 mm ("+fmt(start)+" mm below physical Home). Exit Move and verify center. No command sent.";
  if(!Double.isFinite(word)||word<=0||word>MAX_RAW_WORD)return "Z command word outside characterized positive 0–60 mm bound; no movement.";
  if(!XYTrialSequence.center(h.raw()[2]-word)||!XYTrialSequence.center(h.raw()[2]-fallback))return "Z absolute or hypothetical relative endpoint outside 40–110 mm Home-relative band; no movement.";
  return "";
 }
 static String details(Protocol.Operation op,XYTrialSequence.HomeFrame h,Telemetry t){
  if(h==null)return "Z plan unavailable: capture physical Home first.";
  double[] a=h.raw(),p=AxisMapping.position(t);
  String base="Home raw "+h.rawText()+"; touchscreen setup X "+fmt(a[0]-75)+" ±5, Y "+fmt(a[1]+75)+" ±5, Z "+fmt(a[2]-startDistance(op))+" ±2 mm";
  if(p==null)return base+"; current XYZ unknown";
  double word=target(op,p[2]),fallback=relativeFallback(p[2],word);
  String why=whyBlocked(op,h,t,5);
  return base+"; current "+AxisMapping.format(p)+"; proposed absolute raw Z "+fmt(word)+" (home-relative "+fmt(a[2]-word)+"); hypothetical same-sign relative endpoint raw Z "+fmt(fallback)+" (home-relative "+fmt(a[2]-fallback)+"); "+(why.isEmpty()?"Z geometry eligible; actual UP clearance ≥"+upClearance(word)+" mm and DOWN ≥45 mm required.":why);
 }
 static String guide(Protocol.Operation op,XYTrialSequence.HomeFrame h,Telemetry t){
  if(h==null)return "After Home capture: typical raw X 5.0, Y 0.0, Z 54.8 ±2 mm for down. Exact targets appear here.";
  return details(op,h,t);
 }
 static String confirmation(XYTrialSequence.Plan plan){
  return "Z ONLY: physically verify at least "+upClearance(plan.target)+" mm UP and 45 mm DOWN actual unobstructed nozzle travel, and 40 mm horizontal clearance each way. Expected absolute Z "+fmt(plan.target)+"; if firmware instead interprets this positive number as relative, the head could rise about "+fmt(plan.target)+" mm. These two modeled endpoints are bounded, but other firmware faults are not excluded. Cancel if clearance is not verified.";
 }
}
