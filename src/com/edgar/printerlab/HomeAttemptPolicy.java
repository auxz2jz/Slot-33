package com.edgar.printerlab;
/** No acknowledgement alone is sufficient for remote Home. Manual Home capture remains distinct. */
final class HomeAttemptPolicy {
 static boolean allActive(Telemetry t){return Protocol.axisEndstopActive(t,"X")&&Protocol.axisEndstopActive(t,"Y")&&Protocol.axisEndstopActive(t,"Z");}
 static boolean mayConfirm(Protocol.ControlResult r){
  if(r==null||!r.sent||!r.acknowledged||!r.connectionHealthy()||r.motionSamples!=4)return false;
  Telemetry a=new Telemetry(r.before),b=new Telemetry(r.after);
  return HomeMotionPolicy.homingPreflight(b)&&allActive(b)&&(allActive(a)||r.reportedMotionChange);
 }
 static String describe(Protocol.ControlResult r){
  if(r==null||!r.sent)return "Home command not sent.";
  if(!r.acknowledged||!r.connectionHealthy()||r.motionSamples!=4)return "Home command outcome uncertain; inspect printer.";
  Telemetry b=new Telemetry(r.after);
  return mayConfirm(r)?"Home switch evidence present; physical confirmation still required.":"Home not verified: "+(r.reportedMotionChange?"reported change":"no reported movement change")+"; "+EndstopReport.sample(b)+".";
 }
 static boolean stationaryRecovery(Telemetry a,Telemetry b){
  return a!=null&&b!=null&&a.complete&&b.complete&&HomeMotionPolicy.homingPreflight(a)&&HomeMotionPolicy.homingPreflight(b)&&XYTrialSequence.stationary(a,b)&&a.endstops.equals(b.endstops);
 }
}
