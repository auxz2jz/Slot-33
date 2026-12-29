package com.edgar.printerlab;

/** Four fixed, individually supervised trials, not a general-purpose motion envelope. */
final class XYTrialSequence {
 static final Protocol.Operation[] STEPS={Protocol.Operation.XY_Y_BACK,Protocol.Operation.XY_X_LEFT,Protocol.Operation.XY_X_RIGHT,Protocol.Operation.XY_Y_FRONT};
 static Protocol.Operation at(int stage){return stage>=0&&stage<STEPS.length?STEPS[stage]:null;}
 static boolean isStep(Protocol.Operation op){for(Protocol.Operation s:STEPS)if(s==op)return true;return false;}
 static Protocol.Operation fromKind(String kind){for(Protocol.Operation s:STEPS)if(s.name().equals(kind))return s;return null;}
 static String axis(Protocol.Operation op){return op==Protocol.Operation.XY_Y_BACK||op==Protocol.Operation.XY_Y_FRONT?"Y":"X";}
 static int axisIndex(Protocol.Operation op){return axis(op).equals("Y")?1:0;}
 static double target(Protocol.Operation op){switch(op){case XY_Y_BACK:return 0;case XY_X_LEFT:return 10;case XY_X_RIGHT:return 20;case XY_Y_FRONT:return 10;default:throw new IllegalArgumentException();}}
 static double origin(Protocol.Operation op){switch(op){case XY_Y_BACK:case XY_X_RIGHT:return 10;case XY_X_LEFT:return 20;case XY_Y_FRONT:return 0;default:throw new IllegalArgumentException();}}
 static String direction(Protocol.Operation op){switch(op){case XY_Y_BACK:return "toward back";case XY_Y_FRONT:return "toward front";case XY_X_LEFT:return "left";case XY_X_RIGHT:return "right";default:throw new IllegalArgumentException();}}
 static String expectedObservation(Protocol.Operation op){return "Moved "+direction(op)+" about 1 cm; fully stopped";}
 static String window(Protocol.Operation op){return axis(op)+" "+(int)(origin(op)-2)+" to "+(int)(origin(op)+2)+" mm";}
 static boolean eligible(Protocol.Operation op,Telemetry t,boolean allowLocal){
  if(!isStep(op)||t==null||t.acknowledged!=Protocol.QUERIES.length||!Protocol.supported(t)||!(Protocol.ready(t)||(allowLocal&&ControlPolicy.localPaused(t)))||!t.idleByteCounter||!t.currentFileKnown||!t.currentFileEmpty||!Protocol.axisEndstopClear(t,axis(op)))return false;
  double[] p=AxisMapping.position(t);
  return p!=null&&Math.abs(p[axisIndex(op)]-origin(op))<=2.0;
 }
 static boolean stationary(Telemetry a,Telemetry b){
  double[] p=AxisMapping.position(a),q=AxisMapping.position(b);
  if(p==null||q==null)return false;
  for(double d:AxisMapping.delta(p,q))if(Math.abs(d)>0.03)return false;
  return true;
 }
 static boolean sampleWithinRequest(Protocol.Operation op,Telemetry before,Telemetry sample){
  if(!isStep(op)||!Protocol.axisEndstopClear(sample,axis(op)))return false;
  double[] p=AxisMapping.position(before),q=AxisMapping.position(sample);if(p==null||q==null)return false;
  int i=axisIndex(op);
  for(int j=0;j<3;j++)if(j!=i&&Math.abs(q[j]-p[j])>0.15)return false;
  return q[i]>=Math.min(p[i],target(op))-0.15&&q[i]<=Math.max(p[i],target(op))+0.15;
 }
 static boolean expectedReadback(Protocol.Operation op,Telemetry before,Telemetry after){
  if(!isStep(op)||before==null||after==null||!before.complete||!after.complete||!eligible(op,before,true)||!Protocol.supported(after)||!Protocol.ready(after)||!after.idleByteCounter||!after.currentFileKnown||!after.currentFileEmpty||!Protocol.axisEndstopClear(after,axis(op)))return false;
  double[] p=AxisMapping.position(before),q=AxisMapping.position(after); if(p==null||q==null)return false;
  int i=axisIndex(op); if(Math.abs(q[i]-target(op))>0.15)return false;
  for(int j=0;j<3;j++)if(j!=i&&Math.abs(q[j]-p[j])>0.15)return false;
  double d=q[i]-p[i]; return Math.signum(d)==Math.signum(target(op)-origin(op))&&Math.abs(d)>=7.8&&Math.abs(d)<=12.2;
 }
 static boolean mayAdvance(Protocol.Operation op,boolean acknowledgedHealthy,String observed,Telemetry before,Telemetry after,Telemetry recovery){
  return isStep(op)&&acknowledgedHealthy&&expectedObservation(op).equals(observed)&&expectedReadback(op,before,after)&&expectedReadback(op,before,recovery)&&Protocol.xTrialMatch(recovery,after);
 }
}
