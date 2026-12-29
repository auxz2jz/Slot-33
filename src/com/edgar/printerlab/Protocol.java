package com.edgar.printerlab;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.util.*;

public final class Protocol {
 public static final int PORT=8899;
 public static final String[] QUERIES={"~M115","~M105","~M114","~M119","~M27"};
 public interface Observer {void event(String kind,String cmd,String info);}
 public static boolean localIpv4(String h){if(h==null||!h.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return false;String[] a=h.split("\\.");int[] n=new int[4];for(int i=0;i<4;i++){n[i]=Integer.parseInt(a[i]);if(n[i]>255)return false;}return n[3]>0&&n[3]<255&&(n[0]==10||(n[0]==172&&n[1]>=16&&n[1]<=31)||(n[0]==192&&n[1]==168));}
 public static String redacted(String s){return s.replaceAll("(?im)^.*(?:serial|registration|mac address|wifi mac|password|token|secret|machine name|printer name|currentfile|\\bSN\\s*:).*$","[identifier omitted]").replaceAll("(?i)\\b(?:[0-9a-f]{2}:){5}[0-9a-f]{2}\\b","[MAC]").replaceAll("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b","[IP]");}
 public static boolean accepted(String result){return result!=null&&result.toLowerCase(Locale.ROOT).matches("(?s).*\\bok\\s*$")&&!result.toLowerCase(Locale.ROOT).matches("(?s).*(error|unknown command|unsupported|busy|denied|failed).*");}
 public static boolean controlGranted(String s){return accepted(s)&&s.toLowerCase(Locale.ROOT).contains("control success");}
 public static boolean controlReleased(String s){return accepted(s)&&s.toLowerCase(Locale.ROOT).contains("control release");}
 static String exchange(Socket s,String command)throws IOException{
  if(!command.equals("~M601 S1")&&!command.equals("~M602")&&!Arrays.asList(QUERIES).contains(command))throw new IllegalArgumentException("Only fixed read-only probes allowed");
  s.getOutputStream().write((command+"\r\n").getBytes(StandardCharsets.US_ASCII));s.getOutputStream().flush();
  ByteArrayOutputStream buf=new ByteArrayOutputStream();long deadline=System.nanoTime()+4_000_000_000L;InputStream in=s.getInputStream();
  while(buf.size()<32768&&System.nanoTime()<deadline){try{int b=in.read();if(b<0)break;buf.write(b);if(b=='\n'&&buf.toString("UTF-8").trim().toLowerCase(Locale.ROOT).matches("(?s).*\\bok\\s*$"))break;}catch(SocketTimeoutException e){if(buf.size()>0)break;throw e;}}
  if(buf.size()==0)throw new EOFException("Printer returned no data");
  return redacted(buf.toString("UTF-8").trim());
 }
 public static Map<String,String> probe(String host,int port,Observer cb)throws IOException{
  Map<String,String> results=new LinkedHashMap<>();try(Socket s=new Socket()){s.connect(new InetSocketAddress(host,port),3500);s.setSoTimeout(2500);cb.event("STATE","TCP","connected");
  boolean acquired=false;try{cb.event("REQUEST","~M601 S1","session request");String control=exchange(s,"~M601 S1");results.put("Session",control);cb.event("RESULT","~M601 S1",control);acquired=controlGranted(control);if(!acquired)throw new IOException("Control session not acknowledged; no queries sent");
  for(String cmd:QUERIES){cb.event("REQUEST",cmd,"read-only");try{String r=exchange(s,cmd);results.put(cmd,r);cb.event(accepted(r)?"RESULT":"ERROR",cmd,r);if(!accepted(r))break;}catch(IOException e){cb.event("ERROR",cmd,e.getClass().getSimpleName()+": "+e.getMessage());results.put(cmd,"ERROR: "+e.getClass().getSimpleName());break;}}
  }finally{if(acquired){try{cb.event("REQUEST","~M602","release session");String release=exchange(s,"~M602");results.put("~M602",release);cb.event(controlReleased(release)?"RESULT":"ERROR","~M602",release);}catch(IOException e){results.put("~M602","ERROR: "+e.getClass().getSimpleName());cb.event("ERROR","~M602","session release: "+e.getClass().getSimpleName());}}}}
  return results;
 }
 public static boolean discoveryPacket(byte[] b,int len){return len==140&&b.length>=140&&((b[132]&255)<<8|(b[133]&255))==PORT;}
 public static List<String> discover(InetAddress local,NetworkInterface iface,Observer cb) throws IOException {
  Set<String> found=new LinkedHashSet<>();int packets=0,rejected=0;
  try(MulticastSocket s=new MulticastSocket(null)){
   s.setReuseAddress(false);
   try{s.bind(new InetSocketAddress(local,18001));}catch(BindException e){s.bind(new InetSocketAddress(local,0));}
   if(iface!=null)s.setNetworkInterface(iface);
   s.setTimeToLive(1);s.setSoTimeout(250);
   InetAddress group=InetAddress.getByName("225.0.0.9");
   byte[] basic={0};byte[] alternate=null;
   if(local instanceof Inet4Address){alternate=new byte[8];System.arraycopy(local.getAddress(),0,alternate,0,4);alternate[4]=(byte)(s.getLocalPort()>>8);alternate[5]=(byte)s.getLocalPort();}
   cb.event("STATE","discover","Wi-Fi interface selected="+(iface!=null)+"; optional alternate probe="+(alternate!=null));
   long end=System.nanoTime()+4_000_000_000L, next=0;int sends=0;
   while(System.nanoTime()<end){
    if(sends<3&&System.nanoTime()>=next){s.send(new DatagramPacket(basic,basic.length,group,PORT));if(alternate!=null)s.send(new DatagramPacket(alternate,alternate.length,group,19000));sends++;next=System.nanoTime()+900_000_000L;}
    try{byte[] b=new byte[1024];DatagramPacket p=new DatagramPacket(b,b.length);s.receive(p);packets++;String ip=p.getAddress().getHostAddress();if(discoveryPacket(b,p.getLength())&&localIpv4(ip))found.add(ip);else rejected++;}catch(SocketTimeoutException ignored){}
   }
  }cb.event("RESULT","discovery packets","received="+packets+" rejected="+rejected+" validated="+found.size());return new ArrayList<>(found);
 }
}
