package com.edgar.printerlab;
public class EndstopAssistTest {
 static final String ALL="X-max:1 Y-max:1 Z-max:1", CLEAR="X-max:0 Y-max:0 Z-max:0", XY="X-max:1 Y-max:1 Z-max:0", Z="X-max:0 Y-max:0 Z-max:1", XZ="X-max:1 Y-max:0 Z-max:1";
 static final String HOME="X:80 Y:-75 Z:152.8";
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static Telemetry t(String pos,String flags){return HomeWorkflowTest.ready(pos,flags);}
 static void step(EndstopAssist.Step s,Protocol.Operation op,double amount){check(s.op==op&&Math.abs(s.amount-amount)<0.001&&!s.complete,s.message);}
 static void hold(EndstopAssist.Step s){check(s.op==null&&!s.complete,s.message);}
 public static void main(String[] args){
  Telemetry home=t(HOME,ALL), partial=t(HOME,Z);
  HomeVerification.Window w=new HomeVerification.Window(true);
  check(w.observe(partial,0).state==HomeVerification.State.WAITING,"partial not strict");
  check(w.observe(home,5000).consecutive==1,"first all-active");
  check(w.observe(partial,10000).consecutive==0,"partial resets consecutive count");
  check(w.observe(home,15000).consecutive==1,"restart");
  HomeVerification.Result r=w.observe(home,20000);
  check(r.state==HomeVerification.State.ACCEPTED&&r.frame.allHomeFlagsActive,"strict capture");
  XYTrialSequence.HomeFrame h=r.frame;
  hold(EndstopAssist.next(h,home,home,false));
  hold(EndstopAssist.next(XYTrialSequence.HomeFrame.capture(partial,partial),partial,partial,true));
  check(EndstopAssist.next(h,home,home,true).complete,"all active at reference, no movement");
  Telemetry away=t("X:70 Y:-65 Z:147.8",CLEAR);
  step(EndstopAssist.next(h,away,away,true),Protocol.Operation.HOME_JOG_Z_UP,5);
  Telemetry z=t("X:70 Y:-65 Z:152.8",Z);
  step(EndstopAssist.next(h,z,z,true),Protocol.Operation.HOME_JOG_X_RIGHT,5);
  Telemetry xz=t("X:80 Y:-65 Z:152.8",XZ);
  step(EndstopAssist.next(h,xz,xz,true),Protocol.Operation.HOME_JOG_Y_BACK,5);
  Telemetry near=t("X:80 Y:-75 Z:152.3",XY);
  EndstopAssist.Step s=EndstopAssist.next(h,near,near,true);
  step(s,Protocol.Operation.HOME_JOG_Z_UP,0.5);
  XYTrialSequence.Plan plan=XYTrialSequence.Plan.build(s.op,h,near,s.amount);
  check(plan!=null&&Math.abs(plan.target-152.8)<0.001,"does not cross captured zero");
  Telemetry shortMove=t("X:80 Y:-75 Z:147.6",XY);
  s=EndstopAssist.next(h,shortMove,shortMove,true);
  check(s.op==Protocol.Operation.HOME_JOG_Z_UP&&s.amount<=5&&5.2-s.amount>=0.499,"leaves usable increment");
  hold(EndstopAssist.next(h,t(HOME,XY),t(HOME,XY),true));
  Telemetry shortRemain=t("X:80 Y:-75 Z:152.5",XY);
  hold(EndstopAssist.next(h,shortRemain,shortRemain,true));
  Telemetry earlyActive=t("X:70 Y:-65 Z:147.8",Z);
  hold(EndstopAssist.next(h,earlyActive,earlyActive,true));
  Telemetry missing=t("X:70 Y:-65 Z:147.8","X-max:0 Y-max:0");
  hold(EndstopAssist.next(h,missing,missing,true));
  hold(EndstopAssist.next(h,away,home,true));
  Telemetry outside=t("X:-31 Y:-65 Z:147.8",CLEAR);
  hold(EndstopAssist.next(h,outside,outside,true));
  Telemetry unsafe=HomeWorkflowTest.t("X:70 Y:-65 Z:147.8",CLEAR,"PAUSED","0","","0/100");
  hold(EndstopAssist.next(h,unsafe,unsafe,true));
  Telemetry blocked=HomeWorkflowTest.t("X:70 Y:-65 Z:147.8",CLEAR,"READY","200","","0/100");
  hold(EndstopAssist.next(h,blocked,blocked,true));
  // An active Z switch within the established tolerance is never approached again.
  Telemetry earlyNear=t("X:70 Y:-65 Z:152.4",Z);
  step(EndstopAssist.next(h,earlyNear,earlyNear,true),Protocol.Operation.HOME_JOG_X_RIGHT,5);
  System.out.println("PASS: strict paired Home capture, Z/X/Y priority, bounded raw target, clearance/near-boundary/unknown/active/mismatch/unsafe refusal.");
 }
}
