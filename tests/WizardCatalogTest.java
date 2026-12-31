package com.edgar.printerlab;
import java.util.*;
public class WizardCatalogTest {
 public static void main(String[] args){
  Set<String> old=new HashSet<>(),done=new HashSet<>(Arrays.asList(WizardCatalog.PASSED_041)),ids=new HashSet<>();
  for(WizardCatalog.Step s:WizardCatalog.ORIGINAL)if(!old.add(s.id))throw new AssertionError(s.id);
  if(old.size()!=41||done.size()!=23||!old.containsAll(done))throw new AssertionError("archive counts");
  for(WizardCatalog.Step s:WizardCatalog.STEPS){if(!ids.add(s.id)||done.contains(s.id)||s.instructions.length()<70||s.expected.length()<20||s.page<0||s.page>6)throw new AssertionError(s.id);}
  for(String id:old)if(!done.contains(id)&&!ids.contains(id))throw new AssertionError("missing unfinished: "+id);
  if(ids.size()!=19||!ids.contains("bed-sensor-diagnosis")||!WizardCatalog.STEPS[WizardCatalog.STEPS.length-1].id.equals("export"))throw new AssertionError("remaining tests");
  System.out.println("PASS: 23 completed tests archived, 19 active including read-only cold diagnosis, all unfinished retained.");
 }
}
