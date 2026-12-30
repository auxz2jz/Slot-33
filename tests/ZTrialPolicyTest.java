package com.edgar.printerlab;
public class ZTrialPolicyTest {
 static void check(boolean v,String why){if(!v)throw new AssertionError(why);}
 static Telemetry f(String xyz,String flags){return XYTrialSequenceTest.frame(xyz,flags,"READY","0","","0/100");}
 static Telemetry clear(String z){return f("X:5.0032 Y:0.138093 Z:"+z,"X-max:0 Y-max:0 Z-max:0");}
 static XYTrialSequence.HomeFrame home(String z){Telemetry t=f("X:79.9981 Y:-74.9949 Z:"+z,"X-max:1 Y-max:1 Z-max:1");return XYTrialSequence.HomeFrame.capture(t,t);}
 public static void main(String[] args){
  XYTrialSequence.HomeFrame h=home("152.801");
  Protocol.Operation down=Protocol.Operation.JOG_Z_DOWN,up=Protocol.Operation.JOG_Z_UP;
  check(XYTrialSequence.Plan.build(down,h,clear("77.8132"),5)==null,"old start 77.8 unsafe fallback");
  check(XYTrialSequence.Plan.build(down,h,clear("72.0557"),5)==null,"old start 72.1 unsafe fallback");
  for(double z:new double[]{52.801,54.801,56.801}){
   XYTrialSequence.Plan d=XYTrialSequence.Plan.build(down,h,clear(""+z),5);
   check(d!=null,"down setup "+z);
   XYTrialSequence.Plan u=XYTrialSequence.Plan.build(up,h,clear(""+(z-5)),5);
   check(u!=null,"up setup "+z);
   check(XYTrialSequence.center(h.raw()[2]-d.target)&&XYTrialSequence.center(h.raw()[2]-ZTrialPolicy.relativeFallback(z,d.target)),"both bounded down");
   check(XYTrialSequence.center(h.raw()[2]-u.target)&&XYTrialSequence.center(h.raw()[2]-ZTrialPolicy.relativeFallback(z-5,u.target)),"both bounded up");
   check(d.expectedReadback(clear(""+(z-5)))&&u.expectedReadback(clear(""+z)),"absolute readback");
   check(!d.expectedReadback(clear(""+(z+d.target))),"relative misinterpretation refused");
  }
  check(XYTrialSequence.Plan.build(down,h,clear("56.9"),5)==null,"above setup");
  check(XYTrialSequence.Plan.build(up,h,clear("46.9"),5)==null,"below setup");
  check(XYTrialSequence.Plan.build(down,home("75"),clear("0"),5)==null,"unsupported rebased frame");
  check(XYTrialSequence.Plan.build(down,h,f("X:25 Y:0 Z:54.801","X-max:0 Y-max:0 Z-max:0"),5)==null,"wide X center insufficient for Z");
  check(XYTrialSequence.Plan.build(down,h,f("X:5 Y:0 Z:54.801","X-max:0 Y-max:0 Z-max:1"),5)==null,"Z flag active");
  check(XYTrialSequence.Plan.build(down,h,f("X:5 Y:0 Z:54.801","X-max:0 Y-max:0"),5)==null,"Z flag unknown");
  check(XYTrialSequence.Plan.build(down,h,clear("54.801"),10)==null,"only 5mm");
  check(ZTrialPolicy.upClearance(49.801)==90&&ZTrialPolicy.upClearance(54.801)==95,"physical clearance");
  System.out.println("PASS: model-specific Z frame, actual 0.3.18 rejected targets, narrow setup, both modeled endpoints, endstop validation, correct absolute readback and relative mismatch");
 }
}
