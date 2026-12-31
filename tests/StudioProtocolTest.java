package com.edgar.printerlab;
import java.io.*;import java.net.*;import java.util.*;import java.nio.*;import java.nio.charset.StandardCharsets;
/** Fake printer verifies exact transactions, no fallback or auto-start, failure stop. */
public class StudioProtocolTest{
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static final String REMOTE="PL_0123456789abcdef.gx";
 static byte[] file(){byte[] b=new byte[5000];System.arraycopy("xgcode 1.0".getBytes(StandardCharsets.US_ASCII),0,b,0,10);return b;}
 static String readLine(InputStream in)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();int c;while((c=in.read())!=-1){if(c=='\n')return b.toString("US-ASCII").trim();b.write(c);if(b.size()>8192)throw new IOException("Unexpected bytes");}return b.size()==0?null:b.toString("US-ASCII");}
 static void reply(OutputStream o,String x)throws IOException{o.write((x+"\r\n").getBytes(StandardCharsets.US_ASCII));o.flush();}
 static class Fake implements AutoCloseable{
  ServerSocket server;Thread thread;List<String> commands=Collections.synchronizedList(new ArrayList<>());volatile Throwable fail;volatile String state="READY";boolean badPacket,denyGrant;int size;
  Fake(String state,boolean bad,boolean deny)throws Exception{this.state=state;badPacket=bad;denyGrant=deny;server=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"));thread=new Thread(()->serve());thread.start();}
  void serve(){try(Socket s=server.accept()){s.setSoTimeout(5000);InputStream in=s.getInputStream();OutputStream out=s.getOutputStream();String cmd;
   while((cmd=readLine(in))!=null){commands.add(cmd);switch(cmd){
    case "~M601 S1":reply(out,denyGrant?"CMD M601 Received.\r\nControl Failed.\r\nok":"CMD M601 Received.\r\nControl Success V2.1.\r\nok");break;
    case "~M115":reply(out,"CMD M115 Received.\r\nMachine Type: FlashForge Adventurer III Pro\r\nFirmware: v2.0.9\r\nX: 150 Y: 150 Z: 150\r\nok");break;
    case "~M105":reply(out,"CMD M105 Received.\r\nT0:20/0 B:20/0\r\nok");break;
    case "~M114":reply(out,"CMD M114 Received.\r\nX:80 Y:-75 Z:152.8\r\nok");break;
    case "~M119":reply(out,"CMD M119 Received.\r\nMachineStatus: "+state+"\r\nMoveMode: "+state+"\r\nEndstop: X-max:1 Y-max:1 Z-max:1\r\nCurrentFile: "+(state.equals("READY")?"":"private.gx")+"\r\nok");break;
    case "~M27":reply(out,"CMD M27 Received.\r\nSD printing byte "+(state.equals("READY")?"0":"20")+"/100\r\nok");break;
    case "~M602":reply(out,"CMD M602 Received.\r\nControl Release.\r\nok");return;
    case "~M25":state="PAUSED";reply(out,"CMD M25 Received.\r\nok");break;
    case "~M24":state="PRINTING";reply(out,"CMD M24 Received.\r\nok");break;
    case "~M26":state="READY";reply(out,"CMD M26 Received.\r\nok");break;
    case "~M106":reply(out,"CMD M106 Received.\r\nok");break;
    case "~M28 5000 0:/user/"+REMOTE:
     reply(out,"CMD M28 Received.\r\nWriting to file: 0:/user/"+REMOTE+"\r\nok");byte[] p=new byte[4112];DataInputStream d=new DataInputStream(in);
     for(int i=0;i<2;i++){d.readFully(p);check(Arrays.equals(p,StudioProtocol.packet(file(),i*4096,i)),"wire packet mismatch");if(badPacket){reply(out,"N0009 ok.");break;}reply(out,"N"+String.format(Locale.US,"%04d",i)+" ok.");}
     break;
    case "~M29":reply(out,"CMD M29 Received.\r\nDone saving file.\r\nok");break;
    case "~M23 0:/user/"+REMOTE:state="PRINTING";reply(out,"CMD M23 Received.\r\nFile opened: "+REMOTE+" Size: 5000\r\nFile selected\r\nok");break;
    default:throw new IOException("Unexpected command: "+cmd);
   }}
  }catch(Throwable e){fail=e;}}
  StudioProtocol.Result execute(StudioPolicy.Request r,boolean arm){return StudioProtocol.execute("127.0.0.1",server.getLocalPort(),r,arm,true,true,()->true,(k,c,v)->{check(!v.contains(REMOTE)&&!v.contains("private.gx"),"filename not logged");});}
  public void close()throws Exception{server.close();thread.join(7000);if(thread.isAlive())throw new AssertionError("fake thread stuck");if(fail!=null)throw new AssertionError(fail);}
 }
 public static void main(String[] args)throws Exception{
  try(Fake f=new Fake("READY",false,false)){StudioProtocol.Result r=f.execute(StudioPolicy.Request.upload(REMOTE,file()),false);check(r.verified&&r.uploadSaved&&r.bytesSent==5000&&r.blocks==2,r.summary());check(!f.commands.stream().anyMatch(x->x.startsWith("~M23")),"upload never starts print");}
  try(Fake f=new Fake("READY",true,false)){StudioProtocol.Result r=f.execute(StudioPolicy.Request.upload(REMOTE,file()),false);check(!r.verified&&!r.uploadSaved&&!r.released,"bad packet must hold");check(!f.commands.contains("~M29")&&!f.commands.contains("~M602"),"no text after ambiguous binary transfer");}
  try(Fake f=new Fake("READY",false,false)){StudioProtocol.Result r=f.execute(StudioPolicy.Request.start(REMOTE,5000),true);check(r.verified,r.summary());check(!f.commands.contains("~M24"),"start never auto resumes");}
  try(Fake f=new Fake("READY",false,false)){StudioProtocol.Result r=f.execute(StudioPolicy.Request.start(REMOTE,5000),false);check(!r.sent&&!f.commands.stream().anyMatch(x->x.startsWith("~M23")),"cold authorization required at wire");}
  try(Fake f=new Fake("PRINTING",false,false)){StudioProtocol.Result r=f.execute(StudioPolicy.Request.simple(StudioPolicy.Kind.PAUSE),false);check(r.verified,r.summary());}
  try(Fake f=new Fake("PAUSED",false,false)){StudioProtocol.Result r=f.execute(StudioPolicy.Request.simple(StudioPolicy.Kind.RESUME),false);check(r.verified,r.summary());}
  try(Fake f=new Fake("PAUSED",false,false)){StudioProtocol.Result r=f.execute(StudioPolicy.Request.simple(StudioPolicy.Kind.CANCEL),false);check(r.verified,r.summary());}
  try(Fake f=new Fake("PRINTING",false,false)){StudioProtocol.Result r=f.execute(StudioPolicy.Request.simple(StudioPolicy.Kind.FAN_ON),false);check(!r.sent&&!f.commands.contains("~M106"),"fan blocked while print");}
  try(Fake f=new Fake("READY",false,true)){StudioProtocol.Result r=f.execute(StudioPolicy.Request.simple(StudioPolicy.Kind.FAN_ON),false);check(!r.sent&&f.commands.size()==1,"denied grant must not send control");}
  // BMP example for embedded preview bounds; invalid length refused.
  byte[] gx=new byte[80];System.arraycopy("xgcode 1.0".getBytes(),0,gx,0,10);ByteBuffer bmp=ByteBuffer.wrap(gx).order(ByteOrder.LITTLE_ENDIAN);bmp.position(10);bmp.put((byte)'B').put((byte)'M').putInt(60).putInt(0).putInt(54).putInt(40).putInt(1).putInt(1);check(GxPreview.extract(gx).length==60,"embedded BMP");gx[12]=(byte)99;check(GxPreview.extract(gx)==null,"bad thumbnail length");
  System.out.println("PASS: framed transfer, packet rejection, no auto-start, named start/size, job controls, denied grant, filename privacy, thumbnail bounds.");
 }
}
