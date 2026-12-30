package com.edgar.printerlab;

import java.util.Locale;

/** Home-relative, physically supervised central trials. Nominal build dimensions are not travel limits. */
final class XYTrialSequence {
 static final Protocol.Operation[] STEPS={Protocol.Operation.XY_Y_BACK,Protocol.Operation.XY_X_LEFT,Protocol.Operation.XY_X_RIGHT,Protocol.Operation.XY_Y_FRONT};
 static final double CENTER_MIN=40,CENTER_MAX=110,DELTA=10,RAW_TARGET_MAX=25;
 static Protocol.Operation at(int stage){return stage>=0&&stage<STEPS.length?STEPS[stage]:null;}
 static boolean isStep(Protocol.Operation op){for(Protocol.Operation s:STEPS)if(s==op)return true;return false;}
 static Protocol.Operation fromKind(String kind){for(Protocol.Operation s:STEPS)if(s.name().equals(kind))return s;return null;}
 static boolean homeJog(Protocol.Operation op){return op!=null&&op.name().startsWith("HOME_JOG_");}
 static boolean isJog(Protocol.Operation op){return homeJog(op)|| op==Protocol.Operation.JOG_X_LEFT||op==Protocol.Operation.JOG_X_RIGHT||op==Protocol.Operation.JOG_Y_BACK||op==Protocol.Operation.JOG_Y_FRONT||legacyZ(op)||repeatZ(op);}
 static boolean isPlanned(Protocol.Operation op){return isStep(op)||isJog(op);}
 static boolean legacyZ(Protocol.Operation op){return op==Protocol.Operation.JOG_Z_DOWN||op==Protocol.Operation.JOG_Z_UP;}
 static boolean repeatZ(Protocol.Operation op){return op==Protocol.Operation.JOG_Z_REPEAT_DOWN||op==Protocol.Operation.JOG_Z_REPEAT_UP;}
 static boolean vertical(Protocol.Operation op){return legacyZ(op)||repeatZ(op)||op==Protocol.Operation.HOME_JOG_Z_DOWN||op==Protocol.Operation.HOME_JOG_Z_UP;}
 static Protocol.Operation jogFromKind(String kind){for(Protocol.Operation op:Protocol.Operation.values())if(isJog(op)&&op.name().equals(kind))return op;return null;}
 static String axis(Protocol.Operation op){if(vertical(op))return "Z";return op==Protocol.Operation.XY_Y_BACK||op==Protocol.Operation.XY_Y_FRONT||op==Protocol.Operation.JOG_Y_BACK||op==Protocol.Operation.JOG_Y_FRONT||op==Protocol.Operation.HOME_JOG_Y_BACK||op==Protocol.Operation.HOME_JOG_Y_FRONT?"Y":"X";}
 static int axisIndex(Protocol.Operation op){return vertical(op)?2:axis(op).equals("Y")?1:0;}
 static boolean allowedAmount(Protocol.Operation op,double amount){return homeJog(op)?Double.isFinite(amount)&&amount>=0.5&&amount<=(vertical(op)?5:10):isStep(op)?amount==DELTA:legacyZ(op)?amount==5:repeatZ(op)?(amount==0.5||amount==1||amount==5):isJog(op)&&(amount==0.5||amount==1||amount==5||amount==10);}
 static double delta(Protocol.Operation op){return delta(op,DELTA);}
 static double delta(Protocol.Operation op,double amount){if(!allowedAmount(op,amount))throw new IllegalArgumentException("Invalid movement amount");return op==Protocol.Operation.XY_Y_BACK||op==Protocol.Operation.XY_X_LEFT||op==Protocol.Operation.JOG_Y_BACK||op==Protocol.Operation.JOG_X_LEFT||op==Protocol.Operation.JOG_Z_DOWN||op==Protocol.Operation.JOG_Z_REPEAT_DOWN||op==Protocol.Operation.HOME_JOG_X_LEFT||op==Protocol.Operation.HOME_JOG_Y_BACK||op==Protocol.Operation.HOME_JOG_Z_DOWN?-amount:amount;}
 static String direction(Protocol.Operation op){switch(op){case XY_Y_BACK:case HOME_JOG_Y_BACK:case JOG_Y_BACK:return "toward back";case XY_Y_FRONT:case HOME_JOG_Y_FRONT:case JOG_Y_FRONT:return "toward front";case XY_X_LEFT:case HOME_JOG_X_LEFT:case JOG_X_LEFT:return "left";case XY_X_RIGHT:case HOME_JOG_X_RIGHT:case JOG_X_RIGHT:return "right";case HOME_JOG_Z_DOWN:case JOG_Z_DOWN:case JOG_Z_REPEAT_DOWN:return "down";case HOME_JOG_Z_UP:case JOG_Z_UP:case JOG_Z_REPEAT_UP:return "up";default:throw new IllegalArgumentException();}}
 static String expectedObservation(Protocol.Operation op){return "Moved "+direction(op)+" about 1 cm; fully stopped";}
 static String jogObservation(Protocol.Operation op,double amount){return "Moved "+direction(op)+" about "+String.format(Locale.US,"%s",amount)+" mm; fully stopped";}
 static boolean idle(Telemetry t,boolean allowLocal){
  return t!=null&&t.acknowledged==Protocol.QUERIES.length&&Protocol.supported(t)&&(Protocol.ready(t)||(allowLocal&&ControlPolicy.localPaused(t)))&&t.idleByteCounter&&t.currentFileKnown&&t.currentFileEmpty&&AxisMapping.position(t)!=null;
 }
 static boolean stationary(Telemetry a,Telemetry b){
  double[] p=AxisMapping.position(a),q=AxisMapping.position(b);
  if(p==null||q==null)return false;
  for(double d:AxisMapping.delta(p,q))if(Math.abs(d)>0.03)return false;
  return true;
 }
 static boolean homeEndstops(Telemetry t){return Protocol.axisEndstopActive(t,"X")&&Protocol.axisEndstopActive(t,"Y")&&Protocol.axisEndstopActive(t,"Z");}
 static boolean horizontalClear(Telemetry t){return Protocol.axisEndstopClear(t,"X")&&Protocol.axisEndstopClear(t,"Y");}
 static boolean center(double n){return Double.isFinite(n)&&n>=CENTER_MIN&&n<=CENTER_MAX;}
 /** A software reference, accepted only with physical Home confirmation and a complete stationary idle pair.
  * X/Y flags at actual Home were observed to alternate 0/1 at identical positions on this hardware.
  * Known clear X/Y is therefore a warning at read-only capture, NOT a motion permission.
  * Motion still requires physically verified center, position envelope and unambiguous clear flags. */
 static String homeCaptureBlock(Telemetry a,Telemetry b){
  if(a==null||b==null||!a.complete||!b.complete)return "Read-only reply/release incomplete. Reconnect at physical Home.";
  if(!idle(a,false)||!idle(b,false))return "Printer must be idle READY, both heater targets OFF, empty job and valid XYZ; exit touchscreen Move.";
  if(!stationary(a,b))return "XYZ changed between samples. Remain physically at Home until capture finishes.";
  for(String axis:new String[]{"X","Y","Z"})if(Protocol.axisEndstopValue(a,axis)<0||Protocol.axisEndstopValue(b,axis)<0)return "Home "+axis+" endstop reading missing, invalid or duplicated; inspect/retry at physical Home.";
  if(!Protocol.axisEndstopActive(a,"Z")||!Protocol.axisEndstopActive(b,"Z"))return "Z home switch not reported active in both samples. Verify head is fully up; recapture.";
  return "";
 }
 static final class HomeFrame {
  private final double[] home;
  final boolean allHomeFlagsActive;
  private HomeFrame(double[] h,boolean allActive){home=h.clone();allHomeFlagsActive=allActive;}
  static HomeFrame capture(Telemetry a,Telemetry b){
   if(!homeCaptureBlock(a,b).isEmpty())return null;
   return new HomeFrame(AxisMapping.position(b),homeEndstops(a)&&homeEndstops(b));
  }
  double[] raw(){return home.clone();}
  double[] relative(Telemetry t){
   double[] p=AxisMapping.position(t);return p==null?null:relative(p);
  }
  private double[] relative(double[] p){return new double[]{home[0]-p[0],p[1]-home[1],home[2]-p[2]};}
  String rawText(){return AxisMapping.format(home);}
  String display(Telemetry t){return AxisMapping.format(relative(t));}
  String centerRawHint(){return String.format(Locale.US,"X %.1f  Y %.1f mm (approximate raw touchscreen readings)",home[0]-75,home[1]+75);}
  boolean nearCenter(Telemetry t){double[] p=relative(t);return p!=null&&center(p[0])&&center(p[1]);}
 }
 static String endstopBlock(Telemetry t,boolean includeZ){
  for(String a:includeZ?new String[]{"X","Y","Z"}:new String[]{"X","Y"}){
   int flag=Protocol.axisEndstopValue(t,a);
   if(flag<0)return a+" endstop reading missing, invalid or duplicated. Refresh; do not override.";
   if(flag==1)return a+" endstop ACTIVE. If at Home, use the touchscreen to move physically toward center; if already central, inspect and refresh.";
  }
  return "";
 }
 /** Complete idle/no-job evidence is distinct from instantaneous position validity. A transient M114 sentinel during local Move must not erase the stored Home. */
 static boolean homeSessionSafe(Telemetry t){
  return t!=null&&t.complete&&Protocol.supported(t)&&ControlPolicy.monitorSnapshot(t,true)&&t.idleByteCounter&&t.currentFileKnown&&t.currentFileEmpty;
 }
 static String centerCaptureBlock(HomeFrame h,Telemetry a,Telemetry b){
  if(h==null)return "Home not saved. Physically home and capture first.";
  if(!homeSessionSafe(a)||!homeSessionSafe(b))return "Incomplete or unsafe idle/no-job evidence. Inspect and recapture Home.";
  if(!Protocol.ready(a)||!Protocol.ready(b))return "Printer still in touchscreen Move (PAUSED). Exit to its main menu; wait for READY, then verify center again.";
  if(AxisMapping.position(a)==null||AxisMapping.position(b)==null)return "XYZ unavailable; stop and refresh. Saved Home retained.";
  if(!stationary(a,b))return "XYZ changed between samples. Wait until all movement has stopped; verify again.";
  if(!positionAllowed(Protocol.Operation.JOG_X_LEFT,h,a)||!positionAllowed(Protocol.Operation.JOG_X_LEFT,h,b))return "Not at the central X/Y band (40–110 mm from Home) or nozzle outside high/mid-height range. Use touchscreen to park safely, then verify again.";
  String flags=endstopBlock(a,false);if(flags.isEmpty())flags=endstopBlock(b,false);return flags;
 }
 static double rounded(double d){return Math.round(d*1000.0)/1000.0;}
 static String whyBlocked(Protocol.Operation op,HomeFrame home,Telemetry t,boolean allowLocal){return whyBlocked(op,home,t,allowLocal,DELTA);}
 static boolean motionEndstops(Protocol.Operation op,Telemetry t){return horizontalClear(t)&&(!vertical(op)||Protocol.axisEndstopClear(t,"Z"));}
 static boolean positionAllowed(Protocol.Operation op,HomeFrame home,Telemetry t){return t!=null&&home!=null&&positionAllowed(op,home.relative(t));}
 static boolean positionAllowed(Protocol.Operation op,double[] n){return n!=null&&center(n[0])&&center(n[1])&&(!vertical(op)?(!isJog(op)||(n[2]>=-0.15&&n[2]<=110)):center(n[2]));}
 static String whyBlocked(Protocol.Operation op,HomeFrame home,Telemetry t,boolean allowLocal,double amount){
  if(!isPlanned(op)||!allowedAmount(op,amount))return "Invalid movement selection.";
  if(home==null)return "Home reference required. Use touchscreen Home, then Set Home as Zero.";
  if(!idle(t,allowLocal))return "Requires supported idle READY printer; valid XYZ, empty job, both heater targets OFF.";
  if(homeJog(op))return HomeMotionPolicy.whyBlocked(op,home,t,amount);
  if(!positionAllowed(op,home,t))return vertical(op)?"Park X, Y and Z physically near mid-travel using touchscreen; all home-relative axes must be 40–110 mm.":"Park X and Y physically near center (40–110 mm), and keep nozzle well above bed (home-relative Z 0–110 mm).";
  String endstopWhy=endstopBlock(t,vertical(op));if(!endstopWhy.isEmpty())return endstopWhy;
  double[] raw=AxisMapping.position(t);int i=axisIndex(op);double target=rounded(raw[i]+delta(op,amount));double[] dest=raw.clone();dest[i]=target;
  if(!positionAllowed(op,home.relative(dest)))return "Requested move would leave the central band. Reposition safely using touchscreen.";
  if(repeatZ(op))return ZRepeatPolicy.whyBlocked(op,home,t,amount);
  if(legacyZ(op))return ZTrialPolicy.whyBlocked(op,home,t,amount);
  if(!Double.isFinite(target)||Math.abs(target)>RAW_TARGET_MAX)return "Raw target "+String.format(Locale.US,"%.3f",target)+" exceeds conservative ±25 mm fallback. See center-rebase instructions; do not force.";
  return "";
 }
 static final class Plan {
  final Protocol.Operation op;final HomeFrame home;final Telemetry prepared;final double target,amount;final String command;
  private Plan(Protocol.Operation op,HomeFrame home,Telemetry ref,double amount){
   this.op=op;this.home=home;this.prepared=ref;this.amount=amount;target=homeJog(op)?HomeMotionPolicy.target(op,home,ref,amount):rounded(AxisMapping.position(ref)[axisIndex(op)]+delta(op,amount));
   command=String.format(Locale.US,"~G1 %s%.3f F60",axis(op),target);
  }
  static Plan build(Protocol.Operation op,HomeFrame home,Telemetry ref){return build(op,home,ref,DELTA);}
  static Plan build(Protocol.Operation op,HomeFrame home,Telemetry ref,double amount){
   if(ref==null||!ref.complete||!whyBlocked(op,home,ref,true,amount).isEmpty())return null;
   return new Plan(op,home,ref,amount);
  }
  boolean validFor(Protocol.Operation requested,Telemetry t,boolean allowLocal){
   if(requested!=op||!whyBlocked(op,home,prepared,true,amount).isEmpty()||!whyBlocked(op,home,t,allowLocal,amount).isEmpty())return false;
   return (isJog(op)?stationary(t,prepared):Protocol.xTrialMatch(t,prepared))&&Math.abs(rounded(AxisMapping.position(t)[axisIndex(op)]+delta(op,amount))-target)<=(isJog(op)?0.03:0.15);
  }
  boolean sampleWithinRequest(Telemetry before,Telemetry sample){
   if(!(homeJog(op)?HomeMotionPolicy.currentSafe(home,sample):motionEndstops(op,sample))||!sample.currentFileKnown||!sample.currentFileEmpty)return false;
   double[] p=AxisMapping.position(before),q=AxisMapping.position(sample);if(p==null||q==null||!(homeJog(op)?HomeMotionPolicy.currentSafe(home,sample):positionAllowed(op,home,sample)))return false;
   int i=axisIndex(op);
   for(int j=0;j<3;j++)if(j!=i&&Math.abs(q[j]-p[j])>0.15)return false;
   return q[i]>=Math.min(p[i],target)-0.15&&q[i]<=Math.max(p[i],target)+0.15;
  }
  /** Only the first, non-atomic M119/M114 pair can show the old selected Home
   * switch with the new target position. Never excuse a later, unrelated,
   * unknown, moving-toward-Home, out-of-path or job-active discrepancy. */
  boolean firstHomeSwitchLag(Telemetry before,Telemetry sample,long elapsedMs){
   if(!homeJog(op)||elapsedMs>250||elapsedMs<0||!HomeMotionPolicy.currentSafe(home,before)||!HomeMotionPolicy.knownFlags(sample)||!sample.currentFileKnown||!sample.currentFileEmpty)return false;
   if(!"READY".equals(sample.state)||!"READY".equals(sample.moveMode))return false;
   int i=axisIndex(op);String[] axes={"X","Y","Z"};
   double[] p=home.relative(before),q=home.relative(sample),old=AxisMapping.position(before),now=AxisMapping.position(sample);
   if(p==null||q==null||old==null||now==null||p[i]>HomeMotionPolicy.SWITCH_ZONE||q[i]<=HomeMotionPolicy.SWITCH_ZONE||!Protocol.axisEndstopActive(before,axes[i])||!Protocol.axisEndstopActive(sample,axes[i]))return false;
   if((i==1?delta(op,amount):-delta(op,amount))<=0||Math.abs(now[i]-target)>0.10)return false;
   for(int j=0;j<3;j++){
    if(q[j]<-HomeMotionPolicy.EPS||q[j]>HomeMotionPolicy.LIMIT+HomeMotionPolicy.EPS)return false;
    if(j!=i&&(Math.abs(now[j]-old[j])>0.10||Protocol.axisEndstopValue(before,axes[j])!=Protocol.axisEndstopValue(sample,axes[j])||Protocol.axisEndstopActive(sample,axes[j])&&q[j]>HomeMotionPolicy.SWITCH_ZONE))return false;
   }
   return true;
  }
  boolean expectedReadback(Telemetry after){
   if(after==null||!after.complete||!idle(after,false)||!(homeJog(op)?HomeMotionPolicy.currentSafe(home,after):motionEndstops(op,after)&&positionAllowed(op,home,after)))return false;
   double[] p=AxisMapping.position(prepared),q=AxisMapping.position(after);if(p==null||q==null)return false;
   int i=axisIndex(op);double tolerance=isJog(op)?0.10:0.15;
   if(Math.abs(q[i]-target)>tolerance)return false;
   for(int j=0;j<3;j++)if(j!=i&&Math.abs(q[j]-p[j])>tolerance)return false;
   return Math.abs((q[i]-p[i])-delta(op,amount))<=(isJog(op)?0.10:0.20);
  }
  boolean mayAdvance(boolean healthy,String observed,Telemetry after,Telemetry recovery){
   return healthy&&(isJog(op)?jogObservation(op,amount):expectedObservation(op)).equals(observed)&&expectedReadback(after)&&expectedReadback(recovery)&&(isJog(op)?stationary(recovery,after):Protocol.xTrialMatch(recovery,after));
  }
 }
}
