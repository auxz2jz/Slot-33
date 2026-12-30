package com.edgar.printerlab;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.util.*;

public final class Protocol {
 public static final int PORT=8899;
 public static final String[] QUERIES={"~M115","~M105","~M114","~M119","~M27"};
 public interface Observer {void event(String kind,String cmd,String info);}
 public static boolean localIpv4(String h){if(h==null||!h.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return false;String[] a=h.split("\\.");int[] n=new int[4];for(int i=0;i<4;i++){n[i]=Integer.parseInt(a[i]);if(n[i]>255)return false;}return n[3]>0&&n[3]<255&&(n[0]==10||(n[0]==172&&n[1]>=16&&n[1]<=31)||(n[0]==192&&n[1]==168));}
 public static String redacted(String s){return s.replaceAll("(?im)^.*(?:serial|registration|mac address|wifi mac|password|token|secret|machine name|printer name|currentfile|\\bSN\\s*:).*$","[identifier omitted]").replaceAll("(?i)\\b(?:[0-9a-f]{2}:){5}[0-9a-f]{2}\\b","[MAC]").replaceAll("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b","[IP]");}
 // Normalize the file field before redaction. Keep only the existence state;
 // never carry the filename out of the wire parser or into a log.
 static String sanitizeStatusReply(String raw){
  java.util.regex.Matcher f=java.util.regex.Pattern.compile("(?im)^CurrentFile[ \t]*:[ \t]*([^\\r\\n]*)").matcher(raw);
  String evidence="UNKNOWN";
  if(f.find()){evidence=f.group(1).trim().isEmpty()?"EMPTY":"PRESENT";if(f.find())evidence="UNKNOWN";}
  // Do not accept a preexisting derived marker from the wire.
  String cleaned=redacted(raw.replaceAll("(?im)^JobFileEvidence[ \t]*:[^\\r\\n]*","[field omitted]"));
  // Preserve the final 'ok' terminator and keep the marker on its own line.
  return "JobFileEvidence: "+evidence+"\r\n"+cleaned;
 }
 public static boolean accepted(String result){return result!=null&&result.toLowerCase(Locale.ROOT).matches("(?s).*\\bok\\s*$")&&!result.toLowerCase(Locale.ROOT).matches("(?s).*(error|unknown command|unsupported|busy|denied|failed).*");}
 public static boolean controlGranted(String s){return accepted(s)&&s.toLowerCase(Locale.ROOT).contains("control success");}
 public static boolean controlReleased(String s){return accepted(s)&&s.toLowerCase(Locale.ROOT).contains("control release");}
 static String exchange(Socket s,String command)throws IOException{
  if(!command.equals("~M601 S1")&&!command.equals("~M602")&&!Arrays.asList(QUERIES).contains(command))throw new IllegalArgumentException("Only fixed read-only probes allowed");
  return wire(s,command,4000,2500);
 }
 // Never expose this transport as a free-form command entry. Only fixed read queries and
 // the typed, preflight-checked operation enum below can reach it.
 private static String wire(Socket s,String command,int deadlineMs,int readMs)throws IOException{
  s.getOutputStream().write((command+"\r\n").getBytes(StandardCharsets.US_ASCII));s.getOutputStream().flush();
  ByteArrayOutputStream buf=new ByteArrayOutputStream();long deadline=System.nanoTime()+deadlineMs*1_000_000L;InputStream in=s.getInputStream();
  while(buf.size()<32768&&System.nanoTime()<deadline){try{
   long remain=Math.max(1,(deadline-System.nanoTime())/1_000_000L);s.setSoTimeout((int)Math.min(readMs,remain));int b=in.read();if(b<0)break;buf.write(b);
   if(b=='\n'&&buf.toString("UTF-8").trim().toLowerCase(Locale.ROOT).matches("(?s).*\\bok\\s*$"))break;
  }catch(SocketTimeoutException e){if(buf.size()>0)break;throw e;}}
  if(buf.size()==0)throw new EOFException("Printer returned no data");
  String raw=buf.toString("UTF-8").trim();
  return command.equals("~M119")?sanitizeStatusReply(raw):redacted(raw);
 }
 public enum Operation {
  LIGHT_ON("~M146 r255 g255 b255 F0","Light on",false),
  LIGHT_OFF("~M146 r0 g0 b0 F0","Light off",false),
  PROFILE_HOME_ALL("~G28 X Y Z","Home all axes & capture",true),
  HOME_ALL("~G28","Home all axes",true),
  HOME_XY("~G28 X Y","Home X and Y",true),
  X_TRIAL("~G1 X20 F60","One-shot X-right movement trial",true),
  Y_TRIAL("~G1 Y10 F60","One-shot Y-front movement trial",true),
  XY_Y_BACK("","Y backward — plate toward rear",true),
  XY_X_LEFT("","X left — printhead left",true),
  XY_X_RIGHT("","X right — printhead right",true),
  XY_Y_FRONT("","Y forward — plate toward front",true),
  JOG_X_LEFT("","X left",true), JOG_X_RIGHT("","X right",true),
  JOG_Y_BACK("","Y backward",true), JOG_Y_FRONT("","Y forward",true),
  JOG_Z_DOWN("","Z down — first vertical trial",true), JOG_Z_UP("","Z up — return vertical trial",true),
  JOG_Z_REPEAT_DOWN("","Z down",true), JOG_Z_REPEAT_UP("","Z up",true),
  HOME_JOG_X_LEFT("","X left",true), HOME_JOG_X_RIGHT("","X right",true),
  HOME_JOG_Y_BACK("","Y back",true), HOME_JOG_Y_FRONT("","Y front",true),
  HOME_JOG_Z_DOWN("","Z down",true), HOME_JOG_Z_UP("","Z up",true);
  final String command;public final String title;public final boolean motion;
  Operation(String c,String t,boolean m){command=c;title=t;motion=m;}
  boolean guidedTrial(){return this==X_TRIAL||this==Y_TRIAL||XYTrialSequence.isPlanned(this);}
 }
 public static final class ControlResult {
  public final Map<String,String> before=new LinkedHashMap<>(),after=new LinkedHashMap<>();
  public boolean sent,acknowledged,released,readbackMatches,reportedMotionChange;
  public boolean absoluteModeAcknowledged;
  public int motionSamples; public boolean initialSwitchLagObserved,initialSwitchLagResolved; public boolean samplesConsistent=true;
  public long actionAckMs=-1;
  public String beforeLed="—",afterLed="—";
  // A stale firmware LED flag is NOT a communication failure.
  public boolean connectionHealthy(){return acknowledged&&released&&new Telemetry(after).complete;}
  public boolean readyForNextControl(){Telemetry t=new Telemetry(after);return connectionHealthy()&&supported(t)&&ready(t);}

  public String message="Not sent";
  public String summary(){return "sent="+sent+"; acknowledged="+acknowledged+"; released="+released+"; readbackMatches="+readbackMatches+"; connectionHealthy="+connectionHealthy()+"; LED before="+beforeLed+" after="+afterLed+"; ackMs="+actionAckMs+"; absoluteModeAcknowledged="+absoluteModeAcknowledged+"; motionSamples="+motionSamples+"; initialSwitchLagObserved="+initialSwitchLagObserved+"; initialSwitchLagResolved="+initialSwitchLagResolved+"; samplesConsistent="+samplesConsistent+"; reportedMotionChange="+reportedMotionChange+"; "+message;}
 }
 static boolean zero(String v){try{return Double.parseDouble(v)==0;}catch(Exception e){return false;}}
 static boolean supported(Telemetry t){return "FlashForge Adventurer III Pro".equalsIgnoreCase(t.machine)&&"v2.0.9".equalsIgnoreCase(t.firmware)&&"150 × 150 × 150 mm".equals(t.volume);}
 // Narrow trial prerequisites, not a travel envelope. At a user-verified
 // central location with fresh X=8..12, X20 requests 8–12 mm
 // right if absolute or 20 mm if relative. Neither proves travel limits.
 // The operator's confirmed v0.3.8 diagnostic export anchors this
 // project-specific return test even after Android loses its local app data.
 // This is position evidence only, not proof of current identity or clearance.
 static final String PRIOR_LEFT_OK="X trial: Clearly moved left about 1 cm; fully stopped";
 static double[] returnBaseline(boolean previousUsed,String previousOutcome,double[] saved){
  if(!previousUsed&&"Not recorded".equals(previousOutcome)&&saved==null)return new double[]{-10,-74.9949,152.801};
  if(!previousUsed||!PRIOR_LEFT_OK.equals(previousOutcome)||saved==null||saved.length!=3)return null;
  for(double n:saved)if(!Double.isFinite(n)||Math.abs(n)>=500)return null;
  return saved[0]>=-10.15&&saved[0]<=-9.85?saved.clone():null;
 }
 static boolean xTrialPosition(Telemetry t,boolean allowLocal){
  if(t==null||t.acknowledged!=QUERIES.length||!supported(t)||!(ready(t)||(allowLocal&&ControlPolicy.localPaused(t)))||!t.idleByteCounter||!t.currentFileKnown||!t.currentFileEmpty)return false;
  double[] p=AxisMapping.position(t);
  return p!=null&&p[0]>=8.0&&p[0]<=12.0;
 }
 // A central numerical window is only a trial filter, not a machine limit.
 // Y10 is a 6–14 mm positive request if absolute, 10 mm if relative.
 static boolean axisEndstopClear(Telemetry t,String axis){return axisEndstopValue(t,axis)==0;}
 static boolean axisEndstopActive(Telemetry t,String axis){return axisEndstopValue(t,axis)==1;}
 // -1 = missing, invalid or duplicate reading; never treated as clear.
 static int axisEndstopValue(Telemetry t,String axis){
  if(t==null||t.endstops==null||!("X".equals(axis)||"Y".equals(axis)||"Z".equals(axis)))return -1;
  java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)\\b"+axis+"-max\\s*:\\s*([^\\s]+)").matcher(t.endstops);
  if(!m.find())return -1;String value=m.group(1);if(m.find())return -1;
  return "0".equals(value)?0:"1".equals(value)?1:-1;
 }
 static boolean yEndstopClear(Telemetry t){return axisEndstopClear(t,"Y");}
 static boolean yTrialPosition(Telemetry t,boolean allowLocal){
  if(t==null||t.acknowledged!=QUERIES.length||!supported(t)||!(ready(t)||(allowLocal&&ControlPolicy.localPaused(t)))||!t.idleByteCounter||!t.currentFileKnown||!t.currentFileEmpty||!yEndstopClear(t))return false;
  double[] p=AxisMapping.position(t);
  return p!=null&&p[1]>=-4.0&&p[1]<=4.0;
 }
 static boolean yTrialOrigin(Telemetry t){return yTrialPosition(t,false);}
 static boolean trialPosition(Operation op,Telemetry t,boolean allowLocal){return op==Operation.Y_TRIAL?yTrialPosition(t,allowLocal):op==Operation.X_TRIAL&&xTrialPosition(t,allowLocal);}
 static boolean xTrialMatch(Telemetry t,Telemetry ref){return xTrialMatchCoordinates(t,AxisMapping.position(ref));}
 static boolean xTrialMatchCoordinates(Telemetry t,double[] b){
  double[] a=AxisMapping.position(t);
  if(a==null||b==null||b.length!=3)return false;
  for(double n:b)if(!Double.isFinite(n)||Math.abs(n)>=500)return false;
  for(double d:AxisMapping.delta(a,b))if(Math.abs(d)>0.15)return false;
  return true;
 }
 static boolean xTrialOrigin(Telemetry t){return xTrialPosition(t,false);}
 static boolean ready(Telemetry t){return "READY".equalsIgnoreCase(t.state)&&"READY".equalsIgnoreCase(t.moveMode)&&zero(t.nozzleTarget)&&zero(t.bedTarget);}
 private static void readSuite(Socket s,Map<String,String> results,Observer cb)throws IOException{
  for(String cmd:QUERIES){cb.event("REQUEST",cmd,"control pre/postflight read-only");String r=exchange(s,cmd);results.put(cmd,r);cb.event(accepted(r)?"RESULT":"ERROR",cmd,r);if(!accepted(r))throw new IOException("Incomplete control pre/postflight");}
  cb.event("ENDSTOP_SAMPLE","endstop snapshot (control suite; release may still be pending)",EndstopReport.sample(new Telemetry(results)));
 }
 private static String motionSignature(Telemetry t){return "state="+t.state+"; move="+t.moveMode+"; XYZ="+t.x+","+t.y+","+t.z+"; endstops="+t.endstops;}
 public static ControlResult control(String host,int port,Operation op,java.util.function.BooleanSupplier permitted,Observer cb)throws IOException{
  return control(host,port,op,null,permitted,cb);
 }
 static ControlResult control(String host,int port,Operation op,Telemetry trialReference,java.util.function.BooleanSupplier permitted,Observer cb)throws IOException{
  return control(host,port,op,trialReference,null,permitted,cb);
 }
 static ControlResult control(String host,int port,Operation op,Telemetry trialReference,XYTrialSequence.Plan centerPlan,java.util.function.BooleanSupplier permitted,Observer cb)throws IOException{
  Objects.requireNonNull(op);Objects.requireNonNull(permitted);ControlResult result=new ControlResult();
  boolean central=XYTrialSequence.isPlanned(op);
  if(central&&(centerPlan==null||centerPlan.op!=op||centerPlan.prepared!=trialReference)){result.message="Center plan required; no command sent";cb.event("ERROR","XY trial preflight",result.message);return result;}
  final String command=central?centerPlan.command:op.command;
  try(Socket s=new Socket()){s.connect(new InetSocketAddress(host,port),3500);cb.event("STATE","TCP","control connection opened");boolean acquired=false;
   try{
    if(!permitted.getAsBoolean()){result.message="Authorization expired before session";return result;}
    cb.event("REQUEST","~M601 S1","control session request");String grant=exchange(s,"~M601 S1");result.before.put("Session",grant);cb.event(controlGranted(grant)?"RESULT":"ERROR","~M601 S1",grant);acquired=controlGranted(grant);
    if(!acquired){result.message="Control session denied; operation not sent";return result;}
    readSuite(s,result.before,cb);Telemetry t=new Telemetry(result.before);result.beforeLed=t.led;
    if(XYTrialSequence.vertical(op)&&!XYTrialSequence.homeJog(op)&&centerPlan!=null)cb.event("STATE","Z preflight geometry",XYTrialSequence.repeatZ(op)?ZRepeatPolicy.details(op,centerPlan.home,t,centerPlan.amount):ZTrialPolicy.details(op,centerPlan.home,t));
    if(t.acknowledged!=QUERIES.length||!supported(t)||!ready(t)){result.message="Preflight blocked: exact supported model/firmware, READY state and zero heater targets required";cb.event("ERROR","control preflight",result.message);return result;}
    if(op.guidedTrial()){
     String trialAxis=XYTrialSequence.isPlanned(op)?XYTrialSequence.axis(op):op==Operation.Y_TRIAL?"Y":"X";
     if(trialReference==null||!trialReference.complete||!(central?centerPlan.validFor(op,trialReference,true):trialPosition(op,trialReference,true))||!(central?centerPlan.validFor(op,t,false):trialPosition(op,t,false))||!xTrialMatch(t,trialReference)){result.message=trialAxis+" trial blocked: READY, empty job, eligible central position and unchanged prepared reference required";cb.event("ERROR",trialAxis+" trial preflight",result.message+"; "+t.summary());return result;}
     try{Thread.sleep(500);}catch(InterruptedException e){Thread.currentThread().interrupt();result.message=trialAxis+" trial preflight interrupted";return result;}
     if(!permitted.getAsBoolean()){result.message=trialAxis+" trial authorization expired";return result;}
     readSuite(s,result.before,cb);Telemetry second=new Telemetry(result.before);
     if(XYTrialSequence.vertical(op)&&!XYTrialSequence.homeJog(op)&&centerPlan!=null)cb.event("STATE","Z second preflight geometry",XYTrialSequence.repeatZ(op)?ZRepeatPolicy.details(op,centerPlan.home,second,centerPlan.amount):ZTrialPolicy.details(op,centerPlan.home,second));
     if(!(central?centerPlan.validFor(op,second,false):trialPosition(op,second,false))||!xTrialMatch(second,trialReference)){result.message=trialAxis+" trial blocked: second sample disagreed with prepared reference or unsafe status";cb.event("ERROR",trialAxis+" trial preflight",result.message+"; "+second.summary());return result;}
     double[] a=AxisMapping.position(t),b=AxisMapping.position(second);
     for(double d:AxisMapping.delta(a,b))if(Math.abs(d)>0.03){result.message=trialAxis+" trial blocked: stationary readings unstable";cb.event("ERROR",trialAxis+" trial preflight",result.message);return result;}
     cb.event("STATE",trialAxis+" trial preflight","paired stationary samples match prepared central reference; zero targets; empty job; single validated "+command+" target only; physical travel not guaranteed");t=second;
    }
    if(op==Operation.PROFILE_HOME_ALL){
     if(!HomeMotionPolicy.homingPreflight(t)){result.message="Homing requires idle/no-job evidence, valid XYZ and known switches";return result;}
     try{Thread.sleep(500);}catch(InterruptedException e){Thread.currentThread().interrupt();return result;}
     if(!permitted.getAsBoolean())return result;
     readSuite(s,result.before,cb);Telemetry second=new Telemetry(result.before);
     if(!HomeMotionPolicy.homingPreflight(second)||!XYTrialSequence.stationary(t,second)){result.message="Home preflight changed; no homing sent";return result;}t=second;
    }
    if(XYTrialSequence.homeJog(op)){
     if(!permitted.getAsBoolean())return result;
     cb.event("REQUEST","~G90","explicit absolute-mode selection; no coordinate reset");
     String mode=wire(s,"~G90",4000,2500);
     result.absoluteModeAcknowledged=accepted(mode)&&mode.toUpperCase(Locale.ROOT).contains("CMD G90 RECEIVED");
     cb.event(result.absoluteModeAcknowledged?"RESULT":"ERROR","~G90",mode);
     if(!result.absoluteModeAcknowledged){result.message="Absolute mode not explicitly acknowledged; no movement sent. Export diagnostics.";return result;}
     if(!permitted.getAsBoolean())return result;
     readSuite(s,result.before,cb);Telemetry afterMode=new Telemetry(result.before);
     if(!centerPlan.validFor(op,afterMode,false)||!XYTrialSequence.stationary(t,afterMode)){result.message="Position or status changed after mode selection; no movement sent";return result;}t=afterMode;
    }
    if(!permitted.getAsBoolean()){result.message="Authorization expired before operation";cb.event("ERROR","control preflight",result.message);return result;}
    cb.event("STATE","control preflight","model, firmware, READY and zero heater targets confirmed immediately before operation");
    cb.event("REQUEST",command,"explicit single operation; never retried");result.sent=true;
    long sentAt=System.nanoTime();String reply=wire(s,command,op.motion&&!op.guidedTrial()?45000:4000,op.motion&&!op.guidedTrial()?45000:2500);result.actionAckMs=(System.nanoTime()-sentAt)/1_000_000L;
    result.acknowledged=accepted(reply)&&reply.toUpperCase(Locale.ROOT).contains("CMD "+(op.guidedTrial()?"G1":op.motion?"G28":"M146")+" RECEIVED");
    cb.event(result.acknowledged?"RESULT":"ERROR",command,reply);
    if(!result.acknowledged){result.message="Operation delivery uncertain; do not repeat automatically";return result;}
    // Collect a bounded series of read-only status samples, not additional movement commands.
    if(op.motion){long sampleStart=System.nanoTime();String original=motionSignature(t);
     for(int delay:op.guidedTrial()?new int[]{0,1000,2000,3000,4000,5000}:op==Operation.PROFILE_HOME_ALL?new int[]{0,1000,4000,7000}:new int[]{0,600,1400,2400}){
      if(!permitted.getAsBoolean())break;
      try{if(delay>0)Thread.sleep(delay);}catch(InterruptedException e){Thread.currentThread().interrupt();break;}
      if(!permitted.getAsBoolean())break;
      Map<String,String> sample=new LinkedHashMap<>();
      for(String q:new String[]{"~M119","~M114"}){cb.event("REQUEST",q,"motion observation sample "+(result.motionSamples+1));String v=exchange(s,q);sample.put(q,v);cb.event(accepted(v)?"RESULT":"ERROR",q,v);if(!accepted(v))throw new IOException("Motion sample incomplete");}
      Telemetry d=new Telemetry(sample);cb.event("ENDSTOP_SAMPLE","endstop snapshot (motion observation)",EndstopReport.sample(d));result.motionSamples++;
      if(central){
       boolean consistent=centerPlan.sampleWithinRequest(t,d);
       if(result.motionSamples==1&&!consistent&&centerPlan.firstHomeSwitchLag(t,d,(System.nanoTime()-sampleStart)/1_000_000L)){
        result.initialSwitchLagObserved=true;result.samplesConsistent=false;
        cb.event("WARNING","initial non-atomic switch/position pair",op.name()+"; awaiting immediate next sample; "+motionSignature(d));
       }else if(result.motionSamples==2&&result.initialSwitchLagObserved){
        result.initialSwitchLagResolved=consistent&&Protocol.axisEndstopClear(d,XYTrialSequence.axis(op));
        result.samplesConsistent=result.initialSwitchLagResolved;
        cb.event(result.initialSwitchLagResolved?"RESULT":"ERROR","initial switch lag resolution",op.name()+"; "+motionSignature(d));
       }else if(!consistent){result.samplesConsistent=false;cb.event("ERROR","motion sample mismatch",op.name()+"; "+motionSignature(d));}
      }if(!original.equals(motionSignature(d)))result.reportedMotionChange=true;
      cb.event("RESULT",op.guidedTrial()?(XYTrialSequence.isPlanned(op)?op.name()+" sample":op==Operation.Y_TRIAL?"Y trial sample":"X trial sample"):"home sample","elapsedMs="+((System.nanoTime()-sampleStart)/1_000_000L)+"; "+motionSignature(d)+"; changed="+result.reportedMotionChange);
     }
    }
    if(!permitted.getAsBoolean()){result.message="Acknowledged; left foreground before postflight; recovery required";return result;}
    result.after.put("Session",grant);readSuite(s,result.after,cb);
    Telemetry post=new Telemetry(result.after);result.afterLed=post.led;
    result.readbackMatches=!op.motion&&(op==Operation.LIGHT_ON?"1":"0").equals(post.led);
    if(op.motion&&!motionSignature(t).equals(motionSignature(post)))result.reportedMotionChange=true;
    result.message=op.guidedTrial()?(XYTrialSequence.isPlanned(op)?XYTrialSequence.axis(op):op==Operation.Y_TRIAL?"Y":"X")+" trial acknowledged; reported positions do not prove actual movement. Confirm physical result only after fully stopped.":op.motion?(result.reportedMotionChange?"Homing acknowledged; reported changes observed, physical completion unverified":"Homing acknowledged; no reported motion change, inspect printer"):(result.readbackMatches?"Light command acknowledged; firmware flag matches":"Light command acknowledged; firmware flag disagrees, verify visually");
   }catch(IOException e){result.message=(result.sent?"Operation may have executed; inspect printer before any further action: ":"Preflight failed: ")+e.getClass().getSimpleName();cb.event("ERROR","control",result.message);}
   finally{if(acquired){try{cb.event("REQUEST","~M602","release control session");String rel=exchange(s,"~M602");result.released=controlReleased(rel);result.before.put("~M602",rel);result.after.put("~M602",rel);cb.event(result.released?"RESULT":"ERROR","~M602",rel);}catch(IOException e){cb.event("ERROR","~M602","Release unconfirmed: "+e.getClass().getSimpleName());}}}
  }if(central&&result.sent&&result.acknowledged&&result.released)result.readbackMatches=centerPlan.expectedReadback(new Telemetry(result.after));return result;
 }
 public static Map<String,String> probe(String host,int port,Observer cb)throws IOException{
  Map<String,String> results=new LinkedHashMap<>();try(Socket s=new Socket()){s.connect(new InetSocketAddress(host,port),3500);s.setSoTimeout(2500);cb.event("STATE","TCP","connected");
  boolean acquired=false;try{cb.event("REQUEST","~M601 S1","session request");String control=exchange(s,"~M601 S1");results.put("Session",control);cb.event("RESULT","~M601 S1",control);acquired=controlGranted(control);if(!acquired)throw new IOException("Control session not acknowledged; no queries sent");
  for(String cmd:QUERIES){cb.event("REQUEST",cmd,"read-only");try{String r=exchange(s,cmd);results.put(cmd,r);cb.event(accepted(r)?"RESULT":"ERROR",cmd,r);if(!accepted(r))break;}catch(IOException e){cb.event("ERROR",cmd,e.getClass().getSimpleName()+": "+e.getMessage());results.put(cmd,"ERROR: "+e.getClass().getSimpleName());break;}}
  }finally{if(acquired){try{cb.event("REQUEST","~M602","release session");String release=exchange(s,"~M602");results.put("~M602",release);cb.event(controlReleased(release)?"RESULT":"ERROR","~M602",release);}catch(IOException e){results.put("~M602","ERROR: "+e.getClass().getSimpleName());cb.event("ERROR","~M602","session release: "+e.getClass().getSimpleName());}}}}
  cb.event("ENDSTOP_SAMPLE","endstop snapshot (read-only suite)",EndstopReport.sample(new Telemetry(results)));
  return results;
 }
 public static boolean discoveryPacket(byte[] b,int len){return len==140&&b.length>=140&&((b[132]&255)<<8|(b[133]&255))==PORT;}
 public static List<String> discover(InetAddress local,NetworkInterface iface,Observer cb) throws IOException {
  Set<String> found=new LinkedHashSet<>();int packets=0,rejected=0;
  try(MulticastSocket s=new MulticastSocket(null)){
   s.setReuseAddress(false);
   try{s.bind(new InetSocketAddress(local,18001));}catch(BindException e){s.bind(new InetSocketAddress(local,0));}
   if(iface!=null)s.setNetworkInterface(iface);
   s.setTimeToLive(1);s.setSoTimeout(250);
   InetAddress group=InetAddress.getByName("225.0.0.9");
   byte[] basic={0};byte[] alternate=null;
   if(local instanceof Inet4Address){alternate=new byte[8];System.arraycopy(local.getAddress(),0,alternate,0,4);alternate[4]=(byte)(s.getLocalPort()>>8);alternate[5]=(byte)s.getLocalPort();}
   cb.event("STATE","discover","Wi-Fi interface selected="+(iface!=null)+"; optional alternate probe="+(alternate!=null));
   long end=System.nanoTime()+4_000_000_000L, next=0;int sends=0;
   while(System.nanoTime()<end){
    if(sends<3&&System.nanoTime()>=next){s.send(new DatagramPacket(basic,basic.length,group,PORT));if(alternate!=null)s.send(new DatagramPacket(alternate,alternate.length,group,19000));sends++;next=System.nanoTime()+900_000_000L;}
    try{byte[] b=new byte[1024];DatagramPacket p=new DatagramPacket(b,b.length);s.receive(p);packets++;String ip=p.getAddress().getHostAddress();if(discoveryPacket(b,p.getLength())&&localIpv4(ip))found.add(ip);else rejected++;}catch(SocketTimeoutException ignored){}
   }
  }cb.event("RESULT","discovery packets","received="+packets+" rejected="+rejected+" validated="+found.size());return new ArrayList<>(found);
 }
}
