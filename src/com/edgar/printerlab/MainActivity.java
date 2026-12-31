package com.edgar.printerlab;
import android.app.*;import android.os.*;import android.content.*;import android.content.res.ColorStateList;import android.graphics.*;import android.graphics.drawable.GradientDrawable;import android.net.*;import android.net.wifi.WifiManager;import android.view.*;import android.widget.*;
import org.json.*;import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.text.SimpleDateFormat;import java.util.*;import java.util.concurrent.*;

public class MainActivity extends Activity {
 static final String VERSION="0.4.2";
 StudioPanel studio; GuidedWizard wizard; ScrollView studioScroll; LinearLayout[] pages=new LinearLayout[7]; Button[] pageButtons=new Button[7]; int selectedPage=0;
 final String[] pageNames={"Dashboard","Move","Print","Heat/Fan","Camera","Workshop","Testing"};
 boolean studioHeld(){return studio!=null&&studio.held();}
 final int BG=0xff10151b,PANEL=0xff1b252e,ACCENT=0xff5be0c1,FG=0xffecf4f8,MUTED=0xffafc0cc;
 final ExecutorService jobs=TelemetryService.IO;
 final Handler main=new Handler(Looper.getMainLooper()); final String session=UUID.randomUUID().toString();
 final long origin=SystemClock.elapsedRealtime(); long seq=0; int monitorFailures=0;
 volatile boolean busy=false, cameraOn=false; volatile String cameraId=""; volatile HttpURLConnection cameraConnection; volatile long frames=0,lastFrameAt=0;
 EditText host; TextView status,temps,details,camStatus,testText,identity,machineState,position,progress,updated,bedWarning,nozzleMetric,bedMetric,monitorStatus; ImageView preview;
 Button unitBtn,lightOn,lightOff,homeAll,homeXY,yTrialBtn,yPrepBtn,yRecoverBtn,referenceBtn,observeBtn,recoverBtn,lightObserveBtn,stockHomeBtn; TextView controlStatus,referenceStatus,controlAvailability,lightStatus,recoveryBanner,yTrialStatus;
 final TemperatureHistory temperatureHistory=new TemperatureHistory(); View tempChart; TextView tempHistorySummary,jobEvidenceStatus;
 TemperatureDisplay.Unit unit=TemperatureDisplay.Unit.FAHRENHEIT; boolean yTrialUsed=false; String pendingMotionKind="HOME",yTrialOutcome="Not attempted",previousXTrialOutcome="Not recorded"; boolean previousXTrialUsed=false; long stockHomeAt=-1; Telemetry yTrialReference; long yTrialPreparedAt=-1; String yPrepOutcome="Not prepared";
 int xyStage=0; boolean xyStopped=false,xyAttempted=false,xyGood=false;
 String xyStopReason=""; JSONArray xyResults=new JSONArray(); Telemetry xyBefore,xyAfter;
 TextView xyStepLabel,xyChecklist,homeRelativeText,homeFrameStatus;
 Button homeFrameBtn,clearHomeBtn,beginCenterBtn,verifyCenterBtn,homeVerifyCancel;
 TextView homeVerifyProgress,homeVerifySwitches;
 TextView[] endstopLabels=new TextView[3];final String[] endstopAxes={"X","Y","Z"};
 boolean homeVerifyRunning=false;volatile boolean homeVerifyCancelled=false;
 long homeVerifyDeadline=0;int homeVerifyAttempts=0,homeVerifyConsecutive=0;
 String homeVerifyDetail="Not started",homeVerifyOutcome="Not started";
 final Runnable homeVerifyClock=new Runnable(){public void run(){if(!homeVerifyRunning||!foreground)return;renderHomeVerification();if(SystemClock.elapsedRealtime()<homeVerifyDeadline&&!homeVerifyCancelled)main.postDelayed(this,1000);}};

 TextView centerStatus;
 boolean centerPositioning=false;
 Telemetry centerEvidence;
 String centerMessage="Capture physical Home first.";
 XYTrialSequence.HomeFrame homeFrame;
 ReferenceContinuity referenceTracker; TextView referenceLive;
 XYTrialSequence.Plan xyPlan,xyActivePlan;
 TextView jogStatus,jogCoordinates,zStatus,zGuide,prepareStatus;
 Button prepareBtn,manualHomeBtn,repeatZDown,repeatZUp,assistCaptureBtn,assistNextBtn;
 TextView assistStatus; boolean assistReferenceValid=false; String assistLastStatus="Not started";
 boolean profileHomeHealthy=false,profileLegacyRecoveryArmed=false; String remoteHomeEvidence="Not attempted";
 EditText[] targetFields=new EditText[3]; TextView targetGuide; Button targetNext,targetUseCurrent; CheckBox homeToneCheck;
 JSONArray archivedTests=new JSONArray(),archivedMappings=new JSONArray();
 String qualifiedZHost="";
 Button zRecover;
 View jogMap;
 Button[] jogButtons=new Button[4];Button zDown,zUp,jogRecover;
 double jogAmount=1,zJogAmount=5;int zStage=0;boolean jogFault=false,jogGood=false;
 String jogMessage="Home all axes, then move directly from Home.",jogFaultReason="";
 JSONArray jogResults=new JSONArray();XYTrialSequence.Plan jogActive;Telemetry jogAfter;
 String homeFrameMessage="Not captured — use the printer touchscreen Home.";

 boolean priorRightUsed=false; String priorRightOutcome="Not recorded";
 boolean motionPending=false,lightVerified=false,lightObservedCorrect=false,homeObserved=false,unitChanged=false,controlDialog=false;
 String lastControl="No control operation yet",lastAvailability="",lastLightRequest="",lastLightObservation="Not recorded"; boolean newReferenceThisTest=false; boolean stockHomeVerified=false, recoveryPromptShown=false, resumeHomeMonitor=false; long homeMonitorEpoch=-1; String stockHomeObservation="Not tested"; JSONArray references=new JSONArray();
 Button monitorBtn,rawBtn,testAction; boolean monitoring=false,rawExpanded=false,localMonitorConfirmed=false; boolean referenceResume=false; long referenceEpoch=-1; volatile boolean foreground=false; volatile long authorizationEpoch=0; int pollSuccess=0; long lastUpdate=0;
 TextView axisStatus,axisResults; Button axisStart,axisCapture,axisCancel;
 int axisStep=-1; String axisRun="",axisOutcome="Not started"; double[] axisPrevious; JSONArray axisAttempts=new JSONArray();
 Telemetry telemetry; final Runnable pollTick=new Runnable(){public void run(){if(!foreground||!monitoring)return;if(!TelemetryService.desired||TelemetryService.held){monitoring=false;validProbe=false;monitorStatus.setText("Monitoring held/stopped • "+TelemetryService.state);updateControls();return;}if(busy||controlDialog){main.postDelayed(this,500);return;}runProbe(true);}};
 Button discover,probe,camBtn,testPass,testFail; android.content.SharedPreferences settings;
 File trace; String testId=""; int step=0; JSONArray results=new JSONArray(); boolean testActive=false,validProbe=false,exported=false,foundDiscovery=false; String lastProbe=""; byte[] pendingExport; String exportId="";
 final String[] tests={"Set printer address","Read-only printer probe","Automatic telemetry","Live camera","Temperature display","Chamber light","Home all axes","Position reference"};
 final String[] directions={"Enter the printer IP (Tools → About). Discovery is optional. Confirm the target.","Run the read-only suite while idle. Expect all five queries and a successful release.","Connect while idle; live telemetry starts automatically. Wait for two complete refreshes. Check values against the printer screen.","Start camera; confirm live frames show your printer.","Change the unit and confirm actual/target values. OFF remains OFF.","With printer idle, test a light change and verify it physically. Live telemetry pauses and resumes automatically.","Only if the printer is in its recommended operating environment, fully assembled and clear. Home, wait for physical completion, then record the outcome.","Capture a stationary position; optionally use the printer touchscreen to move one axis a small distance and capture a second reference. Use the separate guided X + Y test card for experimental app movement."};
 @Override public void onCreate(Bundle b){super.onCreate(b);settings=getSharedPreferences("lab",MODE_PRIVATE);trace=new File(getFilesDir(),"trace.jsonl");
 jogAmount=JogSteps.restoreXY(settings.getFloat("xyJogStep0323",10));zJogAmount=JogSteps.restoreZ(settings.getFloat("zJogStep0323",5));
 try{unit=TemperatureDisplay.Unit.valueOf(settings.getString("temperatureUnit","FAHRENHEIT"));}catch(Exception ignored){}
 motionPending=settings.getBoolean("motionPending",false);pendingMotionKind=settings.getString("pendingMotionKind","HOME");previousXTrialUsed=settings.getBoolean("xTrialUsed038",false);previousXTrialOutcome=settings.getString("xTrialOutcome038","Not recorded");
 yTrialUsed=settings.getBoolean("yTrialUsed0312",false);yTrialOutcome=settings.getString("yTrialOutcome0312","Not attempted");
 priorRightUsed=settings.getBoolean("xTrialUsed039",false);priorRightOutcome=settings.getString("xTrialOutcome039","Not recorded");
 xyStage=settings.getInt("xyStage0314",0);xyAttempted=settings.getBoolean("xyAttempted0314",false);xyStopped=settings.getBoolean("xyStopped0314",false);xyStopReason=settings.getString("xyStopReason0314","");
 try{xyResults=new JSONArray(settings.getString("xyResults0314","[]"));}catch(Exception e){xyStopped=true;xyStopReason="Invalid saved trial history";}
 jogFault=settings.getBoolean("jogFault0315",false);jogFaultReason=settings.getString("jogFaultReason0315","");
 zStage=settings.getInt("zStage0315",0);if(zStage<0||zStage>2){jogFault=true;jogFaultReason="Invalid Z trial history";}
 try{jogResults=new JSONArray(settings.getString("jogResults0315","[]"));}catch(Exception e){jogFault=true;jogFaultReason="Invalid saved jog history";}
 if(motionPending&&XYTrialSequence.jogFromKind(pendingMotionKind)!=null){jogFault=true;jogFaultReason="Earlier jog outcome unresolved; recover and export. No new remote motion.";}
 if(xyStage<0||xyStage>XYTrialSequence.STEPS.length||xyStage>xyResults.length()){xyStopped=true;xyStopReason="Invalid saved trial stage";}
 if(motionPending&&XYTrialSequence.jogFromKind(pendingMotionKind)==null&&(!xyAttempted||XYTrialSequence.fromKind(pendingMotionKind)==null)){xyStopped=true;xyStopReason="Earlier motion unresolved; export after recovery.";settings.edit().putBoolean("xyStopped0314",true).putString("xyStopReason0314",xyStopReason).commit();}
 if(!motionPending&&xyAttempted){xyStopped=true;if(xyStopReason.isEmpty())xyStopReason="Prior attempt recorded without completed recovery. Export; do not retry.";}
 // Never unlock an unresolved motion on upgrade. If an earlier X trial is
 // pending, require its physical recovery and conservatively hold this trial.
 if(motionPending&&XYTrialSequence.fromKind(pendingMotionKind)==null&&!yTrialUsed){yTrialUsed=true;yTrialOutcome="Earlier motion unresolved; review before any new trial";}
 try{references=new JSONArray(settings.getString("references","[]"));}catch(Exception ignored){}
 try{axisAttempts=new JSONArray(settings.getString("axisAttempts","[]"));axisRun=settings.getString("axisRun","");axisOutcome=settings.getString("axisOutcome","Not started");if("In progress".equals(axisOutcome))axisOutcome="Interrupted; restart required";}catch(Exception ignored){}
 testId=settings.getString("testId","");step=settings.getInt("testStep",0);testActive=settings.getBoolean("testActive",false);try{results=new JSONArray(settings.getString("testResults","[]"));}catch(Exception ignored){}
 try{archivedTests=new JSONArray(settings.getString("archivedGuidedTests0320","[]"));archivedMappings=new JSONArray(settings.getString("archivedMappings0320","[]"));}catch(Exception e){jogFault=true;jogFaultReason="Saved testing history could not be read; export before continuing.";}
 // Preserve prior guided results and all existing safety/diagnostic state on update.
 String previousVersion=settings.getString("guidedVersion","");
 qualifiedZHost=settings.getString("qualifiedZHost0320","");
 if(qualifiedZHost.isEmpty()&&"0.3.19".equals(previousVersion)&&zStage==2&&hasLegacyZPair()){
  qualifiedZHost=settings.getString("host","");
  if(!Protocol.localIpv4(qualifiedZHost))qualifiedZHost="";
 }
 if(!settings.edit().putString("guidedVersion",VERSION).putString("qualifiedZHost0320",qualifiedZHost).commit())qualifiedZHost="";
 
 boolean traceSaved=DiagnosticLog.preservePre0320(this);DiagnosticLog.installCrashHandler(this);buildUI();log(traceSaved?"STATE":"ERROR","prior diagnostic archive",session,traceSaved?"retained pre-v0.3.20 segments protected from current rolling log":"prior trace archive incomplete; export retained diagnostics now");log("STATE","app",session,"created Android "+Build.VERSION.SDK_INT);updateTest();}
 int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
 GradientDrawable bg(int color,int corner){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(corner));return d;}
 TextView label(String s,int sz,int color){TraceLabel t=new TraceLabel();t.setText(s);t.setTextSize(sz);t.setTextColor(color);t.tag=s.isEmpty()?"dynamic label":s;return t;}
 void add(LinearLayout l,View v,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(margin);l.addView(v,p);}
 LinearLayout card(LinearLayout root,String name){LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(dp(16),dp(14),dp(16),dp(14));l.setBackground(bg(PANEL,16));add(root,l,14);TextView t=label(name,18,FG);t.setTypeface(null,1);add(l,t,0);return l;}
 Button button(LinearLayout l,String name,Runnable r){Button b=new TraceButton();b.setText(name);b.setAllCaps(false);b.setTextColor(BG);b.setBackgroundTintList(ColorStateList.valueOf(ACCENT));b.setMinHeight(dp(48));add(l,b,7);b.setOnClickListener(v->{r.run();});return b;}
 TextView metric(LinearLayout row,String title){LinearLayout col=new LinearLayout(this);col.setOrientation(1);col.setPadding(dp(12),dp(12),dp(12),dp(12));col.setBackground(bg(0xff111b23,12));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),0,dp(3),0);row.addView(col,p);add(col,label(title,12,MUTED),0);TextView v=label("—",20,FG);v.setTypeface(null,1);add(col,v,4);return v;}
 void buildJogUI(LinearLayout root){
  LinearLayout card=card(root,"Move printer");
  add(card,label("1. Connect, clear the bed and keep hands clear. 2. Use printer touchscreen Home and capture. 3. Choose separate XY and Z steps. No center setup. Pilot range: 0–110 mm from Home; full travel not calibrated.",13,MUTED),6);
  manualHomeBtn=button(card,"Already homed on printer? Capture Home",()->requestHomeFrame());
  homeToneCheck=new CheckBox(this);homeToneCheck.setText("Phone Home success / failure tones");homeToneCheck.setTextColor(FG);homeToneCheck.setChecked(settings.getBoolean("homeTone0322",true));homeToneCheck.setOnCheckedChangeListener((v,checked)->{settings.edit().putBoolean("homeTone0322",checked).apply();log("USER_ACTION","home completion tone","","enabled="+checked);});add(card,homeToneCheck,4);
  prepareStatus=label("",13,ACCENT);add(card,prepareStatus,5);
  homeVerifyProgress=label("",12,MUTED);add(card,homeVerifyProgress,4);
  homeVerifyCancel=button(card,"Cancel Home check",()->{if(homeVerifyRunning&&!homeVerifyCancelled){homeVerifyCancelled=true;homeVerifyDetail="Cancellation requested • no motion sent.";log("USER_ACTION","Home verification cancel","","cancel requested");renderHomeVerification();updateControls();}});homeVerifyCancel.setVisibility(View.GONE);
  jogCoordinates=label("Home-relative position unavailable",14,ACCENT);add(card,jogCoordinates,8);
  jogMap=new View(this){
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   void txt(Canvas c,String t,float x,float y,int color,float size,Paint.Align align){p.setColor(color);p.setTextSize(dp(size));p.setTextAlign(align);p.setStyle(Paint.Style.FILL);c.drawText(t,x,y,p);}
   @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();float side=Math.min(w-dp(115),h-dp(54));if(side<dp(60))return;float l=(w-side-dp(60))/2,t=dp(26),r=l+side,b=t+side;
    p.setColor(0xff101b24);p.setStyle(Paint.Style.FILL);c.drawRoundRect(l,t,r,b,dp(6),dp(6),p);p.setColor(0xff425560);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));c.drawRoundRect(l,t,r,b,dp(6),dp(6),p);
    float k=side/150f;p.setColor(0xff28665f);p.setStyle(Paint.Style.FILL);c.drawRect(r-110*k,t,r,t+110*k,p);p.setColor(0xff68b6a7);p.setStyle(Paint.Style.STROKE);c.drawRect(r-110*k,t,r,t+110*k,p);
    p.setStyle(Paint.Style.FILL);p.setColor(0xffc9d4dc);c.drawCircle(r,t,dp(4),p);txt(c,"HOME",r,t-dp(7),MUTED,10,Paint.Align.RIGHT);txt(c,"FRONT",l+side/2,b+dp(18),MUTED,11,Paint.Align.CENTER);
    txt(c,"REAR",l,t-dp(7),MUTED,11,Paint.Align.LEFT);
    double[] pos=validProbe&&!centerPositioning&&homeFrame!=null?homeFrame.relative(telemetry):null;
    if(pos!=null&&pos[0]>=0&&pos[0]<=150&&pos[1]>=0&&pos[1]<=150){float x=r-(float)pos[0]*k,y=t+(float)pos[1]*k;p.setColor(ACCENT);c.drawCircle(x,y,dp(6),p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));c.drawCircle(x,y,dp(10),p);p.setStyle(Paint.Style.FILL);}
    else txt(c,"No plotted position",l+side/2,t+side/2,FG,12,Paint.Align.CENTER);
    float zx=r+dp(31);p.setColor(0xff425560);p.setStrokeWidth(dp(5));c.drawLine(zx,t,zx,b,p);p.setColor(0xff28665f);c.drawLine(zx,t,zx,t+110*k,p);if(pos!=null&&pos[2]>=0&&pos[2]<=150){p.setColor(ACCENT);c.drawCircle(zx,t+(float)pos[2]*k,dp(5),p);}txt(c,"Z",zx,t-dp(7),MUTED,11,Paint.Align.CENTER);txt(c,"down",zx,b+dp(18),MUTED,10,Paint.Align.CENTER);
   }
  };jogMap.setContentDescription("Nominal 150 mm coordinate map; highlighted provisional Home-relative envelope. Not a measured travel limit.");LinearLayout mapPanel=new LinearLayout(this);mapPanel.setOrientation(1);mapPanel.addView(jogMap,new LinearLayout.LayoutParams(-1,dp(220)));add(mapPanel,label("Shaded: provisional Home-relative envelope, not measured travel limits.",12,MUTED),0);mapPanel.setVisibility(View.GONE);
  buildStepSelector(card,false);
  LinearLayout row1=new LinearLayout(this);row1.setOrientation(0);add(card,row1,4);jogButtons[0]=jogButton(row1,"← X Left",Protocol.Operation.HOME_JOG_X_LEFT);jogButtons[1]=jogButton(row1,"X Right →",Protocol.Operation.HOME_JOG_X_RIGHT);
  LinearLayout row2=new LinearLayout(this);row2.setOrientation(0);add(card,row2,4);jogButtons[2]=jogButton(row2,"↑ Y Back",Protocol.Operation.HOME_JOG_Y_BACK);jogButtons[3]=jogButton(row2,"↓ Y Front",Protocol.Operation.HOME_JOG_Y_FRONT);
  buildStepSelector(card,true);
  LinearLayout row3=new LinearLayout(this);row3.setOrientation(0);add(card,row3,4);repeatZDown=jogButton(row3,"↓ Z Down",Protocol.Operation.HOME_JOG_Z_DOWN);repeatZUp=jogButton(row3,"↑ Z Up",Protocol.Operation.HOME_JOG_Z_UP);
  jogStatus=label("",14,ACCENT);add(card,jogStatus,8);
  sectionToggle(card,mapPanel,"Position map");
  add(card,label("Go to XYZ (mm from Home)",17,FG),12);
  add(card,label("Enter a destination. Move next step approaches it one axis at a time (X/Y up to 10 mm, Z up to 5 mm). Verify each step; no automatic queue.",12,MUTED),4);
  LinearLayout targetRow=new LinearLayout(this);targetRow.setOrientation(LinearLayout.HORIZONTAL);add(card,targetRow,6);
  for(int i=0;i<3;i++){
   final int n=i;LinearLayout cell=new LinearLayout(this);cell.setOrientation(LinearLayout.VERTICAL);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);targetRow.addView(cell,lp);
   add(cell,label(endstopAxes[i]+" (mm)",12,MUTED),0);EditText input=new EditText(this);input.setSingleLine(true);input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);input.setTextColor(FG);input.setHintTextColor(MUTED);input.setHint("0–110");targetFields[i]=input;add(cell,input,0);
   input.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence v,int start,int count,int after){} public void onTextChanged(CharSequence v,int start,int before,int count){log("USER_ACTION","destination "+endstopAxes[n],"","value="+v.toString());updateTargetUI();}public void afterTextChanged(android.text.Editable v){}});
  }
  targetUseCurrent=button(card,"Use current XYZ",()->{if(homeFrame==null||!validProbe)return;double[] q=homeFrame.relative(telemetry);if(q==null||!HomeMotionPolicy.currentSafe(homeFrame,telemetry))return;for(int i=0;i<3;i++)targetFields[i].setText(String.format(Locale.US,"%.1f",Math.max(0,Math.min(HomeMotionPolicy.LIMIT,q[i]))));updateTargetUI();});
  targetGuide=label("",13,ACCENT);add(card,targetGuide,4);
  targetNext=button(card,"Move next step toward XYZ",()->{TargetNavigation.Step step=targetStep();if(step.op==null){toast(step.message);return;}log("USER_ACTION","destination step","","goal="+Arrays.toString(targetValues())+"; "+step.op.name()+"; amount="+step.amount);requestJog(step.op,step.amount);});

  add(card,label("Endstop-assisted return • experimental",17,FG),14);
  add(card,label("If initial Home captured all three active switches, use that same Home. Otherwise assisted return remains unavailable until a physical switch-verified Home is captured. Tap Next Home step only after verified motion; confirm each clear path and observed stop. Z first, then X/Y. No travel past saved Home.",13,MUTED),4);
  assistCaptureBtn=button(card,"Capture switch-verified Home",()->requestHomeFrame(true));
  assistStatus=label("",13,ACCENT);add(card,assistStatus,6);
  assistNextBtn=button(card,"Next Home step",()->requestAssistStep());
  LinearLayout priorHomePanel=new LinearLayout(this);priorHomePanel.setOrientation(1);
  add(priorHomePanel,label("Native network G28 acknowledged without observed motion on this firmware. Not needed for the assisted return.",12,MUTED),0);
  prepareBtn=button(priorHomePanel,"Native Home diagnostic (known failure)",()->requestControl(Protocol.Operation.PROFILE_HOME_ALL));
  sectionToggle(card,priorHomePanel,"historical native Home test");
  jogRecover=button(card,"Record actual motion / recover",()->showHomeRecovery());
  add(card,label("If blocked, follow the displayed reason. Do not reset or reinstall to retry uncertain motion.",12,MUTED),6);
 }
 void buildStepSelector(LinearLayout panel,boolean vertical){
  add(panel,label(vertical?"Z step size (mm)":"X/Y step size (mm)",13,MUTED),8);
  RadioGroup sizes=new RadioGroup(this);sizes.setOrientation(RadioGroup.HORIZONTAL);
  for(double amount:JogSteps.options(vertical)){
   RadioButton rb=new RadioButton(this);rb.setText(amount==0.5?"0.5":String.valueOf((int)amount));rb.setTextColor(FG);rb.setButtonTintList(ColorStateList.valueOf(ACCENT));rb.setId(View.generateViewId());sizes.addView(rb,new RadioGroup.LayoutParams(0,-2,1));
   if(amount==(vertical?zJogAmount:jogAmount))sizes.check(rb.getId());
   rb.setOnClickListener(v->{if(vertical)zJogAmount=amount;else jogAmount=amount;settings.edit().putFloat(vertical?"zJogStep0323":"xyJogStep0323",(float)amount).apply();log("USER_ACTION",vertical?"Z jog step size":"XY jog step size","","mm="+amount);updateJogUI();});
  }
  add(panel,sizes,4);
 }
 double selectedJogAmount(Protocol.Operation op){return XYTrialSequence.vertical(op)?zJogAmount:jogAmount;}
 void buildZUI(LinearLayout root){
  LinearLayout z=card(root,"Previous Z qualification — v0.3.19");
  add(z,label("Historical v0.3.19 qualification: down and up were verified on the tested printer. Use this original pair only if this installation has no completed Z qualification; otherwise use the main controls.",14,FG),8);
  add(z,label("1. Empty bed, fully assembled, cool/idle, heater targets OFF; independently check dry room 15–30°C. Home all axes on the printer touchscreen once, exit Move. Connect, wait READY, tap Set Home as Zero above and wait HOME SAVED. Do not reboot or home again.\n2. On the printer touchscreen only, park X/Y near the displayed raw center targets. Set Z to the displayed DOWN start (typically raw 54.8 ±2 mm, 98 mm below Home). Verify actual up/down clearance as shown; do not use remote XY moves.\n3. Exit touchscreen Move, wait READY, tap Verify center above. Review live raw XYZ and endstop states.\n4. Tap Z down 5 mm ONCE. Stay beside power switch; stop immediately if unexpected movement. Wait until fully stopped; record actual direction/distance.\n5. Only after a verified down pass, leave printer unchanged. Raw Z should be around 49.8. Tap Z up 5 mm ONCE, observe, record. Export diagnostics. If any warning or unexpected motion, stop and export instead.",14,FG),8);
  add(z,label("Raw startup zero is not physical Home. Saved Home is app-relative (0,0,0). Endstop flags are sampled, not continuous limit protection.",12,MUTED),6);
  zGuide=label("",13,FG);add(z,zGuide,8);
  zStatus=label("",14,ACCENT);add(z,zStatus,6);zDown=button(z,"Z down 5 mm • one-time test",()->requestJog(Protocol.Operation.JOG_Z_DOWN,5));zUp=button(z,"Z up 5 mm • one-time test",()->requestJog(Protocol.Operation.JOG_Z_UP,5));
  zRecover=button(z,"Record actual Z motion / recover",()->showHomeRecovery());
  button(z,"Export Z diagnostics (JSON)",()->export());

 }
 void sectionToggle(LinearLayout parent,LinearLayout child,String name){
  child.setVisibility(View.GONE);
  Button toggle=button(parent,"Show "+name,()->{});
  toggle.setOnClickListener(v->{boolean open=child.getVisibility()!=View.VISIBLE;child.setVisibility(open?View.VISIBLE:View.GONE);toggle.setText((open?"Hide ":"Show ")+name);log("STATE","section visibility","",name+"; "+(open?"expanded":"collapsed"));});
  add(parent,child,4);
 }
 boolean hasLegacyZPair(){
  boolean down=false,up=false;
  for(int i=0;i<jogResults.length();i++){JSONObject r=jogResults.optJSONObject(i);if(r==null||!r.optBoolean("passed"))continue;String op=r.optString("operation");if("JOG_Z_DOWN".equals(op))down=true;if("JOG_Z_UP".equals(op)&&down)up=true;}
  return down&&up;
 }
 boolean repeatZQualified(){
  return zStage==2&&hasLegacyZPair()&&!qualifiedZHost.isEmpty()&&qualifiedZHost.equals(settings.getString("host",""));
 }
 void prepareMovement(){
  if(jogFault||motionPending){String why=motionPending?"Resolve the last motion first.":jogFaultReason;log("STATE","prepare controls refused","",why);toast(why);return;}
  if(homeFrame==null){requestHomeFrame();return;}
  requestCenterVerify();
 }
 double[] targetValues(){
  if(targetFields[0]==null||targetFields[1]==null||targetFields[2]==null)return null;
  return TargetNavigation.parse(new String[]{targetFields[0].getText().toString(),targetFields[1].getText().toString(),targetFields[2].getText().toString()});
 }
 TargetNavigation.Step targetStep(){
  if(homeFrame==null||!validProbe||centerEvidence==null)return new TargetNavigation.Step(null,0,"Home and verify stationary position first.");
  return TargetNavigation.next(homeFrame.relative(telemetry),targetValues());
 }
 void updateTargetUI(){
  if(targetNext==null||targetGuide==null)return;
  if(targetUseCurrent!=null)targetUseCurrent.setEnabled(foreground&&!busy&&!controlDialog&&!motionPending&&validProbe&&homeFrame!=null&&HomeMotionPolicy.currentSafe(homeFrame,telemetry));
  TargetNavigation.Step step=targetStep();
  String why=step.op==null?step.message:jogBlock(step.op,step.amount);
  boolean ok=step.op!=null&&why.isEmpty()&&foreground&&!busy&&!controlDialog&&!motionPending;
  targetNext.setEnabled(ok);targetNext.setText(step.op==null?"Move next step toward XYZ":String.format(Locale.US,"Next: %s %.3f mm",step.op.title,step.amount));
  targetGuide.setText(step.op==null?step.message:why.isEmpty()?"Next single-axis step: "+step.op.title+". Confirm physical clearance.":why);
 }
 boolean profileLegacyRecoveryEligible(){
  if(!jogFault||motionPending||!Known0321Recovery.FAULT.equals(jogFaultReason)||jogResults.length()==0)return false;
  for(int i=0;i<jogResults.length()-1;i++){JSONObject old=jogResults.optJSONObject(i);if(old==null||!old.optBoolean("passed"))return false;}
  JSONObject r=jogResults.optJSONObject(jogResults.length()-1);
  return r!=null&&!r.optBoolean("passed")&&Known0321Recovery.matches(r.optString("appVersion"),r.optString("operation"),r.optDouble("amountMm"),r.optString("command"),r.optString("home"),r.optString("observation"),r.optString("before"),r.optString("postflight"),r.optString("recoveryFirst"),r.optString("recoverySecond"));
 }
 boolean finishLegacyFalseFaultAfterHome(){
  if(!jogFault)return true;
  if(!profileLegacyRecoveryArmed)return false;
  boolean saved=settings.edit().putBoolean("jogFault0315",false).putString("jogFaultReason0315","").putString("recovery0322","Known 0.3.21 first-pair switch lag: fresh confirmed physical Home; original failed record retained").commit();
  if(saved){jogFault=false;jogFaultReason="";log("TEST_RESULT","known 0.3.21 false-fault migration","","fresh physically confirmed and paired verified Home; prior failed record retained");}
  profileLegacyRecoveryArmed=false;return saved;
 }
 void playHomeTone(){playHomeTone(true);}
 void playHomeTone(boolean success){
  if(!settings.getBoolean("homeTone0322",true))return;
  try{android.media.ToneGenerator tone=new android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION,75);boolean started=tone.startTone(success?android.media.ToneGenerator.TONE_PROP_ACK:android.media.ToneGenerator.TONE_PROP_NACK,success?220:450);main.postDelayed(tone::release,650);log("RESULT","home outcome tone","","success="+success+"; phone tone requested; started="+started);}catch(Exception e){log("WARNING","home completion tone","","Phone tone unavailable");}
 }
 String setupSummary(){
  if(jogFault)return profileLegacyRecoveryEligible()?"Known v0.3.21 false lock detected. Home all axes once to verify and recover; history stays saved.":"Held: "+jogFaultReason;
  if(motionPending)return "PROFILE_HOME_ALL".equals(pendingMotionKind)?"Home pending • "+remoteHomeEvidence+"\nUse Record actual motion / recover when fully stopped.":"Motion awaiting physical confirmation / Home recovery.";
  if(homeVerifyRunning)return "Checking physical Home • stay stationary.";
  if(homeFrame==null)return "Use touchscreen Home once and capture. No manual center setup.";
  if(centerEvidence==null||centerPositioning)return "Home saved • "+centerMessage;
  if(!HomeMotionPolicy.usableHome(homeFrame))return "Home coordinates outside pilot profile; inspect and capture physical Home again.";
  return "Home saved • ready for bounded movements. Only directions within 0–110 mm are enabled.";
 }
 String zGeometry(Protocol.Operation op,XYTrialSequence.HomeFrame h,Telemetry t,double amount){return XYTrialSequence.homeJog(op)?HomeMotionPolicy.details(op,h,t,amount):XYTrialSequence.repeatZ(op)?ZRepeatPolicy.details(op,h,t,amount):ZTrialPolicy.details(op,h,t);}
 Button jogButton(LinearLayout row,String name,Protocol.Operation op){
  Button btn=new TraceButton();btn.setText(name);btn.setAllCaps(false);btn.setTextColor(BG);btn.setBackgroundTintList(ColorStateList.valueOf(ACCENT));btn.setMinHeight(dp(48));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),0,dp(3),0);row.addView(btn,p);btn.setOnClickListener(v->{if(!XYTrialSequence.homeJog(op)&&homeFrame!=null&&(centerPositioning||centerEvidence==null)&&!motionPending&&!jogFault){log("STATE","jog preparation","","Read-only prepare required; no motion sent for "+op.name());prepareMovement();}else requestJog(op,selectedJogAmount(op));});return btn;
 }
 String jogBlock(Protocol.Operation op,double amount){
  if(studioHeld())return "Studio operation hold; verify physically stopped/cool in Testing first.";
  if(jogFault)return "Remote movement held: "+jogFaultReason;
  if(motionPending)return "Resolve the last physical motion before another command.";
  if(xyAttempted||xyStage>0&&xyStage<XYTrialSequence.STEPS.length&&!xyStopped)return "Prior guided test incomplete; resolve/export it before manual movement.";
  if(homeFrame==null)return "Home not saved. Home all axes or capture physical Home first.";
  if(XYTrialSequence.homeJog(op)){
   if(centerPositioning||centerEvidence==null||referenceTracker==null||referenceTracker.state()!=ReferenceContinuity.State.READY)return "Home saved; "+centerMessage;
   if(!controlAllowed())return "Connect / refresh while READY, idle and in foreground; exit touchscreen Move.";
   if(lastUpdate==0||System.currentTimeMillis()-lastUpdate>30000||System.currentTimeMillis()<lastUpdate)return "Refresh telemetry first.";
   if(!XYTrialSequence.stationary(centerEvidence,telemetry))return "Position changed; wait for automatic stationary verification. Home retained.";
   return XYTrialSequence.whyBlocked(op,homeFrame,telemetry,false,amount);
  }
  if(centerPositioning||centerEvidence==null)return "Home saved. Position using printer touchscreen, exit Move, then tap Verify center.";
  if(!controlAllowed())return "Connect / refresh while READY, idle and in foreground; exit touchscreen Move.";
  if(lastUpdate==0||System.currentTimeMillis()-lastUpdate>30000||System.currentTimeMillis()<lastUpdate)return "Refresh telemetry first (snapshot more than 30 seconds old).";
  if(XYTrialSequence.repeatZ(op)&&!repeatZQualified())return "Repeated Z requires the saved down/up qualification for this printer. See Testing; do not reinstall or reset to bypass.";
  if(op==Protocol.Operation.JOG_Z_DOWN&&zStage!=0||op==Protocol.Operation.JOG_Z_UP&&zStage!=1)return "Z trial not available at this stage.";
  if(op==Protocol.Operation.JOG_Z_UP&&!zReturnMatches())return "Z up requires the unchanged verified down endpoint and same saved Home. Do not reposition/re-home; export diagnostics.";
  if(XYTrialSequence.vertical(op)&&!XYTrialSequence.stationary(centerEvidence,telemetry))return "Z position changed since Verify center or prior successful down test. Verify center again before moving; for the original unfinished Z pair, stop and export.";
  return XYTrialSequence.whyBlocked(op,homeFrame,telemetry,false,amount);
 }
 boolean zReturnMatches(){
  if(homeFrame==null||telemetry==null)return false;
  double[] now=AxisMapping.position(telemetry);if(now==null)return false;
  for(int i=jogResults.length()-1;i>=0;i--){
   JSONObject r=jogResults.optJSONObject(i);if(r==null||!r.optBoolean("passed")||!"JOG_Z_DOWN".equals(r.optString("operation")))continue;
   JSONArray pos=r.optJSONArray("recoveryRawXYZ");if(pos==null||pos.length()!=3||!homeFrame.rawText().equals(r.optString("home")))return false;
   for(int a=0;a<3;a++){double n=pos.optDouble(a,Double.NaN);if(!Double.isFinite(n)||Math.abs(now[a]-n)>0.03)return false;}
   return true;
  }return false;
 }
 void updateJogUI(){
  if(jogStatus==null)return;
  if(prepareBtn!=null){prepareBtn.setEnabled(profileHomeAllowed());manualHomeBtn.setEnabled(homeFrameBlock().isEmpty()&&(!jogFault||profileLegacyRecoveryEligible()));prepareStatus.setText(setupSummary());}
  if(jogMap!=null)jogMap.invalidate();
  jogCoordinates.setText(homeFrame==null||!validProbe?"Home-relative XYZ unavailable":centerPositioning?"Saved Home • positioning; verify new XYZ":homeFrame.display(telemetry));
  Protocol.Operation[] ops={Protocol.Operation.HOME_JOG_X_LEFT,Protocol.Operation.HOME_JOG_X_RIGHT,Protocol.Operation.HOME_JOG_Y_BACK,Protocol.Operation.HOME_JOG_Y_FRONT};
  StringBuilder available=new StringBuilder();String first="";
  for(int i=0;i<ops.length;i++){String why=jogBlock(ops[i],jogAmount);if(i==0)first=why;if(why.isEmpty()){if(available.length()>0)available.append(", ");available.append(ops[i].title);}if(jogButtons[i]!=null)jogButtons[i].setEnabled(why.isEmpty()&&foreground&&!busy&&!controlDialog&&!motionPending&&!jogFault);}
  Protocol.Operation[] zOps={Protocol.Operation.HOME_JOG_Z_DOWN,Protocol.Operation.HOME_JOG_Z_UP};Button[] zButtons={repeatZDown,repeatZUp};String firstZ="";
  for(int i=0;i<2;i++){String reason=jogBlock(zOps[i],zJogAmount);if(!reason.isEmpty())firstZ+=(firstZ.isEmpty()?"":"\n")+zOps[i].title+": "+reason;if(reason.isEmpty()){if(available.length()>0)available.append(", ");available.append(zOps[i].title);}if(zButtons[i]!=null)zButtons[i].setEnabled(reason.isEmpty()&&foreground&&!busy&&!controlDialog&&!motionPending&&!jogFault);}
  jogStatus.setText((available.length()>0?"Available (XY "+jogAmount+" mm / Z "+zJogAmount+" mm): "+available:"Blocked: "+first)+"\n"+(firstZ.isEmpty()?"":"Z: "+firstZ+"\n")+jogMessage+"\nMovement observations recorded: "+jogResults.length());
  if(jogRecover!=null){jogRecover.setVisibility(motionPending&&(XYTrialSequence.jogFromKind(pendingMotionKind)!=null||"PROFILE_HOME_ALL".equals(pendingMotionKind))?View.VISIBLE:View.GONE);jogRecover.setEnabled(ControlPolicy.canRecover(foreground,busy,controlDialog,motionPending,monitoring));}
  updateTargetUI();
  updateAssistUI();
  if(zStatus!=null){Protocol.Operation zOp=zStage==1?Protocol.Operation.JOG_Z_UP:Protocol.Operation.JOG_Z_DOWN;zGuide.setText(zStage>=2?"Both tests complete. Save diagnostics.":ZTrialPolicy.guide(zOp,homeFrame,validProbe?telemetry:null));if(zRecover!=null){zRecover.setVisibility(motionPending&&XYTrialSequence.vertical(XYTrialSequence.jogFromKind(pendingMotionKind))?View.VISIBLE:View.GONE);zRecover.setEnabled(ControlPolicy.canRecover(foreground,busy,controlDialog,motionPending,monitoring));}String why=zStage>=2?"Both vertical observations completed; export diagnostics.":jogBlock(zStage==0?Protocol.Operation.JOG_Z_DOWN:Protocol.Operation.JOG_Z_UP,5);zStatus.setText("Z trial "+zStage+"/2 complete. "+(why.isEmpty()?"Current trial eligible; verify clearance.":why));zDown.setEnabled(zStage==0&&foreground&&!busy&&!controlDialog&&!motionPending&&!jogFault);zUp.setEnabled(zStage==1&&foreground&&!busy&&!controlDialog&&!motionPending&&!jogFault);}
 }
 EndstopAssist.Step assistStep(){
  if(!validProbe||lastUpdate==0||System.currentTimeMillis()-lastUpdate>30000||System.currentTimeMillis()<lastUpdate)
   return new EndstopAssist.Step(null,0,"Refresh live telemetry first.",false);
  if(!foreground||busy||controlDialog||motionPending||jogFault||centerPositioning)
   return new EndstopAssist.Step(null,0,"Wait for current operation or resolve motion before another step.",false);
  return EndstopAssist.next(homeFrame,telemetry,centerEvidence,assistReferenceValid);
 }
 void updateAssistUI(){
  if(assistStatus==null||assistNextBtn==null)return;
  assistCaptureBtn.setEnabled(homeFrameBlock().isEmpty());
  EndstopAssist.Step s=assistStep();
  String why=s.op==null?s.message:jogBlock(s.op,s.amount);
  String message=s.op==null?s.message:why.isEmpty()?s.message+" Confirm one step.":why;
  assistStatus.setText(message);
  if(!message.equals(assistLastStatus)){assistLastStatus=message;log("STATE","endstop assist status","",message+(telemetry==null?"":"; "+EndstopReport.sample(telemetry)));}
  assistNextBtn.setText(s.op==null?"Next Home step":String.format(Locale.US,"Next Home step: %s %.3f mm",s.op.title,s.amount));
  assistNextBtn.setEnabled(s.op!=null&&why.isEmpty());
 }
 void requestAssistStep(){
  EndstopAssist.Step s=assistStep();String why=s.op==null?s.message:jogBlock(s.op,s.amount);
  log("USER_ACTION","endstop assist step","","reason="+why+"; "+s.message+"; operation="+(s.op==null?"none":s.op.name())+"; step="+s.amount+(telemetry==null?"":"; "+EndstopReport.sample(telemetry)));
  if(s.op==null||!why.isEmpty()){toast(why);updateAssistUI();return;}
  requestJog(s.op,s.amount);
 }
 void requestJog(Protocol.Operation op,double amount){
  String why=jogBlock(op,amount);if(XYTrialSequence.vertical(op))log("STATE","Z validation","",zGeometry(op,homeFrame,telemetry,amount)+"; UI gate="+(why.isEmpty()?"eligible":why));if(!why.isEmpty()){jogMessage=why;log("STATE","jog blocked","",op.name()+"; "+why);updateJogUI();toast(why);return;}
  final XYTrialSequence.Plan plan=XYTrialSequence.Plan.build(op,homeFrame,telemetry,amount);if(plan==null)return;
  final long epoch=authorizationEpoch;final boolean wasMonitoring=monitoring;controlDialog=true;if(wasMonitoring)stopMonitor("paused for jog confirmation");updateControls();
  String clearance=XYTrialSequence.homeJog(op)?"Verify the requested "+XYTrialSequence.direction(op)+" physical path is clear for "+amount+" mm, nozzle clear of bed and hands clear. The app selects absolute mode first; it will not send movement without an explicit G90 acknowledgement. Acknowledgement does not prove physical execution.":XYTrialSequence.repeatZ(op)?ZRepeatPolicy.confirmation(plan):XYTrialSequence.legacyZ(op)?ZTrialPolicy.confirmation(plan):"Head and bed physically near center, 40 mm clear both directions of X and Y, nozzle high and safely clear.";
  AlertDialog d=new TracedBuilder().setTitle(op.title+" • "+amount+" mm?")
   .setMessage("Confirm the SAME printer is physically stopped and no reboot/reset since Home. "+clearance+" Fully assembled, dry 15–30°C independently verified, idle with no file or heater targets; FlashPrint disconnected. Raw command target "+String.format(Locale.US,"%.3f",plan.target)+" mm. Stay beside power switch, hands clear. If any unexpected/continued motion, immediately switch OFF. One command only; verify actual movement after observation. If unsure, cancel.")
   .setPositiveButton("Confirm one movement",(dd,w)->{controlDialog=false;updateControls();String whyNow=jogBlock(op,amount);if(epoch==authorizationEpoch&&homeFrame==plan.home&&whyNow.isEmpty()&&plan.validFor(op,telemetry,false))executeJog(plan,wasMonitoring,epoch);else{jogMessage="No command sent: "+(epoch!=authorizationEpoch||homeFrame!=plan.home?"Home was cleared; recapture.":!whyNow.isEmpty()?whyNow:"Position changed; wait for new stationary readings.");updateControls();resumeAfterControl(wasMonitoring,epoch,"jog confirmation no send");}})
   .setNegativeButton("Cancel",(dd,w)->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"jog cancelled");}).create();
  d.setOnCancelListener(dd->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"jog cancelled");});showTracked(d);
 }
 void executeJog(XYTrialSequence.Plan plan,boolean wasMonitoring,long epoch){
  if(!jogBlock(plan.op,plan.amount).isEmpty()||homeFrame!=plan.home||epoch!=authorizationEpoch||!plan.validFor(plan.op,telemetry,false))return;
  String ip=target();if(ip==null||homeFrame!=plan.home||!controlAllowed())return;String cid=UUID.randomUUID().toString();
  jogActive=plan;jogAfter=null;jogGood=false;invalidateYReference("Manual move consumes old prepared reference");setBusy(true);
  recoveryPromptShown=false;resumeHomeMonitor=wasMonitoring;homeMonitorEpoch=epoch;stockHomeVerified=false;stockHomeAt=-1;
  if(!setMotionPending(true,plan.op.name())){jogMessage="Cannot persist motion lock; no command sent.";setBusy(false);return;}
  jogMessage="Preflight and observation • "+plan.command+" — stay beside printer.";updateControls();
  log("REQUEST","jog",cid,"amount="+plan.amount+"; "+plan.command+"; home="+plan.home.rawText()+"; before="+plan.prepared.summary());
  jobs.execute(()->{try{
   Protocol.ControlResult r=Protocol.control(ip,Protocol.PORT,plan.op,plan.prepared,plan,()->foreground&&authorizationEpoch==epoch&&!Thread.currentThread().isInterrupted(),(k,c,m)->log(k,c,cid,m));
   log(r.connectionHealthy()?"RESULT":"ERROR","jog result",cid,r.summary());
   main.post(()->{if(isDestroyed())return;lastControl=plan.op.title+": "+r.summary();
    jogAfter=new Telemetry(r.after);jogGood=r.sent&&r.acknowledged&&r.released&&r.motionSamples==6&&r.samplesConsistent&&r.connectionHealthy()&&r.reportedMotionChange&&plan.expectedReadback(jogAfter);
    Map<String,String> latest=r.after.size()>2?r.after:r.before;telemetry=new Telemetry(latest);lastProbe=replyText(latest);lastUpdate=System.currentTimeMillis();validProbe=telemetry.complete;
    if(!validProbe){if(r.sent)invalidateHomeFrame("Sent jog with uncertain readback; inspect and recover.");else suspendReference("Preflight incomplete; no motion sent, waiting for fresh readings.");}
    if(!r.sent){jogMessage="No command sent: "+r.message;if(!XYTrialSequence.homeSessionSafe(telemetry)||!XYTrialSequence.homeJog(plan.op)||!XYTrialSequence.stationary(plan.prepared,telemetry)||!HomeMotionPolicy.currentSafe(plan.home,telemetry)){suspendReference("No command sent; waiting for automatic stationary verification.");}else{centerEvidence=telemetry;centerMessage="No motion sent; stationary position retained. Review the refusal and export diagnostics.";}boolean cleared=setMotionPending(false);if(cleared){jogActive=null;jogAfter=null;}resumeHomeMonitor=false;}
    else jogMessage=r.message+"\n"+(jogGood?"Readback matched. Confirm actual stopped movement.":"Readback uncertain; inspect and recover, no automatic retry.");
    setBusy(false);renderTelemetry();updateControls();if(r.sent||motionPending)maybeShowHomeRecovery();else resumeAfterControl(wasMonitoring,epoch,"jog not sent");
   });
  }catch(Exception e){log("ERROR","jog exception",cid,e.toString());main.post(()->{if(isDestroyed())return;validProbe=false;jogGood=false;jogMessage="Jog outcome uncertain. Inspect printer; do not repeat.";invalidateHomeFrame("Jog connection uncertain.");setBusy(false);renderTelemetry();updateControls();maybeShowHomeRecovery();});}});
 }
 void showJogRecovery(Protocol.Operation op,long epoch){
  XYTrialSequence.Plan plan=jogActive;
  String expected=plan==null?"Unknown previous motion; fully stopped":XYTrialSequence.jogObservation(op,plan.amount);
  if(plan!=null&&jogGood&&!XYTrialSequence.legacyZ(op)){
   AlertDialog simple=new TracedBuilder().setTitle(op.title+" • "+plan.amount+" mm")
    .setMessage("Reported movement matches. Inspect the printer, then confirm ONLY if the actual direction and distance were correct and motion has fully stopped. If unsure or wrong, choose Problem. If still moving, wait and switch OFF if unexpected.")
    .setPositiveButton("Correct & stopped",(dd,w)->recoverJog(op,expected,epoch))
    .setNeutralButton("Problem & stopped",(dd,w)->recoverJog(op,"Wrong or uncertain movement; fully stopped",epoch))
    .setNegativeButton("Wait",(dd,w)->dismissHomePrompt()).create();
   simple.setOnCancelListener(dd->dismissHomePrompt());showTracked(simple);return;
  }
  String[] choices={expected,"Wrong distance, direction or other axis moved; fully stopped","No visible movement; fully stopped","Not sure; fully stopped"};
  AlertDialog d=new TracedBuilder().setTitle("Verify actual motion — "+op.title).setSingleChoiceItems(choices,-1,null)
   .setPositiveButton("Save observation",(dd,w)->{int sel=((AlertDialog)dd).getListView().getCheckedItemPosition();if(sel>=0)recoverJog(op,choices[sel],epoch);else dismissHomePrompt();})
   .setNegativeButton("Wait / not stopped",(dd,w)->dismissHomePrompt()).create();
  d.setOnCancelListener(dd->dismissHomePrompt());showTracked(d);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);d.getListView().setOnItemClickListener((parent,view,pos,id)->{log("USER_ACTION","dialog selection","","index="+pos+"; "+String.valueOf(parent.getItemAtPosition(pos)));d.getListView().setItemChecked(pos,true);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);});
 }
 void recoverJog(Protocol.Operation op,String observed,long epoch){
  controlDialog=false;updateControls();if(epoch!=authorizationEpoch||XYTrialSequence.jogFromKind(pendingMotionKind)!=op||!ControlPolicy.canRecover(foreground,busy,controlDialog,motionPending,monitoring))return;
  String ip=target();if(ip==null)return;String cid=UUID.randomUUID().toString();XYTrialSequence.Plan plan=jogActive;Telemetry after=jogAfter;boolean good=jogGood;setBusy(true);jogMessage="Checking stationary recovery…";updateControls();log("REQUEST","jog recovery",cid,observed);
  jobs.execute(()->{try{
   Map<String,String> a=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));Telemetry first=new Telemetry(a);
   Thread.sleep(500);Map<String,String> b=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));Telemetry second=new Telemetry(b);
   boolean safe=first.complete&&second.complete&&XYTrialSequence.idle(first,false)&&XYTrialSequence.idle(second,false)&&XYTrialSequence.stationary(first,second);
   main.post(()->{if(isDestroyed())return;telemetry=second;lastProbe=replyText(b);lastUpdate=System.currentTimeMillis();validProbe=second.complete;
    if(!safe||!foreground||epoch!=authorizationEpoch){jogMessage="Recovery not verified. Motion lock retained. Inspect the printer and retry read-only recovery only.";log("ERROR","jog recovery",cid,jogMessage);if(!validProbe)invalidateHomeFrame("Recovery incomplete.");setBusy(false);renderTelemetry();updateControls();return;}
    boolean passed=!jogFault&&plan!=null&&plan.home==homeFrame&&plan.op==op&&plan.mayAdvance(good,observed,after,first)&&plan.mayAdvance(good,observed,after,second);
    try{
     JSONArray records=new JSONArray(jogResults.toString());JSONObject r=new JSONObject();r.put("operation",op.name());r.put("amountMm",plan==null?0:plan.amount);r.put("command",plan==null?"":plan.command);r.put("home",plan==null?"":plan.home.rawText());r.put("before",plan==null?"":plan.prepared.summary());r.put("postflight",after==null?"":after.summary());r.put("recoveryFirst",first.summary());r.put("recoverySecond",second.summary());if(XYTrialSequence.vertical(op)){JSONArray xyz=new JSONArray();double[] pos=AxisMapping.position(second);if(pos!=null)for(double value:pos)xyz.put(value);r.put("recoveryRawXYZ",xyz);}r.put("observation",observed);r.put("passed",passed);r.put("appVersion",VERSION);r.put("timestampMs",System.currentTimeMillis());records.put(r);
     int nextZ=zStage+(passed&&XYTrialSequence.legacyZ(op)?1:0);String fault=passed?"":"Uncertain or mismatched physical/readback outcome. Export diagnostics; no new remote movement in this build.";
     boolean committed=settings.edit().putInt("zStage0315",nextZ).putString("jogResults0315",records.toString()).putBoolean("jogFault0315",!passed).putString("jogFaultReason0315",fault).putBoolean("motionPending",false).commit();
     if(committed){motionPending=false;zStage=nextZ;jogResults=records;if(passed&&op==Protocol.Operation.JOG_Z_UP&&nextZ==2){qualifiedZHost=settings.getString("host","");settings.edit().putString("qualifiedZHost0320",qualifiedZHost).commit();}jogFault=!passed;jogFaultReason=fault;jogMessage=passed?"Verified: "+observed:fault;jogActive=null;jogAfter=null;jogGood=false;if(!passed)invalidateHomeFrame(fault);else{centerEvidence=second;centerMessage="Stationary position verified after successful movement.";if(referenceTracker!=null){referenceTracker.observe(first,SystemClock.elapsedRealtime());referenceTracker.observe(second,SystemClock.elapsedRealtime());syncReferenceState(second,"verified jog recovery");}}}
     else{jogMessage="Cannot persist recovery; motion lock retained.";}
     log(committed?"TEST_RESULT":"ERROR","jog recovery",cid,"passed="+passed+"; persisted="+committed+"; "+observed);
    }catch(Exception e){log("ERROR","jog recovery",cid,e.toString());jogMessage="Recovery save failed; lock retained.";}
    setBusy(false);renderTelemetry();updateControls();if(!motionPending){boolean resume=resumeHomeMonitor;resumeHomeMonitor=false;resumeAfterControl(resume,homeMonitorEpoch,"jog recovery complete");}
   });
  }catch(Exception e){log("ERROR","jog recovery",cid,e.toString());main.post(()->{if(isDestroyed())return;validProbe=false;invalidateHomeFrame("Recovery connection failed; motion locked.");jogMessage="Recovery failed; inspect printer; lock retained.";setBusy(false);renderTelemetry();updateControls();});}});
 }
 void selectPage(int n){
  if(n<0||n>=pages.length)return;selectedPage=n;
  for(int i=0;i<pages.length;i++){if(pages[i]!=null)pages[i].setVisibility(i==n?View.VISIBLE:View.GONE);if(pageButtons[i]!=null){pageButtons[i].setTextColor(i==n?BG:FG);pageButtons[i].setBackgroundTintList(ColorStateList.valueOf(i==n?ACCENT:PANEL));}}
  if(studioScroll!=null)studioScroll.post(()->studioScroll.scrollTo(0,0));
  log("USER_ACTION","screen navigation","","page="+pageNames[n]);if(studio!=null)studio.refresh();if(wizard!=null)wizard.refresh();
 }
 void disconnectStudio(){
  if(busy||controlDialog){toast("Wait for the current request to end.");return;}
  new TracedBuilder().setTitle("Disconnect app?").setMessage("Stops only the app camera and telemetry. Does NOT stop any printer job, motion or heater. Resolve active operations on the printer itself.").setPositiveButton("Disconnect",(d,w)->{authorizationEpoch++;if(studio!=null)studio.resetArm();stopMonitor("user disconnected");if(cameraOn)stopCamera("user disconnected");validProbe=false;invalidateHomeFrame("Disconnected; physically Home again before motion.");status.setText("Disconnected • connect to refresh");renderTelemetry();updateControls();}).setNegativeButton("Cancel",null).show();
 }
 @Override public void onBackPressed(){if(selectedPage!=0)selectPage(0);else super.onBackPressed();}
 void buildUI(){getWindow().setStatusBarColor(BG);studio=new StudioPanel(this);wizard=new GuidedWizard(this);
 LinearLayout shell=new LinearLayout(this);shell.setOrientation(1);shell.setBackgroundColor(BG);shell.setPadding(0,dp(8),0,0);
 LinearLayout header=new LinearLayout(this);header.setOrientation(1);header.setPadding(dp(16),dp(6),dp(16),dp(6));add(shell,header,0);
 TextView title=label("Printer Lab",29,FG);title.setTypeface(null,1);add(header,title,0);add(header,label("Adventurer 3 Pro  •  v"+VERSION+"  •  acceptance candidate",12,ACCENT),2);
 LinearLayout nav=new LinearLayout(this);nav.setOrientation(1);nav.setPadding(dp(10),0,dp(10),dp(5));add(shell,nav,1);
 for(int row=0;row<2;row++){LinearLayout tabs=new LinearLayout(this);tabs.setOrientation(0);add(nav,tabs,0);for(int i=row*4;i<Math.min(pageNames.length,row*4+4);i++){final int n=i;Button b=new TraceButton();b.setAllCaps(false);b.setText(pageNames[i]);b.setTextSize(12);b.setMinHeight(dp(40));b.setMinimumHeight(dp(40));b.setPadding(dp(4),0,dp(4),0);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(44),1);p.setMargins(dp(2),0,dp(2),0);tabs.addView(b,p);b.setOnClickListener(v->selectPage(n));pageButtons[i]=b;}}
 wizard.buildBanner(shell);
 ScrollView sc=new ScrollView(this);studioScroll=sc;sc.setFillViewport(true);LinearLayout holder=new LinearLayout(this);holder.setOrientation(1);holder.setPadding(dp(14),0,dp(14),dp(24));sc.addView(holder);shell.addView(sc,new LinearLayout.LayoutParams(-1,0,1));setContentView(shell);
 for(int i=0;i<pages.length;i++){pages[i]=new LinearLayout(this);pages[i].setOrientation(1);add(holder,pages[i],0);}
 LinearLayout root=pages[0];
 LinearLayout network=card(root,"Printer connection");host=new EditText(this);host.setSingleLine(true);host.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_URI|android.text.InputType.TYPE_CLASS_TEXT);host.setTextColor(FG);host.setHint("192.168.x.x");host.setHintTextColor(MUTED);host.setText(settings.getString("host",""));add(network,host,6);
 probe=button(network,"Connect / refresh",()->runProbe(false));discover=button(network,"Discover printers",()->discover());status=label("Enter the printer IP, then connect with no print job and FlashPrint disconnected. Live monitoring starts automatically when safe.",14,MUTED);add(network,status,8);
 recoveryBanner=label("An earlier motion request has not been physically confirmed. Read-only connection remains available.",13,0xffffcf8a);add(network,recoveryBanner,8);
 recoverBtn=button(network,"Resolve motion / recover controls",()->showHomeRecovery());
 LinearLayout tele=card(root,"Live dashboard");identity=label("No printer snapshot yet",14,MUTED);add(tele,identity,8);machineState=label("—",22,FG);machineState.setTypeface(null,1);add(tele,machineState,8);
 updated=label("No data received",12,MUTED);add(tele,updated,4);
 LinearLayout metrics=new LinearLayout(this);metrics.setOrientation(0);add(tele,metrics,12);nozzleMetric=metric(metrics,"NOZZLE");bedMetric=metric(metrics,"BED");add(tele,label("Actual / target temperature",12,MUTED),4);unitBtn=button(tele,"Temperature units: "+unitLabel(),()->chooseUnit());
 bedWarning=label("",12,0xffffcf8a);bedWarning.setVisibility(View.GONE);add(tele,bedWarning,8);
 buildTemperatureHistory(tele);jobEvidenceStatus=label("Job evidence: unknown",13,MUTED);add(tele,jobEvidenceStatus,8);
 position=label("Raw printer X —   Y —   Z — mm",15,FG);add(tele,position,12);referenceLive=label("",13,ACCENT);add(tele,referenceLive,5);homeRelativeText=label("Home-relative XYZ — capture home first",14,ACCENT);add(tele,homeRelativeText,6);progress=label("Print progress: —",14,MUTED);add(tele,progress,6);
 add(tele,label("Endstops • reported switch status",12,MUTED),8);
 LinearLayout stopsRow=new LinearLayout(this);stopsRow.setOrientation(0);add(tele,stopsRow,4);
 for(int i=0;i<3;i++){TextView t=label(endstopAxes[i]+" • UNKNOWN",13,MUTED);t.setGravity(Gravity.CENTER);t.setPadding(dp(5),dp(12),dp(5),dp(12));t.setBackground(bg(0xff111b23,10));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);stopsRow.addView(t,lp);endstopLabels[i]=t;}
 temps=label("Firmware LED / filament / reply status",12,MUTED);add(tele,temps,6);
 monitorBtn=button(tele,"Start live telemetry",()->{if(TelemetryService.desired||monitoring)stopMonitor("user stopped");else requestMonitor();});
 monitorStatus=label("Read-only monitoring also supports recognized print/heat states. Background notification stops monitoring; remote movement requires verified idle.",12,MUTED);add(tele,monitorStatus,6);
 studio.buildDashboard(root);
 buildJogUI(pages[1]);
 studio.buildJobs(pages[2]);
 studio.buildThermal(pages[3]);
 studio.buildWorkshop(pages[5]);
 LinearLayout legacy=new LinearLayout(this);legacy.setOrientation(1);
 add(legacy,label("Background test: Connect while idle and note raw XYZ. Rotate the phone, then leave Printer Lab for 30–60 seconds. While physically beside the idle printer, move one axis a small amount with its touchscreen only if there is clear travel. Return to Printer Lab: do not reconnect; check updated XYZ. Export diagnostics. Enable notification permission and unrestricted battery usage if Android interrupts it. Stop monitoring before starting a print.",13,MUTED),8);
 LinearLayout homeCard=card(legacy,"Physical Home details");
 add(homeCard,label("With the printer idle, clear and in a dry 15–30°C room, use the printer touchscreen Home all axes. Wait until stopped: head right/high, plate rear. Exit Move and refresh READY. Capture this physical position; the raw numbers need not be zero.",14,FG),8);
 homeFrameBtn=button(homeCard,"Set Home as Zero • verify for up to 60s",()->requestHomeFrame());
 homeVerifySwitches=label("Switches: X unknown • Y unknown • Z unknown",13,MUTED);add(homeCard,homeVerifySwitches,6);

 homeFrameStatus=label("",13,ACCENT);add(homeCard,homeFrameStatus,6);
 clearHomeBtn=button(homeCard,"Clear home reference (after restart / change)",()->{invalidateHomeFrame("Cleared by user; physically home and recapture.");renderTelemetry();updateControls();});
 add(homeCard,label("After the touchscreen Home has fully stopped, tap Set Home as Zero and wait for HOME SAVED. The app reads every five seconds for up to 60 seconds, without sending movement. Do not touch the printer, re-home or leave the app during this check. If Home is not saved, read the reason. Only for the retained legacy tests: use the printer touchscreen to park head and plate near physical center, leave the nozzle high and clear, then exit the Move menu. Tap Verify center below. Normal Move printer controls do not require this.",14,FG),8);
 beginCenterBtn=button(homeCard,"Begin touchscreen positioning",()->beginCenterPositioning());
 verifyCenterBtn=button(homeCard,"Verify center / resume live telemetry",()->requestCenterVerify());
 centerStatus=label("",14,ACCENT);add(homeCard,centerStatus,8);
 buildZUI(legacy);
 LinearLayout oldContainer=card(legacy,"Prior four-direction test");
 add(oldContainer,label("v0.3.14 passed all four X/Y directions on your stock printer. The old guided test remains available for reference; repeating it is not required.",13,MUTED),6);
 LinearLayout yCard=new LinearLayout(this);yCard.setOrientation(1);yCard.setVisibility(xyAttempted&&motionPending&&XYTrialSequence.fromKind(pendingMotionKind)!=null?View.VISIBLE:View.GONE);
 button(oldContainer,"Show / hide previous test",()->yCard.setVisibility(yCard.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));add(oldContainer,yCard,8);
 xyChecklist=label("",14,FG);add(yCard,xyChecklist,8);
 add(yCard,label("Use physical Home reference above. Confirm safe idle and centered clearance before starting.",14,FG),8);
 add(yCard,label("3. Use the PRINTER Move screen, X and Y only, in small safe steps to bring printhead and build plate physically near center; leave Z high. App home-relative X (left from home) and Y (front from home) should each be near 75 mm. 40–110 mm is a flexible diagnostic band; you do not need an exact number. Both X and Y must have at least 40 mm real unobstructed clearance in BOTH directions. Stop if physical location and coordinates disagree. Keep live telemetry running; exit Move without moving and wait for READY.",14,FG),8);
 xyStepLabel=label("",15,FG);xyStepLabel.setTypeface(null,1);add(yCard,xyStepLabel,10);
 yTrialStatus=label("",14,ACCENT);add(yCard,yTrialStatus,10);
 add(yCard,label("4. Capture stationary center position. Both horizontal endstops must be clear. The app calculates a 10 mm target from the actual captured coordinate, not a fixed raw target.",14,FG),8);
 yPrepBtn=button(yCard,"Capture stationary center position",()->requestYPreparation());
 add(yCard,label("If the raw target is outside ±25 mm, the app blocks it because an unexpected relative interpretation could move too far. Earlier power-cycle workaround is retired: the real printer restored the original Home coordinates. Reposition safely, use a smaller step, or export; do not restart or reinstall to retry.",13,MUTED),8);
 add(yCard,label("5. Send the current step once. Nominal ~10 mm if coordinates are interpreted as observed. Stay beside switch, hands clear. If anything unexpected or continued movement occurs, switch OFF immediately; do not wait for app.",14,FG),8);
 yTrialBtn=button(yCard,"Send current movement test",()->{Protocol.Operation op=xyCurrent();if(op!=null)requestControl(op);else explainYBlocked("XY trial",yTrialBlockReason());});
 add(yCard,label("6. After fully stopped, record ACTUAL observation. Expected direction, healthy matching readback and clear endstops are needed for next step. Repeat capture and explicit send for each step. No automatic movement. After printer restart, connection loss or app backgrounding, recapture Home before another move.",14,FG),8);
 yRecoverBtn=button(yCard,"Record observed motion / recover controls",()->showHomeRecovery());
 add(yCard,label("7. After all four steps, or if a step fails or is blocked, export JSON. No need to leave this screen between tests.",14,FG),8);
 button(yCard,"Export X + Y diagnostics (JSON)",()->export());
 LinearLayout axisCard=card(legacy,"Manual XYZ mapping");
 add(axisCard,label("Read-only: compare stationary reported positions after one small movement at a time on the printer touchscreen. No movement commands sent.",13,MUTED),6);
 axisStatus=label("",14,FG);add(axisCard,axisStatus,8);axisResults=label("",13,MUTED);add(axisCard,axisResults,6);
 axisStart=button(axisCard,"Start / restart XYZ test",()->startAxisTest());axisCapture=button(axisCard,"Capture next position",()->requestAxisCapture());axisCancel=button(axisCard,"End XYZ test",()->{endAxisTest("Ended by user");updateControls();});
 LinearLayout ctrl=card(pages[3],"Chamber lighting");
 LinearLayout olderControls=card(legacy,"Earlier control and reference tests");
 controlStatus=label(motionPending?"Previous motion unconfirmed. Use recovery at the top if no motion occurred.":"Connect while idle. Lighting temporarily pauses live telemetry.",14,MUTED);add(ctrl,controlStatus,8);
 controlAvailability=label("",12,MUTED);add(ctrl,controlAvailability,4);
 lightOn=button(ctrl,"Chamber light on",()->requestControl(Protocol.Operation.LIGHT_ON));lightOff=button(ctrl,"Chamber light off",()->requestControl(Protocol.Operation.LIGHT_OFF));
 lightStatus=label("Firmware LED flag is not a physical light sensor.",12,MUTED);add(ctrl,lightStatus,5);
 lightObserveBtn=button(olderControls,"Record observed light state",()->observeLight());
 stockHomeBtn=button(olderControls,"Record touchscreen Home test",()->recordStockHome());
 homeAll=button(olderControls,"Remote home all axes (experimental)",()->requestControl(Protocol.Operation.HOME_ALL));homeXY=button(olderControls,"Remote home X and Y (experimental)",()->requestControl(Protocol.Operation.HOME_XY));
 observeBtn=button(ctrl,"Resolve motion / recover controls",()->showHomeRecovery());
 add(ctrl,label("Motion requests are experimental. Stay at the printer. Keep the power switch accessible. ACK does not prove motion stopped.",12,0xffffcf8a),8);
 add(ctrl,label("Bounded motion is on Move. Heating and fan controls are supervised experimental functions on this page; filament handling uses the touchscreen. Arbitrary G-code is not exposed.",13,MUTED),8);
 referenceBtn=button(olderControls,"Capture position reference",()->captureReference(null));
 referenceStatus=label("Saved references: "+references.length(),13,MUTED);add(olderControls,referenceStatus,4);
 LinearLayout video=card(pages[4],"Camera");preview=new ImageView(this);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setBackgroundColor(0xff080c10);LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(224));pp.topMargin=dp(10);video.addView(preview,pp);camStatus=label("Camera stopped. Enable Manual Mode on the printer if idle.",13,MUTED);add(video,camStatus,8);camBtn=button(video,"Start camera",()->{if(cameraOn)stopCamera("user");else startCamera();});
 studio.buildCamera(video);
 LinearLayout guide=card(legacy,"Guided compatibility test");testText=label("",14,FG);add(guide,testText,8);button(guide,"Start / restart guided test",()->{if(testActive)new TracedBuilder().setTitle("Restart guided test?").setMessage("This archives the current guided results and keeps the diagnostic event log.").setPositiveButton("Restart",(d,w)->beginTest()).setNegativeButton("Cancel",(d,w)->log("RESULT","restart test","","cancelled")).show();else beginTest();});
 testAction=button(guide,"Run current step",()->runTestAction());
 testPass=button(guide,"Confirm step passed",()->finishStep(true));testFail=button(guide,"Report a problem",()->finishStep(false));
 wizard.build(pages[6]);studio.buildTesting(pages[6]);
 LinearLayout diagnostic=card(pages[6],"Diagnostics");add(diagnostic,label("Button presses, dialog choices, UI state changes, warnings, network replies, background polling, lifecycle, rotation and test results. Pre-v0.3.20 retained logs archived; current rolling history up to 16 MiB. No camera images or known private identifiers.",13,MUTED),6);
 rawBtn=button(diagnostic,"Show raw replies",()->{rawExpanded=!rawExpanded;details.setVisibility(rawExpanded?View.VISIBLE:View.GONE);rawBtn.setText(rawExpanded?"Hide raw replies":"Show raw replies");log("STATE","raw replies","",rawExpanded?"expanded":"collapsed");});
 details=label("No responses yet.",12,FG);details.setTypeface(Typeface.MONOSPACE);details.setTextIsSelectable(true);details.setVisibility(View.GONE);add(diagnostic,details,8);
 button(diagnostic,"Export diagnostics",()->export());
 LinearLayout testing=card(pages[6],"Historical testing");
 add(testing,label("Prior movement trials retained below. Native G28 did not physically home on this firmware. Use the current acceptance checklist and switch-assisted return on Move.",13,MUTED),8);
 add(testing,label("Historical tests and their data remain available below. Earlier exports remain separate files.",12,MUTED),6);
 sectionToggle(testing,legacy,"previous test procedures");
 host.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){} public void onTextChanged(CharSequence s,int start,int before,int count){log("USER_ACTION","printer address edited","","address omitted");if(studio!=null)studio.targetChanged();invalidateHomeFrame("Target changed; recapture home.");if(xyStage>0||xyAttempted)stopXY("Printer address changed; export and do not continue this sequence.");endAxisTest("Target changed");validProbe=false;lightVerified=false;lightObservedCorrect=false;lastLightRequest="";lastLightObservation="Not recorded";homeObserved=false;stockHomeVerified=false;stockHomeObservation="Not tested";resumeHomeMonitor=false;localMonitorConfirmed=false;referenceResume=false;lastProbe="";stopMonitor("target edited");telemetry=null;lastUpdate=0;pollSuccess=0;temperatureHistory.resetTarget();log("STATE","temperature history","","target changed; graph reset");renderTelemetry();if(cameraOn)stopCamera("target edited");frames=0;updateControls();} public void afterTextChanged(android.text.Editable e){}});
 selectPage(0);updateControls();
 }
 void buildTemperatureHistory(LinearLayout panel){
  add(panel,label("Temperature history",15,FG),12);
  tempChart=new View(this){
   final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   void txt(Canvas c,String value,float x,float y,int color,Paint.Align a){p.setColor(color);p.setTextSize(dp(11));p.setTextAlign(a);p.setStyle(Paint.Style.FILL);c.drawText(value,x,y,p);}
   @Override protected void onDraw(Canvas c){
    super.onDraw(c);float w=getWidth(),h=getHeight(),l=dp(48),r=w-dp(14),t=dp(16),b=h-dp(28);if(r<=l||b<=t)return;
    java.util.List<TemperatureHistory.Sample> list=temperatureHistory.points();
    if(list.isEmpty()){txt(c,"Connect to collect temperatures",w/2,h/2,MUTED,Paint.Align.CENTER);return;}
    boolean f=unit==TemperatureDisplay.Unit.FAHRENHEIT;
    double min=Math.min(temperatureHistory.min(false),temperatureHistory.min(true)),max=Math.max(temperatureHistory.max(false),temperatureHistory.max(true));
    double pad=Math.max(1,(max-min)*0.1);min-=pad;max+=pad;double span=max-min;
    for(int i=0;i<=3;i++){float y=b-(b-t)*i/3;p.setColor(0xff354450);p.setStrokeWidth(dp(1));c.drawLine(l,y,r,y,p);double value=min+span*i/3;txt(c,String.format(Locale.US,"%.0f°%s",f?value*1.8+32:value,f?"F":"C"),l-dp(5),y+dp(4),MUTED,Paint.Align.RIGHT);}
    long oldest=list.get(0).timeMs,newest=list.get(list.size()-1).timeMs,dt=Math.max(1,newest-oldest);
    for(int j=0;j<2;j++){float px=0,py=0;boolean first=true;p.setColor(j==0?0xffffb36b:ACCENT);p.setStrokeWidth(dp(2));
     for(TemperatureHistory.Sample a:list){float x=list.size()==1?r:l+(r-l)*(a.timeMs-oldest)/dt,y=b-(float)((j==0?a.nozzle:a.bed)-min)*(b-t)/(float)span;if(!first)c.drawLine(px,py,x,y,p);else c.drawCircle(x,y,dp(2),p);px=x;py=y;first=false;}c.drawCircle(px,py,dp(3),p);
    }
    txt(c,"-"+Math.round((newest-oldest)/1000.0)+"s",l,h-dp(7),MUTED,Paint.Align.LEFT);txt(c,"Latest sample",r,h-dp(7),MUTED,Paint.Align.RIGHT);
   }
  };tempChart.setContentDescription("Read-only temperature history line chart for nozzle and bed");
  tempChart.setBackground(bg(0xff111b23,12));panel.addView(tempChart,new LinearLayout.LayoutParams(-1,dp(170)));
  LinearLayout legend=new LinearLayout(this);legend.setOrientation(0);legend.addView(label("● Nozzle",12,0xffffb36b));TextView bed=label("   ● Bed",12,ACCENT);legend.addView(bed);add(panel,legend,4);
  tempHistorySummary=label("No complete samples yet",12,MUTED);add(panel,tempHistorySummary,4);
  button(panel,"Clear temperature graph",()->{temperatureHistory.clear();log("USER_ACTION","clear temperature history","","graph cleared; diagnostics preserved");renderTemperatureHistory();});
 }
 void renderTemperatureHistory(){
  if(tempChart==null)return;
  if(validProbe&&temperatureHistory.add(lastUpdate,telemetry))log("RESULT","temperature history sample","","count="+temperatureHistory.points().size()+"; nozzleC="+telemetry.nozzle+"; bedC="+telemetry.bed);
  int n=temperatureHistory.points().size();
  tempHistorySummary.setText(n==0?"No complete samples yet":n+" samples • nozzle "+TemperatureDisplay.actual(String.valueOf(temperatureHistory.min(false)),unit==TemperatureDisplay.Unit.FAHRENHEIT)+" – "+TemperatureDisplay.actual(String.valueOf(temperatureHistory.max(false)),unit==TemperatureDisplay.Unit.FAHRENHEIT)+" • bed "+TemperatureDisplay.actual(String.valueOf(temperatureHistory.min(true)),unit==TemperatureDisplay.Unit.FAHRENHEIT)+" – "+TemperatureDisplay.actual(String.valueOf(temperatureHistory.max(true)),unit==TemperatureDisplay.Unit.FAHRENHEIT)+" • session only");
  tempChart.invalidate();
 }
 String target(){String s=host.getText().toString().trim();if(!Protocol.localIpv4(s)){status.setText("Enter a private IPv4 address such as 192.168.x.x.");log("ERROR","target","","invalid LAN IPv4");return null;}String prior=settings.getString("host","");if(!prior.equals(s)){settings.edit().putString("host",s).apply();invalidateHomeFrame("Target changed; recapture home.");if(xyStage>0||xyAttempted)stopXY("Printer address changed; export and do not continue this sequence.");endAxisTest("Target changed");validProbe=false;lightVerified=false;lightObservedCorrect=false;lastLightRequest="";lastLightObservation="Not recorded";homeObserved=false;stockHomeVerified=false;stockHomeObservation="Not tested";resumeHomeMonitor=false;localMonitorConfirmed=false;referenceResume=false;lastProbe="";telemetry=null;lastUpdate=0;pollSuccess=0;details.setText("Address changed. Connect again.");renderTelemetry();log("STATE","target","","valid target saved (address omitted)");}return s;}
 void renderTelemetry(){
  renderLightStatus();
  renderEndstops();
  renderHomeFrame();
  renderTemperatureHistory();
  if(jobEvidenceStatus!=null)jobEvidenceStatus.setText(telemetry==null||!validProbe?"Job evidence: unknown / stale":!telemetry.currentFileKnown?"Job evidence: unknown":telemetry.currentFileEmpty?"No file reported • "+(telemetry.idleByteCounter?"idle byte counter":"byte counter not idle"):"Printer reports a file • do not interrupt");
  if(telemetry==null){identity.setText("No printer snapshot yet");machineState.setText("—");updated.setText("No current data");nozzleMetric.setText("—");bedMetric.setText("—");position.setText("Raw printer X —   Y —   Z — mm");progress.setText("Print progress: —");temps.setText("Firmware LED / filament / reply status unavailable");bedWarning.setVisibility(View.GONE);details.setText("No current replies.");return;}
  identity.setText(telemetry.machine+"  •  "+telemetry.firmware+"\n"+telemetry.volume);
  machineState.setText(ControlPolicy.localPaused(telemetry)?"Local operation • read-only":telemetry.state+(telemetry.moveMode.equals("—")?"":"  ·  "+telemetry.moveMode));
  machineState.setTextColor("READY".equalsIgnoreCase(telemetry.state)?ACCENT:FG);
  nozzleMetric.setText(TemperatureDisplay.pair(telemetry.nozzle,telemetry.nozzleTarget,unit));bedMetric.setText(TemperatureDisplay.pair(telemetry.bed,telemetry.bedTarget,unit));
  bedWarning.setVisibility(telemetry.coldBed?View.VISIBLE:View.GONE);bedWarning.setText("Bed reports below "+(unit==TemperatureDisplay.Unit.CELSIUS?"5°C":unit==TemperatureDisplay.Unit.FAHRENHEIT?"41°F":"5°C / 41°F")+". Compare with an independent thermometer. Heating is unavailable.");
  position.setText("Raw printer X "+telemetry.x+"   Y "+telemetry.y+"   Z "+telemetry.z+" mm"+(AxisMapping.position(telemetry)==null?"\nUnreliable/missing coordinate sample — not physical travel.":""));
  progress.setText(ControlPolicy.localPaused(telemetry)?"Firmware reports PAUSED / PAUSED • no print file • telemetry can continue": "Print progress: "+telemetry.progress);
  temps.setText("Firmware LED flag: "+("1".equals(telemetry.led)?"1 (may be stale)":"0".equals(telemetry.led)?"0 (may be stale)":"Unknown")+"   •   "+telemetry.acknowledged+"/5 replies • Filament: "+telemetry.filament);
  details.setText(lastProbe);
  updated.setText((homeVerifyRunning&&validProbe?"Home verification sample":monitoring&&validProbe?"Live refresh":validProbe?"Snapshot (not live)":"Incomplete / last available snapshot")+"  ·  "+new SimpleDateFormat("HH:mm:ss",Locale.getDefault()).format(new Date(lastUpdate)));
 }
 void log(String category,String action,String cid,String message){DiagnosticLog.event(this,"activity",category,action,cid,message,testActive?testId:"",testActive?step:-1);}
 void toast(String message){log("NOTICE","toast","",message);Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
 @Override public boolean dispatchTouchEvent(MotionEvent event){if(event.getAction()==MotionEvent.ACTION_UP){View hit=disabledButton(getWindow().getDecorView(),(int)event.getRawX(),(int)event.getRawY());if(hit instanceof Button){log("USER_ACTION",((Button)hit).getText().toString(),"","disabled button tapped; not dispatched");
  Protocol.Operation op=null;Protocol.Operation[] directions={Protocol.Operation.HOME_JOG_X_LEFT,Protocol.Operation.HOME_JOG_X_RIGHT,Protocol.Operation.HOME_JOG_Y_BACK,Protocol.Operation.HOME_JOG_Y_FRONT};
  for(int i=0;i<jogButtons.length;i++)if(hit==jogButtons[i])op=directions[i];
  if(hit==repeatZDown)op=Protocol.Operation.HOME_JOG_Z_DOWN;if(hit==repeatZUp)op=Protocol.Operation.HOME_JOG_Z_UP;
  if(op!=null){String why=jogBlock(op,selectedJogAmount(op));toast(why.isEmpty()?"Wait for the current operation to finish.":why);}
 }}return super.dispatchTouchEvent(event);}
 View disabledButton(View v,int x,int y){if(!v.isShown())return null;android.graphics.Rect r=new android.graphics.Rect();if(!v.getGlobalVisibleRect(r)||!r.contains(x,y))return null;if(v instanceof Button&&!v.isEnabled())return v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=g.getChildCount()-1;i>=0;i--){View found=disabledButton(g.getChildAt(i),x,y);if(found!=null)return found;}}return null;}
 class TraceButton extends Button {
  TraceButton(){super(MainActivity.this);}
  String priorText="";
  @Override protected void onTextChanged(CharSequence text,int start,int before,int after){super.onTextChanged(text,start,before,after);if(priorText!=null&&!priorText.equals(text.toString())){if(!priorText.isEmpty())log("UI_STATE","button label","","from="+priorText+"; to="+text);priorText=text.toString();}}
  @Override public boolean performClick(){log("USER_ACTION",getText().toString(),"","pressed; enabled="+isEnabled());return super.performClick();}
  @Override public void setEnabled(boolean value){boolean changed=value!=isEnabled();super.setEnabled(value);if(changed&&getText()!=null&&getText().length()>0)log("UI_STATE",getText().toString(),"","enabled="+value);}
 }
 class TraceLabel extends TextView {
  String tag;
  @Override public void setVisibility(int v){boolean changed=getVisibility()!=v;super.setVisibility(v);if(tag!=null&&changed)log("UI_STATE",tag,"","visibility="+v);}
  TraceLabel(){super(MainActivity.this);}
  @Override protected void onTextChanged(CharSequence text,int start,int before,int after){super.onTextChanged(text,start,before,after);if(tag!=null){String v=text.toString();if(!v.equals(previous)&&this!=details){previous=v;String lower=v.toLowerCase(Locale.US);log(lower.contains("refused")||lower.contains("failed")||lower.contains("warning")||lower.contains("expired")||lower.contains("blocked")?"WARNING":"UI_STATE",tag,"",v);}}}
  String previous="";
 }
 final java.util.WeakHashMap<AlertDialog,String> dialogNames=new java.util.WeakHashMap<>();
 class TracedBuilder extends AlertDialog.Builder {
  String title="Dialog";
  TracedBuilder(){super(MainActivity.this);}
  @Override public AlertDialog.Builder setTitle(CharSequence t){title=t.toString();return super.setTitle(t);}
  @Override public AlertDialog.Builder setMessage(CharSequence m){log("DIALOG_CONTENT",title,"",m.toString());return super.setMessage(m);}
  DialogInterface.OnClickListener wrap(CharSequence label,DialogInterface.OnClickListener listener){return (d,w)->{log("USER_ACTION",title,"","selected "+label+"; index="+w);if(listener!=null)listener.onClick(d,w);};}
  @Override public AlertDialog.Builder setPositiveButton(CharSequence label,DialogInterface.OnClickListener listener){return super.setPositiveButton(label,wrap(label,listener));}
  @Override public AlertDialog.Builder setNegativeButton(CharSequence label,DialogInterface.OnClickListener listener){return super.setNegativeButton(label,wrap(label,listener));}
  @Override public AlertDialog.Builder setNeutralButton(CharSequence label,DialogInterface.OnClickListener listener){return super.setNeutralButton(label,wrap(label,listener));}
  @Override public AlertDialog.Builder setItems(CharSequence[] items,DialogInterface.OnClickListener listener){return super.setItems(items,(d,w)->{log("USER_ACTION",title,"","selected "+items[w]);if(listener!=null)listener.onClick(d,w);});}
  @Override public AlertDialog.Builder setSingleChoiceItems(CharSequence[] items,int checked,DialogInterface.OnClickListener listener){return super.setSingleChoiceItems(items,checked,listener==null?null:(d,w)->{log("USER_ACTION",title,"","selected "+items[w]);listener.onClick(d,w);});}
  @Override public AlertDialog create(){AlertDialog d=super.create();dialogNames.put(d,title);return d;}
  @Override public AlertDialog show(){AlertDialog d=create();showTracked(d);return d;}
 }
 void showTracked(AlertDialog d){
  d.show();final String name=dialogNames.containsKey(d)?dialogNames.get(d):"Dialog";log("DIALOG","shown","",name);
  for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){Button b=d.getButton(which);if(b!=null)b.setOnTouchListener((v,e)->{if(e.getAction()==MotionEvent.ACTION_UP)log("USER_ACTION","dialog button","","pressed "+b.getText()+"; enabled="+b.isEnabled());return false;});}
  ListView list=d.getListView();if(list!=null)list.setOnTouchListener((v,e)->{if(e.getAction()==MotionEvent.ACTION_UP){int i=list.pointToPosition((int)e.getX(),(int)e.getY());if(i>=0)log("USER_ACTION","dialog list","","index="+i+"; "+String.valueOf(list.getItemAtPosition(i)));}return false;});
  d.setOnDismissListener(x->log("DIALOG","dismissed","",name));d.setOnKeyListener((x,key,e)->{if(key==KeyEvent.KEYCODE_BACK&&e.getAction()==KeyEvent.ACTION_UP)log("USER_ACTION","dialog back","","pressed");return false;});
 }
 void renderEndstops(){
  StringBuilder report=new StringBuilder("Switches: ");
  for(int i=0;i<3;i++){
   int value=validProbe&&telemetry!=null&&telemetry.complete?Protocol.axisEndstopValue(telemetry,endstopAxes[i]):-1;
   String state=EndstopReport.state(value);if(i>0)report.append(" • ");report.append(endstopAxes[i]).append(" ").append(state);
   if(endstopLabels[i]!=null){endstopLabels[i].setText(endstopAxes[i]+"\n"+state);endstopLabels[i].setTextColor(value==1?0xffffcf8a:value==0?ACCENT:MUTED);}
  }
  if(homeVerifySwitches!=null)homeVerifySwitches.setText(report.toString());
 }
 void renderHomeVerification(){
  if(homeVerifyProgress==null)return;
  if(homeVerifyRunning){long seconds=Math.max(0,(homeVerifyDeadline-SystemClock.elapsedRealtime()+999)/1000);
   homeVerifyProgress.setText((homeVerifyCancelled?"CANCELLING":seconds>0?"VERIFYING HOME • "+seconds+"s remaining":"WINDOW EXPIRED • finishing read-only check")+"\nSamples: "+homeVerifyAttempts+" • qualifying: "+homeVerifyConsecutive+"/2\n"+homeVerifyDetail+"\nKeep printer stationary. No motion sent.");
   homeVerifyProgress.setTextColor(0xffffcf8a);
  }else{homeVerifyProgress.setText("Home verification: "+homeVerifyOutcome);homeVerifyProgress.setTextColor(homeFrame!=null?ACCENT:MUTED);}
  if(homeVerifyCancel!=null){homeVerifyCancel.setVisibility(homeVerifyRunning?View.VISIBLE:View.GONE);homeVerifyCancel.setEnabled(homeVerifyRunning&&!homeVerifyCancelled&&foreground);}
 }
 void renderHomeFrame(){
  renderHomeVerification();
  if(referenceLive!=null)referenceLive.setText(homeFrame==null?"Home reference: not verified • "+homeFrameMessage:"Home reference: retained • "+(referenceTracker==null?"waiting":referenceTracker.state())+"\n"+centerMessage+"\nReported coordinates only; physical drift/steps lost cannot be detected.");
  if(homeRelativeText!=null)homeRelativeText.setText(homeFrame==null?"Home-relative XYZ — not set":!validProbe?"Home-relative XYZ — snapshot unavailable":"Home-relative (X left, Y front, Z down from physical home)\n"+homeFrame.display(telemetry));
  if(homeFrameStatus!=null)homeFrameStatus.setText(homeFrame==null?homeFrameMessage:"HOME SAVED (software-only): "+homeFrame.rawText()+"\n"+(homeFrame.allHomeFlagsActive?"All home switches reported active.":"X/Y home switch flags were clear or inconsistent; physical Home confirmed. Movement remains subject to position and switch validation.")+"\n"+(centerPositioning?"Approximate center: "+homeFrame.centerRawHint()+"\nLive position continues when available; verify with printer screen.":"Current: "+(validProbe?homeFrame.display(telemetry):"unavailable")));
  if(centerStatus!=null)centerStatus.setText(homeFrame==null?"Step 1: "+homeFrameMessage:centerPositioning?"Position: "+centerMessage:centerEvidence==null?"Position: "+centerMessage:"POSITION VERIFIED • "+homeFrame.display(centerEvidence)+"\nSelect a movement below.");
 }
 void updateControls(){if(probe==null||monitorBtn==null)return;
 renderHomeFrame();updateJogUI();if(homeFrameBtn!=null){homeFrameBtn.setEnabled(foreground&&!busy&&!controlDialog&&!motionPending);clearHomeBtn.setEnabled(foreground&&!busy&&!controlDialog&&!motionPending&&homeFrame!=null);}

 if(beginCenterBtn!=null){boolean can=foreground&&!busy&&!controlDialog&&!motionPending&&homeFrame!=null&&axisStep<0;beginCenterBtn.setEnabled(can&&!centerPositioning);verifyCenterBtn.setEnabled(can);verifyCenterBtn.setText(busy?"Wait for read-only verification…":"Verify center / resume live telemetry");}
 if(monitoring||cameraOn||busy||centerPositioning)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
 probe.setEnabled(ControlPolicy.canRefresh(foreground,busy,controlDialog,monitoring));
 discover.setEnabled(!studioHeld()&&!busy&&!monitoring&&!controlDialog&&!motionPending);host.setEnabled(!studioHeld()&&!busy&&!monitoring&&!controlDialog&&!motionPending);
 monitorBtn.setEnabled(!homeVerifyRunning&&!controlDialog&&(TelemetryService.desired||monitoring||(!centerPositioning&&foreground&&!busy&&!controlDialog&&!motionPending&&validProbe&&StudioPolicy.viewPermitted(telemetry))));
 monitorBtn.setText(TelemetryService.desired||monitoring?"Stop live telemetry":"Start live telemetry");
 boolean allow=controlAllowed(),recover=ControlPolicy.canRecover(foreground,busy,controlDialog,motionPending,monitoring);
 if(lightOn!=null){lightOn.setEnabled(allow);lightOff.setEnabled(allow);boolean allowHome=!centerPositioning&&!jogFault&&(xyStopped||xyCurrent()==null)&&axisStep<0&&ControlPolicy.canHome(foreground,busy,controlDialog,motionPending,validProbe,telemetry,stockHomeVerified);homeAll.setEnabled(allowHome);homeXY.setEnabled(allowHome);stockHomeBtn.setEnabled(allow);stockHomeBtn.setText("Record touchscreen Home test"+(stockHomeVerified?" • passed":""));
 observeBtn.setVisibility(motionPending?View.VISIBLE:View.GONE);observeBtn.setEnabled(recover);
 recoverBtn.setVisibility(motionPending?View.VISIBLE:View.GONE);recoverBtn.setEnabled(recover);recoveryBanner.setVisibility(motionPending?View.VISIBLE:View.GONE);recoveryBanner.setText(busy?"Motion status check in progress. Inspect printer in person.":"Printer connected if status is valid. Motion is unconfirmed: resolve the physical outcome to restore controls. No need to reconnect.");
 if(yTrialBtn!=null){
  // Keep these informational click targets available; their handlers explain
  // refusals without arming or sending any operation.
  yPrepBtn.setEnabled(foreground&&!controlDialog);yTrialBtn.setEnabled(foreground&&!controlDialog);yRecoverBtn.setVisibility(motionPending?View.VISIBLE:View.GONE);yRecoverBtn.setEnabled(recover);
  Protocol.Operation next=xyCurrent();
  StringBuilder list=new StringBuilder();
  for(int i=0;i<XYTrialSequence.STEPS.length;i++){
   Protocol.Operation op=XYTrialSequence.STEPS[i];
   list.append(i<xyStage?"✓ ":i==xyStage&&!xyStopped?"→ ":"○ ").append(i+1).append(". ").append(op.title).append(i==xyStage&&xyStopped?" — stopped":"").append("\n");
  }
  xyChecklist.setText(list.toString().trim());
  xyStepLabel.setText(xyStopped?"Sequence stopped — export diagnostics":next==null?"All four steps completed — export diagnostics":"Step "+(xyStage+1)+" of 4: "+next.title+"\nNear physical center (X/Y home-relative 40–110 mm); nominal target "+(xyPlan==null?"capture first":xyPlan.command)+".");
  yTrialBtn.setText(next==null?"No further movement":"Send once: "+next.title);
  String prepWhy=yPrepBlockReason(),sendWhy=yTrialBlockReason();
  yTrialStatus.setText(xyStopped?xyStopReason:next==null?"4 of 4 physical/readback checks recorded.":xyAttempted?"A command is already armed/attempted. Record actual outcome when fully stopped; do not repeat.":!freshYReference()?"Capture: "+(prepWhy.isEmpty()?"Ready — confirm clearance and capture.":prepWhy)+"\n"+yPrepOutcome+" • reported XYZ "+(telemetry==null?"—":telemetry.x+" / "+telemetry.y+" / "+telemetry.z)+" mm; endstops "+(telemetry==null?"—":telemetry.endstops)+".":"Captured X "+yTrialReference.x+" / Y "+yTrialReference.y+" / Z "+yTrialReference.z+" mm. "+(sendWhy.isEmpty()?"READY; test once.":sendWhy));

 }

 referenceBtn.setEnabled(axisStep<0&&foreground&&!busy&&!motionPending&&!controlDialog&&validProbe&&ControlPolicy.monitorSnapshot(telemetry,true)&&Protocol.localIpv4(host.getText().toString().trim()));
 lightObserveBtn.setVisibility(lastLightRequest.isEmpty()?View.GONE:View.VISIBLE);lightObserveBtn.setEnabled(!busy&&!controlDialog&&!lastLightRequest.isEmpty());
 String why=centerPositioning?"Touchscreen positioning in progress; Home saved; verify center before remote control.":axisStep>=0?"XYZ mapping in progress; remote controls locked until the test ends.":motionPending?"Motion outcome pending; read-only refresh and recovery available.":controlDialog?"Awaiting your confirmation.":busy?"One network operation is in progress.":!validProbe?"Connect / refresh for a valid status.":ControlPolicy.localPaused(telemetry)?"Printer reports PAUSED; read-only monitoring and stationary references available. Remote controls require READY.":telemetry==null||!Protocol.supported(telemetry)||!Protocol.ready(telemetry)?"Controls require supported model, READY, and both heater targets OFF.":monitoring?"Controls ready; telemetry pauses only during the operation.":"Controls ready.";
 controlAvailability.setText(why);
 String state="busy="+busy+"; monitoring="+monitoring+"; pendingHome="+motionPending+"; validProbe="+validProbe+"; dialog="+controlDialog+"; foreground="+foreground+"; mutateEnabled="+allow+"; recoverEnabled="+recover+"; refreshEnabled="+probe.isEnabled()+"; stockHomeVerified="+stockHomeVerified+"; "+why;
 if(!state.equals(lastAvailability)){lastAvailability=state;log("STATE","control availability","",state);}
 }updateAxisTest();updateTest();if(studio!=null)studio.refresh();if(wizard!=null)wizard.refresh();}
 void setBusy(boolean v){busy=v;updateControls();}
 void discover(){if(busy||monitoring||controlDialog)return;setBusy(true);String cid=UUID.randomUUID().toString();status.setText("Searching Wi-Fi for Flashforge printers…");log("REQUEST","discover",cid,"legacy multicast and optional alternate Wi-Fi probe");jobs.execute(()->{WifiManager.MulticastLock lock=null;try{
  WifiManager wm=(WifiManager)getApplicationContext().getSystemService(Context.WIFI_SERVICE);if(wm!=null){lock=wm.createMulticastLock("PrinterLabDiscovery");lock.setReferenceCounted(false);lock.acquire();log("STATE","discover",cid,"Wi-Fi multicast lock acquired");}
  InetAddress local=null;NetworkInterface iface=null;ConnectivityManager cm=(ConnectivityManager)getSystemService(Context.CONNECTIVITY_SERVICE);
  if(cm!=null)for(Network net:cm.getAllNetworks()){NetworkCapabilities cap=cm.getNetworkCapabilities(net);LinkProperties lp=cm.getLinkProperties(net);if(cap!=null&&cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&lp!=null){for(LinkAddress la:lp.getLinkAddresses())if(la.getAddress() instanceof Inet4Address&&Protocol.localIpv4(la.getAddress().getHostAddress())){local=la.getAddress();iface=NetworkInterface.getByName(lp.getInterfaceName());break;}if(local!=null)break;}}
  List<String> list=Protocol.discover(local,iface,(kind,cmd,msg)->log(kind,cmd,cid,msg));log("RESULT","discover",cid,"found "+list.size()+" valid responses");
  main.post(()->{if(isDestroyed())return;setBusy(false);foundDiscovery=!list.isEmpty();if(list.isEmpty()){status.setText("No discovery reply. Your saved IP can still work: tap Connect / refresh.");return;}if(!foreground){status.setText("Found "+list.size()+" printer(s). Tap Discover again to select.");return;}String[] ips=list.toArray(new String[0]);new TracedBuilder().setTitle("Choose a printer").setItems(ips,(d,i)->{if(!host.getText().toString().trim().equals(ips[i]))host.setText(ips[i]);target();status.setText("Printer selected. Tap Connect / refresh.");log("USER_ACTION","select discovery",cid,"target selected");updateControls();}).setNegativeButton("Cancel",(d,w)->log("RESULT","select discovery",cid,"cancelled")).show();status.setText("Found "+list.size()+" printer(s).");});
 }catch(Exception e){log("ERROR","discover",cid,android.util.Log.getStackTraceString(e));main.post(()->{if(isDestroyed())return;setBusy(false);status.setText("Discovery failed. Use the saved or manual IP.");});}finally{if(lock!=null&&lock.isHeld())lock.release();}});}
 void requestMonitor(){
 if(centerPositioning||!foreground||busy||controlDialog||motionPending||!validProbe||monitoring||!StudioPolicy.viewPermitted(telemetry))return;
 final long epoch=authorizationEpoch;controlDialog=true;updateControls();
 AlertDialog d=new TracedBuilder().setTitle("Start live telemetry?")
 .setMessage("Read-only status sessions open and release during idle, known local Move, heating and recognized print states. FlashPrint must be disconnected. No motion or heat is sent. Background telemetry is not a safety system. Stop monitoring from the app or notification.")
 .setPositiveButton("Start read-only monitoring",(dd,w)->{controlDialog=false;updateControls();if(epoch!=authorizationEpoch||!foreground||busy||motionPending||!validProbe||!StudioPolicy.viewPermitted(telemetry))return;localMonitorConfirmed=true;monitoring=true;pollSuccess=0;startBackground();log("STATE","monitor","","read-only monitoring started");monitorStatus.setText("Monitoring • refreshing now");updateControls();runProbe(true);})
 .setNegativeButton("Cancel",(dd,w)->cancelMonitorStart()).create();
 d.setOnCancelListener(dd->cancelMonitorStart());showTracked(d);}
 void cancelMonitorStart(){controlDialog=false;log("RESULT","monitor","","start cancelled");updateControls();}
 void stopMonitor(String reason){boolean temporary=reason.startsWith("paused");boolean wanted=TelemetryService.desired;if(!temporary&&!reason.startsWith("state/job check"))TelemetryService.disable(this,reason);if(reason.startsWith("state/job check")){TelemetryService.hold(this,reason);validProbe=false;}if(!monitoring&&!wanted)return;monitoring=false;main.removeCallbacks(pollTick);if(!reason.startsWith("paused")&&homeFrame!=null){suspendReference("Monitoring stopped/held: "+reason+"; fresh stationary readings required.");}if(reason.startsWith("state/job check")||reason.equals("incomplete reply or release")||reason.equals("connection failed")){invalidateYReference("Monitoring lost idle evidence; capture again");endAxisTest("Monitoring lost idle evidence; reconnect and restart");}log("RESULT","monitor","","stopped: "+reason+"; successful refreshes="+pollSuccess);monitorStatus.setText((reason.startsWith("paused")?"Polling temporarily suspended • ":"Stopped • ")+reason);renderTelemetry();updateControls();}
 void startBackground(){String ip=settings.getString("host","");if(!Protocol.localIpv4(ip)||!foreground)return;TelemetryService.enable(this,ip);if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED&&!settings.getBoolean("notificationAsked0317",false)){settings.edit().putBoolean("notificationAsked0317",true).apply();main.postDelayed(()->{if(foreground&&!isDestroyed()&&!controlDialog&&homeFrame==null&&!motionPending){log("STATE","notification permission","","request");requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},17);}},1000);}}
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==17)log("STATE","notification permission","","granted="+(results.length>0&&results[0]==0));}
 void pollRetry(String reason){if(studio!=null)studio.resetArm();validProbe=false;if(referenceTracker!=null){referenceTracker.missing(SystemClock.elapsedRealtime(),reason);syncReferenceState(null,"poll interruption");}monitorFailures++;int delay=MonitorPolicy.retryDelay(monitorFailures);monitorStatus.setText("Connection interrupted • retry in "+delay/1000+"s • last XYZ may be stale");log("WARNING","monitor retry","","reason="+reason+"; delayMs="+delay);if(monitoring&&foreground&&TelemetryService.desired){main.removeCallbacks(pollTick);main.postDelayed(pollTick,delay);} }
 void resumePositionPolling(){if(foreground&&!busy&&!motionPending&&TelemetryService.desired&&!TelemetryService.held&&MonitorPolicy.permitted(telemetry)){localMonitorConfirmed=true;monitoring=true;main.removeCallbacks(pollTick);main.postDelayed(pollTick,1500);monitorStatus.setText("Live XYZ • touchscreen positioning; remote movement locked");}}
 void runProbe(boolean poll){if(busy||!foreground||controlDialog||(poll&&motionPending)||(!poll&&monitoring)||(poll&&!monitoring))return;String ip=target();if(ip==null){if(poll)stopMonitor("invalid address");return;}setBusy(true);
 String id=UUID.randomUUID().toString();status.setText(poll?"Refreshing printer…":"Connecting to TCP 8899…");log("REQUEST",poll?"poll":"probe",id,"read-only suite");
 jobs.execute(()->{try{Map<String,String> map=Protocol.probe(ip,Protocol.PORT,(kind,cmd,msg)->log(kind,cmd,id,msg));Telemetry data=new Telemetry(map);StringBuilder sb=new StringBuilder();for(Map.Entry<String,String> e:map.entrySet())sb.append(e.getKey()).append("\n").append(e.getValue()).append("\n\n");String body=sb.toString();TelemetryService.publish(ip,map);log(data.complete?"RESULT":"ERROR",poll?"poll":"probe",id,data.summary());
 main.post(()->{if(isDestroyed())return;telemetry=data;lastProbe=body;lastUpdate=System.currentTimeMillis();validProbe=data.complete;
 if(poll&&monitoring&&data.complete)pollSuccess++;
 if(!poll&&foreground&&!motionPending&&!centerPositioning&&StudioPolicy.viewPermitted(data)){localMonitorConfirmed=true;monitoring=true;monitorFailures=0;startBackground();TelemetryService.publish(ip,map);log("STATE","auto monitor",id,"Connect succeeded; recognized status, continuing read-only monitoring");}
 if(data.complete)monitorFailures=0;
 if(referenceTracker!=null){referenceTracker.observe(data,SystemClock.elapsedRealtime());syncReferenceState(data,"foreground read-only");}if(wizard!=null)wizard.sample(data);
 if(yTrialReference!=null&&(xyPlan==null||!xyPlan.validFor(xyCurrent(),data,true)))invalidateYReference("Position or idle evidence changed after capture; capture again");
 setBusy(false);status.setText(data.complete?"Connected • 5/5 queries and release acknowledged":"Incomplete response • "+data.acknowledged+"/5 queries; release "+(data.released?"OK":"not confirmed"));
 if(monitoring&&foreground){if(!data.complete)pollRetry("incomplete reply or release");else if(!StudioPolicy.viewPermitted(data))stopMonitor("state/job check: "+data.state+"; "+(data.currentFileKnown?(data.currentFileEmpty?"no file":"file reported"):"file status unknown")+"; zero-byte="+data.idleByteCounter);else{boolean paused=ControlPolicy.localPaused(data);int delay=paused?8000:5000;monitorStatus.setText("Monitoring • "+(paused?"local operation":data.state)+" • "+pollSuccess+" successful refreshes • next in "+(delay/1000)+"s"+(paused?" • read-only":""));log("STATE","monitor scheduling",id,"state="+data.state+"; localNoJob="+localMonitorConfirmed+"; delayMs="+delay+"; remote controls require READY");main.postDelayed(pollTick,delay);}}renderTelemetry();updateControls();});
 }catch(Exception e){log("ERROR",poll?"poll":"probe",id,android.util.Log.getStackTraceString(e));main.post(()->{if(isDestroyed())return;validProbe=false;if(referenceTracker!=null){referenceTracker.missing(SystemClock.elapsedRealtime(),"Connection failed; waiting for fresh readings.");syncReferenceState(null,"connection failed");}setBusy(false);status.setText("Connection failed: "+Protocol.redacted(String.valueOf(e.getMessage())));if(poll)pollRetry("connection failed");renderTelemetry();updateControls();});}});}
 String unitLabel(){return unit==TemperatureDisplay.Unit.BOTH?"°C + °F":unit==TemperatureDisplay.Unit.FAHRENHEIT?"°F":"°C";}
 void chooseUnit(){String[] values={"Celsius (°C)","Fahrenheit (°F)","Both"};new TracedBuilder().setTitle("Temperature display").setSingleChoiceItems(values,unit.ordinal(),(d,i)->{unit=TemperatureDisplay.Unit.values()[i];unitChanged=true;settings.edit().putString("temperatureUnit",unit.name()).apply();unitBtn.setText("Temperature units: "+unitLabel());log("RESULT","temperature units","",unit.name()+"; internal protocol remains Celsius");renderTelemetry();updateTest();d.dismiss();}).setNegativeButton("Cancel",null).show();}
 void renderLightStatus(){if(lightStatus==null)return;String flag=telemetry==null?"unknown":telemetry.led;lightStatus.setText("Firmware LED flag: "+flag+" (may be stale)"+(lastLightRequest.isEmpty()?"":"\nLast acknowledged request: "+lastLightRequest+"\nObserved light: "+lastLightObservation));}
 void observeLight(){if(lastLightRequest.isEmpty()||busy)return;new TracedBuilder().setTitle("What do you actually see?").setItems(new String[]{"Light is ON","Light is OFF","Not sure"},(d,i)->{lastLightObservation=new String[]{"ON","OFF","UNKNOWN"}[i];lightObservedCorrect=lastLightRequest.equals(lastLightObservation);log("TEST_RESULT","physical light observation","","requested="+lastLightRequest+"; observed="+lastLightObservation+"; matches="+lightObservedCorrect+"; firmware flag="+(telemetry==null?"unknown":telemetry.led));renderLightStatus();updateTest();}).setNegativeButton("Cancel",null).show();}
 boolean controlAllowed(){return !studioHeld()&&!centerPositioning&&axisStep<0&&ControlPolicy.canOperate(foreground,busy,controlDialog,motionPending,validProbe,telemetry);}
 void resumeAfterControl(boolean wasMonitoring,long epoch,String reason){
  if(!wasMonitoring||centerPositioning||!TelemetryService.desired||TelemetryService.held)return;
  if(epoch!=authorizationEpoch||!foreground||busy||controlDialog||motionPending){log("STATE","monitor auto resume","","not resumed: "+reason+"; "+lastAvailability);return;}
  if(!validProbe||telemetry==null||!telemetry.complete){monitoring=true;pollRetry("control finished; fresh status needed");updateControls();return;}
  if(!StudioPolicy.viewPermitted(telemetry)){stopMonitor("state/job check: "+telemetry.state);return;}
  if(!TelemetryService.desired||TelemetryService.held)return;monitoring=true;main.removeCallbacks(pollTick);main.postDelayed(pollTick,2500);monitorStatus.setText("Monitoring resumed • next refresh shortly");log("STATE","monitor auto resume","",reason+"; count preserved="+pollSuccess);renderTelemetry();updateControls();
 }
 static boolean isXMotionKind(String kind){return "X_TRIAL".equals(kind)||"X_RETURN".equals(kind);}
 static boolean isGuidedMotionKind(String kind){return isXMotionKind(kind)||"Y_TRIAL".equals(kind)||XYTrialSequence.fromKind(kind)!=null;}
 double[] localLeftCoordinates(){for(int i=references.length()-1;i>=0;i--){JSONObject r=references.optJSONObject(i);if(r==null||!Protocol.PRIOR_LEFT_OK.equals(r.optString("label")))continue;try{return new double[]{Double.parseDouble(r.getString("x")),Double.parseDouble(r.getString("y")),Double.parseDouble(r.getString("z"))};}catch(Exception e){return new double[0];}}return null;}
 double[] priorLeftCoordinates(){return Protocol.returnBaseline(previousXTrialUsed,previousXTrialOutcome,localLeftCoordinates());}
 boolean priorLeftVerified(){return priorLeftCoordinates()!=null;}
 String priorLeftSource(){return !priorLeftVerified()?"UNAVAILABLE_OR_CONFLICT":previousXTrialUsed?"LOCAL_V038_OBSERVATION":"VERIFIED_V038_DIAGNOSTIC_EXPORT";}
 boolean matchesPriorLeft(Telemetry t){return Protocol.xTrialMatchCoordinates(t,priorLeftCoordinates());}
 Protocol.Operation xyCurrent(){return XYTrialSequence.at(xyStage);}
 void suspendReference(String why){
  if(referenceTracker!=null){referenceTracker.suspend(why);syncReferenceState(null,"suspend");}
  else if(homeFrame!=null){centerEvidence=null;centerMessage=why;}
 }
 void syncReferenceState(Telemetry data,String event){
  if(referenceTracker==null||homeFrame==null)return;
  ReferenceContinuity.State state=referenceTracker.state();String why=referenceTracker.reason();
  if(state==ReferenceContinuity.State.LOST){invalidateHomeFrame(why);return;}
  boolean ready=state==ReferenceContinuity.State.READY&&data!=null&&data.complete&&foreground&&!centerPositioning;
  boolean changed=(centerEvidence==null)!=(!ready)||!why.equals(centerMessage);
  centerEvidence=ready?data:null;centerMessage=why;
  if(changed)log("REFERENCE",event,"",state+"; "+why+"; "+(data==null?"no sample":data.summary()));
 }
 void invalidateHomeFrame(String reason){
  if(homeFrame!=null){log("STATE","home frame invalidated","",reason);homeVerifyOutcome="Reference cleared. "+reason;}
  if(referenceTracker!=null){referenceTracker.lost(reason);if(TelemetryService.reference==referenceTracker)TelemetryService.reference=null;referenceTracker=null;}assistReferenceValid=false;homeFrame=null;homeFrameMessage=reason;centerPositioning=false;centerEvidence=null;centerMessage="Home required.";invalidateYReference(reason);renderHomeFrame();
 }
 String homeFrameBlock(){
  if(studioHeld())return "Studio operation hold: verify physically stopped/cool in Testing.";
  if(!foreground||controlDialog||busy)return "Wait for current operation / confirmation.";
  if(motionPending||xyAttempted&&!xyStopped)return "Unresolved motion — recover first.";
  if(jogFault&&!profileLegacyRecoveryEligible())return "Unresolved motion fault — export diagnostics.";
  if(axisStep>=0)return "End Manual XYZ mapping first.";
  if(!validProbe||!XYTrialSequence.homeSessionSafe(telemetry)||!XYTrialSequence.idle(telemetry,false))return "Wait for a complete idle READY reading with valid XYZ; exit the printer touchscreen Move menu before capturing Home.";
  return "";
 }
 void requestHomeFrame(){requestHomeFrame(false);}
 void requestHomeFrame(boolean strict){
  String why=homeFrameBlock();if(!why.isEmpty()){toast(why);log("STATE","home frame blocked","",why);return;}
  final long epoch=authorizationEpoch;final boolean wasMonitoring=monitoring;controlDialog=true;if(wasMonitoring)stopMonitor("paused for home-frame read-only confirmation");updateControls();
  AlertDialog d=new TracedBuilder().setTitle(strict?"Capture switch-verified Home?":"Set physical Home as Zero?")
   .setMessage("Confirm you just homed this SAME printer using its touchscreen: head right/high, plate rear, all motion stopped. A network G28 acknowledgement does not count as physical Home. No print or heater targets; assembled, dry, room independently measured 15–30°C. Stay stationary and in the app until HOME SAVED (up to 60 s). This verifies two stationary READY samples with "+(strict?"ALL THREE Home switches ACTIVE":"active Z Home and known X/Y switches")+"; no motion or reset is sent. Cancel if unsure or anything changes.")
   .setPositiveButton("Physically homed — capture",(dd,w)->{controlDialog=false;updateControls();if(epoch==authorizationEpoch&&homeFrameBlock().isEmpty())captureHomeFrame(wasMonitoring,epoch,false,strict);else resumeAfterControl(wasMonitoring,epoch,"Home capture cancelled");})
   .setNegativeButton("Cancel",(dd,w)->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"Home capture cancelled");}).create();
  d.setOnCancelListener(dd->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"Home capture cancelled");});showTracked(d);
 }
 void captureHomeFrame(boolean wasMonitoring,long epoch){captureHomeFrame(wasMonitoring,epoch,false);}
 void captureHomeFrame(boolean wasMonitoring,long epoch,boolean remote){captureHomeFrame(wasMonitoring,epoch,remote,remote);}
 void captureHomeFrame(boolean wasMonitoring,long epoch,boolean remote,boolean strict){
  String ip=target();if(ip==null||(remote?!ControlPolicy.canRecover(foreground,busy,controlDialog,motionPending,monitoring)||!profileHomeHealthy||!"PROFILE_HOME_ALL".equals(pendingMotionKind):!homeFrameBlock().isEmpty())){resumeAfterControl(wasMonitoring,epoch,"Home verification did not start");return;}
  if(!remote)profileLegacyRecoveryArmed=profileLegacyRecoveryEligible();
  invalidateHomeFrame("Verifying physically observed Home…");
  homeVerifyRunning=true;homeVerifyCancelled=false;homeVerifyAttempts=0;homeVerifyConsecutive=0;
  homeVerifyOutcome="In progress";homeVerifyDetail="Reading first stationary Home sample…";
  final long started=SystemClock.elapsedRealtime();homeVerifyDeadline=started+HomeVerification.WINDOW_MS;
  setBusy(true);main.removeCallbacks(homeVerifyClock);main.post(homeVerifyClock);
  String cid=UUID.randomUUID().toString();
  log("REQUEST","home verification",cid,"Operator confirmed physical Home; requireAll="+strict+"; bounded "+HomeVerification.WINDOW_MS+"ms read-only window; interval="+HomeVerification.INTERVAL_MS+"ms; no G92 or motion");
  jobs.execute(()->{
   HomeVerification.Window window=new HomeVerification.Window(strict);HomeVerification.Result decision=null;
   Map<String,String> latestMap=null;Telemetry latestData=null;int reads=0;String refusal="";boolean failure=false;
   try {
    while(!homeVerifyCancelled&&foreground&&authorizationEpoch==epoch&&(!wasMonitoring||TelemetryService.desired)){
     long elapsed=SystemClock.elapsedRealtime()-started;
     if(elapsed>=HomeVerification.WINDOW_MS){decision=window.expire();break;}
     reads++;log("REQUEST","home verification sample",cid,"attempt="+reads+"; elapsedMs="+elapsed);
     latestMap=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));latestData=new Telemetry(latestMap);TelemetryService.publish(ip,latestMap);
     decision=window.observe(latestData,SystemClock.elapsedRealtime()-started);
     final HomeVerification.Result current=decision;final Telemetry sample=latestData;final Map<String,String> reply=latestMap;final int n=reads;
     log(decision.state==HomeVerification.State.REFUSED?"WARNING":"RESULT","home verification sample",cid,"attempt="+reads+"; "+decision.state+"; consecutive="+decision.consecutive+"; "+EndstopReport.sample(sample)+"; "+decision.reason);
     main.post(()->{if(isDestroyed()||!homeVerifyRunning||homeVerifyCancelled||authorizationEpoch!=epoch||!foreground)return;telemetry=sample;lastProbe=replyText(reply);lastUpdate=System.currentTimeMillis();validProbe=sample.complete;homeVerifyAttempts=n;homeVerifyConsecutive=current.consecutive;homeVerifyDetail=current.reason;renderTelemetry();updateControls();});
     if(decision.state!=HomeVerification.State.WAITING)break;
     long next=Math.min(started+HomeVerification.WINDOW_MS,SystemClock.elapsedRealtime()+HomeVerification.INTERVAL_MS);
     while(!homeVerifyCancelled&&foreground&&authorizationEpoch==epoch&&(!wasMonitoring||TelemetryService.desired)&&SystemClock.elapsedRealtime()<next)Thread.sleep(Math.min(250,Math.max(1,next-SystemClock.elapsedRealtime())));
    }
   }catch(Exception e){failure=true;refusal="Connection interrupted; reconnect and physically home again.";log("ERROR","home verification",cid,android.util.Log.getStackTraceString(e));}
   final boolean cancelled=homeVerifyCancelled||!foreground||authorizationEpoch!=epoch||(wasMonitoring&&!TelemetryService.desired);
   if(!cancelled&&!failure&&(decision==null||decision.state==HomeVerification.State.WAITING))decision=window.expire();
   final HomeVerification.Result result=decision;final boolean failed=failure;final Telemetry last=latestData;final Map<String,String> lastRaw=latestMap;final int count=reads;
   final String reason=cancelled?"Verification cancelled; physically home again before retry.":failed?refusal:result==null?"No qualifying reading.":result.reason;
   log(cancelled?"STATE":failed||result==null||result.frame==null?"WARNING":"RESULT","home verification finished",cid,"cancelled="+cancelled+"; reads="+count+"; elapsedMs="+(SystemClock.elapsedRealtime()-started)+"; "+reason+(last==null?"":"; "+EndstopReport.sample(last)));
   main.post(()->{
    if(isDestroyed())return;
    main.removeCallbacks(homeVerifyClock);homeVerifyRunning=false;homeVerifyAttempts=count;homeVerifyConsecutive=result==null?0:result.consecutive;homeVerifyDetail=reason;
    boolean sameSession=foreground&&authorizationEpoch==epoch&&!cancelled&&!homeVerifyCancelled&&(!wasMonitoring||TelemetryService.desired);
    if(last!=null&&sameSession){telemetry=last;lastProbe=replyText(lastRaw);lastUpdate=System.currentTimeMillis();validProbe=!failed&&last.complete;}
    else if(failed||!sameSession)validProbe=false;
    XYTrialSequence.HomeFrame frame=sameSession&&!failed&&result!=null?result.frame:null;
    if(frame!=null&&HomeMotionPolicy.usableHome(frame)&&(!strict||frame.allHomeFlagsActive)&&(!remote||profileHomeHealthy&&frame.allHomeFlagsActive&&setMotionPending(false))&&finishLegacyFalseFaultAfterHome()){
      homeFrame=frame;referenceTracker=new ReferenceContinuity(frame,last,SystemClock.elapsedRealtime());TelemetryService.reference=referenceTracker;assistReferenceValid=!remote&&frame.allHomeFlagsActive;homeFrameMessage="Captured";homeVerifyOutcome="HOME SAVED • "+count+" readings";centerPositioning=false;centerEvidence=last;centerMessage="Home verified. Move directly from Home.";jogMessage="Home saved, select an available direction. Normal moves retain this reference.";homeObserved=true;
      if(remote){resumeHomeMonitor=false;profileHomeHealthy=false;}
      monitorStatus.setText("Home saved • live XYZ");playHomeTone();log("TEST_RESULT","home frame accepted",cid,frame.rawText()+"; software-only Home; allHomeFlagsActive="+frame.allHomeFlagsActive+"; remote="+remote+"; strictAssist="+assistReferenceValid);
    }
    else{homeFrameMessage="Home not saved: "+(!sameSession?"Verification cancelled or app session changed; physically home again.":frame!=null&&!HomeMotionPolicy.usableHome(frame)?"Raw Home outside plausible pilot bounds. Inspect and export.":remote&&frame!=null?"Remote Home switches or recovery not verified; use stopped recovery then touchscreen Home.":reason);homeVerifyOutcome=homeFrameMessage;playHomeTone(false);log("STATE","Home verification outcome",cid,homeFrameMessage);}
    setBusy(false);renderTelemetry();updateControls();if(centerPositioning)resumePositionPolling();else if(!motionPending)resumeAfterControl(wasMonitoring,epoch,"Home verification finished");
   });
  });
 }

 void beginCenterPositioning(){
  if(homeFrame==null||!foreground||busy||controlDialog||motionPending||axisStep>=0)return;
  assistReferenceValid=false;centerPositioning=true;centerEvidence=null;centerMessage="Home retained. Use the printer touchscreen to position X/Y physically near center (follow Z-only guide or keep nozzle safely high for XY). Exit Move, then Verify center. Do not reset or home again.";invalidateYReference("Touchscreen positioning started");
  resumePositionPolling();
  monitorStatus.setText("Home retained • live XYZ during verified local operation");log("STATE","center positioning","","started; saved home="+homeFrame.rawText());renderTelemetry();updateControls();
 }
 void requestCenterVerify(){
  if(homeFrame==null||!foreground||busy||controlDialog||motionPending||axisStep>=0)return;
  final XYTrialSequence.HomeFrame h=homeFrame;final long epoch=authorizationEpoch;
  assistReferenceValid=false;centerPositioning=true;centerEvidence=null;centerMessage="Confirm physical center and clear travel; this verification sends no movement.";
  if(monitoring)stopMonitor("paused for center verification");controlDialog=true;updateControls();
  AlertDialog d=new TracedBuilder().setTitle("Verify stationary center?")
   .setMessage("Confirm same printer, no reboot/reset/re-home since capture. Head and bed near center, ≥40 mm horizontal clearance each way, nozzle clear of bed. For Z aim near raw 50–55 mm at the known Home frame. Fully stopped, Move menu closed, no print or heat targets; FlashPrint disconnected, dry room independently measured 15–30°C. Two read-only samples; no motion sent.")
   .setPositiveButton("Verify center (read only)",(dd,w)->{controlDialog=false;updateControls();if(foreground&&epoch==authorizationEpoch&&homeFrame==h)captureCenter(h,epoch);})
   .setNegativeButton("Cancel",(dd,w)->{controlDialog=false;centerMessage="Home saved. Position safely; tap Verify center when stopped.";resumePositionPolling();updateControls();}).create();
  d.setOnCancelListener(dd->{controlDialog=false;centerMessage="Home saved. Verify center when stopped.";resumePositionPolling();updateControls();});showTracked(d);
 }
 void captureCenter(XYTrialSequence.HomeFrame h,long epoch){
  if(busy||controlDialog||motionPending||!foreground||homeFrame!=h||epoch!=authorizationEpoch)return;
  String ip=target();if(ip==null||homeFrame!=h)return;String cid=UUID.randomUUID().toString();setBusy(true);centerMessage="Verifying center with two stationary read-only samples…";updateControls();
  log("REQUEST","center verification",cid,"home="+h.rawText()+"; physical clearance confirmed; no movement requested");
  jobs.execute(()->{try{
   Map<String,String> a=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));Telemetry first=new Telemetry(a);
   Thread.sleep(500);if(!foreground||epoch!=authorizationEpoch)throw new InterruptedException("center verification cancelled");
   Map<String,String> b=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));Telemetry second=new Telemetry(b);
   String why=XYTrialSequence.centerCaptureBlock(h,first,second);boolean safe=XYTrialSequence.homeSessionSafe(first)&&XYTrialSequence.homeSessionSafe(second);
   log(why.isEmpty()?"RESULT":"STATE","center verification",cid,"first="+first.summary()+"; flags="+first.endstops+"; second="+second.summary()+"; flags="+second.endstops+"; home-relative="+h.display(second)+"; result="+(why.isEmpty()?"verified":why));
   main.post(()->{if(isDestroyed())return;telemetry=second;lastProbe=replyText(b);lastUpdate=System.currentTimeMillis();validProbe=second.complete;
    boolean accepted=foreground&&epoch==authorizationEpoch&&homeFrame==h&&why.isEmpty();
    if(accepted){centerEvidence=second;centerPositioning=false;centerMessage="Center verified; available movements are below.";if(referenceTracker!=null){referenceTracker.observe(first,SystemClock.elapsedRealtime());referenceTracker.observe(second,SystemClock.elapsedRealtime());syncReferenceState(second,"legacy center pair");}jogMessage="Center verified. Select a movement.";localMonitorConfirmed=true;log("TEST_RESULT","center verification accepted",cid,h.display(second));}
    else if(!safe||!foreground||epoch!=authorizationEpoch||homeFrame!=h){invalidateHomeFrame("Center verification interrupted or unsafe. "+why+" Return to physical Home.");}
    else{centerEvidence=null;centerPositioning=true;centerMessage="Home saved. "+why+" No command sent.";monitorStatus.setText("Polling remains paused • Home retained");}
    setBusy(false);renderTelemetry();updateControls();if(accepted)resumeAfterControl(true,epoch,"center verified");else if(centerPositioning)resumePositionPolling();
   });
  }catch(Exception e){log("ERROR","center verification",cid,e.toString());main.post(()->{if(isDestroyed())return;validProbe=false;invalidateHomeFrame("Center verification connection interrupted. Inspect printer and recapture physical Home.");setBusy(false);renderTelemetry();updateControls();});}});
 }
 void stopXY(String reason){xyStopped=true;xyStopReason=reason;settings.edit().putBoolean("xyStopped0314",true).putString("xyStopReason0314",reason).commit();log("STATE","XY sequence stopped","",reason);}
 boolean freshYReference(){return homeFrame!=null&&xyPlan!=null&&xyPlan.home==homeFrame&&yTrialReference!=null&&yTrialPreparedAt>=0&&SystemClock.elapsedRealtime()-yTrialPreparedAt<=180000;}
 String yPrepBlockReason(){
  if(centerPositioning||homeFrame!=null&&centerEvidence==null)return "Home saved. Verify physical center before this test.";
  if(jogFault)return "Remote motion held after uncertain jog; export diagnostics.";
  if(xyStopped)return xyStopReason;
  Protocol.Operation op=xyCurrent();
  if(op==null)return "All four steps recorded. Export diagnostics.";
  if(motionPending)return "Unresolved motion; inspect and recover before any new action.";
  if(xyAttempted)return "This step was already attempted; export diagnostics.";
  if(axisStep>=0)return "End separate Manual XYZ mapping first.";
  if(!foreground)return "Bring Printer Lab to foreground.";
  if(controlDialog)return "Finish current confirmation.";
  if(busy)return "Network operation in progress; wait a moment.";
  if(!validProbe||telemetry==null||!telemetry.complete)return "Connect / refresh for valid telemetry.";
  if(!Protocol.supported(telemetry))return "Unsupported printer model or firmware.";
  return XYTrialSequence.whyBlocked(op,homeFrame,telemetry,true);
 }
 boolean yPrepAllowed(){return yPrepBlockReason().isEmpty();}
 String yTrialBlockReason(){
  String why=yPrepBlockReason();if(!why.isEmpty())return why;
  if(!freshYReference())return "Capture a fresh stationary position first.";
  if(!Protocol.ready(telemetry))return "Wait for READY (exit local touchscreen Move menu without moving).";
  if(!xyPlan.validFor(xyCurrent(),telemetry,false))return "Current position, center band, endstops or target no longer match. Capture again." ;
  if(!Protocol.xTrialMatch(telemetry,yTrialReference))return "Current XYZ differs from capture; do not send movement.";
  if(!controlAllowed())return "Remote control not available; check status.";
  return "";
 }
 boolean yTrialAllowed(){return yTrialBlockReason().isEmpty();}
 void explainYBlocked(String action,String why){log("STATE",action+" blocked","",why+"; "+(telemetry==null?"no telemetry":telemetry.summary()));toast(why);if(yTrialStatus!=null)yTrialStatus.setText(why);}
 void invalidateYReference(String reason){xyPlan=null;if(yTrialReference!=null){yTrialReference=null;yTrialPreparedAt=-1;yPrepOutcome=reason;log("STATE","XY preparation","",reason);}}
 void requestYPreparation(){
  if(!yPrepAllowed()){explainYBlocked("XY preparation",yPrepBlockReason());return;}
  final Protocol.Operation op=xyCurrent();final long epoch=authorizationEpoch;final boolean wasMonitoring=monitoring;controlDialog=true;if(wasMonitoring)stopMonitor("paused for stationary XY reference");updateControls();
  AlertDialog d=new TracedBuilder().setTitle("Confirm safe current position")
   .setMessage("Step "+(xyStage+1)+": "+op.title+". Confirm SAME printer, fully stopped, no unresolved motion or previous attempt of this step (including before reinstall). No printer restart, loss of power or coordinate reset since Home capture. Both printhead and bed physically near middle of safe travel; at least 40 mm unobstructed clearance BOTH directions of X AND Y, nozzle high and well clear of bed. Do not assume clearance from telemetry. If uncertain, cancel. Fully assembled, idle, no active or paused print job, FlashPrint disconnected, dry room independently measured 15–30°C / 59–86°F. Stay beside switch; hands clear. This is read-only. Keep all axes stationary.")
   .setPositiveButton("Confirm / capture",(dd,w)->{controlDialog=false;updateControls();if(epoch==authorizationEpoch&&op==xyCurrent()&&yPrepAllowed())captureYPreparation(wasMonitoring,epoch);else resumeAfterControl(wasMonitoring,epoch,"Y capture cancelled");})
   .setNegativeButton("Cancel",(dd,w)->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"Y capture cancelled");}).create();
  d.setOnCancelListener(dd->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"Y capture cancelled");});showTracked(d);
 }
 void captureYPreparation(boolean wasMonitoring,long epoch){
  final Protocol.Operation op=xyCurrent();final XYTrialSequence.HomeFrame frame=homeFrame;String ip=target();if(ip==null||op==null||frame==null||!yPrepAllowed())return;invalidateYReference("Recapturing");String cid=UUID.randomUUID().toString();setBusy(true);yTrialStatus.setText("Capturing stationary reference twice…");log("REQUEST","XY preparation",cid,op.name()+"; user confirmed same printer, stationary safe central position, no previous step attempt or unresolved motion, 40 mm clearance both directions and safe room; read-only");
  jobs.execute(()->{try{
   Map<String,String> a=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));Telemetry first=new Telemetry(a);
   Thread.sleep(500);if(!foreground||epoch!=authorizationEpoch)throw new InterruptedException("capture interrupted");
   Map<String,String> b=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));Telemetry second=new Telemetry(b);
   XYTrialSequence.Plan plan=XYTrialSequence.Plan.build(op,frame,second);
   boolean ok=first.complete&&second.complete&&plan!=null&&XYTrialSequence.whyBlocked(op,frame,first,true).isEmpty()&&XYTrialSequence.stationary(first,second);
   log(ok?"RESULT":"ERROR","XY preparation",cid,"first="+first.summary()+"; second="+second.summary()+"; accepted="+ok);
   main.post(()->{if(isDestroyed())return;telemetry=second;lastProbe=replyText(b);lastUpdate=System.currentTimeMillis();validProbe=second.complete;
    if(ok&&foreground&&authorizationEpoch==epoch&&op==xyCurrent()&&!xyStopped&&homeFrame==frame){yTrialReference=second;xyPlan=plan;yTrialPreparedAt=SystemClock.elapsedRealtime();yPrepOutcome="Captured";log("RESULT","center motion plan",cid,"home="+frame.rawText()+"; normalized="+frame.display(second)+"; command="+plan.command);}
    else{if(!first.complete||!second.complete)invalidateHomeFrame("Incomplete center capture; reconnect and recapture home.");yPrepOutcome="Capture refused or expired; keep printer stopped and check coordinates";}
    setBusy(false);renderTelemetry();updateControls();resumeAfterControl(wasMonitoring,epoch,"Y reference capture finished");
   });
  }catch(Exception e){log("ERROR","XY preparation",cid,e.toString());main.post(()->{if(isDestroyed())return;validProbe=false;invalidateHomeFrame("Center capture interrupted; recapture home.");yPrepOutcome="Capture interrupted; reconnect and retry";setBusy(false);renderTelemetry();updateControls();});}});
 }
 boolean profileHomeAllowed(){return !studioHeld()&&foreground&&!busy&&!controlDialog&&!motionPending&&(!jogFault||profileLegacyRecoveryEligible())&&axisStep<0&&!xyAttempted&&validProbe&&telemetry!=null&&telemetry.complete&&HomeMotionPolicy.homingPreflight(telemetry);}
 void requestControl(Protocol.Operation op){if(studioHeld()){toast("Studio operation hold; recover in Testing.");log("WARNING","legacy control","","studio hold");return;}if(op!=null&&op.motion&&jogFault&&!(op==Protocol.Operation.PROFILE_HOME_ALL&&profileLegacyRecoveryEligible())){controlStatus.setText("Remote motion held: "+jogFaultReason);return;}if(op==null||(op.guidedTrial()&&!XYTrialSequence.isStep(op)))return;if(XYTrialSequence.isStep(op)&&(op!=xyCurrent()||!yTrialAllowed())){explainYBlocked("XY trial",yTrialBlockReason());return;}if(op.motion&&!op.guidedTrial()&&op!=Protocol.Operation.PROFILE_HOME_ALL&&(!stockHomeVerified||(!xyStopped&&xyCurrent()!=null))){log("STATE","home gated","","stock touchscreen Home not verified");controlStatus.setText("Remote Home needs a completed or stopped X/Y sequence and verified touchscreen Home.");return;}if(!(op==Protocol.Operation.PROFILE_HOME_ALL?profileHomeAllowed():controlAllowed())){log("ERROR","control blocked","",op.title+"; "+lastAvailability);controlStatus.setText("Connect/refresh an idle supported printer with both heater targets OFF.");return;}
 final boolean wasMonitoring=monitoring;final long epoch=authorizationEpoch;
 controlDialog=true;if(wasMonitoring)stopMonitor("paused automatically for "+op.title);updateControls();
 String warning=XYTrialSequence.isStep(op)?"Step "+(xyStage+1)+": "+op.title+". Fresh center capture requests raw "+XYTrialSequence.axis(op)+" target "+xyPlan.target+" mm, nominal 10 mm "+XYTrialSequence.direction(op)+" if interpreted as absolute. Other axes unchanged. No restart or coordinate reset since home capture; verify both X and Y have at least 40 mm physical clearance each direction, nozzle high, fully assembled, dry and idle; no job or heat targets, independent room 15–30°C / 59–86°F. If direction, distance, noise or continued motion is unexpected, turn power OFF immediately. Hands clear, stay beside switch. The app will sample for about 15 seconds. No repeat.":op.motion?"Confirm this is the SAME tested stock printer, fully assembled, idle, dry room 15–30°C / 59–86°F, empty bed, unobstructed build area, FlashPrint disconnected. Stay beside printer, hands clear, power switch accessible. This candidate uses an explicit-axis Home command (G28 X Y Z for the main Home button). After it stops at right/rear/high Home, confirm physical completion only if true. ACK is not physical confirmation. No automatic retry.":"Change chamber light while idle. Fresh preflight runs first.";
 AlertDialog d=new TracedBuilder().setTitle(op.title+"?").setMessage(warning).setPositiveButton(XYTrialSequence.isStep(op)?"I am beside printer — test once":op.motion?"I am present — home now":"Confirm",(dialog,w)->{controlDialog=false;updateControls();if(epoch!=authorizationEpoch){log("ERROR","control confirmation","","expired after lifecycle change");controlStatus.setText("Confirmation expired. Select the command again when present.");return;}executeControl(op,wasMonitoring,epoch);}).setNegativeButton("Cancel",(dialog,w)->cancelControlDialog(op,wasMonitoring,epoch)).create();
 d.setOnCancelListener(dialog->cancelControlDialog(op,wasMonitoring,epoch));showTracked(d);}
 void cancelControlDialog(Protocol.Operation op,boolean wasMonitoring,long epoch){controlDialog=false;log("RESULT","control confirmation","",op.title+" cancelled");updateControls();resumeAfterControl(wasMonitoring,epoch,"control cancelled");}
 boolean setMotionPending(boolean pending){return setMotionPending(pending,pendingMotionKind);}
 boolean setMotionPending(boolean pending,String kind){
  boolean legacyY=yTrialUsed||(pending&&"Y_TRIAL".equals(kind));String outcome=pending&&"Y_TRIAL".equals(kind)?"Armed; physical result pending":yTrialOutcome;
  boolean attempt=xyAttempted||(pending&&XYTrialSequence.fromKind(kind)!=null);
  boolean saved=settings.edit().putBoolean("motionPending",pending).putString("pendingMotionKind",kind).putBoolean("yTrialUsed0312",legacyY).putString("yTrialOutcome0312",outcome).putBoolean("xyAttempted0314",attempt).commit();
  if(saved){yTrialUsed=legacyY;yTrialOutcome=outcome;pendingMotionKind=kind;xyAttempted=attempt;}motionPending=pending||!saved;
  log(saved?"STATE":"ERROR","motion recovery lock","", "requested="+pending+"; persisted="+saved+"; effective="+motionPending);updateControls();return saved;
 }
 boolean finishXY(Protocol.Operation op,String observed,Telemetry recovery,boolean advance){
  int next=advance?xyStage+1:xyStage;String why=advance?"":"Stopped: "+observed+". Expected, healthy and matching readback required. Export; do not retry.";
  JSONArray newResults;try{newResults=new JSONArray(xyResults.toString());JSONObject o=new JSONObject();
   o.put("step",xyStage+1);o.put("operation",op.name());o.put("observation",observed);o.put("advance",advance);
   o.put("homeRaw",xyActivePlan==null?"":xyActivePlan.home.rawText());o.put("command",xyActivePlan==null?"":xyActivePlan.command);o.put("before",xyBefore==null?"":xyBefore.summary());o.put("postflight",xyAfter==null?"":xyAfter.summary());o.put("recovery",recovery==null?"":recovery.summary());newResults.put(o);
  }catch(Exception e){stopXY("Unable to save trial; lock retained.");return false;}
  boolean ok=settings.edit().putInt("xyStage0314",next).putBoolean("xyStopped0314",!advance).putString("xyStopReason0314",why).putBoolean("xyAttempted0314",!advance).putString("xyResults0314",newResults.toString()).putBoolean("motionPending",false).commit();
  if(ok){if(advance){centerEvidence=recovery;centerMessage="Center verified after movement.";}xyStage=next;xyStopped=!advance;xyStopReason=why;xyAttempted=!advance;xyResults=newResults;motionPending=false;xyBefore=null;xyAfter=null;xyActivePlan=null;xyGood=false;}else{motionPending=true;stopXY("Unable to persist trial result; motion lock retained.");}
  log(ok?"TEST_RESULT":"ERROR","XY step outcome","",op.name()+"; observed="+observed+"; advance="+advance+"; persisted="+ok);
  updateControls();return ok;
 }
 void executeControl(Protocol.Operation op,boolean wasMonitoring,long authorizedEpoch){if(studioHeld()){toast("Studio operation hold; no command sent");return;}if((op.motion&&jogFault&&!(op==Protocol.Operation.PROFILE_HOME_ALL&&profileLegacyRecoveryEligible()))||(XYTrialSequence.isStep(op)&&(op!=xyCurrent()||!yTrialAllowed()))||!(op==Protocol.Operation.PROFILE_HOME_ALL?profileHomeAllowed():controlAllowed())||authorizedEpoch!=authorizationEpoch||(op.motion&&!op.guidedTrial()&&op!=Protocol.Operation.PROFILE_HOME_ALL&&!stockHomeVerified)){log("ERROR","control blocked","",op.title+"; "+lastAvailability);resumeAfterControl(wasMonitoring,authorizedEpoch,"control not sent");return;}String ip=target();if(ip==null||!(op==Protocol.Operation.PROFILE_HOME_ALL?profileHomeAllowed():controlAllowed())||(op.motion&&jogFault&&!(op==Protocol.Operation.PROFILE_HOME_ALL&&profileLegacyRecoveryEligible()))||(op.motion&&!op.guidedTrial()&&op!=Protocol.Operation.PROFILE_HOME_ALL&&!stockHomeVerified))return;String cid=UUID.randomUUID().toString();
 if(op==Protocol.Operation.PROFILE_HOME_ALL)profileLegacyRecoveryArmed=profileLegacyRecoveryEligible();
 final Telemetry prepared=XYTrialSequence.isStep(op)?yTrialReference:null;
 final XYTrialSequence.Plan currentPlan=XYTrialSequence.isStep(op)?xyPlan:null;
 if(XYTrialSequence.isStep(op)){xyBefore=prepared;xyAfter=null;xyActivePlan=currentPlan;xyGood=false;}
 log("USER_ACTION","control confirmation",cid,op.title+" explicitly approved; monitoringWasOn="+wasMonitoring);setBusy(true);
 if(op.motion){if(op==Protocol.Operation.PROFILE_HOME_ALL){profileHomeHealthy=false;remoteHomeEvidence="Explicit-axis Home requested; awaiting evidence.";}if(!XYTrialSequence.isStep(op))invalidateHomeFrame("Remote Home requested; recapture after physical homing.");else invalidateYReference("Motion requested; reference consumed");stockHomeAt=-1;homeObserved=false;recoveryPromptShown=false;resumeHomeMonitor=wasMonitoring;homeMonitorEpoch=authorizedEpoch;if(!setMotionPending(true,XYTrialSequence.isStep(op)||op==Protocol.Operation.PROFILE_HOME_ALL?op.name():"HOME")){validProbe=false;controlStatus.setText("Cannot persist motion lock. Motion not sent.");setBusy(false);return;}}else{lightVerified=false;lightObservedCorrect=false;lastLightObservation="Not recorded";lastLightRequest="";}
 controlStatus.setText("Preflight • "+op.title+"; stay at printer");lastControl=op.title+" pending";renderLightStatus();
 jobs.execute(()->{try{Protocol.ControlResult r=Protocol.control(ip,Protocol.PORT,op,prepared,currentPlan,()->foreground&&authorizationEpoch==authorizedEpoch&&!Thread.currentThread().isInterrupted(),(kind,cmd,msg)->log(kind,cmd,cid,msg));
 String summary=op.title+": "+r.summary();log(r.connectionHealthy()?"RESULT":"ERROR","control result",cid,summary);
 main.post(()->{if(isDestroyed())return;lastControl=summary;
 if(op==Protocol.Operation.PROFILE_HOME_ALL){
  remoteHomeEvidence=HomeAttemptPolicy.describe(r);profileHomeHealthy=HomeAttemptPolicy.mayConfirm(r);
  log(profileHomeHealthy?"RESULT":"WARNING","remote Home evidence",cid,remoteHomeEvidence);
  if(!profileHomeHealthy){playHomeTone(false);toast("Remote Home not verified. Inspect printer; recover only when stopped.");}
 }
 if(op.motion&&!r.sent){if(XYTrialSequence.isStep(op))finishXY(op,"Preflight blocked; no command sent",null,false);else setMotionPending(false);resumeHomeMonitor=false;}
 if(XYTrialSequence.isStep(op)&&r.sent){xyAfter=new Telemetry(r.after);xyGood=r.acknowledged&&r.released&&r.motionSamples==6&&r.samplesConsistent&&r.connectionHealthy()&&r.reportedMotionChange;stockHomeVerified=false;stockHomeAt=-1;log("RESULT","XY postflight",cid,"eligible for observation="+xyGood+"; expected readback="+(currentPlan!=null&&currentPlan.expectedReadback(xyAfter)));}
 validProbe=false;
 if(r.after.size()>2){telemetry=new Telemetry(r.after);lastProbe=replyText(r.after);lastUpdate=System.currentTimeMillis();validProbe=r.connectionHealthy();}else if(!r.before.isEmpty()){telemetry=new Telemetry(r.before);lastProbe=replyText(r.before);lastUpdate=System.currentTimeMillis();}
 if(!validProbe)invalidateHomeFrame("Control connection not fully verified; recapture home.");
 if(!op.motion&&r.acknowledged&&r.released){lastLightRequest=op==Protocol.Operation.LIGHT_ON?"ON":"OFF";lightVerified=r.readbackMatches&&validProbe;}
 // Do not invalidate a healthy session merely because the firmware's LED bit is stale.
 log("STATE","control UI result",cid,"connected="+validProbe+"; LED mismatch="+(!op.motion&&!r.readbackMatches)+"; next control allowed="+(validProbe&&!motionPending&&r.readyForNextControl()));
 if(op.motion){controlStatus.setText(r.message+"\n"+(motionPending?"Resolve observed outcome to restore controls. No auto-retry.":"No motion command sent."));if(r.sent&&!r.reportedMotionChange){stockHomeVerified=false;stockHomeObservation="Repeat stock check required after no reported remote motion";}}
 else controlStatus.setText(r.message+(validProbe?"\nConnected — another light request is available.":"\nConnection status uncertain — refresh first."));
 setBusy(false);renderTelemetry();updateControls();if(!op.motion||!motionPending)resumeAfterControl(wasMonitoring,authorizedEpoch,op.motion?"motion not sent":"light operation finished");else maybeShowHomeRecovery();});
 }catch(Exception e){log("ERROR","control exception",cid,android.util.Log.getStackTraceString(e));main.post(()->{if(isDestroyed())return;lastControl=op.title+": connection or operation uncertain; inspect printer";validProbe=false;invalidateHomeFrame("Control connection uncertain; recapture home.");controlStatus.setText(lastControl+(motionPending?"\nUse recovery only after motion stops.":""));setBusy(false);renderTelemetry();if(op.motion)maybeShowHomeRecovery();});}});}
 String replyText(Map<String,String> replies){StringBuilder sb=new StringBuilder();for(Map.Entry<String,String> e:replies.entrySet())sb.append(e.getKey()).append("\n").append(e.getValue()).append("\n\n");return sb.toString();}
 void observeHome(){showHomeRecovery();}
 void maybeShowHomeRecovery(){if(ControlPolicy.canPromptRecovery(foreground,busy,controlDialog,motionPending,monitoring,recoveryPromptShown))showHomeRecovery();}
 void showHomeRecovery(){
  if(!ControlPolicy.canRecover(foreground,busy,controlDialog,motionPending,monitoring))return;
  recoveryPromptShown=true;controlDialog=true;final long epoch=authorizationEpoch;updateControls();
  log("STATE","home recovery prompt","","shown; connected="+validProbe+"; prior result="+lastControl);
  if("PROFILE_HOME_ALL".equals(pendingMotionKind)){
   AlertDialog d=new TracedBuilder().setTitle(profileHomeHealthy?"Confirm physical Home":"Remote Home not verified")
    .setMessage(profileHomeHealthy?"All three Home switches are reported active. Look at the SAME printer: is the head fully right and high, bed fully rear, all motion stopped? Confirm only if true. Two fresh stationary readings are required.":remoteHomeEvidence+"\n\nIf the printer is fully stopped, choose Stopped / recover. This sends only two read-only checks, clears the pending lock if healthy, then you can Home on the touchscreen and capture it. If still moving or uncertain, choose Wait.")
    .setPositiveButton("At Home & stopped",(dd,w)->{controlDialog=false;updateControls();if(profileHomeHealthy&&epoch==authorizationEpoch)captureHomeFrame(resumeHomeMonitor,epoch,true);})
    .setNeutralButton("Stopped / recover",(dd,w)->recoverFailedProfileHome(epoch))
    .setNegativeButton("Wait",(dd,w)->dismissHomePrompt()).create();
   d.setOnCancelListener(dd->dismissHomePrompt());showTracked(d);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(profileHomeHealthy);return;
  }
  final boolean trial=isGuidedMotionKind(pendingMotionKind);final boolean returning="X_RETURN".equals(pendingMotionKind);final boolean y="Y_TRIAL".equals(pendingMotionKind);
  final Protocol.Operation jogOp=XYTrialSequence.jogFromKind(pendingMotionKind);if(jogOp!=null){showJogRecovery(jogOp,epoch);return;}
  final Protocol.Operation xyOp=XYTrialSequence.fromKind(pendingMotionKind);
  if(xyOp!=null){
   String[] choices={XYTrialSequence.expectedObservation(xyOp),"Moved in expected direction but less than expected; fully stopped","Wrong direction or excessive movement; fully stopped","No visible movement; fully stopped","Not sure whether it moved; fully stopped"};
   AlertDialog d=new TracedBuilder().setTitle(xyOp.title+" — actual result, fully stopped").setSingleChoiceItems(choices,-1,null)
    .setPositiveButton("Save observation",(dd,w)->{int selected=((AlertDialog)dd).getListView().getCheckedItemPosition();if(selected>=0)finishGuidedTrialPrompt(xyOp.name()+": "+choices[selected],epoch);else dismissHomePrompt();})
    .setNegativeButton("Wait / not stopped",(dd,w)->dismissHomePrompt()).create();
   d.setOnCancelListener(dd->dismissHomePrompt());showTracked(d);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
   d.getListView().setOnItemClickListener((parent,view,pos,id)->{log("USER_ACTION","dialog selection","","index="+pos+"; "+String.valueOf(parent.getItemAtPosition(pos)));d.getListView().setItemChecked(pos,true);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);});return;
  }
  if(trial){
   String direction=y?"toward front":returning?"right":"left";
   String[] choices=y?new String[]{"Build plate moved toward front about 1 cm; fully stopped","Build plate moved toward front less than expected; fully stopped","Build plate moved toward back; fully stopped","No visible movement; fully stopped","Excessive or other unexpected movement; fully stopped","Not sure whether it moved; fully stopped"}:new String[]{"Clearly moved "+direction+" about 1 cm; fully stopped","Moved "+direction+" less than expected; fully stopped","No visible movement; fully stopped","Wrong direction or excessive movement; fully stopped","Not sure whether it moved; fully stopped"};
   AlertDialog d=new TracedBuilder().setTitle((y?"Y trial":"X trial")+": select actual observation only when idle and fully stopped")
    .setSingleChoiceItems(choices,-1,null)
    .setPositiveButton("Save observation",(dd,w)->{int selected=((AlertDialog)dd).getListView().getCheckedItemPosition();if(selected>=0)finishGuidedTrialPrompt((y?"Y trial: ":returning?"X return: ":"X trial: ")+choices[selected],epoch);else dismissHomePrompt();})
    .setNegativeButton("Wait / not stopped",(dd,w)->dismissHomePrompt()).create();
   d.setOnCancelListener(dd->dismissHomePrompt());showTracked(d);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
   d.getListView().setOnItemClickListener((parent,view,pos,id)->{log("USER_ACTION","dialog selection","","index="+pos+"; "+String.valueOf(parent.getItemAtPosition(pos)));d.getListView().setItemChecked(pos,true);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);});return;
  }
  AlertDialog d=new TracedBuilder().setTitle("Homing outcome — restore controls")
   .setMessage("The printer has not confirmed physical homing. Look at the SAME printer in person. Select an outcome only if the printer is fully stopped and idle. If no movement or homing failed, choose Failed / stopped. The app will check READY status and position before restoring controls. No movement or retry will be sent. If moving, unsafe or unknown, select Wait.")
   .setPositiveButton("Completed / stopped",(dd,w)->finishHomePrompt(true,epoch))
   .setNeutralButton("Failed / stopped",(dd,w)->finishHomePrompt(false,epoch))
   .setNegativeButton("Wait",(dd,w)->dismissHomePrompt()).create();
  d.setOnCancelListener(dd->dismissHomePrompt());showTracked(d);
 }
 void recoverFailedProfileHome(long epoch){
  controlDialog=false;updateControls();
  if(epoch!=authorizationEpoch||!"PROFILE_HOME_ALL".equals(pendingMotionKind)||!ControlPolicy.canRecover(foreground,busy,controlDialog,motionPending,monitoring))return;
  String ip=target();if(ip==null)return;String cid=UUID.randomUUID().toString();
  setBusy(true);prepareStatus.setText("Checking stationary printer — no movement sent.");
  log("USER_ACTION","failed Home stopped recovery",cid,"physically stopped confirmed; paired read-only checks");
  jobs.execute(()->{try{
   Map<String,String> first=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));
   Thread.sleep(750);
   if(!foreground||authorizationEpoch!=epoch)throw new IOException("Recovery authorization expired");
   Map<String,String> second=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));
   Telemetry a=new Telemetry(first),b=new Telemetry(second);
   boolean safe=HomeAttemptPolicy.stationaryRecovery(a,b);
   main.post(()->{if(isDestroyed())return;boolean same=foreground&&authorizationEpoch==epoch;
    if(same){telemetry=b;lastProbe=replyText(second);lastUpdate=System.currentTimeMillis();validProbe=b.complete;}
    boolean recovered=same&&safe&&setMotionPending(false);
    profileHomeHealthy=false;invalidateHomeFrame(recovered?"Remote Home failed; use printer touchscreen Home and capture.":"Home recovery not verified; lock retained.");
    remoteHomeEvidence=recovered?"Failed/declined Home; stopped recovery verified. No new motion sent.":"Recovery refused; stationary safe readings required.";
    jogMessage=remoteHomeEvidence;controlStatus.setText(homeFrameMessage);log(recovered?"TEST_RESULT":"WARNING","failed Home recovery",cid,remoteHomeEvidence+"; first="+a.summary()+"; second="+b.summary());
    setBusy(false);renderTelemetry();updateControls();
    if(recovered){boolean resume=resumeHomeMonitor;resumeHomeMonitor=false;resumeAfterControl(resume,epoch,"failed Home recovered");toast("Stopped recovery complete. Home on touchscreen, then capture.");}
   });
  }catch(Exception e){log("ERROR","failed Home recovery",cid,android.util.Log.getStackTraceString(e));main.post(()->{if(isDestroyed())return;validProbe=false;remoteHomeEvidence="Recovery interrupted; lock retained.";setBusy(false);renderTelemetry();updateControls();toast(remoteHomeEvidence);});}});
 }
 void finishGuidedTrialPrompt(String outcome,long epoch){
  controlDialog=false;updateControls();
  if(epoch!=authorizationEpoch||!isGuidedMotionKind(pendingMotionKind)||!ControlPolicy.canRecover(foreground,busy,controlDialog,motionPending,monitoring)){log("ERROR","guided trial recovery","","confirmation expired or unavailable");return;}
  log("USER_ACTION","guided trial outcome","",outcome);captureReference(outcome);
 }

 void dismissHomePrompt(){controlDialog=false;log("RESULT","home recovery","","deferred; lock retained");updateControls();}
 void finishHomePrompt(boolean completed,long epoch){
  controlDialog=false;updateControls();if(epoch!=authorizationEpoch||!ControlPolicy.canRecover(foreground,busy,controlDialog,motionPending,monitoring)){log("ERROR","home recovery","","confirmation expired or unavailable");return;}
  String outcome=isGuidedMotionKind(pendingMotionKind)?("Y_TRIAL".equals(pendingMotionKind)?"Y trial: ":"X_RETURN".equals(pendingMotionKind)?"X return: ":"X trial: ")+"Uncertain movement; stopped":(completed?"Home completed and stopped":"Home failed / no movement; stopped");
  log("USER_ACTION","home recovery","",outcome);captureReference(outcome);
 }
 void recordStockHome(){
  if(!controlAllowed())return;final boolean wasMonitoring=monitoring;final long epoch=authorizationEpoch;
  controlDialog=true;if(wasMonitoring)stopMonitor("paused for local touchscreen Home test");updateControls();
  AlertDialog d=new TracedBuilder().setTitle("Stock touchscreen Home result")
   .setMessage("Use the printer itself: Tools → Home. Only test with the printer fully assembled, idle, clear and within the recommended room temperature (15–30°C / 59–86°F). Stay beside it. If it is already at home, no movement alone is inconclusive. Choose a result only after it is stationary; do not run another remote home to check.")
   .setPositiveButton("Home moved and stopped",(dd,w)->finishStockHome("Moved and stopped",wasMonitoring,epoch))
   .setNeutralButton("No movement / failed",(dd,w)->finishStockHome("No movement / failed",wasMonitoring,epoch))
   .setNegativeButton("Not tested",(dd,w)->finishStockHome("Not tested",wasMonitoring,epoch)).create();
  d.setOnCancelListener(dd->finishStockHome("Not tested",wasMonitoring,epoch));showTracked(d);
 }
 void finishStockHome(String observation,boolean wasMonitoring,long epoch){
  controlDialog=false;if(epoch!=authorizationEpoch||!foreground){stockHomeVerified=false;stockHomeObservation="Expired";log("ERROR","stock home observation","","expired");updateControls();return;}
  stockHomeObservation=observation;stockHomeVerified="Moved and stopped".equals(observation);stockHomeAt=stockHomeVerified?SystemClock.elapsedRealtime():-1;
  log("TEST_RESULT","stock home observation","","physical user report="+observation+"; remote home enabled="+stockHomeVerified);
  controlStatus.setText(stockHomeVerified?"Stock Home physically verified. Remote Home may be tested while safe; a fresh preflight is required.":"Stock Home is not verified. Remote homing stays disabled; lighting and telemetry remain available.");
  updateControls();resumeAfterControl(wasMonitoring,epoch,"stock home observation finished");
 }

 void saveAxisTest(){settings.edit().putString("axisRun",axisRun).putString("axisOutcome",axisOutcome).putString("axisAttempts",axisAttempts.toString()).apply();}
 boolean axisAvailable(){return !centerPositioning&&foreground&&!busy&&!controlDialog&&!motionPending&&validProbe&&ControlPolicy.monitorSnapshot(telemetry,true);}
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
  AlertDialog d=new TracedBuilder().setTitle("Start read-only XYZ mapping?")
   .setMessage("This archives the last mapping run. Confirm no active or paused print, FlashPrint disconnected, fully assembled printer, clear build area, dry room 15–30°C / 59–86°F, and safe clearance on every axis. Stay by the printer. Use only its touchscreen and very small movements; stop immediately if unsafe. The app never moves or heats the printer in this test. Do not home between captures or move more than one axis. Capture each point as soon as the printer is stopped.")
   .setPositiveButton("Confirm / start",(dd,w)->{controlDialog=false;if(epoch!=authorizationEpoch||!axisAvailable()){updateControls();return;}invalidateYReference("Manual mapping started");if(!archiveRun(false)){toast("Could not preserve prior mapping; test not restarted.");updateControls();resumeAfterControl(wasMonitoring,epoch,"mapping archive failed");return;}axisStep=0;axisPrevious=null;axisRun=UUID.randomUUID().toString();axisAttempts=new JSONArray();axisOutcome="In progress";saveAxisTest();log("STATE","axis mapping",axisRun,"started; user confirmed local safe no-job conditions; read-only");updateControls();resumeAfterControl(wasMonitoring,epoch,"mapping started");})
   .setNegativeButton("Cancel",(dd,w)->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"mapping start cancelled");}).create();
  d.setOnCancelListener(dd->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"mapping start cancelled");});showTracked(d);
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
  AlertDialog d=new TracedBuilder().setTitle("Confirm printer stopped and no print job")
   .setSingleChoiceItems(choices[stage],-1,null)
   .setPositiveButton("Capture",(dd,w)->{int selected=((AlertDialog)dd).getListView().getCheckedItemPosition();controlDialog=false;if(selected>=0&&epoch==authorizationEpoch&&run.equals(axisRun)&&stage==axisStep&&axisAvailable())readAxisCapture(stage,choices[stage][selected],wasMonitoring,epoch,run);else{updateControls();resumeAfterControl(wasMonitoring,epoch,"mapping capture cancelled");}})
   .setNegativeButton("Cancel",(dd,w)->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"mapping capture cancelled");}).create();
  d.setOnCancelListener(dd->{controlDialog=false;updateControls();resumeAfterControl(wasMonitoring,epoch,"mapping capture cancelled");});showTracked(d);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
  d.getListView().setOnItemClickListener((parent,view,pos,id)->{log("USER_ACTION","dialog selection","","index="+pos+"; "+String.valueOf(parent.getItemAtPosition(pos)));d.getListView().setItemChecked(pos,true);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);});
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
  AlertDialog d=new TracedBuilder().setTitle("Confirm stationary printer, no active or paused job. Capture read-only position:")
   .setSingleChoiceItems(options,-1,null)
   .setPositiveButton("Capture",(dd,w)->{int i=((AlertDialog)dd).getListView().getCheckedItemPosition();controlDialog=false;updateControls();if(i<0||epoch!=authorizationEpoch||!foreground){resumeAfterControl(wasMonitoring,epoch,"position reference not captured");return;}referenceResume=wasMonitoring;referenceEpoch=epoch;captureReference(options[i]);})
   .setNegativeButton("Cancel",(dd,w)->cancelReference(wasMonitoring,epoch)).create();
  d.setOnCancelListener(dd->cancelReference(wasMonitoring,epoch));
  showTracked(d);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
  d.getListView().setOnItemClickListener((parent,view,pos,id)->{log("USER_ACTION","dialog selection","","index="+pos+"; "+String.valueOf(parent.getItemAtPosition(pos)));d.getListView().setItemChecked(pos,true);d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);});
 }
 void cancelReference(boolean wasMonitoring,long epoch){controlDialog=false;updateControls();log("RESULT","position reference","","cancelled");resumeAfterControl(wasMonitoring,epoch,"position reference cancelled");}
 void captureReference(String observed){if(observed==null){requestPositionReference();return;}if(busy||monitoring||!foreground)return;String ip=target();if(ip==null)return;
 final Protocol.Operation xyOp=XYTrialSequence.fromKind(pendingMotionKind);
 boolean newXY=xyOp!=null&&observed.startsWith(xyOp.name()+": ");
 boolean y=observed.startsWith("Y trial:");boolean returning=observed.startsWith("X return:");boolean trial=newXY||y||returning||observed.startsWith("X trial:");boolean homing=observed.startsWith("Home")||trial;
 if(motionPending!=homing||(homing&&(trial!=isGuidedMotionKind(pendingMotionKind)||(xyOp!=null&&!newXY)||(!newXY&&trial&&(y!="Y_TRIAL".equals(pendingMotionKind)||returning!="X_RETURN".equals(pendingMotionKind))))))return;
 final long recoveryEpoch=authorizationEpoch;String cid=UUID.randomUUID().toString();setBusy(true);controlStatus.setText("Capturing "+observed+"…");log("REQUEST","position reference",cid,observed);
 jobs.execute(()->{try{Map<String,String> map=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));Telemetry t=new Telemetry(map);
 boolean ok=ControlPolicy.referenceSnapshot(t,homing,!homing)&&(!trial||(t.idleByteCounter&&t.currentFileKnown&&t.currentFileEmpty&&AxisMapping.position(t)!=null));
 final boolean paired,secondEndstopClear;
 if(newXY&&ok){Thread.sleep(500);Map<String,String> second=Protocol.probe(ip,Protocol.PORT,(k,c,m)->log(k,c,cid,m));Telemetry recovery2=new Telemetry(second);paired=ControlPolicy.referenceSnapshot(recovery2,true,false)&&recovery2.idleByteCounter&&recovery2.currentFileKnown&&recovery2.currentFileEmpty&&XYTrialSequence.stationary(t,recovery2);secondEndstopClear=XYTrialSequence.horizontalClear(recovery2);log(paired?"RESULT":"ERROR","XY recovery pair",cid,recovery2.summary());}
 else{paired=!newXY;secondEndstopClear=false;}
 final boolean recoveryOK=ok&&paired;
 log(recoveryOK?"RESULT":"ERROR","position reference",cid,observed+"; "+t.summary());main.post(()->{if(isDestroyed())return;telemetry=t;lastProbe=replyText(map);lastUpdate=System.currentTimeMillis();validProbe=t.complete;
 if(recoveryOK&&(!newXY||(foreground&&recoveryEpoch==authorizationEpoch))){try{JSONObject r=new JSONObject();r.put("label",observed);r.put("timestampMs",lastUpdate);r.put("x",t.x);r.put("y",t.y);r.put("z",t.z);r.put("endstops",t.endstops);r.put("state",t.state);r.put("nozzleC",t.nozzle);r.put("bedC",t.bed);
 references.put(r);newReferenceThisTest=true;settings.edit().putString("references",references.toString()).apply();
 referenceStatus.setText("Saved references: "+references.length()+" • "+observed+"  X "+t.x+" Y "+t.y+" Z "+t.z);
 if(homing){if(newXY){stockHomeAt=-1;stockHomeVerified=false;stockHomeObservation="Repeat stock check required";boolean advance=foreground&&recoveryEpoch==authorizationEpoch&&secondEndstopClear&&xyOp==xyCurrent()&&!xyStopped&&xyActivePlan!=null&&homeFrame==xyActivePlan.home&&xyActivePlan.mayAdvance(xyGood,observed.substring(xyOp.name().length()+2),xyAfter,t);finishXY(xyOp,observed,t,advance);}else{if(y){yTrialOutcome=observed;settings.edit().putString("yTrialOutcome0312",yTrialOutcome).commit();stockHomeAt=-1;}else if(trial){stockHomeAt=-1;log("STATE","legacy X recovery",cid,"old observation recorded without overriding previous verified result or new return outcome");}homeObserved=observed.equals("Home completed and stopped");if(!homeObserved){stockHomeVerified=false;stockHomeObservation="Repeat stock check required";}boolean unlocked=setMotionPending(false);log("TEST_RESULT",trial?(y?"Y trial observation":"X trial observation"):"home observation",cid,observed+"; recoveryUnlocked="+unlocked);}}
 }catch(Exception ex){log("ERROR","position reference save",cid,ex.toString());}}
 controlStatus.setText(recoveryOK?"Reference captured: "+observed+(motionPending?" • recovery lock not cleared":" • controls available if READY"):"Reference blocked: safe stationary status or complete position not verified. Inspect printer and check status again.");setBusy(false);renderTelemetry();updateControls();if(homing&&recoveryOK&&!motionPending){boolean resume=resumeHomeMonitor;resumeHomeMonitor=false;resumeAfterControl(resume,homeMonitorEpoch,"verified motion recovery");}else if(!homing){boolean resume=referenceResume;referenceResume=false;resumeAfterControl(resume,referenceEpoch,"position reference finished");}});
 }catch(Exception e){log("ERROR","position reference",cid,android.util.Log.getStackTraceString(e));main.post(()->{if(isDestroyed())return;validProbe=false;invalidateHomeFrame("Recovery connection failed; recapture home.");controlStatus.setText("Unable to capture. Check printer and reconnect; no action was sent.");setBusy(false);renderTelemetry();});}});}
 void startCamera(){String ip=target();if(ip==null||cameraOn||!foreground)return;cameraOn=true;frames=0;lastFrameAt=SystemClock.elapsedRealtime();String id=UUID.randomUUID().toString();cameraId=id;camBtn.setText("Stop camera");camStatus.setText("Connecting on port 8080…");log("REQUEST","camera",id,"MJPEG stream");updateControls();new Thread(()->{HttpURLConnection c=null;try{c=(HttpURLConnection)new URL("http://"+ip+":8080/?action=stream").openConnection(java.net.Proxy.NO_PROXY);c.setConnectTimeout(4000);c.setReadTimeout(7000);c.setInstanceFollowRedirects(false);if(!id.equals(cameraId))return;cameraConnection=c;int code=c.getResponseCode();if(code!=200)throw new IOException("HTTP "+code);log("STATE","camera",id,"HTTP 200; waiting for JPEG frames");try(InputStream in=new BufferedInputStream(c.getInputStream())){ByteArrayOutputStream jpeg=new ByteArrayOutputStream();int prev=-1,b;boolean inside=false;long last=0;while(cameraOn&&id.equals(cameraId)&&(b=in.read())!=-1){if(!inside&&prev==255&&b==216){inside=true;jpeg.reset();jpeg.write(255);jpeg.write(216);}else if(inside){jpeg.write(b);if(jpeg.size()>2*1024*1024){inside=false;log("ERROR","camera",id,"oversize frame dropped");}else if(prev==255&&b==217){inside=false;long now=SystemClock.elapsedRealtime();if(now-last>=150){last=now;byte[] bytes=jpeg.toByteArray();Bitmap bm=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(bm!=null){lastFrameAt=SystemClock.elapsedRealtime();long count=++frames;if(count==1||count%60==0)log("RESULT","camera_frame",id,"decoded frames="+count+" size="+bm.getWidth()+"x"+bm.getHeight());main.post(()->{if(cameraOn&&id.equals(cameraId)&&!isDestroyed()){preview.setImageBitmap(bm);camStatus.setText("Live • "+count+" decoded frames");if(count==1)updateTest();}});}}}}prev=b;} }if(cameraOn&&id.equals(cameraId))throw new EOFException("Camera stream closed");}catch(Exception e){if(cameraOn&&id.equals(cameraId)){log("ERROR","camera",id,android.util.Log.getStackTraceString(e));main.post(()->{if(!id.equals(cameraId)||isDestroyed())return;stopCamera("stream failed");camStatus.setText("Camera disconnected: "+Protocol.redacted(String.valueOf(e.getMessage())));});}}finally{if(c!=null)c.disconnect();if(id.equals(cameraId))cameraConnection=null;} },"mjpeg-reader").start();watchCamera(id);}
 void watchCamera(String id){main.postDelayed(()->{if(!cameraOn||!id.equals(cameraId)||isDestroyed())return;if(SystemClock.elapsedRealtime()-lastFrameAt>=12000){log("ERROR","camera watchdog",id,"no fresh decoded frames for 12 s");stopCamera("timeout");camStatus.setText("Camera stalled. Check manual camera mode or reconnect.");}else watchCamera(id);},3000);}
 void stopCamera(String why){cameraOn=false;String id=cameraId;cameraId="";HttpURLConnection c=cameraConnection;cameraConnection=null;if(c!=null)new Thread(c::disconnect).start();camBtn.setText("Start camera");preview.setImageDrawable(null);camStatus.setText("Camera stopped.");log("RESULT","camera",id,why+"; decoded frames="+frames);updateControls();}
 boolean archiveRun(boolean guided){
  String id=guided?testId:axisRun;JSONArray records=guided?results:axisAttempts;
  if(id.isEmpty()&&records.length()==0)return true;
  try{
   JSONArray archive=new JSONArray((guided?archivedTests:archivedMappings).toString());
   JSONObject record=new JSONObject();record.put("id",id);record.put("archivedAtMs",System.currentTimeMillis());record.put("results",records);if(guided){record.put("step",step);record.put("active",testActive);}else record.put("outcome",axisOutcome);archive.put(record);
   if(!settings.edit().putString(guided?"archivedGuidedTests0320":"archivedMappings0320",archive.toString()).commit())return false;
   if(guided)archivedTests=archive;else archivedMappings=archive;
   log("STATE","history archived",id,(guided?"guided":"mapping")+"; records="+records.length());return true;
  }catch(Exception e){log("ERROR","history archive",id,e.toString());return false;}
 }
 void beginTest(){if(!archiveRun(true)){toast("Could not preserve earlier results; test not restarted.");return;}endAxisTest("Ended by compatibility test restart");if(monitoring)stopMonitor("guided test restarted");pollSuccess=0;unitChanged=false;lightVerified=false;lightObservedCorrect=false;homeObserved=false;newReferenceThisTest=false;testActive=true;testId=UUID.randomUUID().toString();step=0;results=new JSONArray();exported=false;saveTest();log("STATE","test",testId,"started");updateTest();}
 void saveTest(){settings.edit().putString("testId",testId).putInt("testStep",step).putBoolean("testActive",testActive).putString("testResults",results.toString()).apply();}
 boolean evidence(){switch(step){case 0:return Protocol.localIpv4(host.getText().toString().trim());case 1:return validProbe;case 2:return pollSuccess>=2;case 3:return cameraOn&&frames>0;case 4:return unitChanged&&telemetry!=null;case 5:return lightObservedCorrect;case 6:return homeObserved&&!motionPending;case 7:return newReferenceThisTest;default:return false;}}
 void runTestAction(){if(!testActive||step>=tests.length)return;switch(step){case 0:host.requestFocus();target();updateTest();break;case 1:if(monitoring)stopMonitor("guided probe");runProbe(false);break;case 2:if(!monitoring)requestMonitor();break;case 3:if(!cameraOn)startCamera();break;case 4:chooseUnit();break;case 5:if(!lastLightRequest.isEmpty()&&!lightObservedCorrect)observeLight();else requestControl("ON".equals(lastLightRequest)||lastLightRequest.isEmpty()&&telemetry!=null&&"1".equals(telemetry.led)?Protocol.Operation.LIGHT_OFF:Protocol.Operation.LIGHT_ON);break;case 6:if(motionPending)observeHome();else if(!stockHomeVerified)recordStockHome();else requestControl(Protocol.Operation.HOME_ALL);break;case 7:captureReference(null);break;}}
 void updateTest(){if(testText==null||testAction==null||testPass==null||testFail==null)return;boolean active=testActive&&step<tests.length;
 testText.setText(active?("Step "+(step+1)+"/"+tests.length+" • "+tests[step]+"\n"+directions[step]+"\n"+(evidence()?"Evidence available — tap Confirm step passed.":"Awaiting evidence.")):step>=tests.length?"Guided test complete. Export diagnostics below.":"No active guided test. Start when ready.");
 testAction.setEnabled(axisStep<0&&active&&!busy&&!controlDialog&&(step!=2||monitoring||validProbe)&&(step!=5||(!motionPending&&validProbe))&&(step!=6||motionPending||validProbe)&&(step!=7||!motionPending));if(active)testAction.setText(new String[]{"Check address","Run probe","Start live telemetry","Start camera","Choose units","Test light",motionPending?"Record homing result":"Home all axes","Capture reference"}[step]);else testAction.setText("Run current step");
 testPass.setEnabled(active&&evidence());testFail.setEnabled(active);}
 void finishStep(boolean pass){if(!testActive||step>=tests.length||pass&&!evidence())return;EditText note=new EditText(this);note.setHint(pass?"Optional note":"What went wrong?");new TracedBuilder().setTitle(pass?"Confirm result":"Report problem").setView(note).setPositiveButton("Save",(d,w)->{try{if(pass&&!evidence())return;if(pass&&step==0&&target()==null)return;JSONObject r=new JSONObject();r.put("step",step+1);r.put("title",tests[step]);r.put("expected",directions[step]);r.put("result",pass?"MANUAL_PASS_WITH_EVIDENCE":"MANUAL_FAIL");r.put("note",Protocol.redacted(note.getText().toString()));r.put("timestampMs",System.currentTimeMillis());results.put(r);log("TEST_RESULT",tests[step],testId,r.toString());step++;if(step>=tests.length){testActive=false;log("RESULT","guided test",testId,"finished; see individual results");}saveTest();updateTest();}catch(Exception e){log("ERROR","test",testId,e.toString());}}).setNegativeButton("Cancel",null).show();}
 byte[] snapshot()throws Exception{JSONObject j=new JSONObject();j.put("app","Printer Lab");j.put("version",VERSION);j.put("homeRelativePilot",true);if(studio!=null)j.put("fullApp",studio.diagnostics());if(wizard!=null)j.put("guidedWizard",wizard.diagnostics());j.put("referenceContinuity",referenceTracker==null?"NO_HOME":referenceTracker.state()+"; "+referenceTracker.reason());j.put("endstopAssistReferenceValid",assistReferenceValid);j.put("endstopAssistStatus",assistLastStatus);j.put("targetXYZ",targetValues()==null?"":Arrays.toString(targetValues()));j.put("known0321FaultRecovery",settings.getString("recovery0322",""));j.put("homeToneEnabled",settings.getBoolean("homeTone0322",true));j.put("homePilotLimitMm",HomeMotionPolicy.LIMIT);j.put("profileHomeHealthy",profileHomeHealthy);j.put("historicalZBothDirectionsVerifiedExport",true);j.put("homeVerificationRunning",homeVerifyRunning);j.put("homeVerificationAttempts",homeVerifyAttempts);j.put("homeVerificationConsecutive",homeVerifyConsecutive);j.put("homeVerificationOutcome",homeVerifyOutcome);j.put("homeVerificationDetail",homeVerifyDetail);j.put("endstopSample",telemetry==null?"":EndstopReport.sample(telemetry));j.put("jogResults",jogResults);j.put("archivedGuidedTests",archivedTests);j.put("archivedMappingRuns",archivedMappings);j.put("repeatZQualified",repeatZQualified());j.put("repeatZDownValidation",ZRepeatPolicy.details(Protocol.Operation.JOG_Z_REPEAT_DOWN,homeFrame,telemetry,zJogAmount));j.put("repeatZUpValidation",ZRepeatPolicy.details(Protocol.Operation.JOG_Z_REPEAT_UP,homeFrame,telemetry,zJogAmount));j.put("jogAmount",jogAmount);j.put("xyJogAmount",jogAmount);j.put("zJogAmount",zJogAmount);j.put("remoteHomeEvidence",remoteHomeEvidence);j.put("temperatureHistoryCount",temperatureHistory.points().size());j.put("zStage",zStage);j.put("zPlan",ZTrialPolicy.details(zStage==1?Protocol.Operation.JOG_Z_UP:Protocol.Operation.JOG_Z_DOWN,homeFrame,telemetry));j.put("jogFault",jogFault);j.put("jogFaultReason",jogFaultReason);j.put("jogMessage",jogMessage);j.put("jogActiveCommand",jogActive==null?"":jogActive.command);j.put("jogActiveReference",jogActive==null?"":jogActive.prepared.summary());j.put("jogActiveHome",jogActive==null?"":jogActive.home.rawText());j.put("jogPostflight",jogAfter==null?"":jogAfter.summary());j.put("jogPostflightHealthy",jogGood);j.put("temperatureUnit",unit.name());j.put("motionPending",motionPending);j.put("pendingMotionKind",pendingMotionKind);j.put("yTrialUsed",yTrialUsed);j.put("yTrialOutcome",yTrialOutcome);j.put("previousXTrialUsed",previousXTrialUsed);j.put("previousXTrialRecordedOutcome",previousXTrialOutcome);j.put("previousPhysicalMovementVerified",priorLeftVerified());j.put("returnReferenceSource",priorLeftSource());j.put("returnReferenceMatchesPrior",matchesPriorLeft(telemetry));j.put("historicalRightXUsed",priorRightUsed);j.put("historicalRightXOutcome",priorRightOutcome);j.put("historicalXBothDirectionsVerifiedExport",true);j.put("historicalYForwardVerifiedExport",true);j.put("historicalYBackwardVerifiedExport",true);j.put("homeRaw",homeFrame==null?"":homeFrame.rawText());j.put("homeRelative",homeFrame==null||!validProbe?"":homeFrame.display(telemetry));j.put("homeFrameMessage",homeFrameMessage);j.put("homeReferenceValid",homeFrame!=null);j.put("allHomeFlagsActive",homeFrame==null?null:homeFrame.allHomeFlagsActive);j.put("centerPositioning",centerPositioning);j.put("centerVerified",centerEvidence!=null);j.put("centerMessage",centerMessage);j.put("centerEvidence",centerEvidence==null?"":centerEvidence.summary());j.put("xyStage",xyStage);j.put("xyStopped",xyStopped);j.put("xyStopReason",xyStopReason);j.put("xyAttempted",xyAttempted);j.put("xyResults",xyResults);j.put("xyCurrentStep",xyCurrent()==null?"COMPLETE":xyCurrent().name());j.put("xyCurrentCommand",xyPlan==null?"":xyPlan.command);j.put("xyCurrentEligible",xyPlan!=null&&xyPlan.validFor(xyCurrent(),telemetry,false));j.put("xyPostflightHealthy",xyGood);j.put("xyBefore",xyBefore==null?"":xyBefore.summary());j.put("xyAfter",xyAfter==null?"":xyAfter.summary());j.put("yPrepBlockReason",yPrepBlockReason());j.put("yTrialBlockReason",yTrialBlockReason());j.put("yPrepOutcome",yPrepOutcome);j.put("yPreparedReference",yTrialReference==null?"":yTrialReference.summary());j.put("yPreparedFresh",freshYReference());j.put("localMonitorConfirmed",localMonitorConfirmed);j.put("localPausedPattern",ControlPolicy.localPaused(telemetry));j.put("jobFileEvidence",telemetry==null||!telemetry.currentFileKnown?"UNKNOWN":telemetry.currentFileEmpty?"EMPTY":"PRESENT");j.put("stockHomeObservation",stockHomeObservation);j.put("stockHomeVerified",stockHomeVerified);j.put("homeRecoveryPromptShown",recoveryPromptShown);j.put("lastControl",lastControl);j.put("lightVerifiedReadback",lightVerified);j.put("lastLightRequest",lastLightRequest);j.put("lightObservation",lastLightObservation);j.put("lightObservedCorrect",lightObservedCorrect);j.put("controlAvailability",lastAvailability);j.put("homeObserved",homeObserved);j.put("positionReferences",references);j.put("axisMappingRun",axisRun);j.put("axisMappingOutcome",axisOutcome);j.put("axisMappingAttempts",axisAttempts);j.put("session",session);j.put("androidSdk",Build.VERSION.SDK_INT);j.put("status","candidate");j.put("targetEntered",Protocol.localIpv4(settings.getString("host","")));j.put("validProbe",validProbe);j.put("discoveryFound",foundDiscovery);j.put("cameraFrames",frames);j.put("pollSuccess",pollSuccess);j.put("monitoring",monitoring);j.put("lastUpdateMs",lastUpdate);j.put("telemetry",telemetry==null?"":telemetry.summary());j.put("exportedPreviously",exported);j.put("testSession",testId);j.put("testStep",step);j.put("testActive",testActive);j.put("tests",results);j.put("lastProbe",Protocol.redacted(lastProbe));j.put("telemetryService",TelemetryService.diagnostic());j.put("orientation",getResources().getConfiguration().orientation);DiagnosticLog.append(this,j);return j.toString().getBytes(StandardCharsets.UTF_8);}
 void export(){exportId=UUID.randomUUID().toString();log("REQUEST","export",exportId,"create JSON");try{pendingExport=null;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"printer-lab-v"+VERSION+"-diagnostics.json");startActivityForResult(i,42);}catch(Exception e){log("ERROR","export",exportId,android.util.Log.getStackTraceString(e));toast("Could not open export");}}
 @Override protected void onActivityResult(int request,int code,Intent data){super.onActivityResult(request,code,data);if(studio!=null&&studio.result(request,code,data))return;if(request!=42)return;if(code!=RESULT_OK||data==null||data.getData()==null){log("RESULT","export",exportId,"cancelled");return;}try{log("STATE","export destination selected",exportId,"capturing latest diagnostics, including background events");pendingExport=snapshot();int bytes=pendingExport.length;try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"w")){if(out==null)throw new IOException("No output stream");out.write(pendingExport);out.flush();}exported=true;log("RESULT","export",exportId,"saved bytes="+bytes);toast("Diagnostics saved ("+bytes+" bytes)");updateTest();}catch(Exception e){log("ERROR","export",exportId,android.util.Log.getStackTraceString(e));toast("Export failed");}finally{pendingExport=null;}}
 @Override public void onConfigurationChanged(android.content.res.Configuration configuration){super.onConfigurationChanged(configuration);log("STATE","orientation","","orientation="+configuration.orientation+"; retained activity and monitor; wanted="+TelemetryService.desired);updateControls();}
 @Override protected void onPause(){super.onPause();foreground=false;authorizationEpoch++;if(studio!=null)studio.resetArm();TelemetryService.visible=false;if(homeVerifyRunning){homeVerifyCancelled=true;main.removeCallbacks(homeVerifyClock);log("STATE","Home verification lifecycle","","cancelled because UI left foreground");}if(motionPending||homeVerifyRunning)invalidateHomeFrame("App left foreground during unresolved motion/Home verification; inspect and recover.");else suspendReference("App backgrounded; Home retained, awaiting fresh foreground readings.");stockHomeAt=-1;endAxisTest("Interrupted by background; restart required");referenceResume=false;monitoring=false;main.removeCallbacks(pollTick);if( monitorStatus!=null)monitorStatus.setText(TelemetryService.desired?"Background telemetry active • raw XYZ continues":"Telemetry stopped");log("STATE","app",session,"paused; handoff to foreground service; wanted="+TelemetryService.desired+"; pendingMotion="+motionPending);if(cameraOn)stopCamera("app backgrounded");}
 @Override protected void onResume(){super.onResume();foreground=true;TelemetryService.visible=true;
  if(!TelemetryService.desired&&!TelemetryService.running&&settings.getBoolean("telemetryWanted",false)&&!motionPending&&Protocol.localIpv4(settings.getString("host",""))&&!settings.getBoolean("telemetryHeld",false)){startBackground();}
  TelemetryService.Sample s=TelemetryService.latest;if(s!=null&&s.host.equals(settings.getString("host",""))&&s.time>=lastUpdate){telemetry=s.data;lastProbe=s.raw;lastUpdate=s.time;validProbe=s.data.complete&&StudioPolicy.viewPermitted(s.data);log("STATE","background sample restored","","background="+s.background+"; "+s.data.summary());}
  validProbe=false;if(referenceTracker!=null){referenceTracker.missing(SystemClock.elapsedRealtime(),"Resumed; fresh foreground pair required.");syncReferenceState(null,"resume");}
  if(TelemetryService.desired&&!TelemetryService.held&&!motionPending){monitoring=true;localMonitorConfirmed=true;validProbe=false;monitorStatus.setText("Live telemetry resumed • checking latest XYZ");main.removeCallbacks(pollTick);main.postDelayed(pollTick,350);}else{monitoring=false;if(TelemetryService.held){validProbe=false;monitorStatus.setText("Monitoring held • Connect / refresh when idle");}}
  renderTelemetry();updateControls();log("STATE","app",session,"resumed; monitoring="+monitoring+"; service="+TelemetryService.running);maybeShowHomeRecovery();}
 @Override protected void onDestroy(){foreground=false;authorizationEpoch++;TelemetryService.visible=false;homeVerifyCancelled=true;if(studio!=null)studio.close();main.removeCallbacks(homeVerifyClock);endAxisTest("Interrupted by close; restart required");main.removeCallbacks(pollTick);monitoring=false;if(cameraOn)stopCamera("destroy");log("STATE","app",session,"destroyed; background wanted="+TelemetryService.desired);if(TelemetryService.reference==referenceTracker)TelemetryService.reference=null;super.onDestroy();}
}
