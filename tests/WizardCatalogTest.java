package com.edgar.printerlab;
import java.util.*;
public class WizardCatalogTest {
 public static void main(String[] args){
  Set<String> ids=new HashSet<>();for(WizardCatalog.Step s:WizardCatalog.STEPS){if(!ids.add(s.id)||s.instructions.length()<70||s.expected.length()<20||s.page<0||s.page>6)throw new AssertionError(s.id);}
  for(String id:new String[]{"home","local-x","local-y","local-z","rotation","jog-xl","jog-xr","jog-yf","jog-yb","jog-zd","jog-zu","go-to","assist","light-repeat","camera","snapshot","import","file-export","upload","fan-on","fan-off","cold","bed-low","bed-off","nozzle-low","nozzle-off","custom-heat","spool","accessories","maintenance","print-start","print-monitor","print-pause","print-resume","print-cancel","export"})if(!ids.contains(id))throw new AssertionError("Missing: "+id);
  if(!WizardCatalog.STEPS[WizardCatalog.STEPS.length-1].id.equals("export"))throw new AssertionError("export last");
  System.out.println("PASS: "+ids.size()+" unique guided steps, actionable instructions, expected outcomes and all important feature groups.");
 }
}
