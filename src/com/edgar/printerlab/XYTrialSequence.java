package com.edgar.printerlab;

import java.util.Locale;

/** Home-relative, physically supervised central trials. Nominal build dimensions are not travel limits. */
final class XYTrialSequence {
 static final Protocol.Operation[] STEPS={Protocol.Operation.XY_Y_BACK,Protocol.Operation.XY_X_LEFT,Protocol.Operation.XY_X_RIGHT,Protocol.Operation.XY_Y_FRONT};
 static final double CENTER_MIN=40,CENTER_MAX=110,DELTA=10,RAW_TARGET_MAX=25;
 static Protocol.Operation at(int stage){return stage>=0&&stage<STEPS.length?STEPS[stage]:null;}
 static boolean isStep(Protocol.Operation op){for(Protocol.Operation s:STEPS)if(s==op)return true;return false;}
 static Protocol.Operation fromKind(String kind){for(Protocol.Operation s:STEPS)if(s.name().equals(kind))return s;return null;}
 static String axis(Protocol.Operation op){return op==Protocol.Operation.XY_Y_BACK||op==Protocol.Operation.XY_Y_FRONT?"Y":"X";}
 static int axisIndex(Protocol.Operation op){return axis(op).equals("Y")?1:0;}
 static double delta(Protocol.Operation op){if(!isStep(op))throw new IllegalArgumentException("Not XY");return op==Protocol.Operation.XY_Y_BACK||op==Protocol.Operation.XY_X_LEFT?-DELTA:DELTA;}
 static String direction(Protocol.Operation op){switch(op){case XY_Y_BACK:return "toward back";case XY_Y_FRONT:return "toward front";case XY_X_LEFT:return "left";case XY_X_RIGHT:return "right";default:throw new IllegalArgumentException();}}
 static String expectedObservation(Protocol.Operation op){return "Moved "+direction(op)+" about 1 cm; fully stopped";}
 static boolean idle(Telemetry t,boolean allowLocal){
  return t!=null&&t.acknowledged==Protocol.QUERIES.length&&Protocol.supported(t)&&(Protocol.ready(t)||(allowLocal&&ControlPolicy.localPaused(t)))&&t.idleByteCounter&&t.currentFileKnown&&t.currentFileEmpty&&AxisMapping.position(t)!=null;
 }
 static boolean stationary(Telemetry a,Telemetry b){
  double[] p=AxisMapping.position(a),q=AxisMapping.position(b);
  if(p==null||q==null)return false;
  for(double d:AxisMapping.delta(p,q))if(Math.abs(d)>0.03)return false;
  return true;
 }
 static boolean horizontalClear(Telemetry t){return Protocol.axisEndstopClear(t,"X")&&Protocol.axisEndstopClear(t,"Y");}
 static boolean center(double n){return Double.isFinite(n)&&n>=CENTER_MIN&&n<=CENTER_MAX;}
 /** Created only after two healthy read-only snapshots and operator's physical home confirmation. Never sent to firmware. */
 static final class HomeFrame {
  private final double[] home;
  private HomeFrame(double[] h){home=h.clone();}
  static HomeFrame capture(Telemetry a,Telemetry b){
   if(!idle(a,false)||!idle(b,false)||!a.complete||!b.complete||!stationary(a,b))return null;
   return new HomeFrame(AxisMapping.position(b));
  }
  double[] raw(){return home.clone();}
  double[] relative(Telemetry t){
   double[] p=AxisMapping.position(t);return p==null?null:relative(p);
  }
  private double[] relative(double[] p){return new double[]{home[0]-p[0],p[1]-home[1],home[2]-p[2]};}
  String rawText(){return AxisMapping.format(home);}
  String display(Telemetry t){return AxisMapping.format(relative(t));}
  boolean nearCenter(Telemetry t){double[] p=relative(t);return p!=null&&center(p[0])&&center(p[1]);}
 }
 static double rounded(double d){return Math.round(d*1000.0)/1000.0;}
 static String whyBlocked(Protocol.Operation op,HomeFrame home,Telemetry t,boolean allowLocal){
  if(!isStep(op))return "No current movement step.";
  if(home==null)return "Home reference required. Use touchscreen Home, then Set Home as Zero.";
  if(!idle(t,allowLocal))return "Requires supported idle printer; valid XYZ, empty job, both heater targets OFF.";
  if(!horizontalClear(t))return "X or Y endstop active or unknown. Stop and inspect; do not override.";
  if(!home.nearCenter(t))return "Move physically near center using touchscreen only. Aim around 75 mm from home on X and Y; allowed central band 40–110 mm, with actual clearance.";
  double[] raw=AxisMapping.position(t);int i=axisIndex(op);double target=rounded(raw[i]+delta(op));double[] dest=raw.clone();dest[i]=target;
  double[] normalized=home.relative(dest);
  if(!center(normalized[0])||!center(normalized[1]))return "Requested move would leave the central band; move safely nearer center first.";
  // Observed absolute behavior is not a guarantee across boots/modes. In the unexpected relative case,
  // this exact numeric token is also limited in magnitude, below the required 40 mm physical clearance.
  if(!Double.isFinite(target)||Math.abs(target)>RAW_TARGET_MAX)return "Raw target "+String.format(Locale.US,"%.3f",target)+" exceeds conservative ±25 mm fallback. It may move too far if interpreted as relative. See center-rebase instructions; do not force.";
  return "";
 }
 static final class Plan {
  final Protocol.Operation op;final HomeFrame home;final Telemetry prepared;final double target;final String command;
  private Plan(Protocol.Operation op,HomeFrame home,Telemetry ref){
   this.op=op;this.home=home;this.prepared=ref;target=rounded(AxisMapping.position(ref)[axisIndex(op)]+delta(op));
   command=String.format(Locale.US,"~G1 %s%.3f F60",axis(op),target);
  }
  static Plan build(Protocol.Operation op,HomeFrame home,Telemetry ref){
   if(ref==null||!ref.complete||!whyBlocked(op,home,ref,true).isEmpty())return null;
   return new Plan(op,home,ref);
  }
  boolean validFor(Protocol.Operation requested,Telemetry t,boolean allowLocal){
   return requested==op&&whyBlocked(op,home,prepared,true).isEmpty()&&whyBlocked(op,home,t,allowLocal).isEmpty()
    &&Protocol.xTrialMatch(t,prepared)&&Math.abs(rounded(AxisMapping.position(t)[axisIndex(op)]+delta(op))-target)<=0.15;
  }
  boolean sampleWithinRequest(Telemetry before,Telemetry sample){
   if(!horizontalClear(sample)||!sample.currentFileKnown||!sample.currentFileEmpty)return false;
   double[] p=AxisMapping.position(before),q=AxisMapping.position(sample);if(p==null||q==null||!home.nearCenter(sample))return false;
   int i=axisIndex(op);
   for(int j=0;j<3;j++)if(j!=i&&Math.abs(q[j]-p[j])>0.15)return false;
   return q[i]>=Math.min(p[i],target)-0.15&&q[i]<=Math.max(p[i],target)+0.15;
  }
  boolean expectedReadback(Telemetry after){
   if(after==null||!after.complete||!idle(after,false)||!horizontalClear(after)||!home.nearCenter(after))return false;
   double[] p=AxisMapping.position(prepared),q=AxisMapping.position(after);if(p==null||q==null)return false;
   int i=axisIndex(op);if(Math.abs(q[i]-target)>0.15)return false;
   for(int j=0;j<3;j++)if(j!=i&&Math.abs(q[j]-p[j])>0.15)return false;
   return Math.abs((q[i]-p[i])-delta(op))<=0.20;
  }
  boolean mayAdvance(boolean healthy,String observed,Telemetry after,Telemetry recovery){
   return healthy&&expectedObservation(op).equals(observed)&&expectedReadback(after)&&expectedReadback(recovery)&&Protocol.xTrialMatch(recovery,after);
  }
 }
}
