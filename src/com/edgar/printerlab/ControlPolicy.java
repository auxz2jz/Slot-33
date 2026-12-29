package com.edgar.printerlab;

/** Pure UI-session rules; every hardware mutation still requires Protocol.control preflight. */
final class ControlPolicy {
 static boolean canOperate(boolean foreground,boolean busy,boolean dialog,boolean motionPending,boolean validProbe,Telemetry t){
  return foreground&&!busy&&!dialog&&!motionPending&&validProbe&&t!=null&&Protocol.supported(t)&&Protocol.ready(t);
 }
 static boolean canHome(boolean foreground,boolean busy,boolean dialog,boolean motionPending,boolean validProbe,Telemetry t,boolean stockHomeVerified){
  return stockHomeVerified&&canOperate(foreground,busy,dialog,motionPending,validProbe,t);
 }
 static boolean canPromptRecovery(boolean foreground,boolean busy,boolean dialog,boolean motionPending,boolean monitoring,boolean alreadyShown){
  return !alreadyShown&&canRecover(foreground,busy,dialog,motionPending,monitoring);
 }
 // Read-only local monitoring is permitted during the observed PAUSED/PAUSED
 // pattern only with explicit local no-job confirmation and corroborating fields.
 // This never relaxes canOperate/canHome or homing recovery.
 static boolean localPaused(Telemetry t){
  return t!=null&&t.complete&&Protocol.supported(t)&&"PAUSED".equalsIgnoreCase(t.state)&&"PAUSED".equalsIgnoreCase(t.moveMode)
    &&Protocol.zero(t.nozzleTarget)&&Protocol.zero(t.bedTarget)&&t.idleByteCounter&&t.currentFileKnown&&t.currentFileEmpty;
 }
 static boolean monitorSnapshot(Telemetry t,boolean localNoJobConfirmed){
  return localNoJobConfirmed&&t!=null&&t.complete&&Protocol.supported(t)
    &&(Protocol.ready(t)||localPaused(t));
 }
 static boolean canMonitor(boolean foreground,boolean busy,boolean dialog,boolean motionPending,boolean validProbe,Telemetry t,boolean localNoJobConfirmed){
  return foreground&&!busy&&!dialog&&!motionPending&&validProbe&&monitorSnapshot(t,localNoJobConfirmed);
 }
 static boolean referenceSnapshot(Telemetry t,boolean homing,boolean confirmedStationaryNoJob){
  return t!=null&&t.complete&&Protocol.supported(t)
    &&(Protocol.ready(t)||(!homing&&confirmedStationaryNoJob&&localPaused(t)))
    &&!"—".equals(t.x)&&!"—".equals(t.y)&&!"—".equals(t.z);
 }
 // A pending motion outcome must not disable read-only status recovery.
 static boolean canRefresh(boolean foreground,boolean busy,boolean dialog,boolean monitoring){
  return foreground&&!busy&&!dialog&&!monitoring;
 }
 static boolean canRecover(boolean foreground,boolean busy,boolean dialog,boolean motionPending,boolean monitoring){
  return foreground&&!busy&&!dialog&&motionPending&&!monitoring;
 }
 static boolean canResume(boolean foreground,boolean busy,boolean dialog,boolean motionPending,boolean validProbe,Telemetry t){
  return canOperate(foreground,busy,dialog,motionPending,validProbe,t);
 }
}
