package com.edgar.printerlab;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Full-app UI and private local records; owns typed operations, not the legacy motion implementation. */
final class StudioPanel {
 static final int IMPORT=51,EXPORT_FILE=52,SNAPSHOT=53;
 final MainActivity m; final SharedPreferences prefs;
 final ExecutorService local=Executors.newSingleThreadExecutor();
 final ArrayList<Entry> files=new ArrayList<>(); 
 JSONArray history,tests,maintenance;
 Entry selected,exporting; Bitmap snapshot;
 Spinner filePicker,materialPicker,platePicker,nozzlePicker; TextView filesInfo,jobStatus,thermalStatus,holdStatus,fanStatus,workshopStatus,costStatus,testStatus;
 TextView dashStatus,jobProgress,filamentStatus,diagnosisStatus; ProgressBar progressBar; ImageView fileThumb; String previewedId="";
 Button uploadBtn,startBtn,fileConfirmBtn,removeBtn,exportBtn,importBtn,pauseBtn,resumeBtn,cancelBtn,armBtn,bedTestBtn,nozzleTestBtn,bedSetBtn,nozzleSetBtn,bedOffBtn,nozzleOffBtn,fanOn,fanOff,recoverBtn,qualBedBtn,qualNozzleBtn;
 EditText ambientField,bedField,nozzleField,gramsField,priceField,remainingField,screenBedField,screenNozzleField,measuredBedField;
 Button printRecoverBtn,heatRecoverBtn,diagnosisBtn; String coldDiagnosis="Not yet recorded";
 boolean thermalArmed=false,nozzleQualified=false,bedQualified=false,bedTrial=false,nozzleTrial=false,localBusy=false,restoringPicker=false;
 double baselineBed=Double.NaN,baselineNozzle=Double.NaN;
 String lastResult="No new operation",fanObservation="Not observed",lastJobState="",hold="";
 final String[] materialNames={"PLA","PETG","ABS","TPU","Other"};
 String fileSelectionId="",physicalConfirmedId="";
 static final String[] TEST_NAMES={
  "Connection, discovery & dashboard","Active/background read-only monitoring","Camera and image capture","Chamber light","Home capture and X/Y/Z","Endstop-assisted return","File import / review / export","Upload (no print)","Bed and nozzle sensor check","Low-temperature targets & cooldown","Cooling fan","Print start, monitor, pause/resume/cancel","Filament, accessory and maintenance records","Diagnostics export"};
 static final String[] TEST_STEPS={
  "Connect beside the printer. Compare model, temperature, positions, flags and progress with the touchscreen; rotate phone. Pass only if the dashboard updates correctly.",
  "Start read-only monitoring. Lock or leave the app briefly and reopen; compare updates. During a later real print, verify progress also updates. No remote commands are sent by monitoring.",
  "Start camera. Confirm actual live frames from the correct printer. Save one still image to a chosen location and open it.",
  "Turn chamber light on and off while idle. Observe each physical change; firmware LED flags may lag.",
  "Clear bed, room independently 15–30°C. Touchscreen Home and capture. Use small app jogs with physical confirmation in each direction, including Z. Do not force a blocked axis.",
  "Use switch-verified touchscreen Home. Move Z down 5 mm via app; confirm. Next Home step, observe return and switch. If all switches are not verified, record blocked.",
  "Import a known sliced Adventurer 3 Pro .gx/.g/.gcode. Check size and format, select it, export a copy; no motion.",
  "Use a small known sliced file. Upload only; inspect exact generated filename in printer storage. Do not print an uncertain transfer. Confirm stored file only if present and size/preview match.",
  "At a dry 15–30°C independently measured room, cold printer, compare both sensors with room and touchscreen. If inconsistent, fail/skip heating and remote print.",
  "Arm cold sensor check. Test bed 35°C and nozzle 45°C separately; observe actual warming, then turn each OFF and verify on touchscreen. Only after qualification use higher setpoints if needed and supervised. Never leave heating unattended.",
  "At cool idle, request fan ON/OFF; verify physical response, no reliance on ACK alone. Do not interfere with automatic hotend cooling.",
  "Only after upload and cold sensor validation, select the confirmed stored file prepared for this exact printer. Clear bed, verify filament, stay present. Start once, inspect actual print; test pause/resume and cancel only with a sacrificial test print. Use physical screen if any request is uncertain.",
  "Save material/spool values, nozzle/plate, cost estimate and maintenance tasks. Reopen app to check persistence. Follow touchscreen filament and calibration guides when appropriate.",
  "Export JSON from Testing. Confirm saved file exists; send it back with all failures, skips and observations."};
 static final int[] TEST_PAGES={0,0,4,3,1,1,2,2,3,3,3,2,5,6};
 StudioPanel(MainActivity a){m=a;prefs=a.settings;hold=prefs.getString("studioHold040","");history=array("studioHistory040");tests=array("studioTests040");maintenance=array("studioMaintenance040");fileSelectionId=prefs.getString("studioSelected040","");loadFiles();}
 JSONArray array(String key){try{return new JSONArray(prefs.getString(key,"[]"));}catch(Exception e){m.log("ERROR",key,"","saved data invalid; using empty view");return new JSONArray();}}
 void append(JSONArray a,String key,JSONObject o){a.put(o);if(!prefs.edit().putString(key,a.toString()).commit())m.log("ERROR",key,"","save not confirmed");}
 static class Entry{
  String id,name,remote="",host="";long size;boolean saved=false,compatible=false,transferOnly=false;
  Entry(JSONObject j){id=j.optString("id");name=j.optString("name","Print file");size=j.optLong("size");remote=j.optString("remote");host=j.optString("host");saved=j.optBoolean("saved");compatible=j.optBoolean("compatible");transferOnly=j.optBoolean("transferOnly");}
  JSONObject json()throws JSONException{return new JSONObject().put("id",id).put("name",name).put("size",size).put("remote",remote).put("host",host).put("saved",saved).put("compatible",compatible).put("transferOnly",transferOnly);}
 }
 File dir(){File f=new File(m.getFilesDir(),"print-library040");if(!f.exists())f.mkdirs();return f;}
 File body(Entry e){if(e==null||!e.id.matches("[0-9a-f]{16}"))throw new IllegalArgumentException();return new File(dir(),e.id+".bin");}
 void loadFiles(){JSONArray a=array("studioFiles040");for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j==null)continue;Entry f=new Entry(j);if(f.id.matches("[0-9a-f]{16}")&&body(f).isFile()&&body(f).length()==f.size)files.add(f);else m.log("WARNING","file library load","","entry missing or invalid");}}
 boolean saveFiles(){try{JSONArray a=new JSONArray();for(Entry f:files)a.put(f.json());return prefs.edit().putString("studioFiles040",a.toString()).commit();}catch(Exception e){m.log("ERROR","file library","","metadata save failed");return false;}}
 boolean held(){return !hold.isEmpty();}
 boolean fresh(){return m.validProbe&&m.telemetry!=null&&m.telemetry.complete&&m.lastUpdate>0&&System.currentTimeMillis()-m.lastUpdate>=0&&System.currentTimeMillis()-m.lastUpdate<=30000;}
 boolean free(){return m.foreground&&!m.busy&&!m.controlDialog&&!m.motionPending&&!m.centerPositioning&&m.axisStep<0&&!localBusy;}
 void close(){local.shutdown();}
 void resetArm(){thermalArmed=nozzleQualified=bedQualified=bedTrial=nozzleTrial=false;physicalConfirmedId="";m.log("STATE","studio authorization","","session thermal/physical file verification cleared");}
 void targetChanged(){resetArm();refresh();}
 TextView plain(String value,int size){TextView t=new TextView(m);t.setTextColor(m.FG);t.setTextSize(size);t.setText(value);return t;}
 EditText numeric(LinearLayout c,String hint,String initial){EditText t=new EditText(m);t.setSingleLine(true);t.setTextColor(m.FG);t.setHintTextColor(m.MUTED);t.setHint(hint);t.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);t.setText(initial);m.add(c,t,4);return t;}
 double value(EditText t){return StudioPolicy.number(t.getText().toString().trim());}
 int integer(EditText t){double v=value(t);return Double.isFinite(v)&&v==Math.rint(v)&&v>=0&&v<=1000?(int)v:-1;}
 LinearLayout row(LinearLayout c){LinearLayout r=new LinearLayout(m);r.setOrientation(0);m.add(c,r,5);return r;}
 Button action(LinearLayout c,String label,Runnable r){return m.button(c,label,r);}
 void help(LinearLayout c,String s){m.add(c,m.label(s,13,m.MUTED),5);}
 void buildDashboard(LinearLayout root){
  LinearLayout c=m.card(root,"Quick actions");dashStatus=m.label("Connect to see current status.",14,m.ACCENT);m.add(c,dashStatus,4);
  action(c,"Move / home",()->m.selectPage(1));action(c,"Job & file library",()->m.selectPage(2));action(c,"Temperature, fan & light",()->m.selectPage(3));action(c,"Live camera",()->m.selectPage(4));
  action(c,"Disconnect app / stop monitoring",()->m.disconnectStudio());
  help(c,"All physical actions require live evidence and your confirmation. Never use Wi-Fi as an emergency stop.");
 }
 void buildJobs(LinearLayout root){
  LinearLayout live=m.card(root,"Print job");jobStatus=m.label("No current reading",15,m.ACCENT);m.add(live,jobStatus,6);
  progressBar=new ProgressBar(m,null,android.R.attr.progressBarStyleHorizontal);progressBar.setMax(100);m.add(live,progressBar,5);
  jobProgress=m.label("Progress unavailable",13,m.MUTED);m.add(live,jobProgress,5);
  printRecoverBtn=action(live,"Verify cool / clear prior operation hold",()->recover());
  pauseBtn=action(live,"Pause active print",()->confirm(StudioPolicy.Request.simple(StudioPolicy.Kind.PAUSE),null));
  resumeBtn=action(live,"Resume paused print",()->confirm(StudioPolicy.Request.simple(StudioPolicy.Kind.RESUME),null));
  cancelBtn=action(live,"Cancel active print",()->confirm(StudioPolicy.Request.simple(StudioPolicy.Kind.CANCEL),null));
  action(live,"Record job outcome / view history",()->jobHistory());
  help(live,"Pause, resume and cancel are firmware-dependent candidates. Acknowledgement is not physical verification; inspect the printer. Cancel loses the job. Use touchscreen/power for immediate safety.");
  LinearLayout lib=m.card(root,"Local print files");
  help(lib,"Import pre-sliced files made for the stock Adventurer 3 Pro. No slicer or toolpath validation is built in. Files stay on this phone until you explicitly upload.");
  importBtn=action(lib,"Import sliced print file",()->pickFile());
  filePicker=new Spinner(m);m.add(lib,filePicker,5);filesInfo=plain("No file selected",13);m.add(lib,filesInfo,6);fileThumb=new ImageView(m);fileThumb.setScaleType(ImageView.ScaleType.FIT_CENTER);fileThumb.setBackgroundColor(0xff111b23);lib.addView(fileThumb,new LinearLayout.LayoutParams(-1,m.dp(140)));fileThumb.setVisibility(View.GONE);filePicker.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){selected=null;refresh();}public void onItemSelected(AdapterView<?> p,View view,int position,long id){if(restoringPicker)return;selected=position>=0&&position<files.size()?files.get(position):null;fileSelectionId=selected==null?"":selected.id;prefs.edit().putString("studioSelected040",fileSelectionId).apply();physicalConfirmedId="";m.log("USER_ACTION","select print file","","index="+position+"; bytes="+(selected==null?0:selected.size));showThumb();refresh();}});
  exportBtn=action(lib,"Export selected file / USB copy",()->exportFile());
  removeBtn=action(lib,"Remove selected local file",()->removeFile());
  uploadBtn=action(lib,"Upload selected file only (experimental)",()->upload());
  fileConfirmBtn=action(lib,"Confirm file is visible on printer",()->confirmStored());
  startBtn=action(lib,"Start selected print • explicit confirmation",()->{if(selected!=null&&canStart(selected))confirm(StudioPolicy.Request.start(selected.remote,selected.size),selected);});
  help(lib,"The file list is local. Printer-side listing and deletion are not verified on this firmware. Upload uses a new unique filename, never overwrites intentionally, and does not start printing. Confirm the stored file before Start. Queue is manual: select a different file next.");
  populatePicker();
 }
 void buildThermal(LinearLayout root){
  LinearLayout c=m.card(root,"Temperature control");
  thermalStatus=m.label("Connect for readings.",14,m.ACCENT);m.add(c,thermalStatus,6);
  help(c,"Supervised test only. Independent room temperature 15–30°C, fully assembled dry printer, cold sensors agree within 5°C. Never leave heat unattended. Keep power switch within reach.");
  ambientField=numeric(c,"Measured room °C","");
  help(c,"Cold bed diagnosis (read only): enter current touchscreen Celsius values. Optional contact thermometer reading on the COLD plate. No offsets or heater commands are sent.");
  screenNozzleField=numeric(c,"Touchscreen nozzle °C","");
  screenBedField=numeric(c,"Touchscreen bed °C","");
  measuredBedField=numeric(c,"Independent cold plate °C (optional)","");
  diagnosisBtn=action(c,"Record cold sensor diagnosis",()->diagnoseCold());
  diagnosisStatus=m.label("Compare network readings to printer touchscreen and room before heating.",13,m.MUTED);m.add(c,diagnosisStatus,5);
  heatRecoverBtn=action(c,"Verify cool / clear prior operation hold",()->recover());
  armBtn=action(c,"Verify cold sensors (read only)",()->armThermal());
  nozzleTestBtn=action(c,"Test nozzle at 45°C",()->confirm(StudioPolicy.Request.heat(StudioPolicy.Kind.NOZZLE,45),null));
  qualNozzleBtn=action(c,"Confirm nozzle warm test",()->qualify(true));
  bedTestBtn=action(c,"Test bed at 35°C",()->confirm(StudioPolicy.Request.heat(StudioPolicy.Kind.BED,35),null));
  qualBedBtn=action(c,"Confirm bed warm test",()->qualify(false));
  help(c,"Commands use Celsius, independent of dashboard units. Higher targets need a successful low-stage test of each heater; max 230°C nozzle / 80°C bed for this stock-profile candidate.");
  nozzleField=numeric(c,"Nozzle °C","200");nozzleSetBtn=action(c,"Set nozzle target",()->confirm(StudioPolicy.Request.heat(StudioPolicy.Kind.NOZZLE,integer(nozzleField)),null));
  bedField=numeric(c,"Bed °C","60");bedSetBtn=action(c,"Set bed target",()->confirm(StudioPolicy.Request.heat(StudioPolicy.Kind.BED,integer(bedField)),null));
  nozzleOffBtn=action(c,"Nozzle OFF",()->confirm(StudioPolicy.Request.heat(StudioPolicy.Kind.NOZZLE,0),null));
  bedOffBtn=action(c,"Bed OFF",()->confirm(StudioPolicy.Request.heat(StudioPolicy.Kind.BED,0),null));
  help(c,"If the displayed target stays zero or readings are unreliable, stop heating on the touchscreen; no remote high-temperature qualification is granted.");
  LinearLayout fans=m.card(root,"Cooling & accessories");fanStatus=m.label("Fan state unknown • no physical speed sensor.",13,m.MUTED);m.add(fans,fanStatus,6);
  fanOn=action(fans,"Fan ON (experimental)",()->confirm(StudioPolicy.Request.simple(StudioPolicy.Kind.FAN_ON),null));
  fanOff=action(fans,"Fan OFF (experimental)",()->confirm(StudioPolicy.Request.simple(StudioPolicy.Kind.FAN_OFF),null));
  action(fans,"Record actual fan observation",()->observeFan());
  help(fans,"On/off only. Test only on a cold idle printer. Automatic hotend cooling must not be overridden. No assumed fan RPM or chamber fan speed.");
 }
 void buildCamera(LinearLayout c){action(c,"Save current camera snapshot",()->saveSnapshot());help(c,"One still JPEG to a location you choose; images are not included in diagnostics. Camera feed is separate from control sessions.");}
 void buildWorkshop(LinearLayout root){
  LinearLayout c=m.card(root,"Filament & materials");filamentStatus=m.label("Filament sensor: not reported",13,m.ACCENT);m.add(c,filamentStatus,4);help(c,"Local spool record • no RFID or automatic weighing. Values are entered by you.");
  materialPicker=spinner(c,materialNames,prefs.getInt("studioMaterial",0));remainingField=numeric(c,"Spool remaining (g)",prefs.getString("studioRemaining","1000"));priceField=numeric(c,"Price per kg",prefs.getString("studioPrice","20"));gramsField=numeric(c,"Estimated print grams",prefs.getString("studioGrams","10"));
  costStatus=m.label("Enter material values",14,m.ACCENT);m.add(c,costStatus,6);
  action(c,"Save spool / calculate print cost",()->saveMaterial());
  action(c,"Subtract estimated grams from spool",()->consumeMaterial());
  action(c,"Filament loading & unloading guide",()->guide("Filament handling","Use the printer touchscreen Tools → Filament. Follow the printer's load/unload prompts and approved filament temperatures. Keep clear of heat and moving parts. Inspect extrusion and stop locally if jammed. The app does not issue unverified extrusion commands."));
  LinearLayout a=m.card(root,"Installed accessories");
  help(a,"Record your actual equipment. A setting here never modifies firmware or increases heater/travel limits.");
  platePicker=spinner(a,new String[]{"Stock build plate","Glass plate","Flexible PEI plate","Other"},prefs.getInt("studioPlate",0));
  nozzlePicker=spinner(a,new String[]{"Stock 0.4 mm","0.3 mm","0.6 mm","0.8 mm","Other"},prefs.getInt("studioNozzle",0));
  for(String f:new String[]{"Camera installed","Filament sensor installed","External spool holder","Air filter installed","Enclosure / door inspected"}){CheckBox box=new CheckBox(m);box.setText(f);box.setTextColor(m.FG);box.setChecked(prefs.getBoolean("accessory."+f,false));m.add(a,box,2);box.setOnCheckedChangeListener((v,b)->{prefs.edit().putBoolean("accessory."+f,b).apply();m.log("USER_ACTION","accessory setting","","type="+f+"; installed="+b);});}
  action(a,"Save plate and nozzle record",()->{prefs.edit().putInt("studioPlate",platePicker.getSelectedItemPosition()).putInt("studioNozzle",nozzlePicker.getSelectedItemPosition()).apply();m.log("RESULT","accessory record","","plate="+platePicker.getSelectedItemPosition()+"; nozzle="+nozzlePicker.getSelectedItemPosition());m.toast("Accessory record saved");});
  LinearLayout service=m.card(root,"Care & calibration");
  workshopStatus=m.label("",13,m.ACCENT);m.add(service,workshopStatus,5);
  String[] tasks={"Clean build plate","Inspect nozzle / filament path","Check belts and rollers","Check bed level / calibration","Inspect fans / vents","Inspect wiring and enclosure"};
  for(String task:tasks){action(service,task+" • record done",()->recordMaintenance(task));}
  action(service,"Bed calibration guide",()->guide("Bed leveling and calibration","Use the stock touchscreen calibration process with the correct build surface installed. Follow the printer's prompts and verify first-layer clearance with a test print. Do not override raw offsets or endstops from the app."));
  action(service,"Maintenance history",()->maintenanceHistory());
  help(service,"Perform maintenance with power off and printer cool except when the manufacturer's touchscreen procedure specifically requires heat. No firmware flashing, motor release or live electrical work.");
  renderWorkshop();
 }
 Spinner spinner(LinearLayout c,String[] entries,int position){Spinner s=new Spinner(m);ArrayAdapter<String> a=new ArrayAdapter<>(m,android.R.layout.simple_spinner_dropdown_item,entries);s.setAdapter(a);s.setSelection(Math.max(0,Math.min(entries.length-1,position)));m.add(c,s,5);s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int i,long id){m.log("USER_ACTION","workshop choice","","index="+i);}});return s;}
 void buildTesting(LinearLayout root){
  LinearLayout archive=new LinearLayout(m);archive.setOrientation(1);LinearLayout c=m.card(archive,"Earlier 0.4.0 acceptance checklist");
  help(c,"All tests are optional when unsafe or unsupported. Record blocked / fail instead of forcing a command. Progress is saved. The complete diagnostics export includes this checklist and network results.");
  testStatus=m.label("",14,m.ACCENT);m.add(c,testStatus,5);
  action(c,"Open next unrecorded test",()->nextTest());
  for(int i=0;i<TEST_NAMES.length;i++){final int idx=i;action(c,(i+1)+". "+TEST_NAMES[i],()->testDialog(idx));}
  action(c,"Export all diagnostics",()->m.export());
  m.sectionToggle(root,archive,"previous acceptance checklist");
  LinearLayout recover=m.card(root,"Studio operation recovery");
  holdStatus=m.label("No operation hold",13,m.ACCENT);m.add(recover,holdStatus,5);
  recoverBtn=action(recover,"Verify printer cool, idle & stopped / clear studio hold",()->recover());help(recover,"Only use recovery on the same printer, after physically resolving any upload/print and turning heat off on the touchscreen. Two read-only readings are required. Does not clear older movement faults.");
  renderTests();
 }
 void guide(String title,String message){m.log("USER_ACTION","maintenance guide","","opened "+title);AlertDialog d=m.new TracedBuilder().setTitle(title).setMessage(message).setPositiveButton("Close",null).create();m.showTracked(d);}
 void populatePicker(){if(filePicker==null)return;restoringPicker=true;String[] names=new String[files.size()];int pos=0;for(int i=0;i<files.size();i++){Entry f=files.get(i);names[i]=f.name;if(f.id.equals(fileSelectionId))pos=i;}filePicker.setAdapter(new ArrayAdapter<>(m,android.R.layout.simple_spinner_dropdown_item,names));if(files.size()>0){selected=files.get(pos);filePicker.setSelection(pos);}else selected=null;restoringPicker=false;showThumb();refresh();}
 boolean canStart(Entry e){return e!=null&&!e.transferOnly&&e.saved&&e.id.equals(physicalConfirmedId)&&e.host.equals(m.settings.getString("host",""))&&StudioPolicy.safeRemote(e.remote)&&thermalArmed&&StudioPolicy.ambient(m.telemetry,armedRoom)&&!held();}
 double armedRoom=Double.NaN;
 boolean sameHoldHost(){return !held()||prefs.getString("studioHoldHost040","").equals(m.settings.getString("host",""));}
 String blocked(StudioPolicy.Request r,Entry e){
  if(!free()||!fresh())return "Connect with fresh telemetry, wait for current operation and resolve prior motion.";
  if(!sameHoldHost())return "Resolve previous operation on the original printer first.";
  if(m.jogFault&&(r.kind==StudioPolicy.Kind.UPLOAD||r.kind==StudioPolicy.Kind.START||r.heating()&&r.value>0))return "Prior motion fault unresolved; finish existing recovery or use touchscreen.";
  if(held()&&(r.kind==StudioPolicy.Kind.UPLOAD||r.kind==StudioPolicy.Kind.START||r.kind==StudioPolicy.Kind.FAN_ON||r.kind==StudioPolicy.Kind.FAN_OFF))return "Resolve previous studio operation first.";
  if(held()&&"TRANSFER".equals(hold))return "Resolve transfer physically before other hardware requests.";
  if("HEAT_UNCERTAIN".equals(hold)&&(!r.heating()||r.value!=0))return "Heat outcome uncertain. Use touchscreen OFF or request zero, then verify cool recovery.";
  if("JOB_UNCERTAIN".equals(hold)&&r.kind!=StudioPolicy.Kind.CANCEL)return "Job outcome uncertain; inspect locally. No new remote start/pause/resume.";
  if(held()&&hold.startsWith("JOB")&&r.heating())return "Resolve job and allow printer to cool first.";
  if(held()&&hold.startsWith("HEAT")&&r.job())return "Resolve heating first.";
  if(r.kind==StudioPolicy.Kind.START&&!canStart(e))return "Confirm stored file and independently verify cool sensors before starting.";
  return StudioPolicy.block(r,m.telemetry,true,thermalArmed,nozzleQualified,bedQualified);
 }
 void confirm(StudioPolicy.Request r,Entry e){
  // An already OFF target is a read-only result, not a new heater transaction.
  // Never clear an existing uncertain hold here; paired physical recovery is required.
  if(r.heating()&&r.value==0&&free()&&fresh()&&sameHoldHost()&&StudioPolicy.readyNoJob(m.telemetry)&&StudioPolicy.targetMatches(r,m.telemetry)&&!hold.equals("HEAT_UNCERTAIN")){
   lastResult=r.kind+" target already OFF (reported). No command sent. "+(held()?"Use Verify cool / clear prior hold after observing actual cooldown.":"No new operation hold created.");
   m.log("RESULT","already OFF","",lastResult);m.toast(lastResult);refresh();return;
  }
  String why=blocked(r,e);m.log("USER_ACTION","studio "+r.kind,"",r.description()+"; "+(why.isEmpty()?"eligible":why));
  if(!why.isEmpty()){m.toast(why);return;}
  String ip=m.target();if(ip==null)return;long epoch=m.authorizationEpoch;boolean was=m.monitoring;
  m.controlDialog=true;if(was)m.stopMonitor("paused for studio confirmation");m.updateControls();
  String msg=r.description()+". You must be beside the SAME assembled printer, with FlashPrint disconnected and hands clear. Keep the printer power switch accessible. No automatic retries. ";
  if(r.kind==StudioPolicy.Kind.START)msg+="M23 may begin printing immediately. Confirm the file/size on the printer and that it was sliced for the exact machine, nozzle and material; clear the bed and check filament. Stay present throughout the test.";
  else if(r.heating())msg+="Confirm measured temperatures and supervise the printer. If reading or heat response is abnormal, stop with the touchscreen or power switch. OFF requests are not proof of cooldown.";
  else if(r.kind==StudioPolicy.Kind.UPLOAD)msg+=(e!=null&&e.transferOnly?"UPLOAD TEST FIXTURE — never select Print on the touchscreen. ":"")+"Transfer only; check the unique stored file on the printer before any start. A failed transfer may leave an incomplete file; do not print it.";
  else if(r.kind==StudioPolicy.Kind.CANCEL)msg+="Cancel is irreversible and may move axes. Verify that the actual active job is the one you intend to cancel.";
  else if(r.job())msg+="Confirm the active or paused file on the printer physically. Progress is not proof of motion stopped.";
  else msg+="Verify the actual fan response visually/audibly while printer is cool.";
  AlertDialog d=m.new TracedBuilder().setTitle("Confirm "+r.kind.name().toLowerCase(Locale.US)).setMessage(msg)
   .setPositiveButton("Confirm one request",(dd,w)->{m.controlDialog=false;String check=blocked(r,e);if(epoch!=m.authorizationEpoch||!check.isEmpty()){m.log("WARNING","studio confirmation","","no send: "+check);m.updateControls();m.resumeAfterControl(was,epoch,"studio cancelled");return;}execute(ip,r,e,epoch,was);})
   .setNegativeButton("Cancel",(dd,w)->cancelConfirm(was,epoch)).create();d.setOnCancelListener(dd->cancelConfirm(was,epoch));m.showTracked(d);
 }
 void cancelConfirm(boolean was,long epoch){m.controlDialog=false;m.updateControls();m.resumeAfterControl(was,epoch,"studio cancelled");}
 boolean setHold(String kind,String host){if(!prefs.edit().putString("studioHold040",kind).putString("studioHoldHost040",host).commit())return false;hold=kind;m.log("STATE","studio hold","","state="+kind);return true;}
 void execute(String ip,StudioPolicy.Request r,Entry e,long epoch,boolean was){
  boolean risk=r.heating()||r.job()||r.kind==StudioPolicy.Kind.UPLOAD;
  String kind=r.heating()?"HEAT_UNCERTAIN":r.job()?"JOB_UNCERTAIN":"TRANSFER";
  boolean inheritedHeatUncertain="HEAT_UNCERTAIN".equals(hold);
  if(risk&&!setHold(kind,ip)){m.toast("Cannot save safety hold. No command sent.");m.resumeAfterControl(was,epoch,"studio hold unavailable");return;}
  if(risk)m.invalidateHomeFrame("Studio heat/job/transfer requested; new physical Home required before remote jog.");
  final boolean armed=thermalArmed,nq=nozzleQualified,bq=bedQualified;
  m.setBusy(true);lastResult="Sending "+r.kind+" • wait for verification";refresh();String cid=UUID.randomUUID().toString();
  m.jobs.execute(()->{
   StudioProtocol.Result result=StudioProtocol.execute(ip,Protocol.PORT,r,armed,nq,bq,()->m.foreground&&m.authorizationEpoch==epoch&&ip.equals(prefs.getString("host","")),(k,c,v)->{m.log(k,"studio "+c,cid,v);if(k.equals("PROGRESS")&&v.matches("index=[0-9]*[05];.*"))m.main.post(()->{if(!m.isDestroyed()){lastResult=v;refresh();}});});
   m.log(result.verified?"RESULT":"WARNING","studio outcome",cid,result.summary());
   m.main.post(()->{if(m.isDestroyed())return;lastResult=r.kind+" • "+result.summary();
    if(m.authorizationEpoch==epoch&&m.foreground&&!result.after.isEmpty()){m.telemetry=new Telemetry(result.after);m.validProbe=m.telemetry.complete;m.lastProbe=m.replyText(result.after);m.lastUpdate=System.currentTimeMillis();TelemetryService.publish(ip,result.after);}
    if(r.kind==StudioPolicy.Kind.UPLOAD&&result.verified&&e!=null&&files.contains(e)){e.saved=true;e.host=ip;e.remote=r.remote;physicalConfirmedId="";if(saveFiles()){prefs.edit().putBoolean("studioEvidence.upload",true).apply();setHold("","");}else lastResult+="; local metadata not saved, inspect file and recover.";}
    if(r.heating()){if(!result.verified){thermalArmed=nozzleQualified=bedQualified=false;}else if(!inheritedHeatUncertain)setHold("HEAT",ip);}
    if(r.job()&&result.verified)setHold("JOB",ip);
    if(r.kind==StudioPolicy.Kind.NOZZLE&&r.value==StudioPolicy.TEST_NOZZLE)nozzleTrial=result.verified;
    if(r.kind==StudioPolicy.Kind.BED&&r.value==StudioPolicy.TEST_BED)bedTrial=result.verified;
    if(r.kind==StudioPolicy.Kind.FAN_ON||r.kind==StudioPolicy.Kind.FAN_OFF){fanObservation="Requested "+r.kind+"; ACK="+result.acknowledged+"; actual state not verified.";}
    if(r.job())recordHistory(r.kind.name(),result.summary());if(result.verified)prefs.edit().putBoolean("studioEvidence."+r.kind.name(),true).apply();
    m.setBusy(false);m.renderTelemetry();m.updateControls();
    if(m.foreground&&m.authorizationEpoch==epoch){if(m.validProbe&&StudioPolicy.viewPermitted(m.telemetry)&&!m.motionPending&&(was||TelemetryService.desired||r.job()||r.heating())){m.monitoring=true;m.startBackground();m.main.removeCallbacks(m.pollTick);m.main.postDelayed(m.pollTick,1500);}else m.resumeAfterControl(was,epoch,"studio operation finished");}
   });
  });
 }
 void diagnoseCold(){
  if(!free()||!fresh()){m.toast("Connect; wait for fresh telemetry. No heater command sent.");return;}
  double room=value(ambientField),sn=value(screenNozzleField),sb=value(screenBedField),mb=value(measuredBedField);
  coldDiagnosis=ColdSensorDiagnosis.evaluate(m.telemetry,room,sn,sb,mb);
  m.log("TEST_RESULT","cold sensor diagnosis","","room="+room+"; touchscreen nozzle="+sn+"; touchscreen bed="+sb+"; independent bed="+mb+"; reported="+m.telemetry.summary()+"; result="+coldDiagnosis);
  try{JSONObject record=new JSONObject().put("roomC",Double.isFinite(room)?room:JSONObject.NULL).put("screenNozzleC",Double.isFinite(sn)?sn:JSONObject.NULL).put("screenBedC",Double.isFinite(sb)?sb:JSONObject.NULL).put("independentBedC",Double.isFinite(mb)?mb:JSONObject.NULL).put("reported",m.telemetry.summary()).put("result",coldDiagnosis).put("time",System.currentTimeMillis());prefs.edit().putString("coldDiagnosis042",record.toString()).apply();}catch(Exception x){m.log("ERROR","cold sensor diagnosis","","record save failed");}
  diagnosisStatus.setText(coldDiagnosis);m.toast(coldDiagnosis);refresh();
 }
 boolean coldEnteredAgreement(){
  if(m.telemetry==null)return false;
  double b=StudioPolicy.number(m.telemetry.bed),n=StudioPolicy.number(m.telemetry.nozzle);
  double sb=value(screenBedField),sn=value(screenNozzleField),mb=value(measuredBedField);
  return (!Double.isFinite(sb)||Math.abs(sb-b)<=2)&&(!Double.isFinite(sn)||Math.abs(sn-n)<=2)&&(!Double.isFinite(mb)||Math.abs(mb-b)<=5);
 }
 void armThermal(){double room=value(ambientField);if(!free()||!fresh()||!StudioPolicy.ambient(m.telemetry,room)||!coldEnteredAgreement()||held()&&!hold.equals("HEAT")){m.log("WARNING","thermal sensor check","","refused; room range/sensor/status/hold mismatch");m.toast("Cold verification refused: room "+room+"°C; "+(m.telemetry==null?"no reading":"nozzle "+m.telemetry.nozzle+"°C, bed "+m.telemetry.bed+"°C")+". Wait for acclimation and record cold sensor diagnosis. Do not heat on inconsistent readings.");return;}
  AlertDialog d=m.new TracedBuilder().setTitle("Independent sensor check").setMessage("Confirm room temperature was independently measured, both cold readings match the printer touchscreen, no condensation or damage, nozzle and bed clear. Stay beside printer. This enables only supervised low-temperature tests initially.").setPositiveButton("Confirm cold readings",(dd,w)->{if(!fresh()||!StudioPolicy.ambient(m.telemetry,room)||!coldEnteredAgreement())return;thermalArmed=true;armedRoom=room;baselineBed=StudioPolicy.number(m.telemetry.bed);baselineNozzle=StudioPolicy.number(m.telemetry.nozzle);prefs.edit().putBoolean("studioEvidence.cold",true).apply();m.log("TEST_RESULT","cold sensor validation","","room="+room+"; cold nozzle="+baselineNozzle+"; bed="+baselineBed+"; operator confirmed");refresh();}).setNegativeButton("Cancel",null).create();m.showTracked(d);
 }
 boolean warmEvidence(boolean nozzle){int target=nozzle?45:35;double actual=m.telemetry==null?Double.NaN:StudioPolicy.number(nozzle?m.telemetry.nozzle:m.telemetry.bed);double base=nozzle?baselineNozzle:baselineBed;return thermalArmed&&(nozzle?nozzleTrial:bedTrial)&&fresh()&&StudioPolicy.targetMatches(StudioPolicy.Request.heat(nozzle?StudioPolicy.Kind.NOZZLE:StudioPolicy.Kind.BED,target),m.telemetry)&&Double.isFinite(base)&&actual>=base+3&&Math.abs(actual-target)<=5;}
 void qualify(boolean nozzle){double actual=m.telemetry==null?Double.NaN:StudioPolicy.number(nozzle?m.telemetry.nozzle:m.telemetry.bed);
  if(!warmEvidence(nozzle)){m.toast("Low target and actual warming near target must be verified first. Do not force.");m.log("WARNING","warm qualification","","missing corroborating reading");return;}
  AlertDialog d=m.new TracedBuilder().setTitle("Verify actual warming").setMessage("Confirm the printer touchscreen matches the reported warm temperature and there is no unexpected heating or sensor error. Do not touch hot components. This permits supervised higher targets only in this foreground session.").setPositiveButton("Confirmed",(dd,w)->{if(warmEvidence(nozzle)){if(nozzle)nozzleQualified=true;else bedQualified=true;prefs.edit().putBoolean("studioEvidence.warm."+nozzle,true).apply();m.log("TEST_RESULT","warm qualification","","heater="+(nozzle?"nozzle":"bed")+"; observed="+actual);refresh();}}).setNegativeButton("Cancel",null).create();m.showTracked(d);
 }
 void observeFan(){new AlertDialog.Builder(m).setTitle("Actual fan response").setItems(new String[]{"Clearly on","Clearly off","No change / uncertain"},(d,i)->{fanObservation=new String[]{"Physically observed ON","Physically observed OFF","Not verified"}[i];m.log("TEST_RESULT","fan observation","","choice="+i);refresh();}).setNegativeButton("Cancel",(d,w)->m.log("USER_ACTION","fan observation","","cancelled")).show();}
 void recover(){
  if(!held()||!free()||!fresh()||!sameHoldHost()){m.toast("Connect to original printer, wait and resolve other motion.");return;}
  AlertDialog d=m.new TracedBuilder().setTitle("Recover studio controls?").setMessage("Physically verify any print is ended, upload resolved, both temperatures are off and cooled, and printer is fully stopped. Use touchscreen, not remote commands. Two stationary read-only readings required. This does not reset coordinates or clear old movement faults.").setPositiveButton("Physically verified",(dd,w)->{
    String ip=m.target();if(ip==null)return;boolean was=m.monitoring;long epoch=m.authorizationEpoch;if(was)m.stopMonitor("paused for studio recovery");m.setBusy(true);String cid=UUID.randomUUID().toString();
    m.jobs.execute(()->{try{Map<String,String>a=Protocol.probe(ip,Protocol.PORT,(k,c,v)->m.log(k,"studio recovery "+c,cid,v));Thread.sleep(500);Map<String,String>b=Protocol.probe(ip,Protocol.PORT,(k,c,v)->m.log(k,"studio recovery "+c,cid,v));Telemetry t=new Telemetry(a),u=new Telemetry(b);boolean ok=t.complete&&u.complete&&Protocol.supported(t)&&Protocol.supported(u)&&StudioPolicy.readyNoJob(t)&&StudioPolicy.readyNoJob(u)&&StudioPolicy.cool(t)&&StudioPolicy.cool(u)&&XYTrialSequence.stationary(t,u);m.main.post(()->{if(m.isDestroyed())return;if(ok&&m.foreground&&epoch==m.authorizationEpoch){setHold("","");m.telemetry=u;m.validProbe=true;m.lastUpdate=System.currentTimeMillis();m.lastProbe=m.replyText(b);lastResult="Studio hold cleared by paired stopped/cool readings.";m.log("TEST_RESULT","studio recovery",cid,lastResult);}else{lastResult="Recovery not verified: keep hold.";m.log("WARNING","studio recovery",cid,lastResult);}m.setBusy(false);m.renderTelemetry();m.updateControls();m.resumeAfterControl(was,epoch,"studio recovery");});}catch(Exception e){m.log("ERROR","studio recovery",cid,e.getClass().getSimpleName());m.main.post(()->{if(!m.isDestroyed()){m.setBusy(false);lastResult="Recovery failed; hold retained";refresh();m.resumeAfterControl(was,epoch,"studio recovery failed");}});}});
   }).setNegativeButton("Cancel",null).create();m.showTracked(d);
 }
  void showThumb(){
  if(fileThumb==null)return;Entry e=selected;String id=e==null?"":e.id;if(id.equals(previewedId))return;previewedId=id;fileThumb.setImageDrawable(null);fileThumb.setVisibility(View.GONE);
  if(e==null||!PrintFileInspector.extension(e.name).equals("gx"))return;
  local.execute(()->{try{byte[] data;try(FileInputStream in=new FileInputStream(body(e));ByteArrayOutputStream b=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while(b.size()<GxPreview.MAX_SCAN&&(n=in.read(buf,0,Math.min(buf.length,GxPreview.MAX_SCAN-b.size())))!=-1)b.write(buf,0,n);data=b.toByteArray();}
    byte[] image=GxPreview.extract(data);if(image==null){m.log("RESULT","file thumbnail","","no recognized embedded image");return;}
    android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();opts.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeByteArray(image,0,image.length,opts);
    if(opts.outWidth<=0||opts.outHeight<=0||opts.outWidth>4096||opts.outHeight>4096)return;opts.inJustDecodeBounds=false;opts.inSampleSize=Math.max(1,Math.max(opts.outWidth,opts.outHeight)/512);
    Bitmap bmp=android.graphics.BitmapFactory.decodeByteArray(image,0,image.length,opts);if(bmp!=null){m.log("RESULT","file thumbnail","","decoded "+bmp.getWidth()+"x"+bmp.getHeight());m.main.post(()->{if(!m.isDestroyed()&&selected==e){fileThumb.setImageBitmap(bmp);fileThumb.setVisibility(View.VISIBLE);}});}
   }catch(Exception x){m.log("WARNING","file thumbnail","","preview unavailable: "+x.getClass().getSimpleName());}});
 }
 void pickFile(){if(localBusy||m.busy)return;try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");m.log("REQUEST","import print file","","picker opened");m.startActivityForResult(i,IMPORT);}catch(Exception e){m.log("ERROR","file picker","",e.getClass().getSimpleName());}}
 String displayName(Uri u){try(Cursor c=m.getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()){String n=c.getString(0);if(n!=null&&!n.isEmpty())return n.replaceAll("[\\p{Cntrl}]","_");}}catch(Exception ignored){}return "unknown";}
 byte[] readLimited(InputStream in)throws IOException{if(in==null)throw new IOException("Missing stream");try(InputStream i=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=i.read(b))!=-1){if(out.size()+n>StudioPolicy.MAX_FILE)throw new IOException("Size limit");out.write(b,0,n);}return out.toByteArray();}}
 void importResult(Uri uri){
  localBusy=true;refresh();String cid=UUID.randomUUID().toString();
  local.execute(()->{File output=null;try{String name=displayName(uri);if(!PrintFileInspector.extensionAllowed(name))throw new IOException("Unsupported extension");byte[] bytes=readLimited(m.getContentResolver().openInputStream(uri));boolean good=PrintFileInspector.compatible(name,bytes);String id=UUID.randomUUID().toString().replace("-","").substring(0,16);Entry e=new Entry(new JSONObject().put("id",id).put("name",name).put("size",bytes.length).put("compatible",good).put("transferOnly",PrintFileInspector.transferOnly(bytes)));output=body(e);try(FileOutputStream out=new FileOutputStream(output)){out.write(bytes);out.getFD().sync();}m.log("RESULT","import print file",cid,"bytes="+bytes.length+"; format="+PrintFileInspector.extension(name)+"; recognized="+good);m.main.post(()->{if(m.isDestroyed())return;files.add(e);fileSelectionId=id;if(!saveFiles()){files.remove(e);body(e).delete();m.toast("File metadata not saved.");}else prefs.edit().putBoolean("studioEvidence.import",true).apply();localBusy=false;populatePicker();m.toast(good?"File imported":"File imported for review only; format unrecognized");});}catch(Exception x){if(output!=null)output.delete();m.log("ERROR","import print file",cid,x.getClass().getSimpleName()+"; no private name or URI");m.main.post(()->{if(!m.isDestroyed()){localBusy=false;refresh();m.toast("Import failed: use .gx, .g or .gcode (max 25 MB).");}});}});
 }
 void exportFile(){if(selected==null||localBusy)return;exporting=selected;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/octet-stream");i.putExtra(Intent.EXTRA_TITLE,selected.name);m.log("REQUEST","export print file","","picker opened; bytes="+selected.size);m.startActivityForResult(i,EXPORT_FILE);}
 void removeFile(){Entry f=selected;if(f==null||localBusy)return;AlertDialog d=m.new TracedBuilder().setTitle("Remove local file?").setMessage("Remove the selected copy from this phone only? Printer storage and the original file will not be changed.").setPositiveButton("Remove local copy",(dd,w)->{int index=files.indexOf(f);if(index<0)return;files.remove(index);if(saveFiles()){boolean deleted=body(f).delete();m.log("RESULT","remove local file","","metadata removed; bytesDeleted="+deleted);physicalConfirmedId="";fileSelectionId="";populatePicker();}else{files.add(index,f);m.toast("Could not save deletion");}}).setNegativeButton("Cancel",null).create();m.showTracked(d);}
 void upload(){Entry e=selected;if(e==null||!e.compatible||localBusy||!fresh()||!free()||held())return;localBusy=true;refresh();String token=UUID.randomUUID().toString().replace("-","").substring(0,16);local.execute(()->{try{byte[] bytes=readLimited(new FileInputStream(body(e)));if(bytes.length!=e.size||!PrintFileInspector.compatible(e.name,bytes))throw new IOException("File no longer valid");boolean transferOnly=PrintFileInspector.transferOnly(bytes);String remote=(transferOnly?"PL_TEST_":"PL_")+token+"."+PrintFileInspector.extension(e.name);m.main.post(()->{if(!m.isDestroyed()){localBusy=false;refresh();if(selected==e){e.transferOnly=transferOnly;saveFiles();confirm(StudioPolicy.Request.upload(remote,bytes),e);}}});}catch(Exception x){m.log("ERROR","prepare upload","","file read failed");m.main.post(()->{if(!m.isDestroyed()){localBusy=false;refresh();m.toast("Cannot read selected file");}});}});}
 void confirmStored(){Entry e=selected;if(e==null||!e.saved||!e.host.equals(prefs.getString("host",""))||!fresh()||!free()||held())return;
  // Display the local file name privately; do not use a traced label or traced dialog message for it.
  AlertDialog d=new AlertDialog.Builder(m).setTitle("Inspect printer storage").setMessage("On the printer touchscreen, confirm the file "+e.remote+" exists and the size/preview is correct. Do not select Print yet. Was this exact file saved intact?").setPositiveButton("File confirmed",(dd,w)->{if(selected==e&&fresh()){physicalConfirmedId=e.id;m.log("TEST_RESULT","stored file","","operator confirmed generated file and size/preview; bytes="+e.size);refresh();}}).setNegativeButton("Not confirmed",(dd,w)->m.log("TEST_RESULT","stored file","","not confirmed")).create();m.showTracked(d);
 }
 void saveSnapshot(){if(m.preview==null||!(m.preview.getDrawable() instanceof BitmapDrawable)){m.toast("Start camera and wait for a frame.");return;}try{Bitmap bmp=((BitmapDrawable)m.preview.getDrawable()).getBitmap();snapshot=bmp.copy(Bitmap.Config.ARGB_8888,false);Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/jpeg");i.putExtra(Intent.EXTRA_TITLE,"printer-snapshot.jpg");m.log("REQUEST","camera snapshot","","frame selected; "+snapshot.getWidth()+"x"+snapshot.getHeight());m.startActivityForResult(i,SNAPSHOT);}catch(Exception e){snapshot=null;m.log("ERROR","camera snapshot","",e.getClass().getSimpleName());m.toast("Snapshot unavailable.");}}
 boolean result(int request,int code,Intent data){
  if(request!=IMPORT&&request!=EXPORT_FILE&&request!=SNAPSHOT)return false;
  Uri u=data==null?null:data.getData();if(code!=Activity.RESULT_OK||u==null){m.log("RESULT","studio file picker","","cancelled; request="+request);exporting=null;snapshot=null;return true;}
  if(request==IMPORT){importResult(u);return true;}
  Entry e=exporting;Bitmap bmp=snapshot;exporting=null;snapshot=null;localBusy=true;refresh();
  local.execute(()->{boolean success=false;try(OutputStream out=m.getContentResolver().openOutputStream(u,"w")){if(out==null)throw new IOException("No destination");if(request==SNAPSHOT){if(bmp==null||!bmp.compress(Bitmap.CompressFormat.JPEG,90,out))throw new IOException("No frame");}else{if(e==null)throw new IOException("No file");try(InputStream in=new FileInputStream(body(e))){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}}out.flush();success=true;}catch(Exception x){m.log("ERROR","studio export","",x.getClass().getSimpleName());}final boolean ok=success;if(ok)prefs.edit().putBoolean(request==SNAPSHOT?"studioEvidence.snapshot":"studioEvidence.export",true).apply();m.log(ok?"RESULT":"ERROR",request==SNAPSHOT?"camera snapshot":"file export","","saved="+ok);m.main.post(()->{if(!m.isDestroyed()){localBusy=false;m.toast(ok?"Saved":"Save failed");refresh();}});});return true;
 }
 void saveMaterial(){double grams=value(gramsField),price=value(priceField),remaining=value(remainingField),cost=PrintFileInspector.materialCost(grams,price);if(!Double.isFinite(cost)||!Double.isFinite(remaining)||remaining<0||remaining>100000){m.toast("Enter valid grams and price.");m.log("WARNING","material record","","invalid numeric input");return;}prefs.edit().putInt("studioMaterial",materialPicker.getSelectedItemPosition()).putString("studioRemaining",Double.toString(remaining)).putString("studioPrice",Double.toString(price)).putString("studioGrams",Double.toString(grams)).commit();costStatus.setText(String.format(Locale.US,"Estimated material cost: %.2f • %.1f g needed • %.1f g remaining%s",cost,grams,remaining,grams>remaining?" • insufficient recorded filament":""));m.log("RESULT","material record","","material index="+materialPicker.getSelectedItemPosition()+"; grams="+grams+"; remaining="+remaining+"; cost estimate="+cost);}
 void consumeMaterial(){double g=value(gramsField),r=value(remainingField);if(!Double.isFinite(g)||!Double.isFinite(r)||g<0||g>r){m.toast("Invalid usage or insufficient recorded filament.");return;}m.new TracedBuilder().setTitle("Record filament usage?").setMessage("Subtract the entered estimated grams from your local spool record. This is not a measured extrusion amount.").setPositiveButton("Subtract",(d,w)->{remainingField.setText(String.format(Locale.US,"%.2f",r-g));saveMaterial();m.log("RESULT","spool consumption","","grams="+g);}).setNegativeButton("Cancel",null).show();}
 void recordMaintenance(String task){m.new TracedBuilder().setTitle("Record maintenance").setMessage(task+" — confirm you physically completed the task using a safe manufacturer-approved procedure.").setPositiveButton("Completed",(d,w)->{try{append(maintenance,"studioMaintenance040",new JSONObject().put("task",task).put("time",System.currentTimeMillis()));m.log("TEST_RESULT","maintenance","","task="+task+"; completed by user");renderWorkshop();}catch(Exception e){m.log("ERROR","maintenance","","record failed");}}).setNegativeButton("Cancel",null).show();}
 void renderWorkshop(){if(workshopStatus!=null)workshopStatus.setText("Completed maintenance records: "+maintenance.length());}
 void maintenanceHistory(){StringBuilder b=new StringBuilder();for(int i=maintenance.length()-1;i>=0&&i>=maintenance.length()-25;i--){JSONObject o=maintenance.optJSONObject(i);if(o!=null)b.append(new Date(o.optLong("time"))).append(" • ").append(o.optString("task")).append("\n");}guide("Maintenance history",b.length()==0?"No records":b.toString());}
 void recordHistory(String action,String outcome){try{append(history,"studioHistory040",new JSONObject().put("action",action).put("outcome",outcome).put("time",System.currentTimeMillis()));}catch(Exception e){m.log("ERROR","job history","","save failed");}}
 void jobHistory(){StringBuilder b=new StringBuilder();for(int i=history.length()-1;i>=0&&i>=history.length()-15;i--){JSONObject o=history.optJSONObject(i);if(o!=null)b.append(new Date(o.optLong("time"))).append(" • ").append(o.optString("action")).append("\n").append(o.optString("outcome")).append("\n\n");}
  new AlertDialog.Builder(m).setTitle("Job history / physical outcome").setMessage(b.length()==0?"No recorded events yet":b.toString()).setPositiveButton("Record outcome",(d,w)->new AlertDialog.Builder(m).setTitle("Actual job outcome").setItems(new String[]{"Completed successfully","Canceled","Failed / uncertain"},(dd,i)->{String result=new String[]{"Completed successfully","Canceled","Failed / uncertain"}[i];recordHistory("Observed",result);m.log("TEST_RESULT","physical job outcome","",result);}).setNegativeButton("Cancel",null).show()).setNegativeButton("Close",null).show();}
 String testState(int index){for(int i=tests.length()-1;i>=0;i--){JSONObject o=tests.optJSONObject(i);if(o!=null&&o.optInt("index")==index)return o.optString("outcome","Not tested");}return "Not tested";}
 void renderTests(){if(testStatus==null)return;int n=0,pass=0;for(int i=0;i<TEST_NAMES.length;i++){String s=testState(i);if(!s.equals("Not tested"))n++;if(s.equals("PASS"))pass++;}testStatus.setText(pass+" passed • "+n+"/"+TEST_NAMES.length+" recorded. "+(n==TEST_NAMES.length?"Export diagnostics for review.":"Select a test or open the next one."));}
 void nextTest(){for(int i=0;i<TEST_NAMES.length;i++)if(testState(i).equals("Not tested")){testDialog(i);return;}m.toast("All steps recorded. Export diagnostics.");}
  String automaticEvidence(int i){
  switch(i){
   case 0:return fresh()?"Complete fresh status":"No fresh status";
   case 1:return "Foreground polls="+m.pollSuccess+"; background polls="+TelemetryService.backgroundCount;
   case 2:return "Camera frames="+m.frames+"; saved still="+prefs.getBoolean("studioEvidence.snapshot",false);
   case 3:return "Last LED request="+m.lastLightRequest+"; physical confirmation="+m.lightObservedCorrect;
   case 4:return "Home captured="+(m.homeFrame!=null)+"; retained jog observations="+m.jogResults.length();
   case 5:return "Strict reference="+m.assistReferenceValid+"; "+m.assistLastStatus;
   case 6:return "Import="+prefs.getBoolean("studioEvidence.import",false)+"; export="+prefs.getBoolean("studioEvidence.export",false)+"; local files="+files.size();
   case 7:return "Upload save confirmed="+prefs.getBoolean("studioEvidence.upload",false)+"; physical stored-file confirmation="+!physicalConfirmedId.isEmpty();
   case 8:return "Cold sensor validation recorded="+prefs.getBoolean("studioEvidence.cold",false);
   case 9:return "Nozzle warm="+prefs.getBoolean("studioEvidence.warm.true",false)+"; bed warm="+prefs.getBoolean("studioEvidence.warm.false",false)+"; hold="+hold;
   case 10:return fanObservation;
   case 11:return "Start="+prefs.getBoolean("studioEvidence.START",false)+"; pause="+prefs.getBoolean("studioEvidence.PAUSE",false)+"; resume="+prefs.getBoolean("studioEvidence.RESUME",false)+"; cancel="+prefs.getBoolean("studioEvidence.CANCEL",false);
   case 12:return "Maintenance records="+maintenance.length()+"; material saved="+prefs.contains("studioRemaining");
   case 13:return "Previous export flag="+m.exported;
   default:return "Not applicable";
  }
 }
 void testDialog(int i){m.log("USER_ACTION","full app test","","step="+i+"; status="+testState(i));AlertDialog d=m.new TracedBuilder().setTitle(TEST_NAMES[i]+" • "+testState(i)).setMessage(TEST_STEPS[i]+"\n\nApp evidence: "+automaticEvidence(i)+". Manual verdict is recorded separately.").setPositiveButton("Open feature",(dd,w)->m.selectPage(TEST_PAGES[i])).setNeutralButton("Record result",(dd,w)->recordTest(i)).setNegativeButton("Close",null).create();m.showTracked(d);}
 void recordTest(int i){new AlertDialog.Builder(m).setTitle("Actual observed result").setItems(new String[]{"PASS — observed expected result","FAIL — did not work","BLOCKED / SKIPPED — unsafe, not available, not tested"},(d,n)->{String outcome=new String[]{"PASS","FAIL","BLOCKED"}[n];try{append(tests,"studioTests040",new JSONObject().put("index",i).put("feature",TEST_NAMES[i]).put("outcome",outcome).put("time",System.currentTimeMillis()).put("evidence",fresh()?m.telemetry.summary():"no fresh sample").put("lastOperation",lastResult).put("automaticEvidence",automaticEvidence(i)));m.log("TEST_RESULT","full integrated test","","step="+i+"; "+outcome+"; manual operator verdict");renderTests();}catch(Exception e){m.log("ERROR","test record","","save failed");}}).setNegativeButton("Cancel",null).show();}
 void enable(Button b,boolean yes){if(b!=null)b.setEnabled(yes);}
 void refresh(){
  boolean current=fresh(),available=free()&&current;Telemetry t=m.telemetry;boolean idle=available&&StudioPolicy.readyNoJob(t)&&StudioPolicy.cool(t),validHold=sameHoldHost();
  if(current&&thermalArmed&&(!StudioPolicy.temperaturesKnown(t)||StudioPolicy.number(t.nozzle)<10||StudioPolicy.number(t.bed)<10)){thermalArmed=nozzleQualified=bedQualified=false;m.log("WARNING","thermal qualification","","sensor readings no longer plausible; qualification cleared");}
  if(dashStatus!=null)dashStatus.setText((current?"Connected • "+t.state:"Waiting for fresh status")+(held()?" • "+hold+" operation hold: see Testing":"")+"\n"+lastResult);
  if(jobStatus!=null){jobStatus.setText(current?(StudioPolicy.jobActive(t)?"Printing":StudioPolicy.jobPaused(t)?"Print paused":StudioPolicy.readyNoJob(t)?"Ready • no print file":"State: "+t.state+" • file evidence "+(t.currentFileKnown?(t.currentFileEmpty?"empty":"present"):"unknown")):"No fresh job reading");jobProgress.setText(current?t.progress:"Progress unavailable");int percent=0;if(current){java.util.regex.Matcher x=java.util.regex.Pattern.compile("([0-9]+(?:\\.[0-9]+)?)%").matcher(t.progress);if(x.find())percent=(int)Math.min(100,StudioPolicy.number(x.group(1)));}progressBar.setProgress(percent);}
  if(current){String state=t.state+"; "+(t.currentFileEmpty?"EMPTY":t.currentFileKnown?"PRESENT":"UNKNOWN");if(!state.equals(lastJobState)){m.log("STATE","job transition","","previous="+lastJobState+"; now="+state);if((lastJobState.startsWith("PRINTING")||lastJobState.startsWith("BUILDING")||lastJobState.startsWith("PAUSED; PRESENT"))&&StudioPolicy.readyNoJob(t))recordHistory("Job state changed","Printer now reports READY / EMPTY; physical success not inferred.");lastJobState=state;}}
  if(filesInfo!=null){Entry e=selected;filesInfo.setText(e==null?"No local file selected":e.name+"\n"+e.size+" bytes • "+(e.transferOnly?"UPLOAD TEST ONLY — printing disabled":e.compatible?"Recognized format; verify slicing":"Unsupported content; export only")+(e.saved?"\nStored candidate: "+e.remote+(e.id.equals(physicalConfirmedId)?" • physically confirmed":" • confirmation required"):"\nNot uploaded"));}
  enable(importBtn,!localBusy&&!m.busy);enable(exportBtn,selected!=null&&!localBusy&&!m.busy);enable(removeBtn,selected!=null&&!localBusy&&!m.busy);enable(uploadBtn,idle&&!m.jogFault&&!held()&&selected!=null&&selected.compatible);enable(fileConfirmBtn,available&&!held()&&selected!=null&&selected.saved&&selected.host.equals(prefs.getString("host","")));enable(startBtn,idle&&!m.jogFault&&canStart(selected));
  enable(pauseBtn,available&&validHold&&!hold.startsWith("HEAT")&&!hold.equals("TRANSFER")&&!hold.equals("JOB_UNCERTAIN")&&StudioPolicy.jobActive(t));enable(resumeBtn,available&&validHold&&!hold.startsWith("HEAT")&&!hold.equals("TRANSFER")&&!hold.equals("JOB_UNCERTAIN")&&StudioPolicy.jobPaused(t));enable(cancelBtn,available&&validHold&&!hold.startsWith("HEAT")&&!hold.equals("TRANSFER")&&(StudioPolicy.jobActive(t)||StudioPolicy.jobPaused(t)));
  boolean thermal=available&&validHold&&StudioPolicy.readyNoJob(t)&&!hold.startsWith("JOB")&&!hold.equals("TRANSFER");
  boolean heatEligible=thermal&&!hold.equals("HEAT_UNCERTAIN")&&!m.jogFault;
  if(thermalStatus!=null)thermalStatus.setText((current?"Nozzle "+t.nozzle+" / "+t.nozzleTarget+"°C • bed "+t.bed+" / "+t.bedTarget+"°C":"No fresh readings")+"\nCold check: "+(thermalArmed?"confirmed":"required")+" • nozzle warm test "+(nozzleQualified?"qualified":"pending")+" • bed warm test "+(bedQualified?"qualified":"pending")+"\n"+lastResult);
  enable(armBtn,heatEligible&&StudioPolicy.cool(t));enable(nozzleTestBtn,heatEligible&&thermalArmed);enable(bedTestBtn,heatEligible&&thermalArmed);enable(nozzleSetBtn,heatEligible&&thermalArmed);enable(bedSetBtn,heatEligible&&thermalArmed);enable(nozzleOffBtn,thermal);enable(bedOffBtn,thermal);enable(qualNozzleBtn,thermal&&nozzleTrial);enable(qualBedBtn,thermal&&bedTrial);enable(fanOn,idle&&!held());enable(fanOff,idle&&!held());
  if(fanStatus!=null)fanStatus.setText(fanObservation);
  if(filamentStatus!=null)filamentStatus.setText("Firmware filament status: "+(current&&!t.filament.equals("—")?t.filament+" (reported only)":"not reported / unknown"));
  if(holdStatus!=null)holdStatus.setText(held()?"Hold: "+hold+" • "+lastResult:"No studio hold • "+lastResult);enable(recoverBtn,available&&held()&&validHold);enable(printRecoverBtn,available&&held()&&validHold);enable(heatRecoverBtn,available&&held()&&validHold);enable(diagnosisBtn,available&&StudioPolicy.readyNoJob(t)&&StudioPolicy.cool(t));
 }
 JSONObject diagnostics()throws JSONException{
  JSONObject j=new JSONObject();j.put("coldSensorDiagnosis",prefs.getString("coldDiagnosis042",""));j.put("hold",hold).put("thermalArmed",thermalArmed).put("coldNozzleBaseline",Double.isFinite(baselineNozzle)?baselineNozzle:JSONObject.NULL).put("coldBedBaseline",Double.isFinite(baselineBed)?baselineBed:JSONObject.NULL).put("nozzleQualified",nozzleQualified).put("bedQualified",bedQualified).put("lastResult",lastResult).put("fanObservation",fanObservation).put("jobHistory",history).put("fullAcceptanceTests",tests).put("maintenance",maintenance);
  JSONArray safeFiles=new JSONArray();for(Entry e:files)safeFiles.put(new JSONObject().put("bytes",e.size).put("extension",PrintFileInspector.extension(e.name)).put("recognized",e.compatible).put("transferOnly",e.transferOnly).put("savedCandidate",e.saved).put("selected",e==selected));j.put("localFileLibrary",safeFiles);
  j.put("materialIndex",prefs.getInt("studioMaterial",0)).put("remainingGrams",prefs.getString("studioRemaining","")).put("pricePerKg",prefs.getString("studioPrice","")).put("estimatedGrams",prefs.getString("studioGrams","")).put("plateIndex",prefs.getInt("studioPlate",0)).put("nozzleIndex",prefs.getInt("studioNozzle",0));JSONObject acc=new JSONObject();for(String f:new String[]{"Camera installed","Filament sensor installed","External spool holder","Air filter installed","Enclosure / door inspected"})acc.put(f,prefs.getBoolean("accessory."+f,false));j.put("accessories",acc);return j;
 }
}
