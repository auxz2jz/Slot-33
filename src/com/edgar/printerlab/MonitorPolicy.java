package com.edgar.printerlab;
/** Shared read-only monitoring rules. Never authorizes movement. */
final class MonitorPolicy {
 static boolean permitted(Telemetry t){return ControlPolicy.monitorSnapshot(t,true)&&t.currentFileKnown&&t.currentFileEmpty&&t.idleByteCounter;}
 static boolean backgroundPoll(boolean desired,boolean visible,boolean pending,boolean held){return desired&&!visible&&!pending&&!held;}
 static int retryDelay(int failures){return Math.min(30000,5000*(1<<Math.min(3,Math.max(0,failures-1))));}
 static int interval(Telemetry t){return ControlPolicy.localPaused(t)?8000:5000;}
}
