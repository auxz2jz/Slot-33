package com.edgar.printerlab;

/** Repeated supervised Z jogging after physical up/down qualification. No full travel calibration. */
final class ZRepeatPolicy {
 static String whyBlocked(Protocol.Operation op,XYTrialSequence.HomeFrame h,Telemetry t,double amount){
  if(!XYTrialSequence.repeatZ(op)||!XYTrialSequence.allowedAmount(op,amount))return "Z supports 0.5, 1 or 5 mm steps for now.";
  if(!ZTrialPolicy.knownHome(h))return "Z needs the observed stock Home Z around 152.801 mm. Capture physical Home; no reset.";
  double[] p=AxisMapping.position(t);
  if(p==null||!XYTrialSequence.positionAllowed(op,h,t))return "Position outside central test area. Park safely using printer touchscreen.";
  double word=XYTrialSequence.rounded(p[2]+XYTrialSequence.delta(op,amount)),fallback=p[2]+word;
  if(!Double.isFinite(word)||word<=0||word>ZTrialPolicy.MAX_RAW_WORD)return "Z target outside 0–60 mm raw command bound. Use a smaller step or park the head near raw Z 50–55.";
  if(!XYTrialSequence.center(h.raw()[2]-word)||!XYTrialSequence.center(h.raw()[2]-fallback))return "Z target/fallback outside central safe test band. Try a smaller step or park near raw Z 50–55.";
  return "";
 }
 static String details(Protocol.Operation op,XYTrialSequence.HomeFrame h,Telemetry t,double amount){
  String why=whyBlocked(op,h,t,amount);
  double[] p=AxisMapping.position(t);
  if(h==null||p==null||!XYTrialSequence.allowedAmount(op,amount))return why;
  double word=XYTrialSequence.rounded(p[2]+XYTrialSequence.delta(op,amount)),fallback=p[2]+word;
  return "repeat Z step="+amount+"; Home "+h.rawText()+"; current "+AxisMapping.format(p)+"; requested raw target="+ZTrialPolicy.fmt(word)+"; modeled relative endpoint="+ZTrialPolicy.fmt(fallback)+"; actual UP clearance ≥"+ZTrialPolicy.upClearance(word)+" mm, DOWN ≥"+((long)Math.ceil(amount+40))+" mm; "+(why.isEmpty()?"geometry eligible":why);
 }
 static String confirmation(XYTrialSequence.Plan plan){
  return "Verify at least "+ZTrialPolicy.upClearance(plan.target)+" mm actual unobstructed UP clearance and "+((long)Math.ceil(plan.amount+40))+" mm DOWN clearance, plus ≥40 mm horizontal clearance each way. The absolute target is "+ZTrialPolicy.fmt(plan.target)+"; unexpected positive-relative interpretation could move upwards by that amount. Other firmware faults are not ruled out.";
 }
}
