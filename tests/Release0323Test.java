package com.edgar.printerlab;
import java.util.*;
public class Release0323Test {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static final String CLEAR="X-max:0 Y-max:0 Z-max:1",ALL="X-max:1 Y-max:1 Z-max:1";
 static Map<String,String> fixture(String xyz,String flags,String state,String temp,String file){
  Map<String,String> m=new LinkedHashMap<>();
  m.put("Session","Control Success V2.1.\nok");m.put("~M115","Machine Type: FlashForge Adventurer III Pro\nFirmware: v2.0.9\nX: 150 Y: 150 Z: 150\nok");
  m.put("~M105",temp+"\nok");m.put("~M114",xyz+"\nok");m.put("~M119",Protocol.sanitizeStatusReply("Endstop: "+flags+"\nMachineStatus: "+state+"\nMoveMode: "+state+"\nCurrentFile: "+file+"\nok"));
  m.put("~M27","SD printing byte 0/100\nok");m.put("~M602","Control Release.\nok");return m;
 }
 public static void main(String[] args){
  check(JogSteps.restoreXY(10)==10&&JogSteps.restoreZ(10)==5&&JogSteps.restoreZ(1)==1,"separate XY and Z");
  check(JogSteps.options(true).length==3&&JogSteps.options(false).length==4,"independent available choices");
  Protocol.ControlResult r=new Protocol.ControlResult();r.sent=r.acknowledged=r.released=true;r.motionSamples=4;
  Map<String,String> away=fixture("X:49.998 Y:-54.995 Z:152.801",CLEAR,"READY","T0:19/0 B:5/0","");
  Map<String,String> home=fixture("X:69.998 Y:-74.995 Z:152.801",ALL,"READY","T0:19/0 B:5/0","");
  r.before.putAll(away);r.after.putAll(away);
  check(!HomeAttemptPolicy.mayConfirm(r),"actual .22 ACK/no motion must not count as Home");
  Telemetry a=new Telemetry(away),b=new Telemetry(home);
  check(HomeAttemptPolicy.stationaryRecovery(a,a),"stopped recovery with paired ready readings");
  check(!HomeAttemptPolicy.stationaryRecovery(a,b),"moving or changed switch denied");
  r.after.putAll(home);r.reportedMotionChange=true;check(HomeAttemptPolicy.mayConfirm(r),"remote switch evidence");
  r.after.putAll(away);check(!HomeAttemptPolicy.mayConfirm(r),"reported changes alone do not count");
  check(!HomeAttemptPolicy.stationaryRecovery(a,new Telemetry(fixture("X:49.998 Y:-54.995 Z:152.801",CLEAR,"READY","T0:19/200 B:5/0",""))),"heated state refused");
  check(!HomeAttemptPolicy.stationaryRecovery(a,new Telemetry(fixture("X:49.998 Y:-54.995 Z:152.801",CLEAR,"READY","T0:19/0 B:5/0","job.gx"))),"job refused");
  TemperatureHistory h=new TemperatureHistory();
  check(h.add(100,a)&&!h.add(100,a)&&!h.add(99,a),"dedupe timestamp");
  for(int i=101;i<245;i++)check(h.add(i,a),"accept complete reading");
  check(h.points().size()==120&&h.min(false)==19&&h.max(true)==5,"history bounded and exact");
  h.clear();check(h.points().isEmpty()&&!h.add(244,a),"clear does not replay old reading");
  h.resetTarget();check(h.add(1,b),"target resets timestamp");
  Map<String,String> bad=new LinkedHashMap<>(home);bad.remove("~M602");check(!h.add(2,new Telemetry(bad)),"incomplete ignored");
  System.out.println("PASS: independent jog steps, v0.3.22 no-motion Home refusal, paired stationary recovery, graph retention and completeness.");
 }
}
