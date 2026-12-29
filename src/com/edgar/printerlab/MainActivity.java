package com.edgar.printerlab;
import android.app.*;import android.os.*;import android.content.*;import android.content.res.ColorStateList;import android.graphics.*;import android.graphics.drawable.GradientDrawable;import android.net.*;import android.net.wifi.WifiManager;import android.view.*;import android.widget.*;
import org.json.*;import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.text.SimpleDateFormat;import java.util.*;import java.util.concurrent.*;

public class MainActivity extends Activity {
 static final String VERSION="0.3.11";
 final int BG=0xff10151b,PANEL=0xff1b252e,ACCENT=0xff5be0c1,FG=0xffecf4f8,MUTED=0xffafc0cc;
 final ExecutorService jobs=Executors.newSingleThreadExecutor();
 final Handler main=new Handler(Looper.getMainLooper()); final String session=UUID.randomUUID().toString();
 final long origin=SystemClock.elapsedRealtime(); long seq=0;
 volatile boolean busy=false, cameraOn=false; volatile String cameraId=""; volatile HttpURLConnection cameraConnection; volatile long frames=0,lastFrameAt=0;
 EditText host; TextView status,temps,details,camStatus,testText,identity,machineState,position,progress,updated,bedWarning,nozzleMetric,bedMetric,monitorStatus; ImageView preview;
 Button unitBtn,lightOn,lightOff,homeAll,homeXY,xTrialBtn,xPrepBtn,referenceBtn,observeBtn,recoverBtn,lightObserveBtn,stockHomeBtn; TextView controlStatus,referenceStatus,controlAvailability,lightStatus,recoveryBanner,xTrialStatus;
 TemperatureDisplay.Unit unit=TemperatureDisplay.Unit.FAHRENHEIT; boolean xTrialUsed=false; String pendingMotionKind="HOME",xTrialOutcome="Not attempted",previousXTrialOutcome="Not recorded"; boolean previousXTrialUsed=false; long stockHomeAt=-1; Telemetry xTrialReference; long xTrialPreparedAt=-1; String xPrepOutcome="Not prepared";
 boolean motionPending=false,lightVerified=false,lightObservedCorrect=false,homeObserved=false,unitChanged=false,controlDialog=false;
 String lastControl="No control operation yet",lastAvailability="",lastLightRequest="",lastLightObservation="Not recorded"; boolean newReferenceThisTest=false; boolean stockHomeVerified=false, recoveryPromptShown=false, resumeHomeMonitor=false; long homeMonitorEpoch=-1; String stockHomeObservation="Not tested"; JSONArray references=new JSONArray();
 Button monitorBtn,rawBtn,testAction; boolean monitoring=false,rawExpanded=false,localMonitorConfirmed=false; boolean referenceResume=false; long referenceEpoch=-1; volatile boolean foreground=false; volatile long authorizationEpoch=0; int pollSuccess=0; long lastUpdate=0;
 TextView axisStatus,axisResults; Button axisStart,axisCapture,axisCancel;
 int axisStep=-1; String axisRun="",axisOutcome="Not started"; double[] axisPrevious; JSONArray axisAttempts=new JSONArray();
 Telemetry telemetry; final Runnable pollTick=()->{if(monitoring&&foreground&&!busy)runProbe(true);};
 Button discover,probe,camBtn,testPass,testFail; android.content.SharedPreferences settings;
 File trace; String testId=""; int step=0; JSONArray results=new JSONArray(); boolean testActive=false,validProbe=false,exported=false,foundDiscovery=false; String lastProbe=""; byte[] pendingExport; String exportId="";
 final String[] tests={"Set printer address","Read-only printer probe","Automatic telemetry","Live camera","Temperature display","Chamber light","Home all axes","Position reference"};
 final String[] directions={"Enter the printer IP (Tools → About). Discovery is optional. Confirm the target.","Run the read-only suite while idle. Expect all five queries and a successful release.","Start live telemetry while idle; wait for two complete refreshes. Check values against the printer screen.","Start camera; confirm live frames show your printer.","Change the unit and confirm actual/target values. OFF remains OFF.","With printer idle, test a light change and verify it physically. Live telemetry pauses and resumes automatically.","Only if the printer is in its recommended operating environment, fully assembled and clear. Home, wait for physical completion, then record the outcome.","Capture a stationary position; optionally use the printer touchscreen to move one axis a small distance and capture a second reference. No app jog in this build."};
 @Override public void onCreate(Bundle b){super.onCreate(b);settings=getSharedPreferences("lab",MODE_PRIVATE);trace=new File(getFilesDir(),"trace.jsonl");
 try{unit=TemperatureDisplay.Unit.valueOf(settings.getString("temperatureUnit","FAHRENHEIT"));}catch(Exception ignored){}
 motionPending=settings.getBoolean("motionPending",false);pendingMotionKind=settings.getString("pendingMotionKind","HOME");previousXTrialUsed=settings.getBoolean("xTrialUsed038",false);previousXTrialOutcome=settings.getString("xTrialOutcome038","Not recorded");
 xTrialUsed=settings.getBoolean("xTrialUsed039",false);xTrialOutcome=settings.getString("xTrialOutcome039","Not attempted");
 // Never unlock an unresolved motion on upgrade. If an earlier X trial is
 // pending, require its physical recovery and conservatively hold this trial.
 if(motionPending&&isXMotionKind(pendingMotionKind)&&!xTrialUsed){xTrialUsed=true;xTrialOutcome="Earlier X motion unresolved; review before any new trial";}
 try{references=new JSONArray(settings.getString("references","[]"));}catch(Exception ignored){}
 try{axisAttempts=new JSONArray(settings.getString("axisAttempts","[]"));axisRun=settings.getString("axisRun","");axisOutcome=settings.getString("axisOutcome","Not started");if("In progress".equals(axisOutcome))axisOutcome="Interrupted; restart required";}catch(Exception ignored){}
 testId=settings.getString("testId","");step=settings.getInt("testStep",0);testActive=settings.getBoolean("testActive",false);try{results=new JSONArray(settings.getString("testResults","[]"));}catch(Exception ignored){}
 if(!VERSION.equals(settings.getString("guidedVersion",""))){testId="";step=0;testActive=false;results=new JSONArray();settings.edit().putString("guidedVersion",VERSION).apply();saveTest();}
 Thread.UncaughtExceptionHandler old=Thread.getDefaultUncaughtExceptionHandler();Thread.setDefaultUncaughtExceptionHandler((t,e)->{log("CRASH","app","",android.util.Log.getStackTraceString(e));if(old!=null)old.uncaughtException(t,e);});
 buildUI();log("STATE","app",session,"created Android "+Build.VERSION.SDK_INT);updateTest();}
 int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
 GradientDrawable bg(int color,int corner){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(corner));return d;}
 TextView label(String s,int sz,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(sz);t.setTextColor(color);return t;}
 void add(LinearLayout l,View v,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(margin);l.addView(v,p);}
 LinearLayout card(LinearLayout root,String name){LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(dp(16),dp(14),dp(16),dp(14));l.setBackground(bg(PANEL,16));add(root,l,14);TextView t=label(name,18,FG);t.setTypeface(null,1);add(l,t,0);return l;}
 Button button(LinearLayout l,String name,Runnable r){Button b=new Button(this);b.setText(name);b.setAllCaps(false);b.setTextColor(BG);b.setBackgroundTintList(ColorStateList.valueOf(ACCENT));b.setMinHeight(dp(48));add(l,b,7);b.setOnClickListener(v->{log("USER_ACTION",b.getText().toString(),"","pressed");r.run();});return b;}
 TextView metric(LinearLayout row,String title){LinearLayout col=new LinearLayout(this);col.setOrientation(1);col.setPadding(dp(12),dp(12),dp(12),dp(12));col.setBackground(bg(0xff111b23,12));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),0,dp(3),0);row.addView(col,p);add(col,label(title,12,MUTED),0);TextView v=label("—",20,FG);v.setTypeface(null,1);add(col,v,4);return v;}
 void buildUI(){getWindow().setStatusBarColor(BG);ScrollView sc=new ScrollView(this);sc.setFillViewport(true);LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(16),dp(18),dp(16),dp(24));root.setBackgroundColor(BG);sc.addView(root);setContentView(sc);
 TextView title=label("Printer Lab",30,FG);title.setTypeface(null,1);add(root,title,0);add(root,label("ADVENTURER SERIES   •   v"+VERSION,12,ACCENT),3);
 LinearLayout network=card(root,"Printer connection");host=new EditText(this);host.setSingleLine(true);host.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_URI|android.text.InputType.TYPE_CLASS_TEXT);host.setTextColor(FG);host.setHint("192.168.x.x");host.setHintTextColor(MUTED);host.setText(settings.getString("host",""));add(network,host,6);
 probe=button(network,"Connect / refresh",()->runProbe(false));discover=button(network,"Discover printers",()->discover());status=label("Enter the printer IP, then connect. Test while idle.",14,MUTED);add(network,status,8);
 recoveryBanner=label("An earlier motion request has not been physically confirmed. Read-only connection remains available.",13,0xffffcf8a);add(network,recoveryBanner,8);
 recoverBtn=button(network,"Resolve motion / recover controls",()->showHomeRecovery());
 LinearLayout tele=card(root,"Live dashboard");identity=label("No printer snapshot yet",14,MUTED);add(tele,identity,8);machineState=label("—",22,FG);machineState.setTypeface(null,1);add(tele,machineState,8);
 updated=label("No data received",12,MUTED);add(tele,updated,4);
 LinearLayout metrics=new LinearLayout(this);metrics.setOrientation(0);add(tele,metrics,12);nozzleMetric=metric(metrics,"NOZZLE");bedMetric=metric(metrics,"BED");add(tele,label("Actual / target temperature",12,MUTED),4);unitBtn=button(tele,"Temperature units: "+unitLabel(),()->chooseUnit());
 bedWarning=label("",12,0xffffcf8a);bedWarning.setVisibility(View.GONE);add(tele,bedWarning,8);
 position=label("Reported X —   Y —   Z — mm",15,FG);add(tele,position,12);progress=label("Print progress: —",14,MUTED);add(tele,progress,6);
 temps=label("Endstops: —",12,MUTED);add(tele,temps,6);
 monitorBtn=button(tele,"Start live telemetry",()->{if(monitoring)stopMonitor("user stopped");else requestMonitor();});
 monitorStatus=label("Read-only refreshes every 5 seconds while idle, 8 seconds during the verified local PAUSED pattern. Remote controls require READY.",12,MUTED);add(tele,monitorStatus,6);
 LinearLayout xCard=card(root,"Guided X-right test (~1 cm)");
 add(xCard,label("Step 1: Leave the printer stationary at its current position. Latest export reports X +9.996 mm. This test accepts a fresh X between +8 and +12 mm, from a physically verified central position with at least 40 mm clearance BOTH directions and nozzle well above bed. No old app data or exact historic XYZ needed. Do not home or reposition to make a match.",13,FG),8);
 xTrialStatus=label("",14,MUTED);add(xCard,xTrialStatus,7);
 xPrepBtn=button(xCard,"Capture stationary X position",()->requestXPreparation());
 xTrialBtn=button(xCard,"Send one X-right test (~1 cm)",()->requestControl(Protocol.Operation.X_TRIAL));
 add(xCard,label("Step 2: Wait for READY and matching fresh position. Do not enter Move or home. One X20 request: expected 8–12 mm right if absolute, 20 mm if relative. Watch in person and record actual result; no automatic retry.",13,MUTED),8);
 LinearLayout axisCard=card(root,"Manual XYZ mapping");
 add(axisCard,label("Read-only: compare stationary reported positions after one small movement at a time on the printer touchscreen. No movement commands sent.",13,MUTED),6);
 axisStatus=label("",14,FG);add(axisCard,axisStatus,8);axisResults=label("",13,MUTED);add(axisCard,axisResults,6);
 axisStart=button(axisCard,"Start / restart XYZ test",()->startAxisTest());axisCapture=button(axisCard,"Capture next position",()->requestAxisCapture());axisCancel=button(axisCard,"End XYZ test",()->{endAxisTest("Ended by user");updateControls();});
 LinearLayout ctrl=card(root,"Printer controls");
 controlStatus=label(motionPending?"Previous motion unconfirmed. Use recovery at the top if no motion occurred.":"Connect while idle. Lighting temporarily pauses live telemetry.",14,MUTED);add(ctrl,controlStatus,8);
 controlAvailability=label("",12,MUTED);add(ctrl,controlAvailability,4);
 lightOn=button(ctrl,"Chamber light on",()->requestControl(Protocol.Operation.LIGHT_ON));lightOff=button(ctrl,"Chamber light off",()->requestControl(Protocol.Operation.LIGHT_OFF));
 lightStatus=label("Firmware LED flag is not a physical light sensor.",12,MUTED);add(ctrl,lightStatus,5);
 lightObserveBtn=button(ctrl,"Record observed light state",()->observeLight());
 stockHomeBtn=button(ctrl,"Record touchscreen Home test",()->recordStockHome());
 homeAll=button(ctrl,"Remote home all axes (experimental)",()->requestControl(Protocol.Operation.HOME_ALL));homeXY=button(ctrl,"Remote home X and Y (experimental)",()->requestControl(Protocol.Operation.HOME_XY));
 observeBtn=button(ctrl,"Resolve motion / recover controls",()->showHomeRecovery());
 add(ctrl,label("Motion requests are experimental. Stay at the printer. Keep the power switch accessible. ACK does not prove motion stopped.",12,0xffffcf8a),8);
 add(ctrl,label("General jogging and heating are disabled. For the X test, use Guided X movement test (~1 cm) above; remote Home is not required.",13,MUTED),8);
 referenceBtn=button(ctrl,"Capture position reference",()->captureReference(null));
 referenceStatus=label("Saved references: "+references.length(),13,MUTED);add(ctrl,referenceStatus,4);
 LinearLayout video=card(root,"Camera");preview=new ImageView(this);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setBackgroundColor(0xff080c10);LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(224));pp.topMargin=dp(10);video.addView(preview,pp);camStatus=label("Camera stopped. Enable Manual Mode on the printer if idle.",13,MUTED);add(video,camStatus,8);camBtn=button(video,"Start camera",()->{if(cameraOn)stopCamera("user");else startCamera();});
 LinearLayout guide=card(root,"Guided compatibility test");testText=label("",14,FG);add(guide,testText,8);button(guide,"Start / restart guided test",()->{if(testActive)new AlertDialog.Builder(this).setTitle("Restart guided test?").setMessage("This replaces the current guided results, but keeps the diagnostic event log.").setPositiveButton("Restart",(d,w)->beginTest()).setNegativeButton("Cancel",(d,w)->log("RESULT","restart test","","cancelled")).show();else beginTest();});
 testAction=button(guide,"Run current step",()->runTestAction());
 testPass=button(guide,"Confirm step passed",()->finishStep(true));testFail=button(guide,"Report a problem",()->finishStep(false));
 LinearLayout diagnostic=card(root,"Diagnostics");add(diagnostic,label("Raw replies, connection events, refreshes, errors and guided-test results. No images or known device identifiers.",13,MUTED),6);
 rawBtn=button(diagnostic,"Show raw replies",()->{rawExpanded=!rawExpanded;details.setVisibility(rawExpanded?View.VISIBLE:View.GONE);rawBtn.setText(rawExpanded?"Hide raw replies":"Show raw replies");log("STATE","raw replies","",rawExpanded?"expanded":"collapsed");});
 details=label("No responses yet.",12,FG);details.setTypeface(Typeface.MONOSPACE);details.setTextIsSelectable(true);details.setVisibility(View.GONE);add(diagnostic,details,8);
 button(diagnostic,"Export diagnostics",()->export());
 host.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){} public void onTextChanged(CharSequence s,int start,int before,int count){invalidateXReference("Target changed");endAxisTest("Target changed");validProbe=false;lightVerified=false;lightObservedCorrect=false;lastLightRequest="";lastLightObservation="Not recorded";homeObserved=false;stockHomeVerified=false;stockHomeObservation="Not tested";resumeHomeMonitor=false;localMonitorConfirmed=false;referenceResume=false;lastProbe="";stopMonitor("target edited");telemetry=null;lastUpdate=0;pollSuccess=0;renderTelemetry();if(cameraOn)stopCamera("target edited");frames=0;updateControls();} public void afterTextChanged(android.text.Editable e){}});
 updateControls();
 }
 String target(){String s=host.getText().toString().trim();if(!Protocol.localIpv4(s)){status.setText("Enter a private IPv4 address such as 192.168.x.x.");log("ERROR","target","","invalid LAN IPv4");return null;}String prior=settings.getString("host","");if(!prior.equals(s)){settings.edit().putString("host",s).apply();invalidateXReference("Target changed");endAxisTest("Target changed");validProbe=false;lightVerified=false;lightObservedCorrect=false;lastLightRequest="";lastLightObservation="Not recorded";homeObserved=false;stockHomeVerified=false;stockHomeObservation="Not tested";resumeHomeMonitor=false;localMonitorConfirmed=false;referenceResume=false;lastProbe="";telemetry=null;lastUpdate=0;pollSuccess=0;details.setText("Address changed. Connect again.");renderTelemetry();log("STATE","target","","valid target saved (address omitted)");}return s;}
 void renderTelemetry(){
  renderLightStatus();
  if(telemetry==null){identity.setText("No printer snapshot yet");machineState.setText("—");updated.setText("No current data");nozzleMetric.setText("—");bedMetric.setText("—");position.setText("Reported X —   Y —   Z — mm");progress.setText("Print progress: —");temps.setText("Endstops: —");bedWarning.setVisibility(View.GONE);details.setText("No current replies.");return;}
  identity.setText(telemetry.machine+"  •  "+telemetry.firmware+"\n"+telemetry.volume);
  machineState.setText(ControlPolicy.localPaused(telemetry)?"Local operation • read-only":telemetry.state+(telemetry.moveMode.equals("—")?"":"  ·  "+telemetry.moveMode));
  machineState.setTextColor("READY".equalsIgnoreCase(telemetry.state)?ACCENT:FG);
  nozzleMetric.setText(TemperatureDisplay.pair(telemetry.nozzle,telemetry.nozzleTarget,unit));bedMetric.setText(TemperatureDisplay.pair(telemetry.bed,telemetry.bedTarget,unit));
  bedWarning.setVisibility(telemetry.coldBed?View.VISIBLE:View.GONE);bedWarning.setText("Bed reports below "+(unit==TemperatureDisplay.Unit.CELSIUS?"5°C":unit==TemperatureDisplay.Unit.FAHRENHEIT?"41°F":"5°C / 41°F")+". Compare with an independent thermometer. Heating is unavailable.");
  position.setText("Reported X "+telemetry.x+"   Y "+telemetry.y+"   Z "+telemetry.z+" mm"+(AxisMapping.position(telemetry)==null?"\nUnreliable/missing coordinate sample — not physical travel.":""));
  progress.setText(ControlPolicy.localPaused(telemetry)?"Firmware reports PAUSED / PAUSED • no print file • telemetry can continue": "Print progress: "+telemetry.progress);
  temps.setText("Endstops: "+telemetry.endstops+"\nFirmware LED flag: "+("1".equals(telemetry.led)?"1 (may be stale)":"0".equals(telemetry.led)?"0 (may be stale)":"Unknown")+"   •   "+telemetry.acknowledged+"/5 replies");
  details.setText(lastProbe);
  updated.setText((monitoring&&validProbe?"Live refresh":validProbe?"Snapshot (not live)":"Incomplete / last available snapshot")+"  ·  "+new SimpleDateFormat("HH:mm:ss",Locale.getDefault()).format(new Date(lastUpdate)));
 }
 synchronized void log(String category,String action,String cid,String message){try{if(trace==null)return;if(trace.length()>1024*1024){File prior=new File(getFilesDir(),"trace.previous.jsonl");prior.delete();trace.renameTo(prior);}JSONObject e=new JSONObject();e.put("session",session);e.put("sequence",++seq);e.put("utc",new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",Locale.US){{setTimeZone(TimeZone.getTimeZone("UTC"));}}.format(new Date()));e.put("elapsedMs",SystemClock.elapsedRealtime()-origin);e.put("category",category);e.put("action",action);e.put("correlation",cid);e.put("testSession",testActive?testId:"");e.put("testStep",testActive?step:-1);e.put("app",VERSION);e.put("message",Protocol.redacted(message));try(FileOutputStream f=new FileOutputStream(trace,true)){f.write((e.toString()+"\n").getBytes(StandardCharsets.UTF_8));}}catch(Exception e){android.util.Log.e("PrinterLab","trace failure",e);}}
 void updateControls(){if(probe==null||monitorBtn==null)return;
 if(monitoring||cameraOn||busy)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
 probe.setEnabled(ControlPolicy.canRefresh(foreground,busy,controlDialog,monitoring));
 discover.setEnabled(!busy&&!monitoring&&!controlDialog);host.setEnabled(!busy&&!monitoring&&!controlDialog);
 monitorBtn.setEnabled(!controlDialog&&(monitoring||ControlPolicy.canMonitor(foreground,busy,controlDialog,motionPending,validProbe,telemetry,true)));
 monitorBtn.setText(monitoring?"Stop live telemetry":"Start live telemetry");
 boolean allow=controlAllowed(),recover=ControlPolicy.canRecover(foreground,busy,controlDialog,motionPending,monitoring);
 if(lightOn!=null){lightOn.setEnabled(allow);lightOff.setEnabled(allow);boolean allowHome=axisStep<0&&ControlPolicy.canHome(foreground,busy,controlDialog,motionPending,validProbe,telemetry,stockHomeVerified);homeAll.setEnabled(allowHome);homeXY.setEnabled(allowHome);stockHomeBtn.setEnabled(allow);stockHomeBtn.setText("Record touchscreen Home test"+(stockHomeVerified?" • passed":""));
 observeBtn.setVisibility(motionPending?View.VISIBLE:View.GONE);observeBtn.setEnabled(recover);
 recoverBtn.setVisibility(motionPending?View.VISIBLE:View.GONE);recoverBtn.setEnabled(recover);recoveryBanner.setVisibility(motionPending?View.VISIBLE:View.GONE);recoveryBanner.setText(busy?"Motion status check in progress. Inspect printer in person.":"Printer connected if status is valid. Motion is unconfirmed: resolve the physical outcome to restore controls. No need to reconnect.");
 if(xTrialBtn!=null){
  // Keep these informational click targets available; their handlers explain
  // refusals without arming or sending any operation.
  xPrepBtn.setEnabled(foreground&&!controlDialog);xTrialBtn.setEnabled(foreground&&!controlDialog);
  String prepWhy=xPrepBlockReason(),sendWhy=xTrialBlockReason();
  xTrialStatus.setText(xTrialUsed?"X-right test: "+xTrialOutcome+" • one-shot recorded; export diagnostics.":!freshXReference()?"Capture: "+(prepWhy.isEmpty()?"Ready — confirm physical clearance and capture.":prepWhy)+"\n"+xPrepOutcome+" • reported X "+(telemetry==null?"—":telemetry.x)+" mm.": "Captured X "+xTrialReference.x+" / Y "+xTrialReference.y+" / Z "+xTrialReference.z+" mm. "+(sendWhy.isEmpty()?"READY; test once.":sendWhy));

 }

 referenceBtn.setEnabled(axisStep<0&&foreground&&!busy&&!motionPending&&!controlDialog&&validProbe&&ControlPolicy.monitorSnapshot(telemetry,true)&&Protocol.localIpv4(host.getText().toString().trim()));
 lightObserveBtn.setVisibility(lastLightRequest.isEmpty()?View.GONE:View.VISIBLE);lightObserveBtn.setEnabled(!busy&&!controlDialog&&!lastLightRequest.isEmpty());
 String why=axisStep>=0?"XYZ mapping in progress; remote controls locked until the test ends.":motionPending?"Motion outcome pending; read-only refresh and recovery available.":controlDialog?"Awaiting your confirmation.":busy?"One network operation is in progress.":!validProbe?"Connect / refresh for a valid status.":ControlPolicy.localPaused(telemetry)?"Printer reports PAUSED; read-only monitoring and stationary references available. Remote controls require READY.":telemetry==null||!Protocol.supported(telemetry)||!Protocol.ready(telemetry)?"Controls require supported model, READY, and both heater targets OFF.":monitoring?"Controls ready; telemetry pauses only during the operation.":"Controls ready.";
 controlAvailability.setText(why+(!motionPending&&!stockHomeVerified?"\nRemote homing requires a successful stock touchscreen Home test.": ""));
 String state="busy="+busy+"; monitoring="+monitoring+"; pendingHome="+motionPending+"; validProbe="+validProbe+"; dialog="+controlDialog+"; foreground="+foreground+"; mutateEnabled="+allow+"; recoverEnabled="+recover+"; refreshEnabled="+probe.isEnabled()+"; stockHomeVerified="+stockHomeVerified+"; "+why;
 if(!state.equals(lastAvailability)){lastAvailability=state;log("STATE","control availability","",state);}
 }updateAxisTest();updateTest();}
 void setBusy(boolean v){busy=v;updateControls();}
 void discover(){if(busy||monitoring||controlDialog)return;setBusy(true);String cid=UUID.randomUUID().toString();status.setText("Searching Wi-Fi for Flashforge printers…");log("REQUEST","discover",cid,"legacy multicast and optional alternate Wi-Fi probe");jobs.execute(()->{WifiManager.MulticastLock lock=null;try{
  WifiManager wm=(WifiManager)getApplicationContext().getSystemService(Context.WIFI_SERVICE);if(wm!=null){lock=wm.createMulticastLock("PrinterLabDiscovery");lock.setReferenceCounted(false);lock.acquire();log("STATE","discover",cid,"Wi-Fi multicast lock acquired");}
  InetAddress local=null;NetworkInterface iface=null;ConnectivityManager cm=(ConnectivityManager)getSystemService(Context.CONNECTIVITY_SERVICE);
  if(cm!=null)for(Network net:cm.getAllNetworks()){NetworkCapabilities cap=cm.getNetworkCapabilities(net);LinkProperties lp=cm.getLinkProperties(net);if(cap!=null&&cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&lp!=null){for(LinkAddress la:lp.getLinkAddresses())if(la.getAddress() instanceof Inet4Address&&Protocol.localIpv4(la.getAddress().getHostAddress())){local=la.getAddress();iface=NetworkInterface.getByName(lp.getInterfaceName());break;}if(local!=null)break;}}
  List<String> list=Protocol.discover(local,iface,(kind,cmd,msg)->log(kind,cmd,cid,msg));log("RESULT","discover",cid,"found "+list.size()+" valid responses");
  main.post(()->{if(isDestroyed())return;setBusy(false);foundDiscovery=!list.isEmpty();if(list.isEmpty()){status.setText("No discovery reply. Your saved IP can still work: tap Connect / refresh.");return;}if(!foreground){status.setText("Found "+list.size()+" printer(s). Tap Discover again to select.");return;}String[] ips=list.toArray(new String[0]);new AlertDialog.Builder(this).setTitle("Choose a printer").setItems(ips,(d,i)->{if(!host.getText().toString().trim().equals(ips[i]))host.setText(ips[i]);target();status.setText("Printer selected. Tap Connect / refresh.");log("USER_ACTION","select discovery",cid,"target selected");updateControls();}).setNegativeButton("Cancel",(d,w)->log("RESULT","select discovery",cid,"cancelled")).show();status.setText("Found "+list.size()+" printer(s).");});
 }catch(Exception e){log("ERROR","discover",cid,android.util.Log.getStackTraceString(e));main.post(()->{if(isDestroyed())return;setBusy(false);status.setText("Discovery failed. Use the saved or manual IP.");});}finally{if(lock!=null&&lock.isHeld())lock.release();}});}
 void requestMonitor(){if(!ControlPolicy.canMonitor(foreground,busy,controlDialog,motionPending,validProbe,telemetry,true)||monitoring)return;
 final long epoch=authorizationEpoch;controlDialog=true;updateControls();
 AlertDialog d=new AlertDialog.Builder(this).setTitle("Start live telemetry?")
 .setMessage("Confirm you are beside an idle printer, with no active or paused print job and FlashPrint disconnected. Status-only sessions open and release each time, also during the known touchscreen PAUSED pattern. No movement or heat commands are sent. Monitoring stops on a different state, active job evidence, failed reply/release, or leaving the app.")
 .setPositiveButton("No job — start",(dd,w)->{controlDialog=false;updateControls();if(epoch!=authorizationEpoch||!ControlPolicy.canMonitor(foreground,busy,controlDialog,motionPending,validProbe,telemetry,true))return;localMonitorConfirmed=true;monitoring=true;pollSuccess=0;log("STATE","monitor","","started; user confirmed no active/paused print; READY 5s / local PAUSED 8s");monitorStatus.setText("Monitoring • refreshing now");updateControls();runProbe(true);})
 .setNegativeButton("Cancel",(dd,w)->cancelMonitorStart()).create();
 d.setOnCancelListener(dd->cancelMonitorStart());d.show();}
 void cancelMonitorStart(){controlDialog=false;log("RESULT","monitor","","start cancelled");updateControls();}
 void stopMonitor(String reason){if(!monitoring)return;monitoring=false;main.removeCallbacks(pollTick);if(reason.startsWith("state/job check")||reason.equals("incomplete reply or release")||reason.equals("connection failed")){invalidateXReference("Monitoring lost idle evidence; capture again");endAxisTest("Monitoring lost idle evidence; reconnect and restart");}log("RESULT","monitor","","stopped: "+reason+"; successful refreshes="+pollSuccess);monitorStatus.setText((reason.startsWith("paused")?"Polling temporarily suspended • ":"Stopped • ")+reason);renderTelemetry();updateControls();}
 void runProbe(boolean poll){if(busy||!foreground||controlDialog||(poll&&motionPending)||(!poll&&monitoring)||(poll&&!monitoring))return;String ip=target();if(ip==null){if(poll)stopMonitor("invalid address");return;}setBusy(true);
 String id=UUID.randomUUID().toString();status.setText(poll?"Refreshing printer…":"Connecting to TCP 8899…");log("REQUEST",poll?"poll":"probe",id,"read-only suite");
 jobs.execute(()->{try{Map<String,String> map=Protocol.probe(ip,Protocol.PORT,(kind,cmd,msg)->log(kind,cmd,id,msg));Telemetry data=new Telemetry(map);StringBuilder sb=new StringBuilder();for(Map.Entry<String,String> e:map.entrySet())sb.append(e.getKey()).append("\n").append(e.getValue()).append("\n\n");String body=sb.toString();log(data.complete?"RESULT":"ERROR",poll?"poll":"probe",id,data.summary());
 main.post(()->{if(isDestroyed())return;telemetry=data;lastProbe=body;lastUpdate=System.currentTimeMillis();validProbe=data.complete;
 if(poll&&monitoring&&data.complete)pollSuccess++;
 if(xTrialReference!=null&&(!Protocol.xTrialPosition(data,true)||!Protocol.xTrialMatch(data,xTrialReference)))invalidateXReference("Position or idle evidence changed after capture; capture again");
 setBusy(false);status.setText(data.complete?"Connected • 5/5 queries and release acknowledged":"Incomplete response • "+data.acknowledged+"/5 queries; release "+(data.released?"OK":"not confirmed"));
 if(poll&&monitoring){if(!data.complete)stopMonitor("incomplete reply or release");else if(!ControlPolicy.monitorSnapshot(data,localMonitorConfirmed))stopMonitor("state/job check: "+data.state+"; "+(data.currentFileKnown?(data.currentFileEmpty?"no file":"file reported"):"file status unknown")+"; zero-byte="+data.idleByteCounter);else{boolean paused=ControlPolicy.localPaused(data);int delay=paused?8000:5000;monitorStatus.setText("Monitoring • "+(paused?"local operation":data.state)+" • "+pollSuccess+" successful refreshes • next in "+(delay/1000)+"s"+(paused?" • read-only":""));log("STATE","monitor scheduling",id,"state="+data.state+"; localNoJob="+localMonitorConfirmed+"; delayMs="+delay+"; remote controls require READY");main.postDelayed(pollTick,delay);}}renderTelemetry();updateControls();});
 }catch(Exception e){log("ERROR",poll?"poll":"probe",id,android.util.Log.getStackTraceString(e));main.post(()->{if(isDestroyed())return;validProbe=false;setBusy(false);status.setText("Connection failed: "+Protocol.redacted(String.valueOf(e.getMessage())));if(poll)stopMonitor("connection failed");renderTelemetry();updateControls();});}});}
 String unitLabel(){return unit==TemperatureDisplay.Unit.BOTH?"°C + °F":unit==TemperatureDisplay.Unit.FAHRENHEIT?"°F":"°C";}
 void chooseUnit(){String[] values={"Celsius (°C)","Fahrenheit (°F)","Both"};new AlertDialog.Builder(this).setTitle("Temperature display").setSingleChoiceItems(values,unit.ordinal(),(d,i)->{unit=TemperatureDisplay.Unit.values()[i];unitChanged=true;settings.edit().putString("temperatureUnit",unit.name()).apply();unitBtn.setText("Temperature units: "+unitLabel());log("RESULT","temperature units","",unit.name()+"; internal protocol remains Celsius");renderTelemetry();updateTest();d.dismiss();}).setNegativeButton("Cancel",null).show();}
 void renderLightStatus(){if(lightStatus==null)return;String flag=telemetry==null?"unknown":telemetry.led;lightStatus.setText("Firmware LED flag: "+flag+" (may be stale)"+(lastLightRequest.isEmpty()?"":"\nLast acknowledged request: "+lastLightRequest+"\nObserved light: "+lastLightObservation));}
 void observeLight(){if(lastLightRequest.isEmpty()||busy)return;new AlertDialog.Builder(this).setTitle("What do you actually see?").setItems(new String[]{"Light is ON","Light is OFF","Not sure"},(d,i)->{lastLightObservation=new String[]{"ON","OFF","UNKNOWN"}[i];lightObservedCorrect=lastLightRequest.equals(lastLightObservation);log("TEST_RESULT","physical light observation","","requested="+lastLightRequest+"; observed="+lastLightObservation+"; matches="+lightObservedCorrect+"; firmware flag="+(telemetry==null?"unknown":telemetry.led));renderLightStatus();updateTest();}).setNegativeButton("Cancel",null).show();}
 boolean controlAllowed(){return axisStep<0&&ControlPolicy.canOperate(foreground,busy,controlDialog,motionPending,validProbe,telemetry);}
 void resumeAfterControl(boolean wasMonitoring,long epoch,String reason){
  if(!wasMonitoring)return;
  if(epoch!=authorizationEpoch||!ControlPolicy.canMonitor(foreground,busy,controlDialog,motionPending,validProbe,telemetry,localMonitorConfirmed)){log("STATE","monitor auto resume","","not resumed: "+reason+"; "+lastAvailability);return;}
  monitoring=true;main.removeCallbacks(pollTick);main.postDelayed(pollTick,2500);monitorStatus.setText("Monitoring resumed • next refresh shortly");log("STATE","monitor auto resume","",reason+"; count preserved="+pollSuccess);renderTelemetry();updateControls();
 }
 static boolean isXMotionKind(String kind){return "X_TRIAL".equals(kind)||"X_RETURN".equals(kind);}
 double[] localLeftCoordinates(){for(int i=references.length()-1;i>=0;i--){JSONObject r=references.optJSONObject(i);if(r==null||!Protocol.PRIOR_LEFT_OK.equals(r.optString("label")))continue;try{return new double[]{Double.parseDouble(r.getString("x")),Double.parseDouble(r.getString("y")),Double.parseDouble(r.getString("z"))};}catch(Exception e){return new double[0];}}return null;}
 double[] priorLeftCoordinates(){return Protocol.returnBaseline(previousXTrialUsed,previousXTrialOutcome,localLeftCoordinates());}
 boolean priorLeftVerified(){return priorLeftCoordinates()!=null;}
 String priorLeftSource(){return !priorLeftVerified()?"UNAVAILABLE_OR_CONFLICT":previousXTrialUsed?"LOCAL_V038_OBSERVATION":"VERIFIED_V038_DIAGNOSTIC_EXPORT";}
 boolean matchesPriorLeft(Telemetry t){return Protocol.xTrialMatchCoordinates(t,priorLeftCoordinates());}
 boolean freshXReference(){return xTrialReference!=null&&xTrialPreparedAt>=0&&SystemClock.elapsedRealtime()-xTrialPreparedAt<=180000;}
 String xPrepBlockReason(){
  if(xTrialUsed)return "One-shot already used; export diagnostics.";
  if(motionPending)return "Unresolved motion; inspect and recover before any new action.";
  if(axisStep>=0)return "End the separate Manual XYZ mapping first.";
  if(!foreground)return "Bring Printer Lab to foreground.";
  if(controlDialog)return "Finish the current confirmation.";
  if(busy)return "Network operation in progress; wait a moment.";
  if(!validProbe||telemetry==null||!telemetry.complete)return "Connect / refresh for valid telemetry.";
  if(!Protocol.supported(telemetry))return "Unsupported printer model or firmware.";
  double[] pos=AxisMapping.position(telemetry);
  if(pos==null)return "Invalid reported XYZ (including sentinel); keep stopped and export.";
  if(pos[0]<8.0||pos[0]>12.0)return "X must be +8 to +12 mm for this test. Actual X "+telemetry.x+". Do not reposition; export.";
  if(!telemetry.idleByteCounter||!telemetry.currentFileKnown||!telemetry.currentFileEmpty)return "Requires idle printer and confirmed empty job.";
  if(!Protocol.zero(telemetry.nozzleTarget)||!Protocol.zero(telemetry.bedTarget))return "Heater targets must both be OFF.";
  if(!Protocol.xTrialPosition(telemetry,true))return "Requires confirmed READY or known local PAUSED idle status.";
  return "";
 }
 boolean xPrepAllowed(){return xPrepBlockReason().isEmpty();}
 String xTrialBlockReason(){
  String why=xPrepBlockReason();if(!why.isEmpty())return why;
  if(!freshXReference())return "Capture a fresh stationary X position first.";
  if(!Protocol.xTrialOrigin(telemetry))return "Wait for READY (exit local touchscreen Move menu without moving).";
  if(!Protocol.xTrialMatch(telemetry,xTrialReference))return "Current XYZ differs from capture; do not send movement.";
  if(!controlAllowed())return "Remote control not available; check status.";
  return "";
 }
 boolean xTrialAllowed(){return xTrialBlockReason().isEmpty();}
 void explainXBlocked(String action,String why){log("STATE",action+" blocked","",why+"; "+(telemetry==null?"no telemetry":telemetry.summary()));Toast.makeText(this,why,Toast.LENGTH_LONG).show();if(xTrialStatus!=null)xTrialStatus.setText(why);}
 void invalidateXReference(String reason){if(xTrialReference!=null){xTrialReference=null;xTrialPreparedAt=-1;xPrepOutcome=reason;log("STATE","X preparation","",reason);}}
 void requestXPreparation(){
  if(!xPrepAllowed()){explainXBlocked("X preparation",xPrepBlockReason());return;}
  final long epoch=authorizationEpoch;final boolean wasMonitoring=monitoring;controlDialog=true;if(wasMonitoring)stopMonitor("paused for stationary X reference");updateControls();
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Confirm safe current position")
   .setMessage("Confirm this is the SAME printer, fully stopped at the current physical position; the previous left test is finished and no remote right command has been attempted or movement is unresolved. The head must be physically near the middle, at least 40 mm unobstructed clearance on BOTH sides and well clear of the bed. No assumption of position from telemetry alone. If uncertain, cancel. Printer fully assembled, stopped, no active or paused print job, FlashPrint disconnected, dry room independently measured 15–30°C / 59–86°F. Stay beside the power switch; hands clear. The next action is read-only. Keep all axes stationary.")
   .setPositiveButton("Confirm / capture",(dd,w)->{controlDialog=false;updateControls();if(epoch==authorizationEpoch&&xPrepAllowed())captureXPreparation(wasMonitoring,epoch);else resumeAfterControl(wasMonitoring,epoch,"X capture cancelled");})
   .setNegativeButton("Cancel",(dd,w)->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"X capture cancelled");}).create();
  d.setOnCancelListener(dd->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"X capture cancelled");});d.show();
 }
 void captureXPreparation(boolean wasMonitoring,long epoch){
  String ip=target();if(ip==null)return;invalidateXReference("Recapturing");String cid=UUID.randomUUID().toString();setBusy(true);xTrialStatus.setText("Capturing stationary reference twice…");log("REQUEST","X preparation",cid,"user confirmed same printer, current stationary physical center, no previous right attempt or unresolved motion, 40 mm clearance and safe room; read-only; historicalSource="+priorLeftSource());
  jobs.execute(()->{try{
   Map<String,String> a=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));Telemetry first=new Telemetry(a);
   Thread.sleep(500);if(!foreground||epoch!=authorizationEpoch)throw new InterruptedException("capture interrupted");
   Map<String,String> b=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));Telemetry second=new Telemetry(b);
   boolean ok=first.complete&&second.complete&&Protocol.xTrialPosition(first,true)&&Protocol.xTrialPosition(second,true)&&Protocol.xTrialMatch(second,first);
   log(ok?"RESULT":"ERROR","X preparation",cid,"first="+first.summary()+"; second="+second.summary()+"; accepted="+ok);
   main.post(()->{if(isDestroyed())return;telemetry=second;lastProbe=replyText(b);lastUpdate=System.currentTimeMillis();validProbe=second.complete;
    if(ok&&foreground&&authorizationEpoch==epoch){xTrialReference=second;xTrialPreparedAt=SystemClock.elapsedRealtime();xPrepOutcome="Captured";}
    else{xPrepOutcome="Capture refused or expired; keep printer stopped and check coordinates";}
    setBusy(false);renderTelemetry();updateControls();resumeAfterControl(wasMonitoring,epoch,"X reference capture finished");
   });
  }catch(Exception e){log("ERROR","X preparation",cid,e.toString());main.post(()->{if(isDestroyed())return;validProbe=false;xPrepOutcome="Capture interrupted; reconnect and retry";setBusy(false);renderTelemetry();updateControls();});}});
 }
 void requestControl(Protocol.Operation op){if(op==Protocol.Operation.X_TRIAL&&!xTrialAllowed()){explainXBlocked("X trial",xTrialBlockReason());return;}if(op.motion&&op!=Protocol.Operation.X_TRIAL&&!stockHomeVerified){log("STATE","home gated","","stock touchscreen Home not verified");controlStatus.setText("Test Home using the printer touchscreen first and record its physical outcome.");return;}if(!controlAllowed()){log("ERROR","control blocked","",op.title+"; "+lastAvailability);controlStatus.setText("Connect/refresh an idle supported printer with both heater targets OFF.");return;}
 final boolean wasMonitoring=monitoring;final long epoch=authorizationEpoch;
 controlDialog=true;if(wasMonitoring)stopMonitor("paused automatically for "+op.title);updateControls();
 String warning=op==Protocol.Operation.X_TRIAL?"Experimental command: request X target +20 mm at low feed rate; from the checked X +8 to +12 position the expected right displacement is 8–12 mm if absolute, or 20 mm if relative. This is a test, not a calibrated jog. The firmware may interpret its coordinate origin differently, may not honor speed, and may move farther than requested. Confirm the head has not moved since the central reference capture, and there is at least 40 mm of unobstructed clearance BOTH directions, nozzle is well clear of the bed, printer fully assembled/dry/idle, no active or paused job, FlashPrint disconnected and room independently confirmed 15–30°C / 59–86°F. Stay beside the physical power switch, hands clear. If any unexpected direction, distance, noise, or continued movement occurs, turn the printer off immediately; do not wait for the app. No heater or other axis command. One attempt only. Read-only sampling runs for about 15 seconds, but do not wait for the app if anything is unsafe. Record what actually happened only after it stops.":op.motion?"This will request physical movement. Only continue if the fully assembled printer is idle, in a dry room within its recommended operating temperature (15–30°C / 59–86°F), with build area clear and nozzle safely away from the bed. Stay beside it, keep hands out and keep the physical power switch accessible. An acknowledgement is not confirmation of completion. If anything seems wrong, use the physical controls or turn the printer off.":"Change the chamber light while the idle printer is under your supervision. A fresh protocol preflight runs first. Live telemetry resumes automatically if it was running.";
 AlertDialog d=new AlertDialog.Builder(this).setTitle(op.title+"?").setMessage(warning).setPositiveButton(op==Protocol.Operation.X_TRIAL?"I am beside printer — test once":op.motion?"I am present — home now":"Confirm",(dialog,w)->{controlDialog=false;updateControls();if(epoch!=authorizationEpoch){log("ERROR","control confirmation","","expired after lifecycle change");controlStatus.setText("Confirmation expired. Select the command again when present.");return;}executeControl(op,wasMonitoring,epoch);}).setNegativeButton("Cancel",(dialog,w)->cancelControlDialog(op,wasMonitoring,epoch)).create();
 d.setOnCancelListener(dialog->cancelControlDialog(op,wasMonitoring,epoch));d.show();}
 void cancelControlDialog(Protocol.Operation op,boolean wasMonitoring,long epoch){controlDialog=false;log("RESULT","control confirmation","",op.title+" cancelled");updateControls();resumeAfterControl(wasMonitoring,epoch,"control cancelled");}
 boolean setMotionPending(boolean pending){return setMotionPending(pending,pendingMotionKind);}
 boolean setMotionPending(boolean pending,String kind){boolean used=xTrialUsed||(pending&&"X_RETURN".equals(kind));String outcome=pending&&"X_RETURN".equals(kind)?"Armed; physical result pending":xTrialOutcome;
  boolean saved=settings.edit().putBoolean("motionPending",pending).putString("pendingMotionKind",kind).putBoolean("xTrialUsed039",used).putString("xTrialOutcome039",outcome).commit();
  if(saved){xTrialUsed=used;xTrialOutcome=outcome;pendingMotionKind=kind;}motionPending=pending||!saved;log(saved?"STATE":"ERROR","motion recovery lock","", "requested="+pending+"; persisted="+saved+"; effective="+motionPending);updateControls();return saved;}
 void executeControl(Protocol.Operation op,boolean wasMonitoring,long authorizedEpoch){if((op==Protocol.Operation.X_TRIAL&&!xTrialAllowed())||!controlAllowed()||authorizedEpoch!=authorizationEpoch||(op.motion&&op!=Protocol.Operation.X_TRIAL&&!stockHomeVerified)){log("ERROR","control blocked","",op.title+"; "+lastAvailability);resumeAfterControl(wasMonitoring,authorizedEpoch,"control not sent");return;}String ip=target();if(ip==null||!controlAllowed()||(op.motion&&op!=Protocol.Operation.X_TRIAL&&!stockHomeVerified))return;String cid=UUID.randomUUID().toString();
 final Telemetry prepared=op==Protocol.Operation.X_TRIAL?xTrialReference:null;
 log("USER_ACTION","control confirmation",cid,op.title+" explicitly approved; monitoringWasOn="+wasMonitoring);setBusy(true);
 if(op.motion){invalidateXReference("Motion requested; reference consumed");stockHomeAt=-1;homeObserved=false;recoveryPromptShown=false;resumeHomeMonitor=wasMonitoring;homeMonitorEpoch=authorizedEpoch;if(!setMotionPending(true,op==Protocol.Operation.X_TRIAL?"X_RETURN":"HOME")){validProbe=false;controlStatus.setText("Cannot persist motion lock. Motion not sent.");setBusy(false);return;}}else{lightVerified=false;lightObservedCorrect=false;lastLightObservation="Not recorded";lastLightRequest="";}
 controlStatus.setText("Preflight • "+op.title+"; stay at printer");lastControl=op.title+" pending";renderLightStatus();
 jobs.execute(()->{try{Protocol.ControlResult r=Protocol.control(ip,Protocol.PORT,op,prepared,()->foreground&&authorizationEpoch==authorizedEpoch&&!Thread.currentThread().isInterrupted(),(kind,cmd,msg)->log(kind,cmd,cid,msg));
 String summary=op.title+": "+r.summary();log(r.connectionHealthy()?"RESULT":"ERROR","control result",cid,summary);
 main.post(()->{if(isDestroyed())return;lastControl=summary;
 if(op.motion&&!r.sent){if(op==Protocol.Operation.X_TRIAL){xTrialOutcome="Preflight blocked; no command sent. Export diagnostics.";settings.edit().putString("xTrialOutcome039",xTrialOutcome).commit();}setMotionPending(false);resumeHomeMonitor=false;}
 if(op==Protocol.Operation.X_TRIAL&&r.sent){xTrialOutcome="Command attempted; physical result pending";settings.edit().putString("xTrialOutcome039",xTrialOutcome).commit();stockHomeVerified=false;stockHomeAt=-1;}
 validProbe=false;
 if(r.after.size()>2){telemetry=new Telemetry(r.after);lastProbe=replyText(r.after);lastUpdate=System.currentTimeMillis();validProbe=r.connectionHealthy();}else if(!r.before.isEmpty()){telemetry=new Telemetry(r.before);lastProbe=replyText(r.before);lastUpdate=System.currentTimeMillis();}
 if(!op.motion&&r.acknowledged&&r.released){lastLightRequest=op==Protocol.Operation.LIGHT_ON?"ON":"OFF";lightVerified=r.readbackMatches&&validProbe;}
 // Do not invalidate a healthy session merely because the firmware's LED bit is stale.
 log("STATE","control UI result",cid,"connected="+validProbe+"; LED mismatch="+(!op.motion&&!r.readbackMatches)+"; next control allowed="+(validProbe&&!motionPending&&r.readyForNextControl()));
 if(op.motion){controlStatus.setText(r.message+"\n"+(motionPending?"Resolve observed outcome to restore controls. No auto-retry.":"No motion command sent."));if(r.sent&&!r.reportedMotionChange){stockHomeVerified=false;stockHomeObservation="Repeat stock check required after no reported remote motion";}}
 else controlStatus.setText(r.message+(validProbe?"\nConnected — another light request is available.":"\nConnection status uncertain — refresh first."));
 setBusy(false);renderTelemetry();updateControls();if(!op.motion||!motionPending)resumeAfterControl(wasMonitoring,authorizedEpoch,op.motion?"motion not sent":"light operation finished");else maybeShowHomeRecovery();});
 }catch(Exception e){log("ERROR","control exception",cid,android.util.Log.getStackTraceString(e));main.post(()->{if(isDestroyed())return;lastControl=op.title+": connection or operation uncertain; inspect printer";validProbe=false;controlStatus.setText(lastControl+(motionPending?"\nUse recovery only after motion stops.":""));setBusy(false);renderTelemetry();if(op.motion)maybeShowHomeRecovery();});}});}
 String replyText(Map<String,String> replies){StringBuilder sb=new StringBuilder();for(Map.Entry<String,String> e:replies.entrySet())sb.append(e.getKey()).append("\n").append(e.getValue()).append("\n\n");return sb.toString();}
 void observeHome(){showHomeRecovery();}
 void maybeShowHomeRecovery(){if(ControlPolicy.canPromptRecovery(foreground,busy,controlDialog,motionPending,monitoring,recoveryPromptShown))showHomeRecovery();}
 void showHomeRecovery(){
  if(!ControlPolicy.canRecover(foreground,busy,controlDialog,motionPending,monitoring))return;
  recoveryPromptShown=true;controlDialog=true;final long epoch=authorizationEpoch;updateControls();
  log("STATE","home recovery prompt","","shown; connected="+validProbe+"; prior result="+lastControl);
  final boolean trial=isXMotionKind(pendingMotionKind);final boolean returning="X_RETURN".equals(pendingMotionKind);
  if(trial){
   String direction=returning?"right":"left";
   String[] choices={"Clearly moved "+direction+" about 1 cm; fully stopped","Moved "+direction+" less than expected; fully stopped","No visible movement; fully stopped","Wrong direction or excessive movement; fully stopped","Not sure whether it moved; fully stopped"};
   AlertDialog d=new AlertDialog.Builder(this).setTitle("X trial: select an actual observation only when idle and fully stopped")
    .setSingleChoiceItems(choices,-1,null)
    .setPositiveButton("Save observation",(dd,w)->{int selected=((AlertDialog)dd).getListView().getCheckedItemPosition();if(selected>=0)finishXTrialPrompt((returning?"X return: ":"X trial: ")+choices[selected],epoch);else dismissHomePrompt();})
    .setNegativeButton("Wait / not stopped",(dd,w)->dismissHomePrompt()).create();
   d.setOnCancelListener(dd->dismissHomePrompt());d.show();d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
   d.getListView().setOnItemClickListener((parent,view,pos,id)->{d.getListView().setItemChecked(pos,true);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);});return;
  }
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Homing outcome — restore controls")
   .setMessage("The printer has not confirmed physical homing. Look at the SAME printer in person. Select an outcome only if the printer is fully stopped and idle. If no movement or homing failed, choose Failed / stopped. The app will check READY status and position before restoring controls. No movement or retry will be sent. If moving, unsafe or unknown, select Wait.")
   .setPositiveButton("Completed / stopped",(dd,w)->finishHomePrompt(true,epoch))
   .setNeutralButton("Failed / stopped",(dd,w)->finishHomePrompt(false,epoch))
   .setNegativeButton("Wait",(dd,w)->dismissHomePrompt()).create();
  d.setOnCancelListener(dd->dismissHomePrompt());d.show();
 }
 void finishXTrialPrompt(String outcome,long epoch){
  controlDialog=false;updateControls();
  if(epoch!=authorizationEpoch||!isXMotionKind(pendingMotionKind)||!ControlPolicy.canRecover(foreground,busy,controlDialog,motionPending,monitoring)){log("ERROR","X trial recovery","","confirmation expired or unavailable");return;}
  log("USER_ACTION","X trial outcome","",outcome);captureReference(outcome);
 }

 void dismissHomePrompt(){controlDialog=false;log("RESULT","home recovery","","deferred; lock retained");updateControls();}
 void finishHomePrompt(boolean completed,long epoch){
  controlDialog=false;updateControls();if(epoch!=authorizationEpoch||!ControlPolicy.canRecover(foreground,busy,controlDialog,motionPending,monitoring)){log("ERROR","home recovery","","confirmation expired or unavailable");return;}
  String outcome=isXMotionKind(pendingMotionKind)?("X_RETURN".equals(pendingMotionKind)?"X return: ":"X trial: ")+"Uncertain movement; stopped":(completed?"Home completed and stopped":"Home failed / no movement; stopped");
  log("USER_ACTION","home recovery","",outcome);captureReference(outcome);
 }
 void recordStockHome(){
  if(!controlAllowed())return;final boolean wasMonitoring=monitoring;final long epoch=authorizationEpoch;
  controlDialog=true;if(wasMonitoring)stopMonitor("paused for local touchscreen Home test");updateControls();
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Stock touchscreen Home result")
   .setMessage("Use the printer itself: Tools → Home. Only test with the printer fully assembled, idle, clear and within the recommended room temperature (15–30°C / 59–86°F). Stay beside it. If it is already at home, no movement alone is inconclusive. Choose a result only after it is stationary; do not run another remote home to check.")
   .setPositiveButton("Home moved and stopped",(dd,w)->finishStockHome("Moved and stopped",wasMonitoring,epoch))
   .setNeutralButton("No movement / failed",(dd,w)->finishStockHome("No movement / failed",wasMonitoring,epoch))
   .setNegativeButton("Not tested",(dd,w)->finishStockHome("Not tested",wasMonitoring,epoch)).create();
  d.setOnCancelListener(dd->finishStockHome("Not tested",wasMonitoring,epoch));d.show();
 }
 void finishStockHome(String observation,boolean wasMonitoring,long epoch){
  controlDialog=false;if(epoch!=authorizationEpoch||!foreground){stockHomeVerified=false;stockHomeObservation="Expired";log("ERROR","stock home observation","","expired");updateControls();return;}
  stockHomeObservation=observation;stockHomeVerified="Moved and stopped".equals(observation);stockHomeAt=stockHomeVerified?SystemClock.elapsedRealtime():-1;
  log("TEST_RESULT","stock home observation","","physical user report="+observation+"; remote home enabled="+stockHomeVerified);
  controlStatus.setText(stockHomeVerified?"Stock Home physically verified. Remote Home may be tested while safe; a fresh preflight is required.":"Stock Home is not verified. Remote homing stays disabled; lighting and telemetry remain available.");
  updateControls();resumeAfterControl(wasMonitoring,epoch,"stock home observation finished");
 }

 void saveAxisTest(){settings.edit().putString("axisRun",axisRun).putString("axisOutcome",axisOutcome).putString("axisAttempts",axisAttempts.toString()).apply();}
 boolean axisAvailable(){return foreground&&!busy&&!controlDialog&&!motionPending&&validProbe&&ControlPolicy.monitorSnapshot(telemetry,true);}
 void updateAxisTest(){
  if(axisStart==null)return;
  axisStart.setEnabled(axisAvailable());axisCapture.setEnabled(axisStep>=0&&axisAvailable());axisCancel.setEnabled(axisStep>=0&&!busy&&!controlDialog);
  String[] instruction={"1/4 — Baseline. Keep the printer stationary at a safe position. Capture before touching any axis.",
   "2/4 — X only. Use touchscreen Move to shift the printhead a small distance left or right, away from limits. Stop completely; capture before any other movement.",
   "3/4 — Y only. Move only the build plate front/back a small distance. Stop completely; capture now.",
   "4/4 — Z only. Move only the printhead vertically a small distance, with safe clearance from bed and limits. Stop completely; capture now."};
  axisStatus.setText(axisStep<0?"Status: "+axisOutcome:instruction[axisStep]);
  axisCapture.setText(axisStep<0?"Capture next position":new String[]{"Capture baseline","Capture after X move","Capture after Y move","Capture after Z move"}[axisStep]);
  StringBuilder out=new StringBuilder();
  for(int i=0;i<axisAttempts.length();i++){JSONObject r=axisAttempts.optJSONObject(i);if(r!=null&&r.optBoolean("accepted")){if(out.length()>0)out.append("\n");out.append(r.optString("step")).append(": ").append(r.optString("position"));if(r.has("delta"))out.append("\n  Δ ").append(r.optString("delta")).append(" · ").append(r.optString("observation"));}}
  if(axisAttempts.length()>0){JSONObject last=axisAttempts.optJSONObject(axisAttempts.length()-1);if(last!=null&&!last.optBoolean("accepted"))out.append("\nLast capture: ").append(last.optString("result"));}
  axisResults.setText(out.length()==0?"No captured reference points.":out.toString().trim());
 }
 void startAxisTest(){
  if(!axisAvailable())return;
  final long epoch=authorizationEpoch;final boolean wasMonitoring=monitoring;
  controlDialog=true;if(wasMonitoring)stopMonitor("paused for mapping confirmation");updateControls();
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Start read-only XYZ mapping?")
   .setMessage("This replaces the last mapping run. Confirm no active or paused print, FlashPrint disconnected, fully assembled printer, clear build area, dry room 15–30°C / 59–86°F, and safe clearance on every axis. Stay by the printer. Use only its touchscreen and very small movements; stop immediately if unsafe. The app never moves or heats the printer in this test. Do not home between captures or move more than one axis. Capture each point as soon as the printer is stopped.")
   .setPositiveButton("Confirm / start",(dd,w)->{controlDialog=false;if(epoch!=authorizationEpoch||!axisAvailable()){updateControls();return;}invalidateXReference("Manual mapping started");axisStep=0;axisPrevious=null;axisRun=UUID.randomUUID().toString();axisAttempts=new JSONArray();axisOutcome="In progress";saveAxisTest();log("STATE","axis mapping",axisRun,"started; user confirmed local safe no-job conditions; read-only");updateControls();resumeAfterControl(wasMonitoring,epoch,"mapping started");})
   .setNegativeButton("Cancel",(dd,w)->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"mapping start cancelled");}).create();
  d.setOnCancelListener(dd->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"mapping start cancelled");});d.show();
 }
 void endAxisTest(String reason){
  if(axisStep<0)return;
  axisStep=-1;axisPrevious=null;axisOutcome=reason;saveAxisTest();log("STATE","axis mapping",axisRun,reason);updateAxisTest();
 }
 void requestAxisCapture(){
  if(axisStep<0||!axisAvailable())return;
  final int stage=axisStep;final long epoch=authorizationEpoch;final String run=axisRun;
  final boolean wasMonitoring=monitoring;
  controlDialog=true;if(wasMonitoring)stopMonitor("paused for stationary XYZ capture");updateControls();
  final String[][] choices={{"Stationary baseline; no movement"},{"Head moved left","Head moved right"},{"Build plate moved toward front","Build plate moved toward back"},{"Printhead moved up","Printhead moved down"}};
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Confirm printer stopped and no print job")
   .setSingleChoiceItems(choices[stage],-1,null)
   .setPositiveButton("Capture",(dd,w)->{int selected=((AlertDialog)dd).getListView().getCheckedItemPosition();controlDialog=false;if(selected>=0&&epoch==authorizationEpoch&&run.equals(axisRun)&&stage==axisStep&&axisAvailable())readAxisCapture(stage,choices[stage][selected],wasMonitoring,epoch,run);else{updateControls();resumeAfterControl(wasMonitoring,epoch,"mapping capture cancelled");}})
   .setNegativeButton("Cancel",(dd,w)->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"mapping capture cancelled");}).create();
  d.setOnCancelListener(dd->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"mapping capture cancelled");});d.show();d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
  d.getListView().setOnItemClickListener((parent,view,pos,id)->{d.getListView().setItemChecked(pos,true);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);});
 }
 void readAxisCapture(int stage,String observation,boolean wasMonitoring,long epoch,String run){
  String ip=target();if(ip==null||!axisAvailable()||stage!=axisStep||!run.equals(axisRun))return;
  final double[] previous=axisPrevious;final String cid=UUID.randomUUID().toString();setBusy(true);
  axisStatus.setText("Capturing two read-only samples. Keep printer still…");
  log("REQUEST","axis mapping capture",cid,"run="+run+"; stage="+stage+"; observed="+observation);
  jobs.execute(()->{try{
   Map<String,String> a=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));Telemetry first=new Telemetry(a);
   Thread.sleep(750);
   if(!foreground||epoch!=authorizationEpoch)throw new InterruptedException("capture interrupted");
   Map<String,String> b=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));Telemetry second=new Telemetry(b);
   String result=AxisMapping.validate(first,second,previous,stage-1);
   log("RESULT","axis mapping samples",cid,"run="+run+"; stage="+stage+"; first="+first.summary()+"; second="+second.summary()+"; result="+result);
   main.post(()->{if(isDestroyed())return;telemetry=second;lastProbe=replyText(b);lastUpdate=System.currentTimeMillis();validProbe=second.complete;
    if(foreground&&epoch==authorizationEpoch&&stage==axisStep&&run.equals(axisRun)){
     try{JSONObject r=new JSONObject();r.put("step",new String[]{"Baseline","X","Y","Z"}[stage]);r.put("observation",observation);r.put("firstReportedXYZ",first.x+","+first.y+","+first.z);r.put("secondReportedXYZ",second.x+","+second.y+","+second.z);r.put("position",AxisMapping.format(AxisMapping.position(second)));r.put("state",second.state);r.put("endstops",second.endstops);r.put("result",result);r.put("timestampMs",lastUpdate);r.put("accepted","OK".equals(result));if(previous!=null&&AxisMapping.position(second)!=null)r.put("delta",AxisMapping.format(AxisMapping.delta(previous,AxisMapping.position(second))));if(axisAttempts.length()>=30){axisOutcome="Too many attempts; restart required";axisStep=-1;axisPrevious=null;}else{axisAttempts.put(r);if("OK".equals(result)){axisPrevious=AxisMapping.position(second);axisStep++;if(axisStep==4){axisStep=-1;axisPrevious=null;axisOutcome="Complete — reported-axis evidence only; review before remote motion.";}}}saveAxisTest();}catch(Exception e){log("ERROR","axis mapping record",cid,e.toString());endAxisTest("Capture could not be saved; restart required");}
    }
    status.setText(second.complete?"Connected • position samples received":"Incomplete position samples");setBusy(false);renderTelemetry();updateControls();resumeAfterControl(wasMonitoring,epoch,"stationary XYZ capture finished");
   });
  }catch(Exception e){log("ERROR","axis mapping capture",cid,android.util.Log.getStackTraceString(e));main.post(()->{if(isDestroyed())return;validProbe=false;endAxisTest("Capture interrupted or failed; reconnect and restart");setBusy(false);renderTelemetry();updateControls();});}});
 }
 void requestPositionReference(){
  if(axisStep>=0||!foreground||busy||motionPending||controlDialog||!validProbe||!ControlPolicy.monitorSnapshot(telemetry,true))return;
  final boolean wasMonitoring=monitoring;final long epoch=authorizationEpoch;
  controlDialog=true;if(wasMonitoring)stopMonitor("paused for position reference");updateControls();
  String[] options={"Stationary baseline","After X touchscreen move","After Y touchscreen move","After Z touchscreen move"};
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Confirm stationary printer, no active or paused job. Capture read-only position:")
   .setSingleChoiceItems(options,-1,null)
   .setPositiveButton("Capture",(dd,w)->{int i=((AlertDialog)dd).getListView().getCheckedItemPosition();controlDialog=false;updateControls();if(i<0||epoch!=authorizationEpoch||!foreground){resumeAfterControl(wasMonitoring,epoch,"position reference not captured");return;}referenceResume=wasMonitoring;referenceEpoch=epoch;captureReference(options[i]);})
   .setNegativeButton("Cancel",(dd,w)->cancelReference(wasMonitoring,epoch)).create();
  d.setOnCancelListener(dd->cancelReference(wasMonitoring,epoch));
  d.show();d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
  d.getListView().setOnItemClickListener((parent,view,pos,id)->{d.getListView().setItemChecked(pos,true);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);});
 }
 void cancelReference(boolean wasMonitoring,long epoch){controlDialog=false;updateControls();log("RESULT","position reference","","cancelled");resumeAfterControl(wasMonitoring,epoch,"position reference cancelled");}
 void captureReference(String observed){if(observed==null){requestPositionReference();return;}if(busy||monitoring||!foreground)return;String ip=target();if(ip==null)return;
 boolean returning=observed.startsWith("X return:");boolean trial=returning||observed.startsWith("X trial:");boolean homing=observed.startsWith("Home")||trial;if(motionPending!=homing||(homing&&(trial!=isXMotionKind(pendingMotionKind)||(trial&&returning!="X_RETURN".equals(pendingMotionKind)))))return;
 String cid=UUID.randomUUID().toString();setBusy(true);controlStatus.setText("Capturing "+observed+"…");log("REQUEST","position reference",cid,observed);
 jobs.execute(()->{try{Map<String,String> map=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));Telemetry t=new Telemetry(map);
 boolean ok=ControlPolicy.referenceSnapshot(t,homing,!homing)&&(!trial||(t.idleByteCounter&&t.currentFileKnown&&t.currentFileEmpty&&AxisMapping.position(t)!=null));
 log(ok?"RESULT":"ERROR","position reference",cid,observed+"; "+t.summary());main.post(()->{if(isDestroyed())return;telemetry=t;lastProbe=replyText(map);lastUpdate=System.currentTimeMillis();validProbe=t.complete;
 if(ok){try{JSONObject r=new JSONObject();r.put("label",observed);r.put("timestampMs",lastUpdate);r.put("x",t.x);r.put("y",t.y);r.put("z",t.z);r.put("endstops",t.endstops);r.put("state",t.state);r.put("nozzleC",t.nozzle);r.put("bedC",t.bed);
 if(references.length()>=32)references.remove(0);references.put(r);newReferenceThisTest=true;settings.edit().putString("references",references.toString()).apply();
 referenceStatus.setText("Saved references: "+references.length()+" • "+observed+"  X "+t.x+" Y "+t.y+" Z "+t.z);
 if(homing){if(returning){xTrialOutcome=observed;settings.edit().putString("xTrialOutcome039",xTrialOutcome).commit();stockHomeAt=-1;}else if(trial){stockHomeAt=-1;log("STATE","legacy X recovery",cid,"old observation recorded without overriding previous verified result or new return outcome");}homeObserved=observed.equals("Home completed and stopped");if(!homeObserved){stockHomeVerified=false;stockHomeObservation="Repeat stock check required";}boolean unlocked=setMotionPending(false);log("TEST_RESULT",trial?"X trial observation":"home observation",cid,observed+"; recoveryUnlocked="+unlocked);}
 }catch(Exception ex){log("ERROR","position reference save",cid,ex.toString());}}
 controlStatus.setText(ok?"Reference captured: "+observed+(motionPending?" • recovery lock not cleared":" • controls available if READY"):"Reference blocked: safe stationary status or complete position not verified. Inspect printer and check status again.");setBusy(false);renderTelemetry();updateControls();if(homing&&ok&&!motionPending){boolean resume=resumeHomeMonitor;resumeHomeMonitor=false;resumeAfterControl(resume,homeMonitorEpoch,"verified motion recovery");}else if(!homing){boolean resume=referenceResume;referenceResume=false;resumeAfterControl(resume,referenceEpoch,"position reference finished");}});
 }catch(Exception e){log("ERROR","position reference",cid,android.util.Log.getStackTraceString(e));main.post(()->{if(isDestroyed())return;validProbe=false;controlStatus.setText("Unable to capture. Check printer and reconnect; no action was sent.");setBusy(false);renderTelemetry();});}});}
 void startCamera(){String ip=target();if(ip==null||cameraOn||!foreground)return;cameraOn=true;frames=0;lastFrameAt=SystemClock.elapsedRealtime();String id=UUID.randomUUID().toString();cameraId=id;camBtn.setText("Stop camera");camStatus.setText("Connecting on port 8080…");log("REQUEST","camera",id,"MJPEG stream");updateControls();new Thread(()->{HttpURLConnection c=null;try{c=(HttpURLConnection)new URL("http://"+ip+":8080/?action=stream").openConnection(java.net.Proxy.NO_PROXY);c.setConnectTimeout(4000);c.setReadTimeout(7000);c.setInstanceFollowRedirects(false);if(!id.equals(cameraId))return;cameraConnection=c;int code=c.getResponseCode();if(code!=200)throw new IOException("HTTP "+code);log("STATE","camera",id,"HTTP 200; waiting for JPEG frames");try(InputStream in=new BufferedInputStream(c.getInputStream())){ByteArrayOutputStream jpeg=new ByteArrayOutputStream();int prev=-1,b;boolean inside=false;long last=0;while(cameraOn&&id.equals(cameraId)&&(b=in.read())!=-1){if(!inside&&prev==255&&b==216){inside=true;jpeg.reset();jpeg.write(255);jpeg.write(216);}else if(inside){jpeg.write(b);if(jpeg.size()>2*1024*1024){inside=false;log("ERROR","camera",id,"oversize frame dropped");}else if(prev==255&&b==217){inside=false;long now=SystemClock.elapsedRealtime();if(now-last>=150){last=now;byte[] bytes=jpeg.toByteArray();Bitmap bm=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(bm!=null){lastFrameAt=SystemClock.elapsedRealtime();long count=++frames;if(count==1||count%60==0)log("RESULT","camera_frame",id,"decoded frames="+count+" size="+bm.getWidth()+"x"+bm.getHeight());main.post(()->{if(cameraOn&&id.equals(cameraId)&&!isDestroyed()){preview.setImageBitmap(bm);camStatus.setText("Live • "+count+" decoded frames");if(count==1)updateTest();}});}}}}prev=b;} }if(cameraOn&&id.equals(cameraId))throw new EOFException("Camera stream closed");}catch(Exception e){if(cameraOn&&id.equals(cameraId)){log("ERROR","camera",id,android.util.Log.getStackTraceString(e));main.post(()->{if(!id.equals(cameraId)||isDestroyed())return;stopCamera("stream failed");camStatus.setText("Camera disconnected: "+Protocol.redacted(String.valueOf(e.getMessage())));});}}finally{if(c!=null)c.disconnect();if(id.equals(cameraId))cameraConnection=null;} },"mjpeg-reader").start();watchCamera(id);}
 void watchCamera(String id){main.postDelayed(()->{if(!cameraOn||!id.equals(cameraId)||isDestroyed())return;if(SystemClock.elapsedRealtime()-lastFrameAt>=12000){log("ERROR","camera watchdog",id,"no fresh decoded frames for 12 s");stopCamera("timeout");camStatus.setText("Camera stalled. Check manual camera mode or reconnect.");}else watchCamera(id);},3000);}
 void stopCamera(String why){cameraOn=false;String id=cameraId;cameraId="";HttpURLConnection c=cameraConnection;cameraConnection=null;if(c!=null)new Thread(c::disconnect).start();camBtn.setText("Start camera");preview.setImageDrawable(null);camStatus.setText("Camera stopped.");log("RESULT","camera",id,why+"; decoded frames="+frames);updateControls();}
 void beginTest(){endAxisTest("Ended by compatibility test restart");if(monitoring)stopMonitor("guided test restarted");pollSuccess=0;unitChanged=false;lightVerified=false;lightObservedCorrect=false;homeObserved=false;newReferenceThisTest=false;testActive=true;testId=UUID.randomUUID().toString();step=0;results=new JSONArray();exported=false;saveTest();log("STATE","test",testId,"started");updateTest();}
 void saveTest(){settings.edit().putString("testId",testId).putInt("testStep",step).putBoolean("testActive",testActive).putString("testResults",results.toString()).apply();}
 boolean evidence(){switch(step){case 0:return Protocol.localIpv4(host.getText().toString().trim());case 1:return validProbe;case 2:return pollSuccess>=2;case 3:return cameraOn&&frames>0;case 4:return unitChanged&&telemetry!=null;case 5:return lightObservedCorrect;case 6:return homeObserved&&!motionPending;case 7:return newReferenceThisTest;default:return false;}}
 void runTestAction(){if(!testActive||step>=tests.length)return;switch(step){case 0:host.requestFocus();target();updateTest();break;case 1:if(monitoring)stopMonitor("guided probe");runProbe(false);break;case 2:if(!monitoring)requestMonitor();break;case 3:if(!cameraOn)startCamera();break;case 4:chooseUnit();break;case 5:if(!lastLightRequest.isEmpty()&&!lightObservedCorrect)observeLight();else requestControl("ON".equals(lastLightRequest)||lastLightRequest.isEmpty()&&telemetry!=null&&"1".equals(telemetry.led)?Protocol.Operation.LIGHT_OFF:Protocol.Operation.LIGHT_ON);break;case 6:if(motionPending)observeHome();else if(!stockHomeVerified)recordStockHome();else requestControl(Protocol.Operation.HOME_ALL);break;case 7:captureReference(null);break;}}
 void updateTest(){if(testText==null||testAction==null||testPass==null||testFail==null)return;boolean active=testActive&&step<tests.length;
 testText.setText(active?("Step "+(step+1)+"/"+tests.length+" • "+tests[step]+"\n"+directions[step]+"\n"+(evidence()?"Evidence available — tap Confirm step passed.":"Awaiting evidence.")):step>=tests.length?"Guided test complete. Export diagnostics below.":"No active guided test. Start when ready.");
 testAction.setEnabled(axisStep<0&&active&&!busy&&!controlDialog&&(step!=2||monitoring||validProbe)&&(step!=5||(!motionPending&&validProbe))&&(step!=6||motionPending||validProbe)&&(step!=7||!motionPending));if(active)testAction.setText(new String[]{"Check address","Run probe","Start live telemetry","Start camera","Choose units","Test light",motionPending?"Record homing result":"Home all axes","Capture reference"}[step]);else testAction.setText("Run current step");
 testPass.setEnabled(active&&evidence());testFail.setEnabled(active);}
 void finishStep(boolean pass){if(!testActive||step>=tests.length||pass&&!evidence())return;EditText note=new EditText(this);note.setHint(pass?"Optional note":"What went wrong?");new AlertDialog.Builder(this).setTitle(pass?"Confirm result":"Report problem").setView(note).setPositiveButton("Save",(d,w)->{try{if(pass&&!evidence())return;if(pass&&step==0&&target()==null)return;JSONObject r=new JSONObject();r.put("step",step+1);r.put("title",tests[step]);r.put("expected",directions[step]);r.put("result",pass?"MANUAL_PASS_WITH_EVIDENCE":"MANUAL_FAIL");r.put("note",Protocol.redacted(note.getText().toString()));r.put("timestampMs",System.currentTimeMillis());results.put(r);log("TEST_RESULT",tests[step],testId,r.toString());step++;if(step>=tests.length){testActive=false;log("RESULT","guided test",testId,"finished; see individual results");}saveTest();updateTest();}catch(Exception e){log("ERROR","test",testId,e.toString());}}).setNegativeButton("Cancel",null).show();}
 byte[] snapshot()throws Exception{JSONObject j=new JSONObject();j.put("app","Printer Lab");j.put("version",VERSION);j.put("temperatureUnit",unit.name());j.put("motionPending",motionPending);j.put("pendingMotionKind",pendingMotionKind);j.put("xTrialUsed",xTrialUsed);j.put("xTrialOutcome",xTrialOutcome);j.put("previousXTrialUsed",previousXTrialUsed);j.put("previousXTrialRecordedOutcome",previousXTrialOutcome);j.put("previousPhysicalMovementVerified",priorLeftVerified());j.put("returnReferenceSource",priorLeftSource());j.put("returnReferenceMatchesPrior",matchesPriorLeft(telemetry));j.put("xTrialDirection","RIGHT");j.put("xTrialCommand","~G1 X20 F60");j.put("xTrialOriginEligible",telemetry!=null&&Protocol.xTrialOrigin(telemetry));j.put("xPrepBlockReason",xPrepBlockReason());j.put("xTrialBlockReason",xTrialBlockReason());j.put("xPrepOutcome",xPrepOutcome);j.put("xPreparedReference",xTrialReference==null?"":xTrialReference.summary());j.put("xPreparedFresh",freshXReference());j.put("localMonitorConfirmed",localMonitorConfirmed);j.put("localPausedPattern",ControlPolicy.localPaused(telemetry));j.put("jobFileEvidence",telemetry==null||!telemetry.currentFileKnown?"UNKNOWN":telemetry.currentFileEmpty?"EMPTY":"PRESENT");j.put("stockHomeObservation",stockHomeObservation);j.put("stockHomeVerified",stockHomeVerified);j.put("homeRecoveryPromptShown",recoveryPromptShown);j.put("lastControl",lastControl);j.put("lightVerifiedReadback",lightVerified);j.put("lastLightRequest",lastLightRequest);j.put("lightObservation",lastLightObservation);j.put("lightObservedCorrect",lightObservedCorrect);j.put("controlAvailability",lastAvailability);j.put("homeObserved",homeObserved);j.put("positionReferences",references);j.put("axisMappingRun",axisRun);j.put("axisMappingOutcome",axisOutcome);j.put("axisMappingAttempts",axisAttempts);j.put("session",session);j.put("androidSdk",Build.VERSION.SDK_INT);j.put("status","candidate");j.put("targetEntered",Protocol.localIpv4(settings.getString("host","")));j.put("validProbe",validProbe);j.put("discoveryFound",foundDiscovery);j.put("cameraFrames",frames);j.put("pollSuccess",pollSuccess);j.put("monitoring",monitoring);j.put("lastUpdateMs",lastUpdate);j.put("telemetry",telemetry==null?"":telemetry.summary());j.put("exportedPreviously",exported);j.put("testSession",testId);j.put("testStep",step);j.put("testActive",testActive);j.put("tests",results);j.put("lastProbe",Protocol.redacted(lastProbe));JSONArray events=new JSONArray();synchronized(this){for(File f:new File[]{new File(getFilesDir(),"trace.previous.jsonl"),trace})if(f.exists())try(BufferedReader br=new BufferedReader(new FileReader(f))){String line;while((line=br.readLine())!=null)try{events.put(new JSONObject(line));}catch(Exception ignored){}}}j.put("events",events);return j.toString(2).getBytes(StandardCharsets.UTF_8);}
 void export(){exportId=UUID.randomUUID().toString();log("REQUEST","export",exportId,"create JSON");try{pendingExport=snapshot();Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"printer-lab-v"+VERSION+"-diagnostics.json");startActivityForResult(i,42);}catch(Exception e){log("ERROR","export",exportId,android.util.Log.getStackTraceString(e));Toast.makeText(this,"Could not open export",Toast.LENGTH_LONG).show();}}
 @Override protected void onActivityResult(int request,int code,Intent data){super.onActivityResult(request,code,data);if(request!=42)return;if(code!=RESULT_OK||data==null||data.getData()==null){log("RESULT","export",exportId,"cancelled");return;}try{if(pendingExport==null)pendingExport=snapshot();int bytes=pendingExport.length;try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"w")){if(out==null)throw new IOException("No output stream");out.write(pendingExport);out.flush();}exported=true;log("RESULT","export",exportId,"saved bytes="+bytes);Toast.makeText(this,"Diagnostics saved ("+bytes+" bytes)",Toast.LENGTH_LONG).show();updateTest();}catch(Exception e){log("ERROR","export",exportId,android.util.Log.getStackTraceString(e));Toast.makeText(this,"Export failed",Toast.LENGTH_LONG).show();}finally{pendingExport=null;}}
 @Override protected void onPause(){super.onPause();foreground=false;authorizationEpoch++;invalidateXReference("App backgrounded; capture again");stockHomeAt=-1;endAxisTest("Interrupted by background; restart required");localMonitorConfirmed=false;referenceResume=false;stopMonitor("app backgrounded");log("STATE","app",session,"paused");if(cameraOn)stopCamera("app backgrounded");}
 @Override protected void onResume(){super.onResume();foreground=true;updateControls();log("STATE","app",session,"resumed");maybeShowHomeRecovery();}
 @Override protected void onDestroy(){foreground=false;authorizationEpoch++;endAxisTest("Interrupted by close; restart required");stopMonitor("destroy");if(cameraOn)stopCamera("destroy");jobs.shutdownNow();log("STATE","app",session,"destroyed");super.onDestroy();}
}
