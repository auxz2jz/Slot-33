package com.edgar.printerlab;
import java.util.concurrent.*;
public class HomeNavigationRegressionTest {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static Telemetry f(String pos,String flags){return XYTrialSequenceTest.frame(pos,flags,"READY","0","","0/100");}
 static final String ALL="X-max:1 Y-max:1 Z-max:1";
 public static void main(String[] args)throws Exception{
  Telemetry home=f("X:79.9981 Y:-74.9949 Z:152.801",ALL);
  XYTrialSequence.HomeFrame h=XYTrialSequence.HomeFrame.capture(home,home);
  XYTrialSequence.Plan plan=XYTrialSequence.Plan.build(Protocol.Operation.HOME_JOG_X_LEFT,h,home,10);
  Telemetry lag=f("X:69.998 Y:-74.9949 Z:152.801",ALL);
  check(!plan.sampleWithinRequest(home,lag)&&plan.firstHomeSwitchLag(home,lag,39),"actual 0.3.21 first-pair lag");
  check(!plan.firstHomeSwitchLag(home,lag,251),"not a late sample");
  check(!plan.firstHomeSwitchLag(home,f("X:69.998 Y:-70 Z:152.801",ALL),39),"other axis moved");
  check(!plan.firstHomeSwitchLag(home,f("X:59.998 Y:-74.9949 Z:152.801",ALL),39),"overshoot");
  check(!plan.firstHomeSwitchLag(home,f("X:69.998 Y:-74.9949 Z:152.801","X-max:1 Y-max:0 Z-max:1"),39),"unrelated switch changed");
  check(!plan.firstHomeSwitchLag(home,f("X:69.998 Y:-74.9949 Z:152.801","X-max:1 Y-max:1"),39),"missing switch");
  String first="ack=5/5; release=true; state=READY; nozzle=19/0; bed=5/0; XYZ=79.9981,-74.9949,152.801; progress=Idle (READY); move=READY; idleByteCounter=true; jobFileEvidence=EMPTY",post=first.replace("79.9981,","69.998,");
  check(Known0321Recovery.matches("0.3.21","HOME_JOG_X_LEFT",10,"~G1 X69.998 F60","X +79.998  Y -74.995  Z +152.801 mm","Moved left about 10.0 mm; fully stopped",first,post,post,post),"known log migration");
  check(!Known0321Recovery.matches("0.3.21","HOME_JOG_X_LEFT",10,"~G1 X69.998 F60","X +79.998  Y -74.995  Z +152.801 mm","Moved left about 10.0 mm; fully stopped",first,post,post,first),"do not unlock other fault");
  double[] goal=TargetNavigation.parse(new String[]{"25.5","15","5"});
  check(goal!=null&&TargetNavigation.parse(new String[]{"111","0","0"})==null&&TargetNavigation.parse(new String[]{"NaN","0","0"})==null,"bounded inputs");
  TargetNavigation.Step step=TargetNavigation.next(new double[]{0,0,0},goal);
  check(step.op==Protocol.Operation.HOME_JOG_X_LEFT&&step.amount==10,"start X leg");
  step=TargetNavigation.next(new double[]{20,0,0},goal);
  check(step.op==Protocol.Operation.HOME_JOG_X_LEFT&&step.amount==5.5,"exact remaining X");
  step=TargetNavigation.next(new double[]{25.5,0,0},goal);
  check(step.op==Protocol.Operation.HOME_JOG_Y_FRONT&&step.amount==10,"then Y");
  step=TargetNavigation.next(new double[]{25.5,15,0},goal);
  check(step.op==Protocol.Operation.HOME_JOG_Z_DOWN&&step.amount==5,"then Z");
  check(TargetNavigation.next(goal,goal).op==null,"no command at target");
  check(TargetNavigation.next(new double[]{25.5,15,5},new double[]{0,0,0}).op==Protocol.Operation.HOME_JOG_Z_UP,"raise before horizontal");
  check(TargetNavigation.next(new double[]{0,0,0},new double[]{10.2,0,0}).amount==9.7,"avoid sub-minimum final step");
  check(XYTrialSequence.Plan.build(Protocol.Operation.HOME_JOG_X_LEFT,h,home,5.5)!=null,"fractional validated leg");
  ExecutorService pool=Executors.newFixedThreadPool(3);
  try{
   Future<?>[] fs=new Future<?>[3];for(int i=0;i<3;i++){final int n=i;fs[i]=pool.submit(()->{try{
    ControlTest.Scenario sc=new ControlTest.Scenario();sc.xyz="X:79.9981 Y:-74.9949 Z:152.801";sc.endstopText=ALL;sc.modeAck=true;sc.releaseMovedSwitch=n!=1;sc.delayMovedSwitch=n==0;
    Protocol.ControlResult result=sc.run(plan.op,()->true,plan);
    check(result.sent&&result.acknowledged&&result.released,"single delivery");
    if(n==0)check(result.initialSwitchLagObserved&&result.initialSwitchLagResolved&&result.samplesConsistent&&result.readbackMatches,"one stale initial pair resolves");
    if(n==1)check(result.initialSwitchLagObserved&&!result.initialSwitchLagResolved&&!result.samplesConsistent&&!result.readbackMatches,"persistent active switch remains fault");
    if(n==2)check(!result.initialSwitchLagObserved&&result.samplesConsistent&&result.readbackMatches,"normal motion stays strict");
   }catch(Exception e){throw new RuntimeException(e);}});}
   for(Future<?> f:fs)f.get();
  }finally{pool.shutdownNow();}
  System.out.println("PASS: real first-pair switch lag fixture; strict late/persistent/cross-axis checks; exact fault migration; bounded coordinate legs, no queue.");
 }
}
