package com.edgar.printerlab;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
/** File-format sniffing, NOT a slicer or validation of print motion/temperatures. */
final class PrintFileInspector {
 static String extension(String n){if(n==null)return "";int i=n.lastIndexOf('.');return i<0?"":n.substring(i+1).toLowerCase(Locale.ROOT);}
 static boolean extensionAllowed(String n){String e=extension(n);return e.equals("gx")||e.equals("g")||e.equals("gcode");}
 static boolean compatible(String n,byte[] bytes){
  if(!extensionAllowed(n)||bytes==null||bytes.length<8||bytes.length>StudioPolicy.MAX_FILE)return false;
  if(extension(n).equals("gx"))return new String(bytes,0,Math.min(10,bytes.length),StandardCharsets.US_ASCII).startsWith("xgcode 1.0");
  int count=Math.min(bytes.length,65536);
  for(int i=0;i<count;i++){int b=bytes[i]&255;if(b==0||b<9||b>13&&b<32)return false;}
  String head=new String(bytes,0,count,StandardCharsets.UTF_8);
  return java.util.regex.Pattern.compile("(?im)^\\s*(?:N\\d+\\s+)?(?:G0?1|G0|G28|M104|M140)(?:\\s|$)").matcher(head).find();
 }
 static final String TRANSFER_MARKER="; PRINTER_LAB_UPLOAD_ONLY_V1";
 static boolean transferOnly(byte[] bytes){
  if(bytes==null)return false;int len=Math.min(bytes.length,65536);
  return new String(bytes,0,len,StandardCharsets.ISO_8859_1).contains(TRANSFER_MARKER);
 }
 static String summary(String n,byte[] bytes){return extension(n).toUpperCase(Locale.ROOT)+" • "+bytes.length+" bytes • "+(compatible(n,bytes)?"recognized print-file format":"unrecognized or invalid format")+"; slicing and safe machine/toolpath settings must be verified separately.";}
 static double materialCost(double grams,double pricePerKg){return Double.isFinite(grams)&&Double.isFinite(pricePerKg)&&grams>=0&&grams<=10000&&pricePerKg>=0&&pricePerKg<=1000?grams*pricePerKg/1000:Double.NaN;}
}
