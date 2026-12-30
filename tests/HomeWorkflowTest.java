package com.edgar.printerlab;
public class HomeWorkflowTest {
 static void check(boolean v,String msg){if(!v)throw new AssertionError(msg);}
 static final String HOME="X:79.9981 Y:-74.9949 Z:152.801",CENTER="X:-0.042 Y:-0.032 Z:152.801",AT_HOME="X-max:1 Y-max:1 Z-max:1",STALE_XY="X-max:0 Y-max:0 Z-max:1";
 static Telemetry t(String pos,String flags,String state,String heat,String file,String bytes){return XYTrialSequenceTest.frame(pos,flags,state,heat,file,bytes);}
 static Telemetry ready(String pos,String flags){return t(pos,flags,"READY","0","","0/100");}
 public static void main(String[] args){
  Telemetry a=ready(HOME,STALE_XY),b=ready(HOME,AT_HOME);
  XYTrialSequence.HomeFrame h=XYTrialSequence.HomeFrame.capture(a,a);
  check(h!=null&&!h.allHomeFlagsActive,"v0.3.15 first five stable home attempts now produce warned read-only reference");
  check(XYTrialSequence.HomeFrame.capture(a,b)!=null&&!XYTrialSequence.HomeFrame.capture(a,b).allHomeFlagsActive,"fluctuating known home flags accepted with warning");
  check(XYTrialSequence.HomeFrame.capture(b,b).allHomeFlagsActive,"all-active pair");
  check(XYTrialSequence.Plan.build(Protocol.Operation.JOG_X_LEFT,h,a,5)==null&&XYTrialSequence.Plan.build(Protocol.Operation.JOG_X_LEFT,h,b,5)==null,"no move at Home whether flags stale or active");
  check(XYTrialSequence.HomeFrame.capture(a,ready(CENTER,STALE_XY))==null,"moved before capture ends");
  check(XYTrialSequence.HomeFrame.capture(a,ready(HOME,"X-max:0 Z-max:1"))==null,"unknown Y at Home rejected");
  check(XYTrialSequence.HomeFrame.capture(a,ready(HOME,"X-max:0 X-max:0 Y-max:0 Z-max:1"))==null,"duplicate X at Home rejected");
  check(XYTrialSequence.HomeFrame.capture(a,ready(HOME,"X-max:0 Y-max:0 Z-max:0"))==null,"no Z-home evidence rejected");
  check(XYTrialSequence.homeCaptureBlock(a,ready(CENTER,STALE_XY)).contains("changed"),"specific capture explanation");
  check(XYTrialSequence.homeSessionSafe(t(CENTER,STALE_XY,"PAUSED","0","","0/100")),"known local move state retains Home");
  Telemetry sentinel=t("X:-1000 Y:0 Z:152.801",STALE_XY,"PAUSED","0","","0/100");
  check(XYTrialSequence.homeSessionSafe(sentinel)&&!XYTrialSequence.idle(sentinel,true),"local sentinel retains Home, no move admission");
  check(!XYTrialSequence.homeSessionSafe(t(CENTER,STALE_XY,"PAUSED","0","active.gx","0/100")),"active file invalidates");
  check(!XYTrialSequence.homeSessionSafe(t(CENTER,STALE_XY,"READY","200","","0/100")),"heater target invalidates");
  check(!XYTrialSequence.homeSessionSafe(t(CENTER,STALE_XY,"PRINTING","0","","0/100")),"unexpected state invalidates");
  check(!XYTrialSequence.homeSessionSafe(t(CENTER,STALE_XY,"READY","0","","1/100")),"print bytes invalidate");
  Telemetry center=ready(CENTER,STALE_XY);
  check(XYTrialSequence.centerCaptureBlock(h,center,center).isEmpty(),"physical center paired READY accepted");
  check(XYTrialSequence.centerCaptureBlock(h,a,a).contains("central"),"still at Home gets positioning instruction");
  check(XYTrialSequence.centerCaptureBlock(h,t(CENTER,STALE_XY,"PAUSED","0","","0/100"),center).contains("PAUSED"),"local menu message, home retained");
  check(XYTrialSequence.centerCaptureBlock(h,center,ready("X:1 Y:-0.032 Z:152.801",STALE_XY)).contains("changed"),"center not stationary");
  Telemetry active=ready(CENTER,"X-max:1 Y-max:0 Z-max:1"),missing=ready(CENTER,"X-max:0 Z-max:1");
  check(XYTrialSequence.centerCaptureBlock(h,center,active).contains("X endstop ACTIVE"),"active switch differentiated");
  check(XYTrialSequence.centerCaptureBlock(h,center,missing).contains("Y endstop reading missing"),"unknown switch differentiated");
  check(XYTrialSequence.Plan.build(Protocol.Operation.JOG_X_LEFT,h,active,5)==null&&XYTrialSequence.Plan.build(Protocol.Operation.JOG_Y_FRONT,h,missing,5)==null,"no override");
  XYTrialSequence.Plan p=XYTrialSequence.Plan.build(Protocol.Operation.JOG_X_LEFT,h,center,5);
  check(p!=null&&p.command.equals("~G1 X-5.042 F60"),"warned home only allows normal bounded center plan");
  check(!p.validFor(p.op,active,false),"fresh preflight rejects active switch");
  System.out.println("PASS: observed fluctuating X/Y Home flags, exact Home rejection reasons, local PAUSED/sentinel retention, unsafe state invalidation, separate stationary center pair, active/missing endstop distinction, normal motion guards.");
 }
}
