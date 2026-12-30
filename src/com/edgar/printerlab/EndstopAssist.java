package com.edgar.printerlab;

/**
 * Supervised return toward a previously verified physical Home, NOT firmware
 * homing or open-loop switch seeking. Never command past the saved reference.
 */
final class EndstopAssist {
 static final double MAX_STEP=5, MIN_STEP=0.5;
 static final String[] AXES={"X","Y","Z"};
 static final Protocol.Operation[] TOWARD={Protocol.Operation.HOME_JOG_X_RIGHT,Protocol.Operation.HOME_JOG_Y_BACK,Protocol.Operation.HOME_JOG_Z_UP};
 static final class Step {
  final Protocol.Operation op; final double amount; final String message;
  final boolean complete;
  Step(Protocol.Operation op,double amount,String message,boolean complete){this.op=op;this.amount=amount;this.message=message;this.complete=complete;}
 }
 private static Step hold(String why){return new Step(null,0,why,false);}
 static Step next(XYTrialSequence.HomeFrame home,Telemetry current,Telemetry verified,boolean strictSession){
  if(!strictSession||home==null||!home.allHomeFlagsActive)return hold("Use Capture switch-verified Home after touchscreen Home. All three switches must report active in two stationary samples.");
  if(current==null||verified==null||!current.complete||!verified.complete||!XYTrialSequence.idle(current,false)||!XYTrialSequence.idle(verified,false)||!XYTrialSequence.stationary(verified,current))return hold("No verified stationary idle position. Recapture at physical Home; do not seek a switch.");
  if(!HomeMotionPolicy.currentSafe(home,current)||!HomeMotionPolicy.currentSafe(home,verified))return hold("Endstop or position inconsistent with saved Home. Stop and use touchscreen Home.");
  double[] p=home.relative(current);
  // Raise first, then X and Y; do not continue other axes if one is unresolved.
  for(int i:new int[]{2,0,1}){
   if(Protocol.axisEndstopActive(current,AXES[i]))continue;
   if(p[i]<MIN_STEP)return hold(AXES[i]+" switch CLEAR at/near saved boundary. No further approach allowed. Use touchscreen Home.");
   // Floor to the permitted interior; cap each supervised move at 5 mm.
   double amount=Math.min(MAX_STEP,Math.floor(p[i]*1000+1e-8)/1000);
   if(amount<MIN_STEP)return hold(AXES[i]+" remaining travel below 0.5 mm. Use touchscreen Home.");
   // Leave a usable final increment instead of a sub-minimum remainder.
   if(p[i]>MAX_STEP&&p[i]-MAX_STEP<MIN_STEP)amount=Math.floor((p[i]-MIN_STEP)*1000)/1000;
   String reason=HomeMotionPolicy.whyBlocked(TOWARD[i],home,current,amount);
   if(!reason.isEmpty())return hold(reason);
   return new Step(TOWARD[i],amount,AXES[i]+" switch CLEAR. Next bounded step toward saved Home.",false);
  }
  return new Step(null,0,"All three switches report ACTIVE near saved Home. Visually verify right / rear / high. This is not a firmware Home or coordinate reset.",true);
 }
}
