package com.edgar.printerlab;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.util.*;

public final class Protocol {
 public static final int PORT=8899;
 public static final String[] QUERIES={"~M115","~M105","~M114","~M119","~M27"};
 public interface Observer {void event(String kind,String cmd,String info);}
 public static boolean localIpv4(String h){if(h==null||!h.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return false;String[] a=h.split("\\.");int[] n=new int[4];for(int i=0;i<4;i++){n[i]=Integer.parseInt(a[i]);if(n[i]>255)return false;}return n[3]>0&&n[3]<255&&(n[0]==10||(n[0]==172&&n[1]>=16&&n[1]<=31)||(n[0]==192&&n[1]==168));}
 public static String redacted(String s){return s.replaceAll("(?im)^.*(?:serial|registration|mac address|wifi mac|password|token|secret|machine name|printer name|\\bSN\\s*:).*$","[identifier omitted]").replaceAll("(?i)\\b(?:[0-9a-f]{2}:){5}[0-9a-f]{2}\\b","[MAC]").replaceAll("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b","[IP]");}
 public static boolean accepted(String result){return result!=null&&result.toLowerCase(Locale.ROOT).matches("(?s).*\\bok\\s*$")&&!result.toLowerCase(Locale.ROOT).matches("(?s).*(error|unknown command|unsupported|busy|denied|failed).*");}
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
  boolean acquired=false;try{cb.event("REQUEST","~M601 S1","session request");String control=exchange(s,"~M601 S1");results.put("Session",control);cb.event("RESULT","~M601 S1",control);acquired=accepted(control);if(!acquired)throw new IOException("Control session not acknowledged; no queries sent");
  for(String cmd:QUERIES){cb.event("REQUEST",cmd,"read-only");try{String r=exchange(s,cmd);results.put(cmd,r);cb.event(accepted(r)?"RESULT":"ERROR",cmd,r);}catch(IOException e){cb.event("ERROR",cmd,e.getClass().getSimpleName()+": "+e.getMessage());results.put(cmd,"ERROR: "+e.getClass().getSimpleName());break;}}
  }finally{if(acquired){try{cb.event("REQUEST","~M602","release session");cb.event("RESULT","~M602",exchange(s,"~M602"));}catch(IOException e){cb.event("ERROR","~M602","session release: "+e.getClass().getSimpleName());}}}}
  return results;
 }
 public static List<String> discover() throws IOException {
  Set<String> found=new LinkedHashSet<>();try(DatagramSocket s=new DatagramSocket()){s.setSoTimeout(600);byte[] msg={0};s.send(new DatagramPacket(msg,msg.length,InetAddress.getByName("225.0.0.9"),PORT));long end=System.nanoTime()+3_000_000_000L;while(System.nanoTime()<end){try{byte[] b=new byte[1024];DatagramPacket p=new DatagramPacket(b,b.length);s.receive(p);String ip=p.getAddress().getHostAddress();if(p.getLength()==140&&localIpv4(ip))found.add(ip);}catch(SocketTimeoutException ignored){}}}return new ArrayList<>(found);
 }
}
