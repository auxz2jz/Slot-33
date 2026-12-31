package com.edgar.printerlab;
/** Read-only diagnosis: never adjusts temperature or authorizes heater output. */
final class ColdSensorDiagnosis {
 static String evaluate(Telemetry t,double room,double screenNozzle,double screenBed,double measuredBed) {
  if(t==null||!t.complete||!StudioPolicy.readyNoJob(t)||!StudioPolicy.cool(t))return "Wait for complete idle, cool telemetry with both heater targets OFF.";
  if(!Double.isFinite(room)||room<15||room>30)return "Measure dry room temperature (15–30°C) before evaluating.";
  if(!Double.isFinite(screenNozzle)||!Double.isFinite(screenBed))return "Enter both current touchscreen readings in Celsius.";
  double n=StudioPolicy.number(t.nozzle), b=StudioPolicy.number(t.bed);
  if(!Double.isFinite(n)||!Double.isFinite(b))return "Raw sensor data missing; heating not authorized.";
  if(Math.abs(n-screenNozzle)>2||Math.abs(b-screenBed)>2)return "Touchscreen and network readings differ. Refresh; record discrepancy. Heating not authorized.";
  if(Math.abs(n-room)>5)return "Nozzle differs from measured room. Let fully acclimate and investigate before heating.";
  if(Double.isFinite(measuredBed)&&Math.abs(b-measuredBed)>5)return "Bed sensor does not agree with independent cold-plate measurement. Suspect sensor/wiring/firmware; do not heat or print.";
  if(Math.abs(b-room)>5||b<10){
   if(Double.isFinite(measuredBed))return "Bed is still colder than room or unsafe to heat. Let dry plate acclimate; if discrepancy persists, seek service. Do not bypass.";
   return "Bed reading differs from measured room. Compare cold bed with contact thermometer if available. Do not heat or print until resolved.";
  }
  return "Readings plausible after acclimation. Use Verify cold sensors separately if physically verified. Diagnosis does not authorize heating.";
 }
}
