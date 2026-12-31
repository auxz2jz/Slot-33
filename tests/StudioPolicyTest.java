package com.edgar.printerlab;
import java.util.*;import java.nio.*;import java.util.zip.CRC32;
public class StudioPolicyTest {
 static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 static Telemetry sample(String state,String file,String target,String bed){return new Telemetry(Release0323Test.fixture("X:80 Y:-75 Z:152.8","X-max:1 Y-max:1 Z-max:1",state,"T0:20/"+target+" B:20/"+bed,file));}
 public static void main(String[] a){
  Telemetry idle=sample("READY","","0","0"),heat=sample("READY","","45","0"),printing=sample("PRINTING","file.gx","200","60"),paused=sample("PAUSED","file.gx","200","60"),local=sample("PAUSED","","0","0");
  check(StudioPolicy.viewPermitted(idle)&&StudioPolicy.viewPermitted(heat)&&StudioPolicy.viewPermitted(printing)&&StudioPolicy.viewPermitted(paused),"read-only active job/heat monitor");
  check(!MonitorPolicy.permitted(heat)&&!MonitorPolicy.permitted(printing),"legacy idle policy unchanged");
  check(!StudioPolicy.viewPermitted(new Telemetry(Collections.emptyMap())),"unknown snapshot");
  check(StudioPolicy.ambient(idle,20)&&!StudioPolicy.ambient(idle,7),"independent cold validation");
  StudioPolicy.Request n=StudioPolicy.Request.heat(StudioPolicy.Kind.NOZZLE,45);
  check(!StudioPolicy.block(n,idle,true,false,false,false).isEmpty(),"unarmed refused");
  check(StudioPolicy.block(n,idle,true,true,false,false).isEmpty(),"warm trial");
  check(!StudioPolicy.block(StudioPolicy.Request.heat(StudioPolicy.Kind.NOZZLE,200),idle,true,true,false,false).isEmpty(),"high requires qualification");
  check(StudioPolicy.block(StudioPolicy.Request.heat(StudioPolicy.Kind.NOZZLE,200),idle,true,true,true,false).isEmpty(),"qualified");
  check(!StudioPolicy.requestValid(StudioPolicy.Request.heat(StudioPolicy.Kind.NOZZLE,265)),"hard cap");
  check(StudioPolicy.block(StudioPolicy.Request.heat(StudioPolicy.Kind.NOZZLE,0),heat,true,false,false,false).isEmpty(),"cooloff without arm");
  check(!StudioPolicy.block(n,printing,true,true,true,true).isEmpty(),"no heating during jobs");
  check(StudioPolicy.block(StudioPolicy.Request.simple(StudioPolicy.Kind.PAUSE),printing,true,false,false,false).isEmpty(),"pause");
  check(StudioPolicy.block(StudioPolicy.Request.simple(StudioPolicy.Kind.RESUME),paused,true,false,false,false).isEmpty(),"resume");
  check(!StudioPolicy.block(StudioPolicy.Request.simple(StudioPolicy.Kind.RESUME),local,true,false,false,false).isEmpty(),"local PAUSED is not job");
  check(!StudioPolicy.block(StudioPolicy.Request.simple(StudioPolicy.Kind.CANCEL),idle,true,false,false,false).isEmpty(),"no cancel idle");
  byte[] bytes=new byte[4100];Arrays.fill(bytes,(byte)1);System.arraycopy("xgcode 1.0".getBytes(),0,bytes,0,10);
  String name="PL_1234567890abcdef.gx";
  check(StudioPolicy.requestValid(StudioPolicy.Request.upload(name,bytes)),"gx upload supported");
  check(!StudioPolicy.requestValid(StudioPolicy.Request.upload("../a.gx",bytes)),"no traversal");
  check(!StudioPolicy.safeRemote("PL_1234567890abcdef.gx\r\n~M23 x"),"no injection");
  byte[] p=StudioProtocol.packet(bytes,4096,1);ByteBuffer b=ByteBuffer.wrap(p);
  CRC32 c=new CRC32();c.update(bytes,4096,4);
  check(p.length==4112&&b.getInt()==0x5a5aa5a5&&b.getInt()==1&&b.getInt()==4&&b.getInt()==(int)c.getValue()&&p[20]==0,"packet header, CRC, final padding");
  check(StudioProtocol.packetAck("N0001 ok.",1)&&!StudioProtocol.packetAck("N0000 ok.",1),"packet sequence");
  check(!StudioProtocol.uploadFinal("CMD M29 Received.\nok")&&StudioProtocol.uploadFinal("CMD M29 Received.\nDone saving file.\nok"),"strict finalize");
  check(StudioProtocol.startAck("CMD M23 Received.\nFile opened: a.gx Size: 4100\nFile selected\nok",4100)&&!StudioProtocol.startAck("CMD M23 Received.\nFile opened: a.gx Size: 0\nok",4100),"start size evidence");
  check(PrintFileInspector.compatible("file.g",";header\nG1 X0 Y0\n".getBytes())&&!PrintFileInspector.compatible("file.g","bad file".getBytes()),"basic format sniff");
  check(PrintFileInspector.materialCost(100,20)==2,"estimator");
  System.out.println("PASS: full app typed controls, cooled/sensor qualification, current job gates, framed CRC, file guards, named ACK and manual fallback");
 }
}
