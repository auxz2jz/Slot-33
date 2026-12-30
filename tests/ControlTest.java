package com.edgar.printerlab;

import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public class ControlTest {
 static void assertTrue(boolean ok,String name){if(!ok)throw new AssertionError(name);}
 static class Scenario {
  String machine="FlashForge Adventurer III Pro", firmware="v2.0.9", state="READY", mode="READY", target="0";
  boolean relativeJog=false,lateJogEndstop=false,modeAck=false,releaseMovedSwitch=false,shiftAfterMode=false,delayMovedSwitch=false;String delayedSwitchAxis=null; boolean modeRequested=false; int jogSends=0; boolean deny=false, failRead=false, failAction=false, failRelease=false, wrongLight=false;boolean changeAfterHome=false,homeSent=false;
  int led=1; String xyz="X:0 Y:0 Z:0",file="",bytes="0/100",secondXYZ=null; int positionReads=0; boolean trialSent=false, yTrialSent=false, noTrialReference=false; String referenceXYZ=null,endstopText="X-max:0 Y-max:0 Z-max:0",referenceEndstops=null;
  final List<String> commands=Collections.synchronizedList(new ArrayList<>());
  String response(String line){
   if(line.equals("~M601 S1"))return deny?"Control Denied.":"Control Success V2.1.";
   if(line.equals("~M602"))return failRelease?"error":"Control Release.";
   if(line.equals("~M115"))return "Machine Type: "+machine+"\r\nFirmware: "+firmware+"\r\nX: 150 Y: 150 Z: 150";
   if(line.equals("~M105"))return failRead?"error":"T0:16/"+target+" B:2/0";
   if(line.equals("~M114")){positionReads++;if(modeRequested&&shiftAfterMode)return "X:78 Y:-74.995 Z:152.801 A:0 B:0";return (trialSent?xyz.replaceFirst("X:[^ ]+","X:20"):yTrialSent?xyz.replaceFirst("Y:[^ ]+","Y:10"):homeSent&&changeAfterHome?"X:0 Y:0 Z:150":secondXYZ!=null&&positionReads>=2?secondXYZ:xyz)+" A:0 B:0";}
   if(line.equals("~M119")){String flags=endstopText;if(delayedSwitchAxis!=null){endstopText=endstopText.replace(delayedSwitchAxis+"-max:1",delayedSwitchAxis+"-max:0");delayedSwitchAxis=null;}return "Endstop: "+flags+"\r\nMachineStatus: "+state+"\r\nMoveMode: "+mode+"\r\nLED: "+led+"\r\nCurrentFile: "+file;}
   if(line.equals("~M27"))return "SD printing byte "+bytes;
   if(line.equals("~G90")){modeRequested=true;return modeAck?"CMD G90 Received.":"unknown command";}
   if(line.startsWith("~M146")){if(failAction)return "error";if(!wrongLight)led=line.contains("r255")?1:0;return "CMD M146 Received.";}
   if(line.matches("~G1 [XYZ]-?[0-9]+\\.[0-9]{3} F60")){String v=line.split(" ")[1],axis=v.substring(0,1);double target=Double.parseDouble(v.substring(1));if(relativeJog){java.util.regex.Matcher m=java.util.regex.Pattern.compile(axis+":[^ ]+").matcher(xyz);if(m.find())target+=Double.parseDouble(m.group().substring(2));}xyz=xyz.replaceFirst(axis+":[^ ]+",axis+":"+String.format(java.util.Locale.US,"%.3f",target));jogSends++;if(releaseMovedSwitch){if(delayMovedSwitch)delayedSwitchAxis=axis;else endstopText=endstopText.replace(axis+"-max:1",axis+"-max:0");}if(lateJogEndstop)endstopText=endstopText.replace(axis+"-max:0",axis+"-max:1");return failAction?"error":"CMD G1 Received.";}
   if(line.equals("~G1 Y0 F60")){xyz=xyz.replaceFirst("Y:[^ ]+","Y:0");return failAction?"error":"CMD G1 Received.";}
   if(line.equals("~G1 X10 F60")){xyz=xyz.replaceFirst("X:[^ ]+","X:10");return failAction?"error":"CMD G1 Received.";}
   if(line.equals("~G1 X20 F60")){trialSent=true;return failAction?"error":"CMD G1 Received.";}
   if(line.equals("~G1 Y10 F60")){yTrialSent=true;return failAction?"error":"CMD G1 Received.";}
   if(line.startsWith("~G28")){homeSent=true;return failAction?"error":"CMD G28 Received.";}
   throw new AssertionError("Unexpected wire command "+line);
  }
  Protocol.ControlResult run(Protocol.Operation op,java.util.function.BooleanSupplier permitted)throws Exception{
   return run(op,permitted,null);
  }
  Protocol.ControlResult run(Protocol.Operation op,java.util.function.BooleanSupplier permitted,XYTrialSequence.Plan plan)throws Exception{
   try(ServerSocket server=new ServerSocket(0)){
    Thread mock=new Thread(()->{try(Socket c=server.accept()){BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()));String line;while((line=r.readLine())!=null){commands.add(line);String ans=response(line);c.getOutputStream().write((ans+"\r\nok\r\n").getBytes(StandardCharsets.UTF_8));c.getOutputStream().flush();if(line.equals("~M602"))break;}}catch(Exception e){throw new RuntimeException(e);}});
    mock.start();try{
     Telemetry ref=null;
     if(op.guidedTrial()&&!noTrialReference){
      Map<String,String> m=new LinkedHashMap<>();m.put("Session","Control Success V2.1.\nok");m.put("~M115","Machine Type: FlashForge Adventurer III Pro\nFirmware: v2.0.9\nX: 150 Y: 150 Z: 150\nok");m.put("~M105","T0:16/0 B:2/0\nok");m.put("~M114",(referenceXYZ==null?xyz:referenceXYZ)+"\nok");m.put("~M119",Protocol.sanitizeStatusReply("Endstop: "+(referenceEndstops==null?endstopText:referenceEndstops)+"\nMachineStatus: PAUSED\nMoveMode: PAUSED\nCurrentFile: \nok"));m.put("~M27","SD printing byte 0/100\nok");m.put("~M602","Control Release.\nok");ref=new Telemetry(m);
     }
     return plan==null?Protocol.control("127.0.0.1",server.getLocalPort(),op,ref,permitted,(k,c,m)->{}):Protocol.control("127.0.0.1",server.getLocalPort(),op,plan.prepared,plan,permitted,(k,c,m)->{});
    }finally{mock.join(3000);assertTrue(!mock.isAlive(),"mock socket closed");}
   }
  }
  boolean mutating(){for(String c:commands)if(c.startsWith("~M146")||c.startsWith("~G28")||c.startsWith("~G1"))return true;return false;}
 }
 public static void main(String[] args)throws Exception{
  Scenario s=new Scenario();Protocol.ControlResult r=s.run(Protocol.Operation.LIGHT_OFF,()->true);
  assertTrue(r.sent&&r.acknowledged&&r.released&&r.readbackMatches&&new Telemetry(r.after).complete,"light off readback");
  assertTrue(s.commands.get(6).equals("~M146 r0 g0 b0 F0")&&Collections.frequency(s.commands,"~M146 r0 g0 b0 F0")==1,"exact single light command");
  s=new Scenario();s.led=0;r=s.run(Protocol.Operation.LIGHT_ON,()->true);assertTrue(r.readbackMatches&&s.led==1,"light on");
  s=new Scenario();r=s.run(Protocol.Operation.HOME_ALL,()->true);assertTrue(r.sent&&r.acknowledged&&r.released&&!r.readbackMatches&&Collections.frequency(s.commands,"~G28")==1&&r.motionSamples==4&&!r.reportedMotionChange,"home ack not physical proof; four unchanged observations");
  s=new Scenario();s.changeAfterHome=true;r=s.run(Protocol.Operation.HOME_XY,()->true);assertTrue(r.acknowledged&&s.commands.contains("~G28 X Y")&&r.reportedMotionChange,"XY only; reported change is diagnostic");
  s=new Scenario();s.state="BUILDING_FROM_SD";r=s.run(Protocol.Operation.HOME_ALL,()->true);assertTrue(!r.sent&&!s.mutating()&&r.released,"active print block");
  s=new Scenario();s.mode="MOVING";r=s.run(Protocol.Operation.HOME_ALL,()->true);assertTrue(!r.sent&&!s.mutating(),"moving block");
  s=new Scenario();s.target="200";r=s.run(Protocol.Operation.HOME_ALL,()->true);assertTrue(!r.sent&&!s.mutating(),"heater target block");
  s=new Scenario();s.machine="Other printer";r=s.run(Protocol.Operation.LIGHT_OFF,()->true);assertTrue(!r.sent&&!s.mutating(),"identity block");
  s=new Scenario();s.firmware="v2.1.0";r=s.run(Protocol.Operation.HOME_ALL,()->true);assertTrue(!r.sent&&!s.mutating(),"firmware block");
  s=new Scenario();s.deny=true;r=s.run(Protocol.Operation.HOME_ALL,()->true);assertTrue(!r.sent&&s.commands.size()==1,"denied session");
  s=new Scenario();s.failRead=true;r=s.run(Protocol.Operation.HOME_ALL,()->true);assertTrue(!r.sent&&r.released&&!s.mutating(),"failed preflight");
  s=new Scenario();AtomicInteger n=new AtomicInteger();r=s.run(Protocol.Operation.HOME_ALL,()->n.incrementAndGet()==1);assertTrue(!r.sent&&r.released&&!s.mutating(),"authorization expired after preflight");
  s=new Scenario();s.failAction=true;r=s.run(Protocol.Operation.HOME_ALL,()->true);assertTrue(r.sent&&!r.acknowledged&&r.released&&Collections.frequency(s.commands,"~G28")==1,"no homing replay");
  s=new Scenario();s.failRelease=true;r=s.run(Protocol.Operation.LIGHT_OFF,()->true);assertTrue(!r.released&&r.sent,"release uncertainty");
  s=new Scenario();s.wrongLight=true;r=s.run(Protocol.Operation.LIGHT_OFF,()->true);
  Telemetry stale=new Telemetry(r.after);
  assertTrue(r.acknowledged&&!r.readbackMatches&&r.connectionHealthy()&&r.readyForNextControl(),"user's stale LED flag is not loss of connection");
  assertTrue(ControlPolicy.canOperate(true,false,false,false,r.connectionHealthy(),stale),"next light action remains enabled after old mismatch");
  assertTrue(ControlPolicy.canResume(true,false,false,false,true,stale),"auto resume healthy status despite light mismatch");
  assertTrue(!ControlPolicy.canResume(false,false,false,false,true,stale)&&!ControlPolicy.canResume(true,false,false,true,true,stale),"no resume on background or pending motion");
  assertTrue(!ControlPolicy.canOperate(true,false,false,true,true,stale)&&ControlPolicy.canRefresh(true,false,false,false)&&ControlPolicy.canRecover(true,false,false,true,false),"pending motion blocks mutations, allows read-only reconnect and recovery");
  assertTrue(!ControlPolicy.canOperate(true,true,false,false,true,stale)&&!ControlPolicy.canOperate(true,false,true,false,true,stale),"no overlapping transactions/dialog");
  assertTrue(!ControlPolicy.canHome(true,false,false,false,true,stale,false)&&ControlPolicy.canOperate(true,false,false,false,true,stale),"unverified stock home gates only remote motion");
  assertTrue(ControlPolicy.canHome(true,false,false,false,true,stale,true)&&!ControlPolicy.canHome(true,false,false,true,true,stale,true),"stock home plus current safe idle required");
  assertTrue(ControlPolicy.canPromptRecovery(true,false,false,true,false,false)&&!ControlPolicy.canPromptRecovery(true,false,false,true,false,true)&&!ControlPolicy.canPromptRecovery(false,false,false,true,false,false)&&!ControlPolicy.canPromptRecovery(true,true,false,true,false,false),"auto prompt once only when foreground and idle");
  assertTrue(ControlPolicy.canResume(true,false,false,false,true,stale)&&!ControlPolicy.canResume(true,false,false,true,true,stale),"resume only after verified recovery");
  // The hardware logs reported LED=1 after every OFF and ON. Exercise alternating sessions.
  for(Protocol.Operation op:new Protocol.Operation[]{Protocol.Operation.LIGHT_ON,Protocol.Operation.LIGHT_OFF,Protocol.Operation.LIGHT_ON,Protocol.Operation.LIGHT_OFF}){
   s=new Scenario();s.wrongLight=true;r=s.run(op,()->true);
   assertTrue(r.connectionHealthy()&&r.readyForNextControl()&&r.beforeLed.equals("1")&&r.afterLed.equals("1")&&ControlPolicy.canOperate(true,false,false,false,true,new Telemetry(r.after)),"stale LED flag repeat control");
  }
  // X trial has an independent paired same-session preflight and exact fixed command.
  s=new Scenario();s.xyz="X:9.99578 Y:-74.9949 Z:152.777";r=s.run(Protocol.Operation.X_TRIAL,()->true);
  assertTrue(r.sent&&r.acknowledged&&r.released&&r.motionSamples==6&&Collections.frequency(s.commands,"~G1 X20 F60")==1,"one fixed X-right return trial");
  double[] exported=Protocol.returnBaseline(false,"Not recorded",null);
  assertTrue(exported!=null&&!Protocol.xTrialMatchCoordinates(new Telemetry(r.before),exported),"old export preserved as historical evidence, not fresh-position gate");
  assertTrue(!Protocol.xTrialMatchCoordinates(new Telemetry(r.after),exported),"export baseline refuses already returned position");
  assertTrue(Protocol.returnBaseline(true,Protocol.PRIOR_LEFT_OK,exported)!=null,"local confirmed result retained");
  assertTrue(Protocol.returnBaseline(true,"No visible movement",exported)==null&&Protocol.returnBaseline(true,Protocol.PRIOR_LEFT_OK,null)==null&&Protocol.returnBaseline(false,"Not recorded",new double[0])==null,"conflicting or corrupt local history cannot fall back");
  assertTrue("20".equals(new Telemetry(r.after).x)&&"-74.9949".equals(new Telemetry(r.after).y)&&"152.777".equals(new Telemetry(r.after).z),"right test readback unchanged Y/Z, not physical proof");
  assertTrue(Collections.frequency(s.commands,"~M115")==3&&s.commands.get(11).equals("~G1 X20 F60"),"two preflight suites then one X trial; a postflight suite");
  s=new Scenario();s.xyz="X:80 Y:-75 Z:152.8";r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"home X near 80 outside central test range blocked");
  s=new Scenario();s.xyz="X:10 Y:-75 Z:152.8";s.referenceXYZ="X:10 Y:-74 Z:152.8";r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"changed Y after capture blocked");
  s=new Scenario();s.xyz="X:10 Y:-75 Z:152.8";s.noTrialReference=true;r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"missing prepared reference blocked");
  s=new Scenario();s.xyz="X:7.99 Y:-75 Z:152.8";r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"outside return X minimum blocked");
  s=new Scenario();s.xyz="X:12.01 Y:-75 Z:152.8";r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"outside return X maximum blocked");
  s=new Scenario();s.xyz="X:20 Y:-75 Z:152.8";r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"already at target blocked");
  s=new Scenario();s.xyz="X:-10 Y:-75 Z:152.8";r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"old negative X not eligible for positive-range test");
  s=new Scenario();s.xyz="X:-1000 Y:0 Z:0";r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"sentinel blocked");
  s=new Scenario();s.xyz="X:10 Y:-75 Z:152.8";s.file="job.gx";r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"file evidence required even READY");
  s=new Scenario();s.xyz="X:10 Y:-75 Z:152.8";s.bytes="1/100";r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"progress blocks X trial");
  s=new Scenario();s.xyz="X:10 Y:-75 Z:152.8";s.state="PAUSED";s.mode="PAUSED";r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"local touchscreen cannot send X trial");
  s=new Scenario();s.xyz="X:10 Y:-75 Z:152.8";s.secondXYZ="X:10.04 Y:-75 Z:152.8";r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"unstable paired samples blocked");
  s=new Scenario();s.xyz="X:10 Y:-75 Z:152.8";s.target="200";r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"heater target blocks X trial");
  s=new Scenario();s.xyz="X:10 Y:-75 Z:152.8";s.failAction=true;r=s.run(Protocol.Operation.X_TRIAL,()->true);assertTrue(r.sent&&!r.acknowledged&&r.released&&Collections.frequency(s.commands,"~G1 X20 F60")==1,"uncertain X trial never retries");
  // First Y trial now uses a fresh central reference and independent endstop gate.
  s=new Scenario();s.xyz="X:20 Y:0.5 Z:152.777";r=s.run(Protocol.Operation.Y_TRIAL,()->true);
  assertTrue(r.sent&&r.acknowledged&&r.released&&r.motionSamples==6&&Collections.frequency(s.commands,"~G1 Y10 F60")==1,"exact one Y10 trial");
  assertTrue("20".equals(new Telemetry(r.after).x)&&"10".equals(new Telemetry(r.after).y)&&"152.777".equals(new Telemetry(r.after).z),"Y trial reports target; X and Z unchanged");
  assertTrue(s.commands.get(11).equals("~G1 Y10 F60")&&Collections.frequency(s.commands,"~M115")==3,"paired Y preflight, one fixed send, postflight");
  s=new Scenario();s.xyz="X:20 Y:-74.9949 Z:152.777";s.endstopText="X-max:0 Y-max:1 Z-max:1";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"prior Y-limit frame refuses");
  s=new Scenario();s.xyz="X:20 Y:0 Z:152.777";s.endstopText="X-max:0 Y-max:1 Z-max:1";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"reported Y active endstop refuses even at central coordinate");
  s=new Scenario();s.xyz="X:20 Y:0 Z:152.777";s.endstopText="X-max:0 Z-max:0";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"missing Y endstop refuses");
  s=new Scenario();s.xyz="X:20 Y:0 Z:152.777";s.endstopText="X-max:0 Y-max:0 Y-max:1 Z-max:0";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"duplicated Y endstop refuses");
  s=new Scenario();s.xyz="X:20 Y:0 Z:152.777";s.referenceEndstops="X-max:0 Y-max:1 Z-max:0";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"unsafe prior capture refuses");
  s=new Scenario();s.xyz="X:20 Y:4.01 Z:152.777";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"upper Y central range refusal");
  s=new Scenario();s.xyz="X:20 Y:-4.01 Z:152.777";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"lower Y central range refusal");
  s=new Scenario();s.xyz="X:20 Y:0 Z:152.777";s.referenceXYZ="X:19 Y:0 Z:152.777";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"X mismatch prevents Y");
  s=new Scenario();s.xyz="X:20 Y:0 Z:152.777";s.referenceXYZ="X:20 Y:0 Z:151.777";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"Z mismatch prevents Y");
  s=new Scenario();s.xyz="X:20 Y:0 Z:152.777";s.secondXYZ="X:20 Y:0.04 Z:152.777";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"Y instability refuses");
  s=new Scenario();s.xyz="X:20 Y:0 Z:152.777";s.state="PAUSED";s.mode="PAUSED";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"local PAUSED cannot send Y");
  s=new Scenario();s.xyz="X:20 Y:0 Z:152.777";s.file="job.gx";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"Y active-file block");
  s=new Scenario();s.xyz="X:20 Y:0 Z:152.777";s.target="200";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"Y heat block");
  s=new Scenario();s.xyz="X:20 Y:-1000 Z:152.777";r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"Y sentinel block");
  s=new Scenario();s.xyz="X:20 Y:0 Z:152.777";s.noTrialReference=true;r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(!r.sent&&!s.mutating(),"Y missing capture block");
  s=new Scenario();s.xyz="X:20 Y:0 Z:152.777";s.failAction=true;r=s.run(Protocol.Operation.Y_TRIAL,()->true);assertTrue(r.sent&&!r.acknowledged&&r.released&&Collections.frequency(s.commands,"~G1 Y10 F60")==1,"Y uncertain acknowledgement never retries");
  try{Protocol.exchange(new Socket(),"~M140 S50");throw new AssertionError("heater allowed");}catch(IllegalArgumentException expected){}
  try{Protocol.exchange(new Socket(),"~G1 X5");throw new AssertionError("jog allowed");}catch(IllegalArgumentException expected){}
  assertTrue(TemperatureDisplay.pair("16","0",TemperatureDisplay.Unit.FAHRENHEIT).equals("60.8°F / OFF"),"Fahrenheit/off");
  assertTrue(TemperatureDisplay.pair("2","50",TemperatureDisplay.Unit.BOTH).equals("2°C / 50°C\n35.6°F / 122°F"),"dual");
  assertTrue(TemperatureDisplay.actual("—",true).equals("—"),"unknown");
  System.out.println("PASS: typed light/homing, delayed unchanged/changed motion samples, safety refusals, stale LED=1 repeat-control regression, polling, stock-home gate and recovery prompt policy, no heater/general jog, paired X and Y prepared-reference one-shot tests with Y endstop gate, temperature units");
 }
}
