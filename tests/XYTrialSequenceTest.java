package com.edgar.printerlab;
import java.util.*;
import java.util.concurrent.*;
public class XYTrialSequenceTest {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static Telemetry frame(String xyz,String endstop,String state,String heater,String file,String progress){
  Map<String,String> m=new LinkedHashMap<>();
  m.put("Session","Control Success V2.1.\nok");
  m.put("~M115","Machine Type: FlashForge Adventurer III Pro\nFirmware: v2.0.9\nX: 150 Y: 150 Z: 150\nok");
  m.put("~M105","T0:16/"+heater+" B:2/0\nok");
  m.put("~M114",xyz+" A:0 B:0\nok");
  m.put("~M119",Protocol.sanitizeStatusReply("Endstop: "+endstop+"\nMachineStatus: "+state+"\nMoveMode: "+state+"\nCurrentFile: "+file+"\nok"));
  m.put("~M27","SD printing byte "+progress+"\nok");m.put("~M602","Control Release.\nok");
  return new Telemetry(m);
 }
 static final String CLEAR="X-max:0 Y-max:0 Z-max:1";
 static Telemetry f(String xyz){return frame(xyz,CLEAR,"READY","0","","0/100");}
 public static void main(String[] args)throws Exception{
  Telemetry homed=frame("X:78.314 Y:-74.995 Z:152.801","X-max:1 Y-max:1 Z-max:1","READY","0","","0/100");
  XYTrialSequence.HomeFrame home=XYTrialSequence.HomeFrame.capture(homed,homed);
  check(home!=null&&Arrays.equals(home.relative(homed),new double[]{0,0,0}),"nonzero physical home defines zero");
  check(XYTrialSequence.HomeFrame.capture(homed,f("X:0 Y:0 Z:0"))==null,"unstable home refused");
  XYTrialSequence.HomeFrame warning=XYTrialSequence.HomeFrame.capture(f("X:78.314 Y:-74.995 Z:152.801"),f("X:78.314 Y:-74.995 Z:152.801"));check(warning!=null&&!warning.allHomeFlagsActive,"known clear horizontal flags warning; physical Home confirmation still required");
  check(XYTrialSequence.HomeFrame.capture(homed,frame("X:78.314 Y:-74.995 Z:152.801",CLEAR,"PAUSED","0","","0/100"))==null,"home requires READY");
  String[] start={"X:3.314 Y:0.005 Z:152.801","X:3.314 Y:-9.995 Z:152.801","X:-6.686 Y:-9.995 Z:152.801","X:3.314 Y:-9.995 Z:152.801"};
  String[] end={"X:3.314 Y:-9.995 Z:152.801","X:-6.686 Y:-9.995 Z:152.801","X:3.314 Y:-9.995 Z:152.801","X:3.314 Y:0.005 Z:152.801"};
  String[] cmd={"~G1 Y-9.995 F60","~G1 X-6.686 F60","~G1 X3.314 F60","~G1 Y0.005 F60"};
  check(home.nearCenter(f(start[0]))&&Math.abs(home.relative(f(start[0]))[0]-75)<0.0001&&Math.abs(home.relative(f(start[0]))[1]-75)<0.0001,"center relative to arbitrary raw home");
  check(XYTrialSequence.Plan.build(XYTrialSequence.at(0),home,f("X:3.314 Y:-63.2677 Z:152.801"))==null,"near back physical edge refused");
  check(XYTrialSequence.Plan.build(XYTrialSequence.at(0),home,f("X:3.314 Y:-29.995 Z:152.801"))==null,"destination outside central band refused");
  XYTrialSequence.HomeFrame zero=XYTrialSequence.HomeFrame.capture(frame("X:0 Y:0 Z:0","X-max:1 Y-max:1 Z-max:1","READY","0","","0/100"),frame("X:0 Y:0 Z:0","X-max:1 Y-max:1 Z-max:1","READY","0","","0/100"));
  check(XYTrialSequence.Plan.build(XYTrialSequence.at(0),zero,f("X:-75 Y:75 Z:0"))==null,"unsafe relative fallback token refused");
  Protocol.ControlResult missing=Protocol.control("127.0.0.1",1,XYTrialSequence.at(0),f(start[0]),null,()->true,(k,c,m)->{});
  check(!missing.sent,"no plan means no motion");
  ExecutorService pool=Executors.newFixedThreadPool(4);List<Future<?>> futures=new ArrayList<>();
  try{
   for(int i=0;i<4;i++){
    final int n=i;Protocol.Operation op=XYTrialSequence.at(i);Telemetry before=f(start[i]),after=f(end[i]);
    XYTrialSequence.Plan plan=XYTrialSequence.Plan.build(op,home,before);
    check(plan!=null&&plan.command.equals(cmd[i]),"computed command "+i);
    check(plan.validFor(op,before,false)&&!plan.validFor(op,after,false),"fresh paired reference "+i);
    check(plan.expectedReadback(after),"readback "+i);
    check(plan.mayAdvance(true,XYTrialSequence.expectedObservation(op),after,after),"expected observed+readback passes "+i);
    check(!plan.mayAdvance(false,XYTrialSequence.expectedObservation(op),after,after),"unhealthy blocks "+i);
    check(!plan.mayAdvance(true,"No visible movement; fully stopped",after,after),"no movement blocks "+i);
    check(!plan.mayAdvance(true,XYTrialSequence.expectedObservation(op),null,after),"lost postflight blocks "+i);
    check(!plan.mayAdvance(true,XYTrialSequence.expectedObservation(op),after,before),"mismatched recovery blocks "+i);
    Telemetry wrongZ=f(end[i].replace("Z:152.801","Z:151.801"));
    check(!plan.expectedReadback(wrongZ)&&!plan.sampleWithinRequest(before,wrongZ),"other axis movement blocks "+i);
    Telemetry limit=frame(end[i],CLEAR.replace("Y-max:0","Y-max:1"),"READY","0","","0/100");
    check(!plan.expectedReadback(limit)&&!plan.sampleWithinRequest(before,limit),"late endstop blocks "+i);
    check(XYTrialSequence.Plan.build(op,null,before)==null,"missing home blocks "+i);
    check(XYTrialSequence.Plan.build(op,home,frame(start[i],CLEAR.replace("X-max:0","X-max:1"),"READY","0","","0/100"))==null,"either horizontal endstop blocks "+i);
    check(XYTrialSequence.Plan.build(op,home,frame(start[i],CLEAR+" X-max:0","READY","0","","0/100"))==null,"duplicate endstop blocks "+i);
    check(XYTrialSequence.Plan.build(op,home,frame(start[i],CLEAR,"READY","100","","0/100"))==null,"heat blocks "+i);
    check(XYTrialSequence.Plan.build(op,home,frame(start[i],CLEAR,"READY","0","job.gx","0/100"))==null,"file blocks "+i);
    Telemetry local=frame(start[i],CLEAR,"PAUSED","0","","0/100");
    check(XYTrialSequence.Plan.build(op,home,local)!=null&&!plan.validFor(op,local,false),"local PAUSED capture only "+i);
    futures.add(pool.submit(()->{try{
     ControlTest.Scenario sc=new ControlTest.Scenario();sc.xyz=start[n];sc.endstopText=CLEAR;Protocol.ControlResult r=sc.run(op,()->true,plan);
     check(r.sent&&r.acknowledged&&r.released&&r.motionSamples==6&&r.samplesConsistent,"healthy 6 samples "+n);
     check(Collections.frequency(sc.commands,cmd[n])==1&&sc.commands.get(11).equals(cmd[n]),"exact single send after double preflight "+n);
     check(plan.expectedReadback(new Telemetry(r.after)),"mock postflight "+n);
     sc=new ControlTest.Scenario();sc.xyz=start[n].replace("Z:152.801","Z:151.801");sc.endstopText=CLEAR;r=sc.run(op,()->true,plan);
     check(!r.sent&&!sc.mutating(),"changed Z blocks wire "+n);
     sc=new ControlTest.Scenario();sc.xyz=start[n];sc.endstopText=CLEAR;sc.failAction=true;r=sc.run(op,()->true,plan);
     check(r.sent&&!r.acknowledged&&Collections.frequency(sc.commands,cmd[n])==1,"no replay "+n);
    }catch(Exception e){throw new RuntimeException(e);}}));
   }
   check(XYTrialSequence.at(-1)==null&&XYTrialSequence.at(4)==null,"out of range has no step");
   for(Future<?> f:futures)f.get();
  }finally{pool.shutdownNow();}
  System.out.println("PASS: arbitrary raw physical home, central relative frame, four dynamic single-send XY trials, clearance-band and fallback, late endstop, heat/job/PAUSED, cross-axis, recovery and no replay.");
 }
}
