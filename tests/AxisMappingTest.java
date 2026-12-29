package com.edgar.printerlab;
import java.util.*;
public class AxisMappingTest {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static Telemetry fixture(String xyz,String state,String file,String bytes,String temp){
  Map<String,String> m=new LinkedHashMap<>();
  m.put("Session","CMD M601 Received.\r\nControl Success V2.1.\r\nok");
  m.put("~M115","Machine Type: FlashForge Adventurer III Pro\nFirmware: v2.0.9\nX: 150 Y: 150 Z: 150\nok");
  m.put("~M105",temp+"\nok");m.put("~M114",xyz+"\nok");
  m.put("~M119",Protocol.sanitizeStatusReply("MachineStatus: "+state+"\nMoveMode: "+state+"\nCurrentFile: "+file+"\nok"));
  m.put("~M27","SD printing byte "+bytes+"\nok");m.put("~M602","CMD M602 Received.\r\nControl Release.\r\nok");
  return new Telemetry(m);
 }
 static Telemetry point(String p){return fixture(p,"PAUSED","","0/100","T0:15/0 B:0/0");}
 static void mainTest(){
  Telemetry a=point("X:80 Y:-75 Z:152.8"),b=point("X:79.99 Y:-75 Z:152.8");
  check("OK".equals(AxisMapping.validate(a,b,null,-1)),"baseline");
  double[] base=AxisMapping.position(b);
  Telemetry x=point("X:75 Y:-75 Z:152.8");
  check("OK".equals(AxisMapping.validate(x,x,base,0)),"X change");
  Telemetry y=point("X:75 Y:-70 Z:152.8"),z=point("X:75 Y:-70 Z:148.8");
  check("OK".equals(AxisMapping.validate(y,y,AxisMapping.position(x),1)),"Y change");
  check("OK".equals(AxisMapping.validate(z,z,AxisMapping.position(y),2)),"Z change");
  check(!"OK".equals(AxisMapping.validate(x,y,base,0)),"unstable");
  check(!"OK".equals(AxisMapping.validate(y,y,base,0)),"cross-axis");
  check(!"OK".equals(AxisMapping.validate(b,b,base,0)),"no movement");
  Telemetry large=point("X:10 Y:-75 Z:152.8"),sentinel=point("X:-1000 Y:-75 Z:152.8");
  check(!"OK".equals(AxisMapping.validate(large,large,base,0)),"large change");
  check(AxisMapping.position(sentinel)==null&&!AxisMapping.suitable(sentinel),"sentinel");
  check(!AxisMapping.suitable(point("X:1 Y:2")),"missing axis");
  check(!AxisMapping.suitable(fixture("X:1 Y:2 Z:3","READY","active.gx","0/100","T0:15/0 B:0/0")),"named file even READY");
  check(!AxisMapping.suitable(fixture("X:1 Y:2 Z:3","PAUSED","","1/100","T0:15/0 B:0/0")),"job progress");
  check(!AxisMapping.suitable(fixture("X:1 Y:2 Z:3","PAUSED","","0/100","T0:15/200 B:0/0")),"heat");
 }
 public static void main(String[] args){mainTest();System.out.println("PASS: stationary paired samples, axis deltas, sentinel/large/cross-axis/no-motion rejection, strict job and heater gates");}
}
