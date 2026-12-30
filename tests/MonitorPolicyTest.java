package com.edgar.printerlab;
import java.util.*;
public class MonitorPolicyTest {
 static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 static Telemetry sample(String state,String file,String bytes,String target){
  Map<String,String> m=new LinkedHashMap<>();
  m.put("Session","CMD M601 Received.\r\nControl Success V2.1.\r\nok");
  m.put("~M115","Machine Type: FlashForge Adventurer III Pro\r\nFirmware: v2.0.9\r\nX: 150 Y: 150 Z: 150\r\nok");
  m.put("~M105","T0:16/"+target+" B:2/0\r\nok");
  m.put("~M114","X:80 Y:-74.99 Z:152.80\r\nok");
  m.put("~M119",Protocol.sanitizeStatusReply("MachineStatus: "+state+"\nMoveMode: "+state+"\n"+file+"\nok"));
  m.put("~M27","SD printing byte "+bytes+"\r\nok");
  m.put("~M602","CMD M602 Received.\r\nControl Release.\r\nok");return new Telemetry(m);
 }
 public static void main(String[] args){
  Telemetry ready=sample("READY","CurrentFile: ","0/100","0"),paused=sample("PAUSED","CurrentFile: ","0/100","0");
  check(MonitorPolicy.permitted(ready)&&MonitorPolicy.permitted(paused),"read-only READY and observed local PAUSED");
  check(!MonitorPolicy.permitted(sample("READY","CurrentFile: test.gx","0/100","0")),"named file even READY held");
  check(!MonitorPolicy.permitted(sample("PAUSED","","0/100","0")),"unknown job held");
  check(!MonitorPolicy.permitted(sample("READY","CurrentFile: ","1/100","0")),"printing bytes held");
  check(!MonitorPolicy.permitted(sample("READY","CurrentFile: ","0/100","200")),"heated state held");
  check(!MonitorPolicy.permitted(sample("PRINTING","CurrentFile: ","0/100","0")),"unknown state held");
  check(MonitorPolicy.backgroundPoll(true,false,false,false),"background owner");
  check(!MonitorPolicy.backgroundPoll(true,true,false,false)&&!MonitorPolicy.backgroundPoll(false,false,false,false)&&!MonitorPolicy.backgroundPoll(true,false,true,false)&&!MonitorPolicy.backgroundPoll(true,false,false,true),"single owner, explicit stop, pending-motion and state locks");
  check(MonitorPolicy.interval(ready)==5000&&MonitorPolicy.interval(paused)==8000,"interval");
  check(MonitorPolicy.retryDelay(1)==5000&&MonitorPolicy.retryDelay(2)==10000&&MonitorPolicy.retryDelay(3)==20000&&MonitorPolicy.retryDelay(99)==30000,"bounded retries");
  check(!ControlPolicy.canOperate(false,false,false,false,true,ready),"background never authorizes motion");
  System.out.println("PASS: background ownership, safe local polling, job holds, retry schedule and foreground-only motion");
 }
}
