package com.edgar.printerlab;
import android.content.Context;
import android.os.SystemClock;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

/** One append-only, bounded log shared by activity and service. */
final class DiagnosticLog {
 static final int SEGMENTS=8, LIMIT=2*1024*1024;
 static final String SESSION=UUID.randomUUID().toString();
 static final long ORIGIN=SystemClock.elapsedRealtime();
 static long sequence=0, writeErrors=0;
 static final EndstopReport.Journal endstopJournal=new EndstopReport.Journal();
 static boolean handlerInstalled=false;
 static synchronized void installCrashHandler(Context c){if(handlerInstalled)return;handlerInstalled=true;Context app=c.getApplicationContext();Thread.UncaughtExceptionHandler old=Thread.getDefaultUncaughtExceptionHandler();Thread.setDefaultUncaughtExceptionHandler((t,e)->{event(app,"process","CRASH","uncaught exception","",android.util.Log.getStackTraceString(e),"",-1);if(old!=null)old.uncaughtException(t,e);});}
 static File segment(Context c,int i){return new File(c.getFilesDir(),i==0?"trace.jsonl":"trace."+i+".jsonl");}
 static synchronized void event(Context c,String source,String category,String action,String cid,String message,String test,int step){
  try{
   File f=segment(c,0);
   if(f.length()>=LIMIT){
    File oldest=segment(c,SEGMENTS-1);
    if(oldest.exists()){if(!oldest.delete())throw new IOException("Could not prune trace");c.getSharedPreferences("lab",0).edit().putLong("tracePruned",c.getSharedPreferences("lab",0).getLong("tracePruned",0)+1).apply();}
    for(int i=SEGMENTS-2;i>=0;i--){File a=segment(c,i);if(a.exists()&&!a.renameTo(segment(c,i+1)))throw new IOException("Could not roll trace");}
   }
   SimpleDateFormat sdf=new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",Locale.US);sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
   JSONObject e=new JSONObject();e.put("session",SESSION);e.put("sequence",++sequence);e.put("utc",sdf.format(new Date()));e.put("elapsedMs",SystemClock.elapsedRealtime()-ORIGIN);e.put("source",source);e.put("category",category);e.put("action",Protocol.redacted(action));e.put("correlation",cid);e.put("testSession",test);e.put("testStep",step);e.put("app",MainActivity.VERSION);e.put("message",Protocol.redacted(message));
   try(FileOutputStream out=new FileOutputStream(f,true)){out.write((e.toString()+"\n").getBytes(StandardCharsets.UTF_8));}
   if("USER_ACTION".equals(category)&&"printer address edited".equals(action))endstopJournal.reset();
   if("ENDSTOP_SAMPLE".equals(category)){String change=endstopJournal.observe(message);if(change!=null)event(c,source,"ENDSTOP_CHANGE","endstop transition",cid,change,test,step);}
  }catch(Exception e){writeErrors++;android.util.Log.e("PrinterLab","diagnostic trace failure",e);}
 }
 static synchronized void append(Context c,JSONObject j)throws Exception{
  JSONArray events=new JSONArray();int malformed=0;
  List<File> files=new ArrayList<>();files.add(new File(c.getFilesDir(),"trace.previous.jsonl"));for(int i=SEGMENTS-1;i>=0;i--)files.add(segment(c,i));
  for(File f:files)if(f.exists())try(BufferedReader br=new BufferedReader(new FileReader(f))){String line;while((line=br.readLine())!=null)try{events.put(new JSONObject(line));}catch(Exception e){malformed++;}}
  j.put("events",events);j.put("diagnosticsRetention", "Up to eight 2 MiB segments plus legacy previous segment; oldest segments pruned when full; no camera images or private addresses.");j.put("diagnosticsPrunedSegments",c.getSharedPreferences("lab",0).getLong("tracePruned",0));j.put("diagnosticsWriteErrorsThisProcess",writeErrors);j.put("diagnosticsMalformedLines",malformed);
 }
}
