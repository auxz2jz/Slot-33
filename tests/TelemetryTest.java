package com.edgar.printerlab;
import java.util.*;
public class TelemetryTest {
 static void check(boolean b,String name){if(!b)throw new AssertionError(name);}
 public static void main(String[] args){
  Map<String,String> m=new LinkedHashMap<>();
  m.put("Session","CMD M601 Received.\r\nControl Success V2.1.\r\nok");
  m.put("~M115","CMD M115 Received.\r\nMachine Type: FlashForge Adventurer III Pro\r\nFirmware: v2.0.9\r\nX: 150 Y: 150 Z: 150\r\nTool Count: 1\r\nok");
  m.put("~M105","CMD M105 Received.\r\nT0:16/0 B:2/0\r\nok");
  m.put("~M114","CMD M114 Received.\r\nX:0 Y:0 Z:0 A:0 B:0\r\nok");
  m.put("~M119",Protocol.sanitizeStatusReply("CMD M119 Received.\r\nEndstop: X-max:0 Y-max:0 Z-max:0\r\nMachineStatus: READY\r\nMoveMode: READY\r\nStatus: S:1 L:0 J:0 F:0\r\nLED: 1\r\nCurrentFile: \r\nok"));
  m.put("~M27","CMD M27 Received.\r\nSD printing byte 0/100\r\nok");
  m.put("~M602","CMD M602 Received.\r\nControl Release.\r\nok");
  Telemetry t=new Telemetry(m);check(t.complete&&t.machine.endsWith("III Pro")&&t.firmware.equals("v2.0.9")&&t.volume.equals("150 × 150 × 150 mm"),"identity");
  check(t.nozzle.equals("16")&&t.bed.equals("2")&&t.bedTarget.equals("0")&&t.coldBed&&t.progress.equals("Idle (READY)")&&t.led.equals("1"),"actual diagnostics fixture");
  check(t.idleByteCounter&&t.currentFileKnown&&t.currentFileEmpty,"idle file indicators");
  m.put("~M114","X:59.8047 Y:-74.9949 Z:152.801 A:0 B:0\r\nok");
  m.put("~M119",Protocol.sanitizeStatusReply("MachineStatus: PAUSED\r\nMoveMode: PAUSED\r\nCurrentFile: \r\nok"));
  t=new Telemetry(m);
  check(t.complete&&t.x.equals("59.8047")&&ControlPolicy.localPaused(t),"observed PAUSED snapshot");
  check(ControlPolicy.canMonitor(true,false,false,false,true,t,true)&&!ControlPolicy.canMonitor(true,false,false,false,true,t,false),"read-only PAUSED monitor requires local no-job confirmation");
  check(!ControlPolicy.canOperate(true,false,false,false,true,t)&&!ControlPolicy.canHome(true,false,false,false,true,t,true),"PAUSED does not enable remote controls");
  check(ControlPolicy.referenceSnapshot(t,false,true)&&!ControlPolicy.referenceSnapshot(t,true,true)&&!ControlPolicy.referenceSnapshot(t,false,false),"local stationary reference allowed, homing recovery remains READY only");
  check(!ControlPolicy.canMonitor(true,false,false,true,true,t,true)&&!ControlPolicy.canMonitor(false,false,false,false,true,t,true),"pending lock and background stop monitoring");
  m.put("~M119",Protocol.sanitizeStatusReply("MachineStatus: PAUSED\nMoveMode: PAUSED\nCurrentFile: sample.gx\nok"));
  check(!ControlPolicy.localPaused(new Telemetry(m)),"named file prevents paused monitoring");
  m.put("~M119",Protocol.sanitizeStatusReply("MachineStatus: PAUSED\nMoveMode: PAUSED\nok"));
  check(!ControlPolicy.localPaused(new Telemetry(m)),"unknown filename prevents paused monitoring");
  m.put("~M119",Protocol.sanitizeStatusReply("MachineStatus: PAUSED\nMoveMode: PAUSED\nCurrentFile: \nok"));
  m.put("~M27","SD printing byte 2/100\nok");
  check(!ControlPolicy.localPaused(new Telemetry(m)),"nonzero printed bytes block");
  m.put("~M27","SD printing byte 0/100\nok");
  m.put("~M105","T0:16/200 B:2/0\nok");
  check(!ControlPolicy.localPaused(new Telemetry(m)),"nonzero heater target blocks");
  m.put("~M105","T0:16/0 B:2/0\nok");
  m.put("~M119",Protocol.sanitizeStatusReply("MachineStatus: READY\nMoveMode: READY\nCurrentFile: \nok"));
  t=new Telemetry(m);check(ControlPolicy.canMonitor(true,false,false,false,true,t,true)&&ControlPolicy.canOperate(true,false,false,false,true,t),"automatic policy returns to READY");
  m.put("~M105","T0:205.5/210 B:58.2/60\r\nok");m.put("~M119",Protocol.sanitizeStatusReply("MachineStatus: PRINTING\nMoveMode: MOVE\nok"));m.put("~M27","SD printing byte 250/1000\nok");m.put("~M114","X:-1.2 Y:10.1 Z:0.25\nok");
  t=new Telemetry(m);check(t.nozzle.equals("205.5")&&t.bed.equals("58.2")&&!t.coldBed&&t.x.equals("-1.2")&&t.progress.startsWith("25.0%"),"decimals printing status");
  m.put("~M27","SD printing byte 5/0\nok");m.remove("~M105");m.remove("~M602");t=new Telemetry(m);check(!t.complete&&t.bed.equals("—")&&t.progress.equals("—"),"bad data not invented");
  System.out.println("PASS: real-response telemetry fixture, decimal temperatures/XYZ, idle versus print progress, missing data, PAUSED read-only and job gates, stationary reference policy");
 }
}
