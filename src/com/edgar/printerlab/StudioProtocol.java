package com.edgar.printerlab;
import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import java.util.zip.CRC32;

/** Explicit typed candidate commands. No free-form sender, no auto-print/retry. */
final class StudioProtocol {
 static final int BLOCK=4096, PACKET=4112;
 static byte[] packet(byte[] bytes,int offset,int sequence){
  if(bytes==null||offset<0||offset>=bytes.length||sequence<0)throw new IllegalArgumentException("Invalid packet");
  int n=Math.min(BLOCK,bytes.length-offset);
  CRC32 crc=new CRC32();crc.update(bytes,offset,n);
  ByteBuffer b=ByteBuffer.allocate(PACKET).order(ByteOrder.BIG_ENDIAN);
  b.putInt(0x5a5aa5a5).putInt(sequence).putInt(n).putInt((int)crc.getValue()).put(bytes,offset,n);
  return b.array();
 }
 static boolean packetAck(String reply,int seq){return reply!=null&&reply.trim().matches("(?i)N"+String.format(Locale.US,"%04d",seq)+"\\s+ok\\.?");}
 static boolean namedAck(String reply,String code){return Protocol.accepted(reply)&&reply.toUpperCase(Locale.ROOT).contains("CMD "+code+" RECEIVED");}
 static boolean uploadFinal(String reply){return namedAck(reply,"M29")&&reply.toLowerCase(Locale.ROOT).contains("done saving file");}
 static boolean startAck(String reply,int expected){if(!namedAck(reply,"M23")||expected<=0)return false;java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)\\bSize:\\s*(\\d+)").matcher(reply);try{return m.find()&&Long.parseLong(m.group(1))==expected;}catch(Exception e){return false;}}
 static final class Result {
  boolean sent,acknowledged,released,verified,uploadSaved;int bytesSent,blocks;
  String message="Not sent";Map<String,String> before=new LinkedHashMap<>(),after=new LinkedHashMap<>();
  String summary(){return "sent="+sent+" ack="+acknowledged+" release="+released+" verified="+verified+" uploadSaved="+uploadSaved+" bytes="+bytesSent+" blocks="+blocks+"; "+message;}
 }
 // Commands generated solely by validated Request; this internal wire never logs filenames or data.
 static String lineReply(Socket s,String command,boolean packet,long maxMs)throws IOException{
  if(command!=null){s.getOutputStream().write((command+"\r\n").getBytes(StandardCharsets.US_ASCII));s.getOutputStream().flush();}
  long end=System.nanoTime()+maxMs*1000000;ByteArrayOutputStream b=new ByteArrayOutputStream();
  while(b.size()<32768&&System.nanoTime()<end){
   s.setSoTimeout((int)Math.max(1,Math.min(2000,(end-System.nanoTime())/1000000)));
   int x;try{x=s.getInputStream().read();}catch(SocketTimeoutException e){if(b.size()>0)break;throw e;}
   if(x<0)break;b.write(x);
   if(x=='\n'){String v=b.toString("UTF-8").trim();if(packet||v.matches("(?is).*\\bok\\s*$")||v.toLowerCase(Locale.ROOT).contains("error"))break;}
  }
  if(b.size()==0)throw new EOFException("No reply");
  return b.toString("UTF-8").trim();
 }
 static final ScheduledExecutorService WATCHDOG=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"studio-wire-watchdog");t.setDaemon(true);return t;});
 static Result execute(String host,int port,StudioPolicy.Request r,boolean armed,boolean nozzleQualified,boolean bedQualified,BooleanSupplier permitted,Protocol.Observer cb){
  Result out=new Result();
  if(!Protocol.localIpv4(host)&&!"127.0.0.1".equals(host)||!StudioPolicy.requestValid(r)){out.message="Request rejected";return out;}
  boolean acquired=false,uploadOpen=false;
  try(Socket s=new Socket()){
   ScheduledFuture<?> timer=WATCHDOG.schedule(()->{try{s.close();}catch(IOException ignored){}},r.kind==StudioPolicy.Kind.UPLOAD?300:45,TimeUnit.SECONDS);
   try{
    if(!permitted.getAsBoolean())return out;
    s.connect(new InetSocketAddress(host,port),3500);cb.event("REQUEST","M601","typed studio session");
    String grant=Protocol.exchange(s,"~M601 S1");out.before.put("Session",grant);acquired=Protocol.controlGranted(grant);cb.event(acquired?"RESULT":"ERROR","M601","grant="+acquired);if(!acquired){out.message="Control denied";return out;}
    suite(s,out.before,cb);
    Telemetry first=new Telemetry(out.before);
    String why=StudioPolicy.block(r,first,false,armed,nozzleQualified,bedQualified);
    if(!why.isEmpty()){out.message=why;return out;}
    // Fresh second read prevents starting on changed state. No requirement for stationary during actual print.
    Thread.sleep(250);suite(s,out.before,cb);Telemetry second=new Telemetry(out.before);
    why=StudioPolicy.block(r,second,false,armed,nozzleQualified,bedQualified);
    if(!why.isEmpty()||(!r.job()||r.kind==StudioPolicy.Kind.START)&&!XYTrialSequence.stationary(first,second)||!permitted.getAsBoolean()){out.message=why.isEmpty()?"State or authorization changed":why;return out;}
    cb.event("REQUEST",r.code(),r.description()+"; one explicit request");
    out.sent=true;if(r.kind==StudioPolicy.Kind.UPLOAD)uploadOpen=true;String reply=lineReply(s,r.command(),false,5000);
    out.acknowledged=r.kind==StudioPolicy.Kind.START?startAck(reply,r.value):namedAck(reply,r.code());
    cb.event(out.acknowledged?"RESULT":"WARNING",r.code(),"named confirmation="+out.acknowledged+"; reply length="+reply.length());
    if(r.kind==StudioPolicy.Kind.UPLOAD){
     // An unconfirmed M28 can already have entered binary mode; close rather than inject text.
     uploadOpen=true;if(!out.acknowledged||!reply.toLowerCase(Locale.ROOT).contains("writing to file")){out.message="Upload open not confirmed; inspect printer storage. No retry.";return out;}
     for(int p=0;p<r.file.length;p+=BLOCK){
      if(!permitted.getAsBoolean()){out.message="Transfer interrupted; inspect printer storage; do not print partial file.";return out;}
      int seq=p/BLOCK;s.getOutputStream().write(packet(r.file,p,seq));s.getOutputStream().flush();
      String ack=lineReply(s,null,true,5000);
      if(!packetAck(ack,seq)){out.message="Packet "+seq+" not acknowledged; no retry. Inspect storage.";return out;}
      out.blocks++;out.bytesSent+=Math.min(BLOCK,r.file.length-p);
      cb.event("PROGRESS","upload block","index="+seq+"; bytes="+out.bytesSent+"/"+r.file.length);
     }
     if(!permitted.getAsBoolean()){out.message="Transfer stopped before finalization; inspect storage.";return out;}
     String save=lineReply(s,"~M29",false,10000);out.uploadSaved=uploadFinal(save);
     if(!out.uploadSaved){out.message="Final save not confirmed; inspect printer storage.";return out;}
     uploadOpen=false;cb.event("RESULT","M29","named save confirmation; bytes="+out.bytesSent);
    }
    if(!out.acknowledged){out.message="Request outcome uncertain; check printer physically, do not resend blindly.";return out;}
    Thread.sleep(500);out.after.put("Session",grant);suite(s,out.after,cb);
    out.message="Acknowledged; compare actual printer state. No automatic follow-up.";
   }finally{
    if(acquired&&!uploadOpen){try{String rel=Protocol.exchange(s,"~M602");out.released=Protocol.controlReleased(rel);out.before.put("~M602",rel);out.after.put("~M602",rel);cb.event(out.released?"RESULT":"WARNING","M602","released="+out.released);}catch(Exception e){cb.event("WARNING","M602","release unconfirmed: "+e.getClass().getSimpleName());}}
    else if(uploadOpen)cb.event("WARNING","upload","binary mode unresolved; socket closed without sending text or retry");
    timer.cancel(false);
   }
  }catch(Exception e){out.message="Operation interrupted: "+e.getClass().getSimpleName()+"; inspect printer; no auto retry";cb.event("ERROR",r.code(),out.message);}
  out.verified=out.acknowledged&&out.released&&(r.kind==StudioPolicy.Kind.UPLOAD?out.uploadSaved&&out.bytesSent==r.file.length&&new Telemetry(out.after).complete&&StudioPolicy.readyNoJob(new Telemetry(out.after)):StudioPolicy.observed(r,new Telemetry(out.after)));
  cb.event("RESULT",r.code(),out.summary());return out;
 }
 static void suite(Socket s,Map<String,String> map,Protocol.Observer cb)throws IOException{
  for(String q:Protocol.QUERIES){String v=Protocol.exchange(s,q);map.put(q,v);cb.event(Protocol.accepted(v)?"RESULT":"ERROR",q,v);if(!Protocol.accepted(v))throw new IOException("Query incomplete");}
 }
}
