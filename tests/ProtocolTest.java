package com.edgar.printerlab;
import java.net.*;import java.io.*;import java.util.*;
public class ProtocolTest {
 public static void main(String[] args)throws Exception{
  if(!Protocol.localIpv4("192.168.1.7")||Protocol.localIpv4("8.8.8.8")||Protocol.localIpv4("192.168.1.999"))throw new AssertionError("IP validation");
  if(!Protocol.accepted("CMD M601 Received.\nControl Success.\nok")||Protocol.accepted("error\nok"))throw new AssertionError("ack");
  if(!Protocol.redacted("Serial: secret\nIP: 192.168.1.5").contains("[IP]")||Protocol.redacted("Serial: secret").contains("secret"))throw new AssertionError("redaction");
  try(ServerSocket server=new ServerSocket(0)){List<String> commands=Collections.synchronizedList(new ArrayList<>());Thread mock=new Thread(()->{try(Socket c=server.accept()){BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()));String line;while((line=r.readLine())!=null){commands.add(line);c.getOutputStream().write(("CMD "+line+" Received.\r\nok\r\n").getBytes("UTF-8"));c.getOutputStream().flush();if(line.equals("~M602"))break;}}catch(Exception e){throw new RuntimeException(e);}});mock.start();Map<String,String> result=Protocol.probe("127.0.0.1",server.getLocalPort(),(k,c,m)->{});mock.join(2000);if(result.size()!=6||commands.size()!=7||!commands.get(0).equals("~M601 S1")||!commands.get(6).equals("~M602"))throw new AssertionError(commands.toString());System.out.println("PASS: private IP validation, redaction, acknowledgements, read-only TCP framing and session release");}
 }
}
