package com.edgar.printerlab;
import android.app.*;
import android.content.*;
import android.os.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;

/** Background polling only. UI and service share a single printer command queue. */
public class TelemetryService extends Service {
 static final ExecutorService IO=Executors.newSingleThreadExecutor();
 static final String STOP="com.edgar.printerlab.STOP_TELEMETRY", CHANNEL="printer_status";
 static volatile boolean desired=false,visible=false,held=false,running=false;
 static volatile String host="",state="Stopped";
 static volatile long generation=0;
 static volatile Sample latest;
 static volatile ReferenceContinuity reference;
 static volatile int backgroundCount=0;
 static final class Sample {
  final String host,raw;final Telemetry data;final long time;final boolean background;
  Sample(String h,Map<String,String> m,boolean b){host=h;data=new Telemetry(m);time=System.currentTimeMillis();background=b;StringBuilder s=new StringBuilder();for(Map.Entry<String,String> e:m.entrySet())s.append(e.getKey()).append("\n").append(e.getValue()).append("\n\n");raw=s.toString();}
 }
 static void record(Context c,String cat,String action,String id,String message){DiagnosticLog.event(c,"telemetry-service",cat,action,id,message,"",-1);}
 static void enable(Context c,String h){if(!h.equals(host)){latest=null;backgroundCount=0;generation++;}host=h;desired=true;held=false;state="Monitoring requested";c.getSharedPreferences("lab",0).edit().putBoolean("telemetryWanted",true).putBoolean("telemetryHeld",false).apply();try{c.startForegroundService(new Intent(c,TelemetryService.class));}catch(Exception e){record(c,"ERROR","foreground service start","",e.toString());state="Background service not started";}}
 static void disable(Context c,String reason){desired=false;held=false;generation++;state="Stopped: "+reason;c.getSharedPreferences("lab",0).edit().putBoolean("telemetryWanted",false).putBoolean("telemetryHeld",false).apply();record(c,"STATE","monitor disabled","",reason);c.stopService(new Intent(c,TelemetryService.class));}
 static void hold(Context c,String reason){held=true;state=reason;c.getSharedPreferences("lab",0).edit().putBoolean("telemetryHeld",true).apply();record(c,"WARNING","monitor held","",reason);}
 static void publish(String h,Map<String,String> m){if(h.equals(host))latest=new Sample(h,m,false);}
 static JSONObject diagnostic()throws JSONException{JSONObject j=new JSONObject();j.put("wanted",desired);j.put("running",running);j.put("foregroundUI",visible);j.put("held",held);j.put("status",state);j.put("backgroundSuccessfulPolls",backgroundCount);Sample s=latest;j.put("lastSampleTimeMs",s==null?0:s.time);j.put("lastSampleBackground",s!=null&&s.background);j.put("lastSample",s==null?"":s.data.summary());return j;}
 PowerManager.WakeLock wake;long wakeAt=0;
 void keepCpu(boolean enabled){try{if(enabled){if(wake==null){wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"PrinterLab:Telemetry");wake.setReferenceCounted(false);}if(!wake.isHeld()||SystemClock.elapsedRealtime()-wakeAt>5*60*1000L){wake.acquire(10*60*1000L);wakeAt=SystemClock.elapsedRealtime();}}else if(wake!=null&&wake.isHeld())wake.release();}catch(Exception e){record(this,"ERROR","wake lock","",e.toString());}}
 final Handler handler=new Handler(Looper.getMainLooper());boolean inFlight=false;int failures=0;String lastNotification="";
 @Override public void onCreate(){super.onCreate();running=true;DiagnosticLog.installCrashHandler(this);record(this,"STATE","service","", "created");NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Printer live telemetry",NotificationManager.IMPORTANCE_LOW));}
 Notification notification(String message){Intent open=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);PendingIntent launch=PendingIntent.getActivity(this,1,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,TelemetryService.class).setAction(STOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);return new Notification.Builder(this,CHANNEL).setContentTitle("Printer Lab • telemetry").setContentText(message).setSmallIcon(android.R.drawable.stat_notify_sync).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(launch).addAction(new Notification.Action.Builder(null,"Stop",stop).build()).build();}
 void notifyState(String message){state=message;if(!message.equals(lastNotification)){lastNotification=message;getSystemService(NotificationManager.class).notify(17,notification(message));record(this,"STATE","notification","",message);}}
 @Override public int onStartCommand(Intent i,int flags,int id){
  startForeground(17,notification("Read-only connection monitoring"));
  if(i!=null&&STOP.equals(i.getAction())){disable(this,"notification stop");return START_NOT_STICKY;}
  if(!desired){android.content.SharedPreferences p=getSharedPreferences("lab",0);host=p.getString("host","");desired=p.getBoolean("telemetryWanted",false)&&Protocol.localIpv4(host);held=p.getBoolean("telemetryHeld",false);}
  if(!desired){stopSelf();return START_NOT_STICKY;}
  record(this,"STATE","service started","","visible="+visible+"; restart="+(i==null));handler.removeCallbacks(tick);handler.post(tick);return START_STICKY;
 }
 final Runnable tick=new Runnable(){public void run(){
  if(!desired){stopSelf();return;}boolean pending=getSharedPreferences("lab",0).getBoolean("motionPending",false);
  if(held||pending){keepCpu(false);notifyState(held?"Held — printer state needs confirmation":"Held — resolve pending motion");handler.postDelayed(this,2000);return;}
  if(visible){keepCpu(false);notifyState("App open • background monitor standing by");handler.postDelayed(this,1000);return;}
  keepCpu(true);if(inFlight){handler.postDelayed(this,1000);return;}
  if(!MonitorPolicy.backgroundPoll(desired,visible,pending,held)){handler.postDelayed(this,1000);return;}
  final long g=generation;final String h=host;inFlight=true;final String cid=UUID.randomUUID().toString();
  IO.execute(()->{Sample sample=null;String error="";
   if(g!=generation||!desired||visible||held||getSharedPreferences("lab",0).getBoolean("motionPending",false)){handler.post(()->{inFlight=false;handler.postDelayed(tick,1000);});return;}
   try{record(TelemetryService.this,"REQUEST","background poll",cid,"read-only suite");sample=new Sample(h,Protocol.probe(h,Protocol.PORT,(k,c,m)->record(TelemetryService.this,k,c,cid,m)),true);record(TelemetryService.this,sample.data.complete?"RESULT":"ERROR","background poll",cid,sample.data.summary());}catch(Exception e){error=e.toString();record(TelemetryService.this,"ERROR","background poll",cid,android.util.Log.getStackTraceString(e));}
   final Sample result=sample;final String problem=error;handler.post(()->{inFlight=false;if(!running||!desired||g!=generation)return;int delay;ReferenceContinuity tracker=reference;if(tracker!=null){ReferenceContinuity.State before=tracker.state();if(result!=null)tracker.observe(result.data,SystemClock.elapsedRealtime());else tracker.missing(SystemClock.elapsedRealtime(),"Background poll interrupted.");if(before!=tracker.state())record(TelemetryService.this,"REFERENCE","background tracking",cid,tracker.state()+"; "+tracker.reason());}if(result!=null&&result.data.complete){latest=result;if(!StudioPolicy.viewPermitted(result.data)){hold(TelemetryService.this,"Background snapshot state/job not verified");notifyState("Held — state/job not verified");record(TelemetryService.this,"WARNING","background hold",cid,result.data.summary());delay=2000;}else{failures=0;backgroundCount++;notifyState("Live • "+result.data.state+" • "+result.data.progress+" • "+result.data.nozzle+"°C");delay=MonitorPolicy.interval(result.data);}}else{failures++;delay=MonitorPolicy.retryDelay(failures);notifyState("Connection interrupted • retry in "+delay/1000+"s");record(TelemetryService.this,"WARNING","retry scheduled",cid,"delayMs="+delay+"; "+problem);}handler.removeCallbacks(tick);handler.postDelayed(tick,delay);});
  });
 }};
 @Override public void onDestroy(){running=false;keepCpu(false);handler.removeCallbacksAndMessages(null);record(this,"STATE","service","","destroyed; wanted="+desired);super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}
