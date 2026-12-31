package com.edgar.printerlab;

/** Candidate controls for the exact stock profile. Independent of and never relaxes motion policies. */
final class StudioPolicy {
 enum Kind { FAN_ON,FAN_OFF, BED,NOZZLE,UPLOAD,START,PAUSE,RESUME,CANCEL }
 static final int MAX_FILE=25*1024*1024;
 static final int MAX_NOZZLE=230,MAX_BED=80,TEST_NOZZLE=45,TEST_BED=35;
 static final class Request {
  final Kind kind;final int value;final String remote;final byte[] file;
  Request(Kind k,int value,String remote,byte[] file){this.kind=k;this.value=value;this.remote=remote;this.file=file;}
  static Request simple(Kind k){return new Request(k,0,null,null);}
  static Request heat(Kind k,int n){return new Request(k,n,null,null);}
  static Request upload(String name,byte[] bytes){return new Request(Kind.UPLOAD,0,name,bytes);}
  static Request start(String name,long expectedSize){return new Request(Kind.START,(int)expectedSize,name,null);}
  String code(){switch(kind){case FAN_ON:return "M106";case FAN_OFF:return "M107";case BED:return "M140";case NOZZLE:return "M104";case UPLOAD:return "M28";case START:return "M23";case PAUSE:return "M25";case RESUME:return "M24";case CANCEL:return "M26";default:throw new AssertionError();}}
  String command(){switch(kind){case BED:return "~M140 S"+value;case NOZZLE:return "~M104 S"+value+" T0";case UPLOAD:return "~M28 "+file.length+" 0:/user/"+remote;case START:return "~M23 0:/user/"+remote;default:return "~"+code();}}
  boolean heating(){return kind==Kind.BED||kind==Kind.NOZZLE;}
  boolean job(){return kind==Kind.START||kind==Kind.PAUSE||kind==Kind.RESUME||kind==Kind.CANCEL;}
  String description(){return kind.name()+(heating()?" target="+value+" C":kind==Kind.UPLOAD?" bytes="+(file==null?0:file.length):"");}
 }
 static boolean safeRemote(String name){return name!=null&&name.matches("PL_[0-9a-f]{16}\\.(gx|g|gcode)");}
 static boolean transferName(String name){return name!=null&&name.matches("PL_TEST_[0-9a-f]{16}\\.(gx|g|gcode)");}
 static boolean requestValid(Request r){if(r==null||r.kind==null)return false;switch(r.kind){
 case NOZZLE:return r.value==0||r.value>=TEST_NOZZLE&&r.value<=MAX_NOZZLE;
 case BED:return r.value==0||r.value>=TEST_BED&&r.value<=MAX_BED;
 case UPLOAD:return r.file!=null&&r.file.length>0&&r.file.length<=MAX_FILE&&PrintFileInspector.compatible(r.remote,r.file)&&(PrintFileInspector.transferOnly(r.file)?transferName(r.remote):safeRemote(r.remote));
 case START:return safeRemote(r.remote)&&r.value>0&&r.value<=MAX_FILE;
 default:return true;}}
 static double number(String v){try{double n=Double.parseDouble(v);return Double.isFinite(n)?n:Double.NaN;}catch(Exception e){return Double.NaN;}}
 static boolean temperaturesKnown(Telemetry t){return t!=null&&reasonable(t.nozzle,-10,280)&&reasonable(t.bed,-10,120)&&reasonable(t.nozzleTarget,0,265)&&reasonable(t.bedTarget,0,110);}
 static boolean reasonable(String s,double lo,double hi){double v=number(s);return v>=lo&&v<=hi;}
 static boolean snapshot(Telemetry t,boolean release){return t!=null&&Protocol.supported(t)&&t.acknowledged==Protocol.QUERIES.length&&(!release||t.complete)&&t.currentFileKnown;}
 static boolean readyNoJob(Telemetry t){return t!=null&&"READY".equalsIgnoreCase(t.state)&&"READY".equalsIgnoreCase(t.moveMode)&&t.currentFileKnown&&t.currentFileEmpty&&t.idleByteCounter;}
 static boolean jobActive(Telemetry t){return t!=null&&t.currentFileKnown&&!t.currentFileEmpty&&("PRINTING".equalsIgnoreCase(t.state)||"BUILDING".equalsIgnoreCase(t.state));}
 static boolean jobPaused(Telemetry t){return t!=null&&t.currentFileKnown&&!t.currentFileEmpty&&"PAUSED".equalsIgnoreCase(t.state);}
 static boolean viewPermitted(Telemetry t){if(!snapshot(t,true))return false;return MonitorPolicy.permitted(t)||readyNoJob(t)||jobActive(t)||jobPaused(t)||(!t.currentFileEmpty&&"READY".equalsIgnoreCase(t.state));}
 static boolean cool(Telemetry t){return temperaturesKnown(t)&&Protocol.zero(t.nozzleTarget)&&Protocol.zero(t.bedTarget)&&number(t.nozzle)<=40&&number(t.bed)<=35;}
 static boolean ambient(Telemetry t,double room){return snapshot(t,true)&&readyNoJob(t)&&cool(t)&&room>=15&&room<=30&&Math.abs(number(t.nozzle)-room)<=5&&Math.abs(number(t.bed)-room)<=5;}
 static String block(Request r,Telemetry t,boolean requireRelease,boolean armed,boolean nozzleQualified,boolean bedQualified){
  if(!requestValid(r))return "Invalid typed request or file.";
  if(!snapshot(t,requireRelease))return "Exact model, firmware, complete status and known job evidence required.";
  switch(r.kind){
  case PAUSE:return jobActive(t)?"":"No active print proven.";
  case RESUME:return jobPaused(t)?"":"No paused print file proven.";
  case CANCEL:return jobActive(t)||jobPaused(t)?"":"No active/paused print proven.";
  case BED:case NOZZLE:
   if(!readyNoJob(t))return "Heating controls require READY with empty job evidence.";
   if(r.value==0)return "";
   if(!armed||!temperaturesKnown(t)||number(t.nozzle)<10||number(t.bed)<10)return "Independently verify cold sensors and room 15–30°C first.";
   if(r.kind==Kind.BED&&r.value>TEST_BED&&!bedQualified||r.kind==Kind.NOZZLE&&r.value>TEST_NOZZLE&&!nozzleQualified)return "Complete and verify the low-temperature test on this heater first.";
   return "";
  case FAN_ON:case FAN_OFF:
   return readyNoJob(t)&&cool(t)?"":"Fan test requires verified idle and cool printer.";
  case START:
   if(!armed||!reasonable(t.nozzle,10,35)||!reasonable(t.bed,10,35)||Math.abs(number(t.nozzle)-number(t.bed))>10)return "Cold sensors and supervision must be independently confirmed before starting.";
   return readyNoJob(t)&&cool(t)?"":"Printer must be READY, empty and cool.";
  case UPLOAD:
   return readyNoJob(t)&&cool(t)?"":"Printer must be READY, empty and cool; finish any current job/heating first.";
  default:return "Unsupported.";
  }
 }
 static boolean targetMatches(Request r,Telemetry t){if(!r.heating()||t==null)return false;return number(r.kind==Kind.BED?t.bedTarget:t.nozzleTarget)==r.value;}
 static boolean observed(Request r,Telemetry t){if(!snapshot(t,true))return false;switch(r.kind){case BED:case NOZZLE:return targetMatches(r,t);case START:case RESUME:return jobActive(t);case PAUSE:return jobPaused(t);case CANCEL:return readyNoJob(t)&&Protocol.zero(t.nozzleTarget)&&Protocol.zero(t.bedTarget);default:return false;}}
}
