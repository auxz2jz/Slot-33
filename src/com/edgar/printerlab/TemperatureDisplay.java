package com.edgar.printerlab;
import java.util.Locale;
public final class TemperatureDisplay {
 public enum Unit { CELSIUS, FAHRENHEIT, BOTH }
 public static String actual(String value,boolean fahrenheit){
  try{double c=Double.parseDouble(value);if(!Double.isFinite(c))return "—";double n=fahrenheit?c*9.0/5.0+32:c;return String.format(Locale.US,Math.abs(n-Math.rint(n))<0.0001?"%.0f°%s":"%.1f°%s",n,fahrenheit?"F":"C");}catch(Exception e){return "—";}
 }
 public static String target(String value,boolean fahrenheit){try{if(Double.parseDouble(value)==0)return "OFF";}catch(Exception ignored){}return actual(value,fahrenheit);}
 public static String pair(String a,String t,Unit u){if(u==Unit.BOTH)return pair(a,t,Unit.CELSIUS)+"\n"+pair(a,t,Unit.FAHRENHEIT);boolean f=u==Unit.FAHRENHEIT;return actual(a,f)+" / "+target(t,f);}
}
