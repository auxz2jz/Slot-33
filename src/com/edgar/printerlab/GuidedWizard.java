package com.edgar.printerlab;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.*;
import org.json.*;
import java.util.*;

/** Persistent operator-led workflow; never sends a command on navigation or verdict. */
final class GuidedWizard {
 final MainActivity m; final SharedPreferences prefs;
 final String KEY="wizard042";
 JSONArray history=new JSONArray(); JSONObject attempt; int index; String run;
 TextView title, instructions, expected, status, snapshot, results; Button begin, verdict, banner; LinearLayout panel;
 GuidedWizard(MainActivity m){this.m=m;prefs=m.settings;run=prefs.getString(KEY+"Run",UUID.randomUUID().toString());index=Math.max(0,Math.min(WizardCatalog.STEPS.length-1,prefs.getInt(KEY+"Index",0)));
  try{history=new JSONArray(prefs.getString(KEY+"History","[]"));String a=prefs.getString(KEY+"Attempt","");if(!a.isEmpty())attempt=new JSONObject(a);}catch(Exception e){m.log("ERROR","guided wizard","","Saved test data unreadable; retain original diagnostics.");}
 }
 WizardCatalog.Step step(){return WizardCatalog.STEPS[index];}
 int size(){return WizardCatalog.STEPS.length;}
 String outcome(int i){String id=WizardCatalog.STEPS[i].id;for(int n=history.length()-1;n>=0;n--){JSONObject a=history.optJSONObject(n);if(a!=null&&id.equals(a.optString("step")))return a.optString("verdict","Not tested");}return "Not tested";}
 boolean active(){return attempt!=null;}
 boolean persist(){
  SharedPreferences.Editor e=prefs.edit().putString(KEY+"Run",run).putInt(KEY+"Index",index).putString(KEY+"History",history.toString()).putString(KEY+"Attempt",attempt==null?"":attempt.toString()).putString(KEY+"Step",attempt==null?"":attempt.optString("step")).putString(KEY+"AttemptId",attempt==null?"":attempt.optString("attemptId"));
  boolean ok=e.commit();if(!ok)m.log("ERROR","wizard persistence","","Save failed; do not assume step stored.");return ok;
 }
 void buildBanner(LinearLayout root){banner=m.button(root,"Current guided test",()->showCurrent());banner.setTextSize(12);banner.setVisibility(View.GONE);banner.setMinHeight(m.dp(38));banner.setMinimumHeight(m.dp(38));refresh();}
 void build(LinearLayout root){
  panel=m.card(root,"Remaining guided tests");m.add(panel,m.label("23 passed tests from v0.4.1 archived. Only unfinished tests and a new cold-bed diagnostic appear here. Printer features remain available.",13,m.MUTED),5);
  status=m.label("",13,m.ACCENT);m.add(panel,status,4);title=m.label("",20,m.FG);title.setTypeface(null,1);m.add(panel,title,8);
  instructions=m.label("",15,m.FG);m.add(panel,instructions,8);expected=m.label("",14,m.ACCENT);m.add(panel,expected,8);
  snapshot=m.label("",12,m.MUTED);m.add(panel,snapshot,8);
  begin=m.button(panel,"Begin test / open feature",()->startAndOpen());verdict=m.button(panel,"Record actual result",()->resultDialog());
  m.button(panel,"Choose another test / review results",()->choose());
  m.button(panel,"Go to next untested step",()->nextUntested());
  m.button(panel,"Export all diagnostics",()->m.export());
  results=m.label("",13,m.MUTED);m.add(panel,results,6);
  m.add(panel,m.label("One test at a time. No action is automatically sent to the printer. PASS is your actual observation; the app's evidence is recorded separately. If blocked, record it instead of forcing a command. Leave hardware in a safe state before moving on.",13,m.MUTED),8);refresh();
 }
 void refresh(){
  if(banner!=null){banner.setVisibility(active()&&m.selectedPage!=6?View.VISIBLE:View.GONE);if(active())banner.setText("Test "+(index+1)+"/"+size()+": "+step().title+" • instructions/result");}
  if(title==null)return;
  int done=0,pass=0,failed=0,blocked=0;for(int i=0;i<size();i++){String a=outcome(i);if(!"Not tested".equals(a))done++;if("PASS".equals(a))pass++;if("FAIL".equals(a))failed++;if("BLOCKED".equals(a))blocked++;}
  status.setText("Step "+(index+1)+" of "+size()+" • "+outcome(index)+(active()?" • running":""));
  title.setText(step().title);instructions.setText(step().instructions);expected.setText("Expected: "+step().expected);
  String age=m.lastUpdate==0?"no sample":Math.max(0,(System.currentTimeMillis()-m.lastUpdate)/1000)+" s old";
  snapshot.setText("Live evidence: "+(m.validProbe?"freshness "+age:"not verified; "+age)+"\n"+(m.telemetry==null?"No printer data":m.telemetry.summary())+"\nHome: "+(m.homeFrame==null?"not saved":m.referenceTracker==null?"saved":m.referenceTracker.state()+" — "+m.referenceTracker.reason()));
  begin.setText(active()?"Return to feature":"Begin test / open feature");verdict.setEnabled(!m.controlDialog);results.setText("Recorded "+done+"/"+size()+" • "+pass+" passed • "+failed+" failed • "+blocked+" blocked. "+(done==size()?"Export diagnostics for review.":"Progress saved on this phone."));
 }
 JSONObject capture(String stage)throws JSONException{
  Telemetry t=m.telemetry;long age=m.lastUpdate==0?-1:System.currentTimeMillis()-m.lastUpdate;
  JSONObject p=new JSONObject().put("stage",stage).put("time",System.currentTimeMillis()).put("diagnosticSession",DiagnosticLog.SESSION).put("sequence",DiagnosticLog.sequence).put("version",MainActivity.VERSION).put("validProbe",m.validProbe).put("sampleAgeMs",age).put("fresh",m.validProbe&&age>=0&&age<=30000).put("telemetry",t==null?"":t.summary()).put("endstops",t==null?"":EndstopReport.sample(t)).put("rawHome",m.homeFrame==null?"":m.homeFrame.rawText()).put("homeRelative",m.homeFrame==null||t==null?"":m.homeFrame.display(t)).put("referenceState",m.referenceTracker==null?"NO_HOME":m.referenceTracker.state().name()).put("referenceReason",m.referenceTracker==null?m.homeFrameMessage:m.referenceTracker.reason()).put("monitoring",m.monitoring).put("service",TelemetryService.state).put("pendingMotion",m.motionPending).put("motionFault",m.jogFault).put("lastControl",Protocol.redacted(m.lastControl)).put("lastJog",Protocol.redacted(m.jogMessage)).put("cameraFrames",m.frames).put("orientation",m.getResources().getConfiguration().orientation);
  if(m.studio!=null)p.put("studioHold",m.studio.hold).put("studioResult",Protocol.redacted(m.studio.lastResult)).put("fanObservation",m.studio.fanObservation);
  return p;
 }
 void sample(Telemetry t){
  if(attempt==null||t==null)return;
  try{int count=attempt.optInt("liveSampleCount",0)+1;attempt.put("liveSampleCount",count);
   JSONArray readings=attempt.optJSONArray("liveSamples");if(readings==null){readings=new JSONArray();attempt.put("liveSamples",readings);}
   // Preserve first 16 and last 48 samples per step; all individual commands and polls
   // also carry the test/attempt ID in the ordinary diagnostic journal.
   if(readings.length()>=64)readings.remove(16);
   readings.put(capture("during"));persist();
  }catch(Exception e){m.log("ERROR","wizard sample","","Cannot save sample checkpoint.");}
 }
 boolean start(){
  if(active())return true;
  try{attempt=new JSONObject().put("run",run).put("attemptId",UUID.randomUUID().toString()).put("step",step().id).put("index",index).put("title",step().title).put("instructions",step().instructions).put("expected",step().expected).put("started",System.currentTimeMillis()).put("before",capture("before")).put("liveSampleCount",0).put("liveSamples",new JSONArray());
   if(!persist()){attempt=null;m.toast("Could not save test start.");return false;}
   m.log("TEST_START","wizard "+step().id,"", "step="+(index+1)+"; before="+attempt.optJSONObject("before"));return true;
  }catch(Exception e){attempt=null;m.log("ERROR","wizard start","","Cannot create test record.");return false;}
 }
 void startAndOpen(){if(start()){refresh();m.selectPage(step().page);}}
 void showCurrent(){if(!active()){m.selectPage(6);return;}
  AlertDialog d=m.new TracedBuilder().setTitle("Test "+(index+1)+": "+step().title).setMessage(step().instructions+"\n\nExpected: "+step().expected).setPositiveButton("Record result",(dd,w)->resultDialog()).setNeutralButton("Testing page",(dd,w)->m.selectPage(6)).setNegativeButton("Continue",null).create();m.showTracked(d);
 }
 void resultDialog(){
  if(!start())return;
  if(m.controlDialog){m.toast("Close the current confirmation first.");return;}
  EditText note=new EditText(m);note.setHint("What did you see? Describe any error or why blocked.");note.setTextColor(m.FG);note.setHintTextColor(m.MUTED);note.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);note.setMinLines(3);note.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(600)});
  LinearLayout b=new LinearLayout(m);b.setOrientation(1);b.setPadding(m.dp(22),m.dp(10),m.dp(22),0);m.add(b,m.label("Expected: "+step().expected+"\nRecord actual observation. PASS never means the hardware was independently verified by the app.",14,m.FG),0);m.add(b,note,8);
  AlertDialog d=m.new TracedBuilder().setTitle("Result: "+step().title).setView(b).setPositiveButton("PASS",(dd,w)->finish("PASS",note.getText().toString())).setNegativeButton("FAIL",(dd,w)->finish("FAIL",note.getText().toString())).setNeutralButton("BLOCKED",(dd,w)->finish("BLOCKED",note.getText().toString())).create();m.showTracked(d);
 }
 void finish(String result,String note){
  if(attempt==null)return;
  if("PASS".equals(result)&&m.motionPending){m.toast("Motion still unresolved. Record FAIL/BLOCKED or finish recovery before PASS.");return;}
  try{JSONObject completed=new JSONObject(attempt.toString()).put("verdict",result).put("operatorNote",Protocol.redacted(note.trim())).put("after",capture("after")).put("completed",System.currentTimeMillis());JSONArray previous=history;
   JSONArray candidate=new JSONArray(history.toString()).put(completed);JSONObject old=attempt;int prior=index;
   // Tag verdict event before clearing the active test ID.
   m.log("TEST_RESULT","wizard "+step().id,"",result+"; observation="+Protocol.redacted(note.trim())+"; app evidence="+completed.optJSONObject("after"));
   history=candidate;attempt=null;if(index+1<size())index++;
   if(!persist()){history=previous;attempt=old;index=prior;m.toast("Result could not be saved; retry recording it.");return;}
   m.selectPage(6);refresh();
  }catch(Exception e){m.log("ERROR","wizard result","","Cannot save step.");m.toast("Result not saved.");}
 }
 void choose(){
  if(active()){m.toast("Record current result (including BLOCKED) before choosing another test.");return;}
  String[] choices=new String[size()];for(int i=0;i<size();i++)choices[i]=(i+1)+". "+WizardCatalog.STEPS[i].title+" — "+outcome(i);
  m.new TracedBuilder().setTitle("Choose test").setItems(choices,(d,i)->{index=i;persist();refresh();}).setNegativeButton("Close",null).show();
 }
 void nextUntested(){
  if(active()){m.toast("Record the current result first.");return;}
  for(int i=0;i<size();i++)if("Not tested".equals(outcome(i))){index=i;persist();refresh();return;}
  m.toast("All tests recorded; export diagnostics.");
 }
 JSONArray priorHistory(){try{return new JSONArray(prefs.getString("wizard041History","[]"));}catch(Exception e){return new JSONArray();}}
 JSONObject diagnostics()throws JSONException{return new JSONObject().put("archivedPassIds041",new JSONArray(java.util.Arrays.asList(WizardCatalog.PASSED_041))).put("prior041History",priorHistory()).put("run",run).put("currentIndex",index).put("stepCount",size()).put("history",history).put("inProgress",attempt==null?JSONObject.NULL:attempt).put("sampleRetention","First 16 and most recent 48 foreground samples per attempt; full journal tagged by step and attempt within rolling log retention.");}
}
