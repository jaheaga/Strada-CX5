#!/usr/bin/env bash
# Buscar la cámara frontal: contra cámaras de mentira en este mismo equipo. Después de assembleDebug; CLASES y SDK_JAR, para correrlo sin Gradle.
set -eu
root=$(cd "${1:-.}" && pwd)
classes=${CLASES:-$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes}
sdk=${SDK_JAR:-${ANDROID_HOME:-$HOME/android-sdk}/platforms/android-35/android.jar}
test -d "$classes" || { echo "Need assembleDebug"; exit 1; }
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT; cd "$tmp"
cat > Check.java <<'JAVA'
package com.stradaos.launcher;
import java.io.*;import java.net.*;import java.util.*;
public class Check {
 static int n;
 static void ok(String msg, boolean status){if(!status) throw new AssertionError(msg);System.out.println(++n+" PASS "+msg);}
 static List<String> asked=Collections.synchronizedList(new ArrayList<String>());
 /** kind: h264 (solo con /xxx.mov), h265 (en la raíz, a pedazos), mudo, web, enorme */
 static int fake(final String kind) throws Exception {
  final ServerSocket s=new ServerSocket(0,50,InetAddress.getByName("127.0.0.1"));
  Thread t=new Thread(()->{try{while(true){final Socket c=s.accept();new Thread(()->{try{
   BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()));String first=r.readLine();asked.add(first);while(r.readLine().length()>0);
   OutputStream o=c.getOutputStream();
   if(kind.equals("mudo")){Thread.sleep(4000);return;}
   if(kind.equals("web")){o.write("HTTP/1.1 400 Bad Request\r\n\r\n".getBytes());o.flush();c.close();return;}
   if(kind.equals("enorme")){byte[] b=new byte[65536];Arrays.fill(b,(byte)'x');for(int i=0;i<200;i++)o.write(b);return;}
   boolean d=first.startsWith("DESCRIBE"),here=kind.equals("h264")?first.contains("/xxx.mov"):true;
   String sdp="v=0\r\nm=video 0 RTP/AVP 96\r\na=rtpmap:96 "+(kind.equals("h264")?"H264":"H265")+"/90000\r\n";
   String a=!d?"RTSP/1.0 200 OK\r\nCSeq: 1\r\nPublic: DESCRIBE\r\n\r\n":here?"RTSP/1.0 200 OK\r\nCSeq: 1\r\nContent-Length: "+sdp.length()+"\r\n\r\n"+sdp:"RTSP/1.0 404 Not Found\r\nCSeq: 1\r\n\r\n";
   for(int i=0;i<a.length();i+=30){o.write(a.substring(i,Math.min(a.length(),i+30)).getBytes());o.flush();Thread.sleep(5);}
  }catch(Exception e){}}).start();}}catch(Exception e){}});t.setDaemon(true);t.start();return s.getLocalPort();
 }
 public static void main(String[] a) throws Exception {
  int p=fake("h264");CamaraBusca.Found f=CamaraBusca.look("127.0.0.1",p,null,800);
  ok("H.264 behind /xxx.mov",f.path.equals("/xxx.mov")&&f.codec.equals("H.264")&&f.url(p).equals("rtsp://127.0.0.1:"+p+"/xxx.mov"));
  asked.clear();CamaraBusca.look("127.0.0.1",p,"/xxx.mov",800);ok("the path that worked goes first",asked.size()==2&&asked.get(1).contains("/xxx.mov"));
  p=fake("h265");f=CamaraBusca.look("127.0.0.1",p,"/viejo.mov",800);ok("H.265 arriving in pieces",f.codec.equals("H.265")&&f.path.equals("/viejo.mov"));
  f=CamaraBusca.look("127.0.0.1",p,null,800);ok("the plain address of the guide",f.path.equals("")&&f.url(554).equals("rtsp://127.0.0.1/"));
  ok("a web page is not a camera",CamaraBusca.look("127.0.0.1",fake("web"),null,800)==null);
  long t=System.nanoTime();ok("one that says nothing does not hang",CamaraBusca.look("127.0.0.1",fake("mudo"),null,800)==null&&(System.nanoTime()-t)/1e9<3);
  ok("an endless answer is cut",CamaraBusca.look("127.0.0.1",fake("enorme"),null,800)==null);
  ok("nobody there",CamaraBusca.look("127.0.0.1",1,null,500)==null);
  List<String> v=CamaraBusca.around("192.168.43.7");ok("only the neighbours, never itself",v.size()==253&&!v.contains("192.168.43.7")&&v.contains("192.168.43.1")&&v.contains("192.168.43.254")&&CamaraBusca.around("x").isEmpty());
  List<CamaraBusca.Found> l=CamaraBusca.scan(CamaraBusca.around("127.0.0.9"),p,600);ok("the scan finds it",l.size()>=1&&l.get(0).codec.equals("H.265"));
  ok("nothing but questions",asked.size()>3&&asked.stream().allMatch(x->x.startsWith("OPTIONS")||x.startsWith("DESCRIBE")));
  ok("typed addresses",CamaraPage.clean(" 192.168.43.20 ").equals("rtsp://192.168.43.20/")&&CamaraPage.clean("rtsp://10.0.0.2:8554/live").equals("rtsp://10.0.0.2:8554/live")&&CamaraPage.clean("").equals("")&&CamaraPage.clean("hola")==null&&CamaraPage.clean("http://10.0.0.2")==null);
  System.exit(0);
 }
}
JAVA
javac -cp "$classes:$sdk" -d . Check.java
java -cp ".:$classes:$sdk" com.stradaos.launcher.Check && echo "cámara: todo bien"
