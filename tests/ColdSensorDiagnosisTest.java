package com.edgar.printerlab;
import java.util.*;
public class ColdSensorDiagnosisTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static Telemetry temp(String readings){return new Telemetry(Release0323Test.fixture("X:80 Y:-75 Z:152.8","X-max:1 Y-max:1 Z-max:1","READY",readings,""));}
 public static void main(String[] args){
  Telemetry cold=temp("T0:17/0 B:3/0"),ok=temp("T0:17/0 B:17/0");
  check(cold.bed.equals("3"),"raw bed reading");
  check(!StudioPolicy.ambient(cold,17),"ambient mismatch");
  check(!StudioPolicy.block(StudioPolicy.Request.heat(StudioPolicy.Kind.BED,35),cold,true,true,false,false).isEmpty(),"low sensor blocks heat even if armed");
  check(ColdSensorDiagnosis.evaluate(cold,17,17,3,17).contains("does not agree"),"actual plate mismatch");
  check(ColdSensorDiagnosis.evaluate(cold,17,17,3,3).contains("acclimate"),"cold plate");
  check(ColdSensorDiagnosis.evaluate(cold,17,17,17,17).contains("differ"),"screen discrepancy");
  check(ColdSensorDiagnosis.evaluate(ok,17,17,17,17).contains("plausible"),"normal");
  check(StudioPolicy.block(StudioPolicy.Request.heat(StudioPolicy.Kind.BED,0),cold,true,false,false,false).isEmpty(),"off remains available");
  byte[] bytes="xgcode 1.0\n; PRINTER_LAB_UPLOAD_ONLY_V1\n".getBytes();
  String test="PL_TEST_1234567890abcdef.gx",normal="PL_1234567890abcdef.gx";
  check(PrintFileInspector.transferOnly(bytes),"fixture marker");
  check(StudioPolicy.requestValid(StudioPolicy.Request.upload(test,bytes)),"test transfer");
  check(!StudioPolicy.requestValid(StudioPolicy.Request.upload(normal,bytes)),"fixture cannot use printable name");
  check(!StudioPolicy.requestValid(StudioPolicy.Request.start(test,bytes.length)),"test cannot start remotely");
  System.out.println("PASS: cold mismatch cannot authorize heat; diagnostic classifications and upload-only start guard.");
 }
}
