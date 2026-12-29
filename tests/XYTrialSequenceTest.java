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
  String[] start={"X:20.0022 Y:10 Z:152.777","X:20.0022 Y:0 Z:152.777","X:10 Y:0 Z:152.777","X:20 Y:0 Z:152.777"};
  String[] end={"X:20.0022 Y:0 Z:152.777","X:10 Y:0 Z:152.777","X:20 Y:0 Z:152.777","X:20 Y:10 Z:152.777"};
  String[] cmd={"~G1 Y0 F60","~G1 X10 F60","~G1 X20 F60","~G1 Y10 F60"};
  ExecutorService pool=Executors.newFixedThreadPool(4);List<Future<?>> futures=new ArrayList<>();
  try{
   for(int i=0;i<4;i++){
    final int n=i;Protocol.Operation op=XYTrialSequence.at(i);Telemetry before=f(start[i]),after=f(end[i]);
    check(op.command.equals(cmd[i]),"fixed command "+i);
    check(XYTrialSequence.eligible(op,before,false),"origin "+i);
    check(!XYTrialSequence.eligible(op,after,false),"already at target blocked "+i);
    check(XYTrialSequence.expectedReadback(op,before,after),"readback "+i);
    check(XYTrialSequence.mayAdvance(op,true,XYTrialSequence.expectedObservation(op),before,after,after),"expected observed+readback passes "+i);
    check(!XYTrialSequence.mayAdvance(op,false,XYTrialSequence.expectedObservation(op),before,after,after),"unhealthy blocks "+i);
    check(!XYTrialSequence.mayAdvance(op,true,"No visible movement; fully stopped",before,after,after),"no movement blocks "+i);
    check(!XYTrialSequence.mayAdvance(op,true,XYTrialSequence.expectedObservation(op),null,after,after),"lost baseline blocks "+i);
    check(!XYTrialSequence.mayAdvance(op,true,XYTrialSequence.expectedObservation(op),before,after,before),"mismatched recovery blocks "+i);
    Telemetry wrongZ=f(end[i].replace("Z:152.777","Z:151.777"));
    check(!XYTrialSequence.expectedReadback(op,before,wrongZ)&&!XYTrialSequence.sampleWithinRequest(op,before,wrongZ),"other axis movement blocks "+i);
    check(!XYTrialSequence.eligible(op,frame(start[i],CLEAR.replace(XYTrialSequence.axis(op)+"-max:0",XYTrialSequence.axis(op)+"-max:1"),"READY","0","","0/100"),false),"active endstop blocks "+i);
    check(!XYTrialSequence.eligible(op,frame(start[i],CLEAR+" "+XYTrialSequence.axis(op)+"-max:0","READY","0","","0/100"),false),"duplicate endstop blocks "+i);
    check(!XYTrialSequence.eligible(op,frame(start[i],CLEAR,"READY","100","","0/100"),false),"heat blocks "+i);
    check(!XYTrialSequence.eligible(op,frame(start[i],CLEAR,"READY","0","job.gx","0/100"),false),"file blocks "+i);
    check(!XYTrialSequence.eligible(op,frame(start[i],CLEAR,"PAUSED","0","","0/100"),false)&&XYTrialSequence.eligible(op,frame(start[i],CLEAR,"PAUSED","0","","0/100"),true),"local PAUSED capture only "+i);
    futures.add(pool.submit(()->{try{
     ControlTest.Scenario sc=new ControlTest.Scenario();sc.xyz=start[n];sc.endstopText=CLEAR;Protocol.ControlResult r=sc.run(op,()->true);
     check(r.sent&&r.acknowledged&&r.released&&r.motionSamples==6&&r.samplesConsistent,"healthy 6 samples "+n);
     check(Collections.frequency(sc.commands,cmd[n])==1&&sc.commands.get(11).equals(cmd[n]),"exact fixed single send after double preflight "+n);
     check(XYTrialSequence.expectedReadback(op,before,new Telemetry(r.after)),"mock postflight "+n);
     sc=new ControlTest.Scenario();sc.xyz=start[n];sc.endstopText=CLEAR;sc.referenceXYZ=start[n].replace("Z:152.777","Z:151.777");r=sc.run(op,()->true);
     check(!r.sent&&!sc.mutating(),"changed Z blocks wire "+n);
     sc=new ControlTest.Scenario();sc.xyz=start[n];sc.endstopText=CLEAR;sc.failAction=true;r=sc.run(op,()->true);
     check(r.sent&&!r.acknowledged&&Collections.frequency(sc.commands,cmd[n])==1,"no replay "+n);
    }catch(Exception e){throw new RuntimeException(e);}}));
   }
   check(XYTrialSequence.at(-1)==null&&XYTrialSequence.at(4)==null,"out of range has no step");
   for(Future<?> f:futures)f.get();
  }finally{pool.shutdownNow();}
  System.out.println("PASS: all four fixed XY trials; origin, exact single send, endstop/job/heat/PAUSED, cross-axis mismatch, result/recovery gates and no replay.");
 }
}
