package com.edgar.printerlab;
import java.net.*;import java.io.*;import java.util.*;
public class ProtocolTest {
 static void check(boolean b,String name){if(!b)throw new AssertionError(name);}
 static Map<String,String> mock(boolean deny,boolean failQuery,boolean failRelease,List<String> commands)throws Exception{
  try(ServerSocket server=new ServerSocket(0)){
   Thread mock=new Thread(()->{try(Socket c=server.accept()){BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()));String line;while((line=r.readLine())!=null){commands.add(line);String answer=line.equals("~M601 S1")?(deny?"Control Denied.":"Control Success V2.1."):line.equals("~M602")?(failRelease?"error":"Control Release."):failQuery&&line.equals("~M105")?"error":"CMD received.";c.getOutputStream().write((answer+"\r\nok\r\n").getBytes("UTF-8"));c.getOutputStream().flush();if(line.equals("~M602"))break;}}catch(Exception e){throw new RuntimeException(e);}});mock.start();try{return Protocol.probe("127.0.0.1",server.getLocalPort(),(k,c,m)->{});}finally{mock.join(3000);check(!mock.isAlive(),"socket closed");}
  }
 }
 // End-to-end wire fixture follows production redaction order, not a raw-map shortcut.
 static Map<String,String> pausedWire(String fileField,List<String> observed)throws Exception{
  try(ServerSocket server=new ServerSocket(0)){
   Thread mock=new Thread(()->{try(Socket c=server.accept()){
    BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()));String line;
    while((line=r.readLine())!=null){
     String answer;
     switch(line){
      case "~M601 S1":answer="Control Success V2.1.";break;
      case "~M115":answer="Machine Type: FlashForge Adventurer III Pro\r\nFirmware: v2.0.9\r\nX: 150 Y: 150 Z: 150";break;
      case "~M105":answer="T0:15/0 B:0/0";break;
      case "~M114":answer="X:20.1828 Y:0 Z:0 A:0 B:0";break;
      case "~M119":answer="Endstop: X-max:0 Y-max:1 Z-max:1\r\nMachineStatus: PAUSED\r\nMoveMode: PAUSED\r\nStatus: S:1 L:0 J:0 F:0\r\nLED: 1"+(fileField.isEmpty()?"":"\r\n"+fileField);break;
      case "~M27":answer="SD printing byte 0/100";break;
      case "~M602":answer="Control Release.";break;
      default:throw new AssertionError("Unexpected command");
     }
     c.getOutputStream().write((answer+"\r\nok\r\n").getBytes("UTF-8"));c.getOutputStream().flush();if(line.equals("~M602"))break;
    }
   }catch(IOException e){throw new RuntimeException(e);}});mock.start();
   try{return Protocol.probe("127.0.0.1",server.getLocalPort(),(k,c,m)->observed.add(Protocol.redacted(m)));}
   finally{mock.join(3000);check(!mock.isAlive(),"paused fixture socket closed");}
  }
 }
 public static void main(String[] args)throws Exception{
  check(Protocol.localIpv4("192.168.1.7")&&!Protocol.localIpv4("8.8.8.8")&&!Protocol.localIpv4("192.168.1.999"),"IP validation");
  check(Protocol.controlGranted("CMD M601 Received.\nControl Success.\nok")&&!Protocol.controlGranted("ok")&&!Protocol.accepted("error\nok"),"ack");
  check(Protocol.redacted("Serial: secret\nIP: 192.168.1.5").contains("[IP]")&&!Protocol.redacted("Serial: secret").contains("secret"),"redaction");
  List<String> commands=Collections.synchronizedList(new ArrayList<>());
  Map<String,String> result=mock(false,false,false,commands);
  check(result.size()==7&&commands.size()==7&&commands.get(0).equals("~M601 S1")&&commands.get(6).equals("~M602")&&new Telemetry(result).complete,"successful complete session");
  commands.clear();try{mock(true,false,false,commands);throw new AssertionError("denial should throw");}catch(IOException expected){check(commands.equals(Arrays.asList("~M601 S1")),"no queries after denial");}
  commands.clear();result=mock(false,true,false,commands);check(commands.equals(Arrays.asList("~M601 S1","~M115","~M105","~M602"))&&!new Telemetry(result).complete,"reject query stops and releases");
  commands.clear();result=mock(false,false,true,commands);check(!new Telemetry(result).complete,"release failure stops validation");
  byte[] packet=new byte[140];packet[132]=(byte)(8899>>8);packet[133]=(byte)8899;
  check(Protocol.discoveryPacket(packet,140)&&!Protocol.discoveryPacket(packet,139)&&!Protocol.discoveryPacket(new byte[140],140),"legacy packet");
  List<String> observed=new ArrayList<>();
  result=pausedWire("CurrentFile: ",observed);Telemetry paused=new Telemetry(result);
  check(paused.complete&&paused.currentFileKnown&&paused.currentFileEmpty&&ControlPolicy.localPaused(paused),"wire redaction preserves empty file evidence");
  check(ControlPolicy.canMonitor(true,false,false,false,true,paused,true)&&!ControlPolicy.canOperate(true,false,false,false,true,paused),"read only PAUSED while mutations locked");
  check(Protocol.redacted(paused.summary()).contains("jobFileEvidence=EMPTY")&&Protocol.redacted(paused.summary()).contains("XYZ=20.1828,0,0"),"summary survives privacy filter");
  observed.clear();result=pausedWire("CurrentFile: private-test-name.gx",observed);paused=new Telemetry(result);
  check(paused.complete&&paused.currentFileKnown&&!paused.currentFileEmpty&&!ControlPolicy.localPaused(paused),"actual job blocks monitoring");
  check(!result.toString().contains("private-test-name")&&!observed.toString().contains("private-test-name"),"filename never leaves sanitizer");
  result=pausedWire("",observed);paused=new Telemetry(result);
  check(paused.complete&&!paused.currentFileKnown&&!ControlPolicy.localPaused(paused),"absent field remains unknown");
  result=pausedWire("CurrentFile: \r\nCurrentFile: another.gx",observed);paused=new Telemetry(result);
  check(!paused.currentFileKnown&&!ControlPolicy.localPaused(paused),"ambiguous field fails closed");
  result=pausedWire("JobFileEvidence: EMPTY",observed);paused=new Telemetry(result);
  check(!paused.currentFileKnown&&!ControlPolicy.localPaused(paused),"derived marker cannot be supplied by raw wire");
  System.out.println("PASS: local IP/redaction, exact framing, deny/query/release failure, discovery validation, end-to-end private job evidence");
 }
}
