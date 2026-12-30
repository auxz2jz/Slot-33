package com.edgar.printerlab;
import java.util.*;
public class HomeVerificationTest {
 static void check(boolean v,String reason){if(!v)throw new AssertionError(reason);}
 static final String HOME="X:79.9981 Y:-74.9949 Z:152.801",
 ALL_CLEAR="X-max:0 Y-max:0 Z-max:0", Z_ACTIVE="X-max:0 Y-max:0 Z-max:1", ALL_ACTIVE="X-max:1 Y-max:1 Z-max:1";
 static Telemetry ready(String pos,String flags){return HomeWorkflowTest.ready(pos,flags);}
 static void expect(HomeVerification.Result r,HomeVerification.State state){check(r.state==state,r.reason+" expected "+state+" got "+r.state);if(state!=HomeVerification.State.ACCEPTED)check(r.frame==null,"no reference without acceptance");}
 public static void main(String[] args){
  Telemetry clear=ready(HOME,ALL_CLEAR),one=ready(HOME,Z_ACTIVE),all=ready(HOME,ALL_ACTIVE);
  HomeVerification.Window delayed=new HomeVerification.Window();
  // Most 0.3.17 probes at real physical home reported all clear; later all active with the same XYZ.
  for(int i=0;i<6;i++){HomeVerification.Result r=delayed.observe(clear,i*5000);expect(r,HomeVerification.State.WAITING);check(r.consecutive==0,"inactive switch never qualifies");}
  HomeVerification.Result r=delayed.observe(all,30000);expect(r,HomeVerification.State.WAITING);check(r.consecutive==1,"first active alone does not save");
  r=delayed.observe(all,35000);expect(r,HomeVerification.State.ACCEPTED);check(r.frame.allHomeFlagsActive&&r.attempts==8,"two consecutive active samples save actual raw Home");
  check(r.frame.relative(all)[2]==0,"saved software reference only");
  check(XYTrialSequence.Plan.build(Protocol.Operation.JOG_Z_DOWN,r.frame,all,5)==null,"cannot jog at home");
  HomeVerification.Window reset=new HomeVerification.Window();expect(reset.observe(one,0),HomeVerification.State.WAITING);expect(reset.observe(clear,5000),HomeVerification.State.WAITING);expect(reset.observe(one,10000),HomeVerification.State.WAITING);r=reset.observe(all,15000);expect(r,HomeVerification.State.ACCEPTED);check(!r.frame.allHomeFlagsActive,"previously accepted known X/Y clear at physical home still warned");
  HomeVerification.Window timeout=new HomeVerification.Window();expect(timeout.observe(clear,0),HomeVerification.State.WAITING);expect(timeout.observe(one,55000),HomeVerification.State.WAITING);expect(timeout.observe(all,60000),HomeVerification.State.TIMED_OUT);expect(timeout.observe(all,61000),HomeVerification.State.TIMED_OUT);
  HomeVerification.Window drift=new HomeVerification.Window();expect(drift.observe(clear,0),HomeVerification.State.WAITING);expect(drift.observe(ready("X:80.02 Y:-74.9949 Z:152.801",ALL_CLEAR),5000),HomeVerification.State.WAITING);expect(drift.observe(ready("X:80.042 Y:-74.9949 Z:152.801",ALL_ACTIVE),10000),HomeVerification.State.REFUSED);
  HomeVerification.Window changed=new HomeVerification.Window();expect(changed.observe(one,0),HomeVerification.State.WAITING);expect(changed.observe(ready("X:1 Y:-74.9949 Z:152.801",ALL_ACTIVE),5000),HomeVerification.State.REFUSED);
  expect(new HomeVerification.Window().observe(ready(HOME,"X-max:0 X-max:0 Y-max:0 Z-max:1"),0),HomeVerification.State.REFUSED);
  expect(new HomeVerification.Window().observe(ready(HOME,"X-max:0 Y-max:0"),0),HomeVerification.State.REFUSED);
  expect(new HomeVerification.Window().observe(HomeWorkflowTest.t(HOME,ALL_ACTIVE,"PAUSED","0","","0/100"),0),HomeVerification.State.REFUSED);
  expect(new HomeVerification.Window().observe(HomeWorkflowTest.t(HOME,ALL_ACTIVE,"READY","200","","0/100"),0),HomeVerification.State.REFUSED);
  expect(new HomeVerification.Window().observe(HomeWorkflowTest.t(HOME,ALL_ACTIVE,"READY","0","foo.gx","0/100"),0),HomeVerification.State.REFUSED);
  expect(new HomeVerification.Window().observe(HomeWorkflowTest.t(HOME,ALL_ACTIVE,"READY","0","","1/100"),0),HomeVerification.State.REFUSED);
  expect(new HomeVerification.Window().observe(new Telemetry(Collections.emptyMap()),0),HomeVerification.State.REFUSED);
  EndstopReport.Journal j=new EndstopReport.Journal();String clearSample=EndstopReport.sample(clear),allSample=EndstopReport.sample(all);
  check(j.observe(clearSample).contains("Initial observation"),"first observation recorded");
  check(j.observe(clearSample)==null,"unchanged flags no duplicate transition");
  String event=j.observe(allSample);check(event.contains("X=CLEAR Y=CLEAR Z=CLEAR")&&event.contains("X=ACTIVE Y=ACTIVE Z=ACTIVE")&&event.contains("XYZ=79.9981,-74.9949,152.801"),"explicit endstop change includes raw coordinate");
  check(j.observe(allSample)==null,"no double count");j.reset();check(j.observe(allSample).contains("Initial observation"),"host edit resets journal");
  System.out.println("PASS: observed delayed flags, stable original Home gate, two consecutive Z-active readings, timeout, movement/drift, unsafe/incomplete/unknown evidence refusal, transition journal.");
 }
}
