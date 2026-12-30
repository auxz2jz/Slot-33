package com.edgar.printerlab;

/** Narrow migration for the specific verified user's 0.3.21 false fault.
 * Original record stays failed for provenance, only new physical Home unlocks. */
final class Known0321Recovery {
 static final String FAULT="Uncertain or mismatched physical/readback outcome. Export diagnostics; no new remote movement in this build.";
 static boolean matches(String version,String operation,double amount,String command,String home,String observation,String before,String post,String first,String second){
  return "0.3.21".equals(version)&&"HOME_JOG_X_LEFT".equals(operation)&&amount==10&&"~G1 X69.998 F60".equals(command)
    && "X +79.998  Y -74.995  Z +152.801 mm".equals(home)&&"Moved left about 10.0 mm; fully stopped".equals(observation)
    && safe(before,"79.9981,-74.9949,152.801")&&safe(post,"69.998,-74.9949,152.801")&&safe(first,"69.998,-74.9949,152.801")&&safe(second,"69.998,-74.9949,152.801");
 }
 static boolean safe(String summary,String xyz){
  return summary!=null&&summary.startsWith("ack=5/5; release=true; state=READY;")&&summary.contains("; XYZ="+xyz+";")&&summary.endsWith("; progress=Idle (READY); move=READY; idleByteCounter=true; jobFileEvidence=EMPTY")&&summary.matches(".*nozzle=[0-9.]+/0; bed=[0-9.]+/0;.*");
 }
}
