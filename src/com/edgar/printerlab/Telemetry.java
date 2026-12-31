package com.edgar.printerlab;

import java.util.*;
import java.util.regex.*;

/** Immutable snapshot produced only from the current acknowledged read-only suite. */
public final class Telemetry {
 public final String machine,firmware,volume,state,moveMode,led,filament,endstops,x,y,z,nozzle,nozzleTarget,bed,bedTarget,progress;
 public final int acknowledged; public final boolean released; public final boolean complete;
 public final boolean coldBed; public final boolean idleByteCounter, currentFileKnown, currentFileEmpty;
 private static String read(Map<String,String> m,String key){String v=m.get(key);return Protocol.accepted(v)?v:"";}
 private static String match(String text,String pattern,int group){Matcher m=Pattern.compile(pattern,Pattern.CASE_INSENSITIVE|Pattern.MULTILINE).matcher(text);return m.find()?m.group(group).trim():"";}
 private static String value(String s){return s.isEmpty()?"—":s;}
 private static final String N="([-+]?[0-9]+(?:\\.[0-9]+)?)";
 public Telemetry(Map<String,String> replies){
  String identity=read(replies,"~M115"),temp=read(replies,"~M105"),position=read(replies,"~M114"),status=read(replies,"~M119"),bytes=read(replies,"~M27");
  machine=value(match(identity,"^Machine Type:\\s*([^\\r\\n]+)",1));
  firmware=value(match(identity,"^Firmware:\\s*([^\\r\\n]+)",1));
  String vx=match(identity,"\\bX:\\s*"+N,1),vy=match(identity,"\\bY:\\s*"+N,1),vz=match(identity,"\\bZ:\\s*"+N,1);
  volume=vx.isEmpty()||vy.isEmpty()||vz.isEmpty()?"—":vx+" × "+vy+" × "+vz+" mm";
  state=value(match(status,"^MachineStatus:\\s*([^\\r\\n]+)",1));
  moveMode=value(match(status,"^MoveMode:\\s*([^\\r\\n]+)",1));
  led=value(match(status,"^LED:\\s*([01])\\b",1));
  String ff=match(status,"^FilamentStatus:[ \t]*([^\r\n]+)",1).toLowerCase(Locale.ROOT);filament=ff.matches("ok|no filament|present|absent|0|1")?ff:"—";
  endstops=value(match(status,"^Endstop:\\s*([^\\r\\n]+)",1));
  x=value(match(position,"\\bX:\\s*"+N,1));y=value(match(position,"\\bY:\\s*"+N,1));z=value(match(position,"\\bZ:\\s*"+N,1));
  nozzle=value(match(temp,"\\bT0:\\s*"+N+"\\s*/\\s*"+N,1));nozzleTarget=value(match(temp,"\\bT0:\\s*"+N+"\\s*/\\s*"+N,2));
  bed=value(match(temp,"\\bB:\\s*"+N+"\\s*/\\s*"+N,1));bedTarget=value(match(temp,"\\bB:\\s*"+N+"\\s*/\\s*"+N,2));
  boolean cold=false;try{cold=Double.parseDouble(bed)<5;}catch(NumberFormatException ignored){}coldBed=cold;
  // The 0/100 counter is observed during both idle and touchscreen PAUSED states.
  // It is not sufficient by itself to prove that no print job exists.
  String printed=match(bytes,"SD printing byte\\s+(\\d+)\\s*/\\s*(\\d+)",1), totalBytes=match(bytes,"SD printing byte\\s+(\\d+)\\s*/\\s*(\\d+)",2);
  idleByteCounter="0".equals(printed)&&"100".equals(totalBytes);
  String jobEvidence=match(status,"^JobFileEvidence:[ \t]*(EMPTY|PRESENT|UNKNOWN)[ \t]*$",1);
  currentFileKnown="EMPTY".equalsIgnoreCase(jobEvidence)||"PRESENT".equalsIgnoreCase(jobEvidence);
  currentFileEmpty="EMPTY".equalsIgnoreCase(jobEvidence);
  String progressValue="—";
  if("READY".equalsIgnoreCase(state))progressValue="Idle (READY)";
  else {String a=match(bytes,"SD printing byte\\s+(\\d+)\\s*/\\s*(\\d+)",1),b=match(bytes,"SD printing byte\\s+(\\d+)\\s*/\\s*(\\d+)",2);try{long done=Long.parseLong(a),total=Long.parseLong(b);if(total>0&&done<=total)progressValue=String.format(Locale.US,"%.1f%% (file bytes)",100.0*done/total);}catch(NumberFormatException ignored){}}
  progress=progressValue;
  int count=0;for(String q:Protocol.QUERIES)if(Protocol.accepted(replies.get(q)))count++;acknowledged=count;
  released=Protocol.controlReleased(replies.get("~M602"));complete=count==Protocol.QUERIES.length&&released&&Protocol.controlGranted(replies.get("Session"));
 }
 public String summary(){return "ack="+acknowledged+"/5; release="+released+"; state="+state+"; nozzle="+nozzle+"/"+nozzleTarget+"; bed="+bed+"/"+bedTarget+"; XYZ="+x+","+y+","+z+"; progress="+progress+"; move="+moveMode+"; filament="+filament+"; idleByteCounter="+idleByteCounter+"; jobFileEvidence="+(currentFileKnown?(currentFileEmpty?"EMPTY":"PRESENT"):"UNKNOWN");}
}
