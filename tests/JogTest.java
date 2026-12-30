package com.edgar.printerlab;
import java.util.*;
import java.util.concurrent.*;
public class JogTest {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static final String CLEAR="X-max:0 Y-max:0 Z-max:0";
 static Telemetry f(String xyz){return XYTrialSequenceTest.frame(xyz,CLEAR,"READY","0","","0/100");}
 static Telemetry endstop(String xyz,String flags){return XYTrialSequenceTest.frame(xyz,flags,"READY","0","","0/100");}
 static String coords(double[] v){return String.format(Locale.US,"X:%.3f Y:%.3f Z:%.3f",v[0],v[1],v[2]);}
 public static void main(String[] args)throws Exception{
  // Actual reported physical home in the verified v0.3.14 diagnostic.
  Telemetry oldHome=endstop("X:79.998 Y:-74.995 Z:152.801","X-max:1 Y-max:1 Z-max:1");
  XYTrialSequence.HomeFrame home=XYTrialSequence.HomeFrame.capture(oldHome,oldHome);
  check(home!=null,"real home");
  Telemetry central=endstop("X:-0.042 Y:-0.032 Z:152.801","X-max:0 Y-max:0 Z-max:1");
  Protocol.Operation[] ops={Protocol.Operation.JOG_X_LEFT,Protocol.Operation.JOG_X_RIGHT,Protocol.Operation.JOG_Y_BACK,Protocol.Operation.JOG_Y_FRONT};
  for(Protocol.Operation op:ops)for(double amount:new double[]{0.5,1,5,10}){
   XYTrialSequence.Plan plan=XYTrialSequence.Plan.build(op,home,central,amount);check(plan!=null,"eligible "+op+" "+amount);
   double[] expected=AxisMapping.position(central);expected[XYTrialSequence.axisIndex(op)]+=XYTrialSequence.delta(op,amount);
   Telemetry finalPos=endstop(coords(expected),"X-max:0 Y-max:0 Z-max:1");
   check(plan.expectedReadback(finalPos)&&plan.mayAdvance(true,XYTrialSequence.jogObservation(op,amount),finalPos,finalPos),"expected complete");
   check(!plan.expectedReadback(central)&&!plan.mayAdvance(false,XYTrialSequence.jogObservation(op,amount),finalPos,finalPos),"unchanged or unhealthy refused");
   check(!plan.mayAdvance(true,"Not sure; fully stopped",finalPos,finalPos),"physical confirmation required");
   check(!plan.validFor(op,endstop("X:-0.102 Y:-0.032 Z:152.801","X-max:0 Y-max:0 Z-max:1"),false),"changed even 0.06 mm reference");
   check(XYTrialSequence.Plan.build(op,home,central,2)==null,"invalid amount blocked");
  }
  check(XYTrialSequence.Plan.build(ops[0],home,f("X:-75 Y:0 Z:152.801"),10)==null,"outside XY band");
  check(XYTrialSequence.Plan.build(ops[1],home,f("X:24 Y:0 Z:152.801"),5)==null,"raw limit");
  check(XYTrialSequence.Plan.build(ops[0],home,f("X:0 Y:0 Z:10"),5)==null,"bed proximity");
  check(XYTrialSequence.Plan.build(ops[0],home,endstop("X:0 Y:0 Z:152.801","X-max:0 Y-max:1 Z-max:1"),5)==null,"other horizontal endstop");
  check(XYTrialSequence.Plan.build(Protocol.Operation.JOG_Z_DOWN,home,central,5)==null,"top Z home blocked");
  check(XYTrialSequence.Plan.build(Protocol.Operation.JOG_Z_DOWN,home,f("X:0 Y:0 Z:75"),5)==null,"Z raw fallback blocks unre-based");
  Telemetry h=endstop("X:79.998 Y:-74.995 Z:75","X-max:1 Y-max:1 Z-max:1");
  XYTrialSequence.HomeFrame zHome=XYTrialSequence.HomeFrame.capture(h,h);
  Telemetry zCenter=f("X:0 Y:0 Z:0"),zDown=f("X:0 Y:0 Z:-5");
  XYTrialSequence.Plan down=XYTrialSequence.Plan.build(Protocol.Operation.JOG_Z_DOWN,zHome,zCenter,5),up=XYTrialSequence.Plan.build(Protocol.Operation.JOG_Z_UP,zHome,zDown,5);
  check(down!=null&&up!=null&&down.command.equals("~G1 Z-5.000 F60")&&up.command.equals("~G1 Z0.000 F60"),"bounded vertical commands");
  check(down.expectedReadback(zDown)&&up.expectedReadback(zCenter),"vertical expected stops");
  check(XYTrialSequence.Plan.build(Protocol.Operation.JOG_Z_DOWN,zHome,zCenter,10)==null,"only five mm Z");
  check(XYTrialSequence.Plan.build(Protocol.Operation.JOG_Z_DOWN,zHome,endstop("X:0 Y:0 Z:0","X-max:0 Y-max:0 Z-max:1"),5)==null,"Z limit active");
  check(!down.sampleWithinRequest(zCenter,endstop("X:0 Y:0 Z:-5","X-max:0 Y-max:0 Z-max:1")),"late Z limit blocks recovery");
  check(!Protocol.control("127.0.0.1",1,ops[0],central,null,()->true,(k,c,m)->{}).sent,"no typed plan, no socket mutation");
  List<XYTrialSequence.Plan> plans=new ArrayList<>();
  plans.add(XYTrialSequence.Plan.build(ops[0],home,central,0.5));plans.add(XYTrialSequence.Plan.build(ops[1],home,central,1));
  plans.add(XYTrialSequence.Plan.build(ops[2],home,central,5));plans.add(XYTrialSequence.Plan.build(ops[3],home,central,10));plans.add(down);plans.add(up);
  ExecutorService pool=Executors.newFixedThreadPool(9);List<Future<?>> tests=new ArrayList<>();
  try{
   for(XYTrialSequence.Plan plan:plans)tests.add(pool.submit(()->{try{
    ControlTest.Scenario sc=new ControlTest.Scenario();sc.xyz=coords(AxisMapping.position(plan.prepared));sc.endstopText=plan.prepared.endstops;
    Protocol.ControlResult r=sc.run(plan.op,()->true,plan);
    check(r.sent&&r.acknowledged&&r.released&&r.samplesConsistent&&r.motionSamples==6&&r.readbackMatches,"wire simulated "+plan.op);
    check(Collections.frequency(sc.commands,plan.command)==1&&sc.commands.get(11).equals(plan.command),"single target after paired preflight");
    check(plan.expectedReadback(new Telemetry(r.after)),"postflight matches");
   }catch(Exception e){throw new RuntimeException(e);}}));
   tests.add(pool.submit(()->{try{
    ControlTest.Scenario sc=new ControlTest.Scenario();sc.xyz=coords(AxisMapping.position(zDown));sc.endstopText=CLEAR;sc.relativeJog=true;
    Protocol.ControlResult r=sc.run(up.op,()->true,up);
    check(r.sent&&r.acknowledged&&!r.readbackMatches,"unexpected relative interpretation fails expected movement");
   }catch(Exception e){throw new RuntimeException(e);}}));
   tests.add(pool.submit(()->{try{
    ControlTest.Scenario sc=new ControlTest.Scenario();sc.xyz=coords(AxisMapping.position(zCenter));sc.endstopText=CLEAR;sc.lateJogEndstop=true;
    Protocol.ControlResult r=sc.run(down.op,()->true,down);check(r.sent&&!r.samplesConsistent&&!r.readbackMatches,"late Z endstop stops advancement");
   }catch(Exception e){throw new RuntimeException(e);}}));
   tests.add(pool.submit(()->{try{
    ControlTest.Scenario sc=new ControlTest.Scenario();sc.xyz=coords(AxisMapping.position(zCenter));sc.endstopText=CLEAR;sc.failAction=true;
    Protocol.ControlResult r=sc.run(down.op,()->true,down);check(r.sent&&!r.acknowledged&&Collections.frequency(sc.commands,down.command)==1,"uncertain command never replayed");
    sc=new ControlTest.Scenario();sc.xyz=coords(AxisMapping.position(zCenter));sc.endstopText=CLEAR;sc.xyz="X:0.06 Y:0 Z:0";r=sc.run(down.op,()->true,down);check(!r.sent&&!sc.mutating(),"changed capture blocks move");
   }catch(Exception e){throw new RuntimeException(e);}}));
   for(Future<?> test:tests)test.get();
  }finally{pool.shutdownNow();}
  System.out.println("PASS: four XY directions, four selectable amounts, center and raw bounds, all-axis Home flags, small delta tolerances, Z down/up, exact single wire command, paired preflight, relative mismatch, late endstop and no replay.");
 }
}
