package com.edgar.printerlab;

/** Tracks a witnessed physical Home within one app/printer session. No encoder/boot ID.
 * A snapshot is never a motion authorization: paired protocol preflight remains mandatory. */
final class ReferenceContinuity {
 static final long MAX_GAP_MS=60000;
 static final double TRACK_LIMIT=155, TRACK_EPS=0.15;
 enum State { WAITING, READY, OUTSIDE_PILOT, LOST }
 final XYTrialSequence.HomeFrame home;
 final String machine, firmware;
 private long lastValid;
 private Telemetry previous, lastPosition;
 private State state=State.WAITING;
 private String detail="Waiting for two stationary idle readings.";
 private int contradictory=0;
 private Telemetry contradictionSample;
 ReferenceContinuity(XYTrialSequence.HomeFrame h,Telemetry verified,long now){
  home=h;machine=verified.machine;firmware=verified.firmware;lastValid=now;previous=lastPosition=verified;
  state=State.READY;detail="Physical Home captured; stationary reading verified.";
 }
 synchronized State state(){return state;}
 synchronized String reason(){return detail;}
 synchronized void suspend(String why){if(state==State.LOST)return;previous=null;state=State.WAITING;detail=why;}
 synchronized void lost(String why){state=State.LOST;previous=null;detail=why;}
 synchronized void missing(long now,String why){
  if(state==State.LOST)return;
  if(now<lastValid||now-lastValid>MAX_GAP_MS)lost("Telemetry continuity lost for over 60 seconds; possible printer restart. Home again.");
  else suspend(why);
 }
 synchronized State observe(Telemetry t,long now){
  if(state==State.LOST)return state;
  if(now<lastValid||now-lastValid>MAX_GAP_MS){lost("Telemetry continuity gap; printer restart cannot be ruled out. Home again.");return state;}
  if(t==null||!t.complete){missing(now,"Incomplete reading; waiting for new stationary pair.");return state;}
  if(!machine.equals(t.machine)||!firmware.equals(t.firmware)){lost("Printer identity or software changed; capture physical Home.");return state;}
  if("PRINTING".equalsIgnoreCase(t.state)||t.currentFileKnown&&!t.currentFileEmpty){lost("Print file active; firmware or sliced file may reset XYZ. New Home required before later movement.");return state;}
  if(!t.currentFileKnown||!t.idleByteCounter){suspend("Job evidence uncertain; movement paused.");return state;}
  if(!Protocol.ready(t)&&!ControlPolicy.localPaused(t)){if(StudioPolicy.viewPermitted(t)&&AxisMapping.position(t)!=null)lastValid=now;suspend("Printer state not stationary READY; movement paused.");return state;}
  double[] p=AxisMapping.position(t), rel=home.relative(t);
  if(p==null||rel==null){suspend("XYZ unavailable; saved Home retained while monitoring.");return state;}
  lastValid=now;
  if(ControlPolicy.localPaused(t)){if(!nearZero(p)||nearZero(home.raw()))lastPosition=t;suspend("Touchscreen operation; tracking XYZ. Exit Move for automatic verification.");return state;}
  // Controller could reset at its current physical position. All-zero after nonzero
  // is suspicious, not proof of a reset; do not auto authorize that frame.
  double[] old=AxisMapping.position(lastPosition),h=home.raw();
  boolean zero=nearZero(p)&&!nearZero(h)&&old!=null&&!nearZero(old);
  boolean conflict=zero;
  for(int i=0;i<3;i++){
   if(rel[i]<-TRACK_EPS||rel[i]>TRACK_LIMIT+TRACK_EPS)conflict=true;
   if(Protocol.axisEndstopValue(t,new String[]{"X","Y","Z"}[i])==1&&rel[i]>HomeMotionPolicy.SWITCH_ZONE+TRACK_EPS)conflict=true;
  }
  if(conflict||contradictory>0&&contradictionSample!=null&&XYTrialSequence.stationary(contradictionSample,t)&&nearZero(p)&&!nearZero(h)){
   int n=contradictionSample!=null&&XYTrialSequence.stationary(contradictionSample,t)?contradictory+1:1;
   contradictory=n;contradictionSample=t;
   if(n>=2)lost("Repeated position/reset or endstop contradiction. Inspect and physically Home again.");
   else suspend("Possible coordinate/reset/endstop contradiction; waiting for corroboration.");
   return state;
  }
  contradictory=0;contradictionSample=null;lastPosition=t;
  if(!HomeMotionPolicy.knownFlags(t)||!XYTrialSequence.idle(t,false)){suspend("Waiting for idle READY and known switches; Home retained.");return state;}
  boolean paired=previous!=null&&XYTrialSequence.stationary(previous,t);
  previous=t;
  if(!paired){state=State.WAITING;detail="Position changed normally; waiting for next matching idle reading.";return state;}
  if(!HomeMotionPolicy.currentSafe(home,t)){state=State.OUTSIDE_PILOT;detail="Position tracked, outside the 0–110 mm motor-control pilot. Use touchscreen to return within the safe range.";return state;}
  state=State.READY;detail="Same Home • latest two stationary READY readings agree.";return state;
 }
 static boolean nearZero(double[] a){return a!=null&&Math.abs(a[0])<0.03&&Math.abs(a[1])<0.03&&Math.abs(a[2])<0.03;}
}
