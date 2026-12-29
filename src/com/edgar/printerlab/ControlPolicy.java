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
