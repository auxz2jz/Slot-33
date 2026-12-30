package com.edgar.printerlab;

/** Firmware observations only; neither the colors nor change log authorize motion. */
final class EndstopReport {
 static String state(int v){return v==1?"ACTIVE":v==0?"CLEAR":"UNKNOWN";}
 static String sample(Telemetry t){
  return "X="+state(Protocol.axisEndstopValue(t,"X"))+" Y="+state(Protocol.axisEndstopValue(t,"Y"))+" Z="+state(Protocol.axisEndstopValue(t,"Z"))+
    "; XYZ="+t.x+","+t.y+","+t.z+"; state="+t.state+"; move="+t.moveMode+"; complete="+t.complete+"; release="+t.released;
 }
 /** DiagnosticLog serializes calls across all readers. Record first observation and every observed transition. */
 static final class Journal {
  private String priorSample=null,priorFlags=null;
  String observe(String sample){
   int sep=sample.indexOf("; XYZ=");if(sep<0)return null;String flags=sample.substring(0,sep);
   String change=priorFlags==null?"Initial observation: "+sample:!flags.equals(priorFlags)?"Previous: "+priorSample+" | Current: "+sample:null;
   priorSample=sample;priorFlags=flags;return change;
  }
  void reset(){priorSample=null;priorFlags=null;}
 }
}
