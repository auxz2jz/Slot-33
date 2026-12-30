package com.edgar.printerlab;
import java.util.*;
import java.util.concurrent.*;

public class HomeMotionPolicyTest {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static Telemetry f(String pos,String flags){return XYTrialSequenceTest.frame(pos,flags,"READY","0","","0/100");}
 static final String ALL="X-max:1 Y-max:1 Z-max:1",CLEAR="X-max:0 Y-max:0 Z-max:0";
 public static void main(String[] args)throws Exception{
  Telemetry actual=f("X:79.9981 Y:-74.9949 Z:152.801",ALL);
  XYTrialSequence.HomeFrame h=XYTrialSequence.HomeFrame.capture(actual,actual);
  check(HomeMotionPolicy.usableHome(h),"observed home");
  Protocol.Operation[] away={Protocol.Operation.HOME_JOG_X_LEFT,Protocol.Operation.HOME_JOG_Y_FRONT,Protocol.Operation.HOME_JOG_Z_DOWN};
  Protocol.Operation[] toward={Protocol.Operation.HOME_JOG_X_RIGHT,Protocol.Operation.HOME_JOG_Y_BACK,Protocol.Operation.HOME_JOG_Z_UP};
  for(int i=0;i<3;i++){
   XYTrialSequence.Plan plan=XYTrialSequence.Plan.build(away[i],h,actual,1);
   check(plan!=null,"away from active Home "+away[i]);
   check(XYTrialSequence.Plan.build(toward[i],h,actual,1)==null,"toward active Home blocked "+toward[i]);
   double[] dest=AxisMapping.position(actual);dest[i]=plan.target;
   String flags=ALL.replace(XYTrialSequence.axis(away[i])+"-max:1",XYTrialSequence.axis(away[i])+"-max:0");
   Telemetry finalPos=f(JogTest.coords(dest),flags);
   check(plan.expectedReadback(finalPos)&&plan.sampleWithinRequest(actual,finalPos),"matches inward move");
   check(XYTrialSequence.Plan.build(toward[i],h,finalPos,1)!=null,"may return to Home");
   check(XYTrialSequence.Plan.build(toward[i],h,finalPos,5)==null,"no overshoot toward Home");
   check(!plan.expectedReadback(actual),"unchanged refused");
  }
  Telemetry reboot=f("X:0 Y:0 Z:0",ALL);
  XYTrialSequence.HomeFrame zero=XYTrialSequence.HomeFrame.capture(reboot,reboot);
  check(XYTrialSequence.Plan.build(away[0],zero,reboot,5).command.equals("~G1 X-5.000 F60"),"boot at home raw zero");
  Telemetry central=f("X:0 Y:0 Z:75",CLEAR);
  check(XYTrialSequence.Plan.build(away[2],h,central,5)!=null,"old raw +/-25 no longer applies");
  check(XYTrialSequence.Plan.build(away[2],h,central,10)==null,"Z step limited to five");
  check(XYTrialSequence.Plan.build(away[0],h,f("X:-28 Y:0 Z:75",CLEAR),5)==null,"110 limit");
  check(XYTrialSequence.Plan.build(away[0],h,f("X:0 Y:0 Z:75","X-max:1 Y-max:0 Z-max:0"),1)==null,"unexpected active switch");
  check(XYTrialSequence.Plan.build(away[0],h,f("X:0 Y:0 Z:75","X-max:0 Z-max:0"),1)==null,"missing switch");
  check(XYTrialSequence.Plan.build(away[0],h,f("X:0 Y:0 Z:75","X-max:0 X-max:1 Y-max:0 Z-max:0"),1)==null,"duplicate switch");
  XYTrialSequence.Plan plan=XYTrialSequence.Plan.build(away[0],h,actual,1);
  ExecutorService pool=Executors.newFixedThreadPool(5);
  List<Future<?>> runs=new ArrayList<>();
  try{
   for(int which=0;which<5;which++){final int n=which;runs.add(pool.submit(()->{try{
    ControlTest.Scenario sc=new ControlTest.Scenario();sc.xyz="X:79.9981 Y:-74.9949 Z:152.801";sc.endstopText=ALL;sc.releaseMovedSwitch=true;
    if(n==3||n==4){if(n==4)sc.file="job.gx";Protocol.ControlResult r=sc.run(Protocol.Operation.PROFILE_HOME_ALL,()->true);
     check(n==3?r.sent&&r.acknowledged&&r.released&&r.motionSamples==4&&Collections.frequency(sc.commands,"~G28 X Y Z")==1:!r.sent&&!sc.mutating(),"home preflight "+n);return;}
    sc.modeAck=n!=1;sc.shiftAfterMode=n==2;
    Protocol.ControlResult r=sc.run(plan.op,()->true,plan);
    if(n==0){check(r.sent&&r.absoluteModeAcknowledged&&r.acknowledged&&r.released&&r.samplesConsistent&&r.readbackMatches,"mode then inward move");check(sc.commands.get(11).equals("~G90")&&sc.commands.get(17).equals(plan.command)&&Collections.frequency(sc.commands,plan.command)==1,"order and no replay");}
    else check(!r.sent&&!sc.mutating()&&r.released,"missing mode acknowledgement or shifted position blocked");
   }catch(Exception e){throw new RuntimeException(e);}}));}
   for(Future<?> f:runs)f.get();
  }finally{pool.shutdownNow();}
  System.out.println("PASS: all six directions from captured Home, variable raw origin, home/110 mm limits, endstops, explicit mode gate, paired Home preflight and no command on refusal.");
 }
}
