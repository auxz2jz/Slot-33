package com.edgar.printerlab;
public class ReferenceContinuityTest {
 static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
 static final String ALL="X-max:1 Y-max:1 Z-max:1", X="X-max:0 Y-max:1 Z-max:1", XY="X-max:0 Y-max:0 Z-max:1", CLEAR="X-max:0 Y-max:0 Z-max:0";
 static Telemetry f(String p,String flags,String state){return XYTrialSequenceTest.frame(p,flags,state,"0","","0/100");}
 static final Telemetry home=f("X:80 Y:-75 Z:152.8",ALL,"READY");
 static ReferenceContinuity tracker(){return new ReferenceContinuity(XYTrialSequence.HomeFrame.capture(home,home),home,1000);}
 static void expect(ReferenceContinuity t,Telemetry v,long n,ReferenceContinuity.State state){check(t.observe(v,n)==state,t.reason()+" expected "+state+" got "+t.state());}
 public static void main(String[] args){
  ReferenceContinuity t=tracker();
  Telemetry x=f("X:75 Y:-75 Z:152.8",X,"READY"),y=f("X:75 Y:-70 Z:152.8",XY,"READY"),z=f("X:75 Y:-70 Z:147.8",CLEAR,"READY");
  expect(t,f("X:75 Y:-75 Z:152.8",X,"PAUSED"),5000,ReferenceContinuity.State.WAITING);
  expect(t,x,8000,ReferenceContinuity.State.WAITING);expect(t,x,13000,ReferenceContinuity.State.READY);
  expect(t,y,18000,ReferenceContinuity.State.WAITING);expect(t,y,23000,ReferenceContinuity.State.READY);
  expect(t,z,28000,ReferenceContinuity.State.WAITING);expect(t,z,33000,ReferenceContinuity.State.READY);
  check(t.home.relative(z)[0]==5&&t.home.relative(z)[1]==5&&Math.abs(t.home.relative(z)[2]-5)<0.001,"same saved Home");
  t.suspend("background");expect(t,z,38000,ReferenceContinuity.State.WAITING);expect(t,z,43000,ReferenceContinuity.State.READY);
  t.missing(47000,"transient");expect(t,z,50000,ReferenceContinuity.State.WAITING);expect(t,z,55000,ReferenceContinuity.State.READY);
  Telemetry outside=f("X:-40 Y:-70 Z:147.8",CLEAR,"READY");
  expect(t,outside,60000,ReferenceContinuity.State.WAITING);expect(t,outside,65000,ReferenceContinuity.State.OUTSIDE_PILOT);
  check(XYTrialSequence.Plan.build(Protocol.Operation.HOME_JOG_X_RIGHT,t.home,outside,5)==null,"old physical motion envelope stays strict");
  expect(t,z,70000,ReferenceContinuity.State.WAITING);expect(t,z,75000,ReferenceContinuity.State.READY);
  Telemetry wrong=f("X:75 Y:-70 Z:147.8","X-max:1 Y-max:0 Z-max:0","READY");
  expect(t,wrong,80000,ReferenceContinuity.State.WAITING);expect(t,z,85000,ReferenceContinuity.State.WAITING);expect(t,z,90000,ReferenceContinuity.State.READY);
  expect(t,wrong,95000,ReferenceContinuity.State.WAITING);expect(t,wrong,100000,ReferenceContinuity.State.LOST);
  expect(t,home,105000,ReferenceContinuity.State.LOST);
  t=tracker();expect(t,x,62000,ReferenceContinuity.State.LOST);
  t=tracker();Telemetry zero=f("X:0 Y:0 Z:0",CLEAR,"READY");expect(t,zero,5000,ReferenceContinuity.State.WAITING);expect(t,zero,10000,ReferenceContinuity.State.LOST);
  t=tracker();expect(t,XYTrialSequenceTest.frame("X:75 Y:-70 Z:147.8",CLEAR,"PRINTING","200","test.gx","10/100"),5000,ReferenceContinuity.State.LOST);
  t=tracker();Telemetry unknown=f("X:75 Y:-70 Z:147.8","X-max:0 Y-max:0","READY");expect(t,unknown,5000,ReferenceContinuity.State.WAITING);expect(t,z,10000,ReferenceContinuity.State.WAITING);expect(t,z,15000,ReferenceContinuity.State.READY);
  System.out.println("PASS: home continuity through touchscreen, spontaneous normal movement, background, transient failure and out-of-pilot position; two READY samples; sticky loss on contradictory coordinates, reset, job, gap; no relaxed travel gates.");
 }
}
