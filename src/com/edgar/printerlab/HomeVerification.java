package com.edgar.printerlab;

/** Bounded read-only evidence collection. Never relax the original HomeFrame gate. */
final class HomeVerification {
 static final long WINDOW_MS=60000, INTERVAL_MS=5000;
 enum State { WAITING, ACCEPTED, REFUSED, TIMED_OUT }
 static final class Result {
  final State state; final String reason; final XYTrialSequence.HomeFrame frame; final int attempts,consecutive;
  Result(State s,String r,XYTrialSequence.HomeFrame f,int n,int count){state=s;reason=r;frame=f;attempts=n;consecutive=count;}
 }
 static final class Window {
  private Telemetry baseline,previous;
  private final boolean requireAll;
  Window(){this(false);}
  Window(boolean requireAll){this.requireAll=requireAll;}
  private int attempts,consecutive;
  private Result terminal;
  private Result result(State s,String reason,XYTrialSequence.HomeFrame f){
   Result r=new Result(s,reason,f,attempts,consecutive);if(s!=State.WAITING)terminal=r;return r;
  }
  Result expire(){return terminal!=null?terminal:result(State.TIMED_OUT,"60-second window expired; no two qualifying Home readings. Inspect physical Home/endstops and retry only after a new physical Home confirmation.",null);}
  Result observe(Telemetry t,long elapsedMs){
   if(terminal!=null)return terminal;
   if(elapsedMs>=WINDOW_MS)return expire();
   attempts++;
   if(t==null||!t.complete)return result(State.REFUSED,"Incomplete read-only reply or release; reconnect before another capture.",null);
   if(!XYTrialSequence.idle(t,false))return result(State.REFUSED,"Printer must remain idle READY with both heater targets OFF, empty job and valid XYZ. Exit touchscreen Move; do not move during capture.",null);
   if(baseline!=null&&(!XYTrialSequence.stationary(baseline,t)||!XYTrialSequence.stationary(previous,t)))return result(State.REFUSED,"XYZ changed during the Home window. Physically home again and start a new capture.",null);
   for(String axis:new String[]{"X","Y","Z"})if(Protocol.axisEndstopValue(t,axis)<0)return result(State.REFUSED,"Home "+axis+" switch reading missing, duplicated or invalid. Inspect and retry at physical Home.",null);
   if(baseline==null)baseline=t;
   Telemetry old=previous;previous=t;
   if(!Protocol.axisEndstopActive(t,"Z")){consecutive=0;return result(State.WAITING,"Waiting for Z home switch ACTIVE. Keep all axes stopped at physical Home.",null);}
   if(requireAll&&!HomeAttemptPolicy.allActive(t)){consecutive=0;return result(State.WAITING,"Waiting for all three switches ACTIVE. Stay at physical Home.",null);}
   consecutive++;
   if(consecutive<2)return result(State.WAITING,(requireAll?"All three home switches ACTIVE":"Z home switch ACTIVE")+" • waiting for second stationary READY reading.",null);
   XYTrialSequence.HomeFrame frame=XYTrialSequence.HomeFrame.capture(old,t);
   if(frame==null)return result(State.REFUSED,XYTrialSequence.homeCaptureBlock(old,t),null);
   return result(State.ACCEPTED,"Two consecutive qualifying stationary READY readings; physical Home reference saved.",frame);
  }
 }
}
