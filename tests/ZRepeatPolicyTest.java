package com.edgar.printerlab;

import java.util.*;
import java.util.concurrent.*;

public final class ZRepeatPolicyTest {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static Telemetry f(String xyz,String flags){return XYTrialSequenceTest.frame(xyz,flags,"READY","0","","0/100");}
 static final String CLEAR="X-max:0 Y-max:0 Z-max:0";
 static Telemetry z(double z){return f("X:5.06694 Y:-0.106225 Z:"+z,CLEAR);}
 static XYTrialSequence.HomeFrame home(double z){Telemetry t=f("X:79.9981 Y:-74.9949 Z:"+z,"X-max:1 Y-max:1 Z-max:1");return XYTrialSequence.HomeFrame.capture(t,t);}
 public static void main(String[] args)throws Exception{
  XYTrialSequence.HomeFrame h=home(152.801);
  Protocol.Operation down=Protocol.Operation.JOG_Z_REPEAT_DOWN,up=Protocol.Operation.JOG_Z_REPEAT_UP;
  List<XYTrialSequence.Plan> plans=new ArrayList<>();
  for(double start:new double[]{49.819,52.111,54.819})for(double amount:new double[]{0.5,1,5}){
   XYTrialSequence.Plan d=XYTrialSequence.Plan.build(down,h,z(start),amount);
   XYTrialSequence.Plan u=XYTrialSequence.Plan.build(up,h,z(start),amount);
   if(start==54.819&&amount==5){check(d!=null&&u==null,"upper fallback blocks 5 mm up from high end");plans.add(d);continue;}
   check(d!=null&&u!=null,"repeat supported without exact legacy start "+start+" / "+amount);
   check(d.expectedReadback(z(d.target))&&u.expectedReadback(z(u.target)),"absolute readback");
   check(!d.expectedReadback(z(start+d.target))&&!u.expectedReadback(z(start+u.target)),"relative result rejected");
   check(!d.expectedReadback(f("X:6 Y:-0.106225 Z:"+d.target,CLEAR)),"unexpected other axis rejected");
   check(!d.validFor(down,z(start+0.1),false),"changed reference rejected");
   check(!d.mayAdvance(true,"Not sure; fully stopped",z(d.target),z(d.target)),"physical observation required");
   check(d.mayAdvance(true,XYTrialSequence.jogObservation(down,amount),z(d.target),z(d.target)),"observed expected movement");

   if(start==49.819&&amount==5)plans.add(u);
  }
  check(XYTrialSequence.Plan.build(up,h,z(54.819),10)==null,"Z ten mm blocked");
  check(XYTrialSequence.Plan.build(down,h,z(72.0557),5)==null,"prior raw out-of-envelope blocked");
  check(XYTrialSequence.Plan.build(up,h,z(60),5)==null,"raw command too large");
  check(XYTrialSequence.Plan.build(down,h,z(44),5)==null,"absolute endpoint beyond central band");
  check(XYTrialSequence.Plan.build(down,home(75),z(50),5)==null,"unknown Home frame");
  check(XYTrialSequence.Plan.build(down,h,f("X:5 Y:0 Z:54","X-max:0 Y-max:0 Z-max:1"),5)==null,"active switch");
  check(XYTrialSequence.Plan.build(up,h,f("X:5 Y:0 Z:54","X-max:0 Y-max:0"),5)==null,"unknown switch");
  check(XYTrialSequence.Plan.build(down,h,f("X:90 Y:0 Z:54",CLEAR),5)==null,"off-center X");
  check(XYTrialSequence.Plan.build(Protocol.Operation.JOG_Z_DOWN,h,z(49.819),5)==null,"historical one-shot stays narrow");
  check(XYTrialSequence.Plan.build(Protocol.Operation.JOG_X_RIGHT,h,f("X:24 Y:0 Z:54",CLEAR),5)==null,"X/Y cap unchanged");
  check(!Protocol.control("127.0.0.1",1,down,()->true,(k,c,m)->{}).sent,"no typed plan, no mutation");
  ExecutorService pool=Executors.newFixedThreadPool(3);
  try{
   List<Future<?>> futures=new ArrayList<>();
   for(XYTrialSequence.Plan plan:plans)futures.add(pool.submit(()->{try{
    ControlTest.Scenario sc=new ControlTest.Scenario();sc.xyz=JogTest.coords(AxisMapping.position(plan.prepared));sc.endstopText=CLEAR;
    Protocol.ControlResult r=sc.run(plan.op,()->true,plan);
    check(r.sent&&r.acknowledged&&r.released&&r.samplesConsistent&&r.motionSamples==6&&r.readbackMatches,"wire repeat "+plan.op);
    check(Collections.frequency(sc.commands,plan.command)==1,"single send");
   }catch(Exception e){throw new RuntimeException(e);}}));
   futures.add(pool.submit(()->{try{
    XYTrialSequence.Plan plan=plans.get(0);ControlTest.Scenario sc=new ControlTest.Scenario();sc.xyz=JogTest.coords(AxisMapping.position(plan.prepared));sc.endstopText=CLEAR;sc.relativeJog=true;
    Protocol.ControlResult r=sc.run(plan.op,()->true,plan);
    check(r.sent&&!r.readbackMatches&&Collections.frequency(sc.commands,plan.command)==1,"relative readback mismatch and no replay");
   }catch(Exception e){throw new RuntimeException(e);}}));
   for(Future<?> future:futures)future.get();
  }finally{pool.shutdownNow();}
  System.out.println("PASS: repeated supervised Z up/down, flexible starts and step sizes, original one-shot and XY safeguards, absolute and relative checks, clear switches, paired stationary preflight, single wire send");
 }
}
