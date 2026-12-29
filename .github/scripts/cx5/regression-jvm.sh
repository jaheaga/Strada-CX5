#!/usr/bin/env bash
# After assembleDebug run from the project root or pass the project path.
set -eu
root=$(cd "${1:-.}" && pwd)
classes=$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes
sdk=${ANDROID_HOME:-$HOME/android-sdk}/platforms/android-35/android.jar
test -f "$sdk" && test -d "$classes" || { echo "Need API 35 and assembleDebug"; exit 1; }
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cd "$tmp"
cat > SystemClock.java <<'JAVA'
package android.os;
public class SystemClock { public static long now=60000; public static long elapsedRealtime(){return now;} }
JAVA
cat > Looper.java <<'JAVA'
package android.os;
public class Looper {public static Looper getMainLooper(){return new Looper();}}
JAVA
cat > Handler.java <<'JAVA'
package android.os;
public class Handler {public Handler(Looper l){} public boolean post(Runnable r){r.run();return true;}}
JAVA
cat > Process.java <<'JAVA'
package android.os;
public class Process {public static void setThreadPriority(int i){}}
JAVA
cat > Log.java <<'JAVA'
package android.util;
public class Log {public static int i(String a,String b){return 0;}}
JAVA
cat > Context.java <<'JAVA'
package android.content;
public class Context {
 public SharedPreferences prefs;
 public Context getApplicationContext(){return this;}
 public SharedPreferences getSharedPreferences(String name,int mode){return prefs;}
}
JAVA
cat > Check.java <<'JAVA'
package com.stradaos.launcher;
import java.util.*;
import java.lang.reflect.Method;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import android.content.*;
import android.os.SystemClock;
class I18n {static String t(CharSequence s){return s.toString();} static Locale loc=Locale.US;}
class Elm {
 List<String> sent=new ArrayList<String>();
 String reject="ATSH726";
 String cmd(String c,int t) throws IOException {
  sent.add(c);
  if(c.equals(reject)) return "?";
  if(c.equals("22D922")) return "62D922AA";
  return c.startsWith("AT")?"OK":"NODATA";
 }
}
class LiveMapView {static OfflineMap fileMap; static void loadFile(Context c){}}
class Net {
 static Queue<HttpURLConnection> replies=new LinkedList<HttpURLConnection>();
 static void init(Context c){}
 static HttpURLConnection open(String url,int timeout){return replies.remove();}
 static void send(final byte[] data,final String range)throws Exception{
  replies.add(new HttpURLConnection(new URL("https://example.invalid")){
   public void disconnect(){} public void connect(){} public boolean usingProxy(){return false;}
   public int getResponseCode(){return range==null?200:206;}
   public String getHeaderField(String name){return name.equals("Content-Length")?String.valueOf(data.length):name.equals("Content-Range")?range:null;}
   public InputStream getInputStream(){return new ByteArrayInputStream(data);}
  });
 }
}
public class Check {
 static int n;
 static void ok(String msg, boolean status){if(!status) throw new AssertionError(msg);System.out.println(++n+" PASS "+msg);}
 static Map<String,Object> values=new HashMap<String,Object>();
 static Object mock(Class<?> type){
  return java.lang.reflect.Proxy.newProxyInstance(Check.class.getClassLoader(),new Class[]{type},(proxy,m,args)->{
   String a=m.getName();
   if(a.equals("edit"))return mock(SharedPreferences.Editor.class);
   if(a.equals("getAll"))return new HashMap<String,Object>(values);
   if(a.startsWith("get"))return values.getOrDefault(args[0],args[1]);
   if(a.startsWith("put"))values.put((String)args[0],args[1]);
   if(a.equals("remove"))values.remove(args[0]);
   if(a.equals("commit"))return true;
   return proxy;
  });
 }
 static void download(Context c,Path dest)throws Exception{
  values.put("map_dl_path","test.map");values.put("map_dl_dest",dest.toString());
  java.util.concurrent.CountDownLatch latch=new java.util.concurrent.CountDownLatch(1);
  MapDownload.onFinish=latch::countDown;
  MapDownload.resume(c);
  if(!latch.await(8,java.util.concurrent.TimeUnit.SECONDS))throw new AssertionError("download timeout");
 }
 static byte[] map()throws Exception{
  ByteArrayOutputStream b=new ByteArrayOutputStream(); DataOutputStream d=new DataOutputStream(b);
  d.writeBytes("mapsforge binary OSM");d.writeInt(72);d.writeInt(5);d.writeLong(101);d.writeLong(0);
  for(int i=0;i<4;i++)d.writeInt(0);
  d.writeShort(256);d.writeByte(8);d.writeBytes("Mercator");d.writeByte(0);d.writeInt(0);
  d.writeByte(1);d.write(new byte[3]);d.writeLong(96);d.writeLong(5);d.write(new byte[5]);return b.toByteArray();
 }
 public static void main(String[] args)throws Exception{
  ok("valid no DTC",CarFaults.parse("5902FF").isEmpty());
  ok("single active DTC",CarFaults.parse("5902FF12340009").get(0).startsWith("P1234-00"));
  ok("demo multiframe with padding",CarFaults.parse("00B\r0:5902FF512A77\r1:09C0010008AAAA").size()==2);
  String[] broken={"5902","007\r0:5902FF1234","00B\r0:5902FF12340009","00B\r0:5902FF512A77\r2:09C0010008AAAA","5902FF12","5902FF\rNODATA","7F1931","5902FF\r5902FF"};
  for(String r:broken)ok("reject "+r.replace('\r',' '),CarFaults.parse(r)==null);
  // tal como contestaron en el carro el 28 dic. 2026
  ok("737 pide esperar y luego contesta",CarFaults.parse("7F1978\r00F\r0:5902CAF00049\r1:40942900409A55\r2:00400000000000").isEmpty());
  ok("esperar y luego una falla",CarFaults.parse("7F1978\r7F1978\r59027B4023622B").size()==1);
  ok("solo pide esperar",CarFaults.parse("7F1978")==null);
  ok("760 real",CarFaults.parse("59027B4023622B").get(0).startsWith("C0023-62"));
  ok("756 real",CarFaults.parse("5902CB50206808").get(0).startsWith("C1020-68"));
  ok("726 real, seis tramas",CarFaults.parse("02F\r0:59024A908788\r1:40908888409092\r2:1140909A124090\r3:A8124093D21240\r4:9C841240C00188\r5:40C1646840C298\r6:6840F000564000").isEmpty());
  ok("gearbox valid",Cx5Tires.value("621E1C04D4",0x1e1c,1)==212);
  ok("no fabricated byte",Cx5Tires.value("621E1C04\rNO DATA",0x1e1c,1)==-1);
  ok("correct fourth tire",Cx5Tires.value("62C901ABACADAE",0xc901,3)==174);
  ok("reject wrong DID",Cx5Tires.value("62D923AA",0xd922)==-1);
  Cx5Scan job; Elm e=new Elm();job=Cx5Scan.request(true);Cx5Scan.poll(null,e);
  ok("adapter rejected before reads",!e.sent.contains("22D922") && job.result.contains("escáner"));
  ok("engine restored after rejection",e.sent.containsAll(Arrays.asList("ATSH7DF","ATCRA","ATAR")));
  e=new Elm();e.reject="ATCRA72E";job=Cx5Scan.request(true);Cx5Scan.poll(null,e);
  ok("filter rejection",!e.sent.contains("22D922") && e.sent.contains("ATSH7DF"));
  e=new Elm();e.reject="";job=Cx5Scan.request(true);Cx5Scan.poll(null,e);ok("valid 34 psi",job.result.contains("34 psi"));
  Context c=new Context(); c.prefs=(SharedPreferences)mock(SharedPreferences.class);
  values.put("found","");
  e=new Elm(){String cmd(String cmd,int t)throws IOException{return cmd.equals("1902FF")?"5902":super.cmd(cmd,t);}};
  job=Cx5Scan.request(false);Cx5Scan.poll(c,e);
  ok("truncated fault report never clean",job.result.contains("No contestaron")&&!job.result.contains("Sin fallas guardadas"));
  ok("engine restored after incomplete scan",e.sent.contains("ATSH7DF"));
  e=new Elm(){String cmd(String cmd,int t)throws IOException{return cmd.equals("1902FF")?"5902FF":super.cmd(cmd,t);}};
  job=Cx5Scan.request(false);Cx5Scan.poll(c,e);ok("complete report clean",job.result.contains("Sin fallas guardadas"));
  e=new Elm(){String cmd(String cmd,int t)throws IOException{if(cmd.equals("22D922"))throw new IOException("test");return super.cmd(cmd,t);}};
  e.reject="";
  try{job=Cx5Scan.request(true);Cx5Scan.poll(null,e);throw new AssertionError();}catch(IOException expected){ok("restore after failed data read",e.sent.contains("ATSH7DF"));}
  e=new Elm();e.reject="ATSH7DF";
  try{job=Cx5Scan.request(true);Cx5Scan.poll(null,e);throw new AssertionError();}catch(IOException expected){ok("failed engine restoration reaches reconnect path",Collections.frequency(e.sent,"ATSH7DF")==2);}
  job=Cx5Scan.request(false);
  ok("one request at a time",job!=null && Cx5Scan.request(true)==null);
  job.cancel();Cx5Scan next=Cx5Scan.request(true);job.cancel();
  ok("stale cancellation cannot cancel retry",next!=null&&Cx5Scan.request(false)==null);
  SystemClock.now+=45001;e=new Elm();Cx5Scan.poll(c,e);
  ok("expired request sends nothing",next.finished&&next.result==null&&e.sent.isEmpty());
  job=Cx5Scan.request(false);
  e=new Elm(){String cmd(String cmd,int t)throws IOException{if(cmd.equals("1902FF"))SystemClock.now+=180001;return super.cmd(cmd,t);}};
  Cx5Scan.poll(c,e);
  ok("stop after worker deadline",Collections.frequency(e.sent,"1902FF")==1 && e.sent.contains("ATSH7DF") && job.finished && job.result==null);
  final Cx5Scan tire=Cx5Scan.request(true);
  e=new Elm(){String cmd(String cmd,int t)throws IOException{if(cmd.equals("22D922")){tire.cancel();if(Cx5Scan.request(false)!=null)throw new AssertionError("overlap");}return super.cmd(cmd,t);}};
  e.reject="";Cx5Scan.poll(c,e);
  ok("cancel during read restores engine",!e.sent.contains("22D926")&&e.sent.contains("ATSH7DF")&&tire.finished&&tire.result==null);
  final Cx5Scan moving=Cx5Scan.request(false);
  e=new Elm(){String cmd(String cmd,int t)throws IOException{if(cmd.startsWith("ATCRA"))moving.moving=true;return super.cmd(cmd,t);}};
  Cx5Scan.poll(c,e);
  ok("movement stops next diagnostic read",!e.sent.contains("1902FF")&&e.sent.contains("ATSH7DF")&&moving.result.contains("Se detuvo"));
  values.put("car_trip_at",System.currentTimeMillis()-29*60000);values.put("car_trip_m",10000f);
  CarTrip.load(c.prefs);ok("restore before deadline",CarTrip.km()==10);
  SystemClock.now+=120000;ok("trip expires across reboot",CarTrip.km()==0);
  CarTrip.add(c.prefs,1000);ok("fresh trip",CarTrip.km()==1 && CarTrip.minutes()==0);
  SystemClock.now+=60000;CarTrip.add(c.prefs,1000);ok("normal travel",CarTrip.km()==2 && CarTrip.minutes()==1);
  SystemClock.now+=181000;CarTrip.add(c.prefs,1000);ok("exclude long stop",CarTrip.minutes()==1);
  Method read=Cx5Car.class.getDeclaredMethod("read",int.class,byte[].class);read.setAccessible(true);
  read.invoke(null,2,new byte[]{0,0});read.invoke(null,17,new byte[]{(byte)150});read.invoke(null,11,new byte[]{0,100});
  ok("fresh doors",Cx5Car.doorsText().equals("Cerradas"));
  ok("fresh temperature",Cx5Car.coolantText().contains("110"));
  ok("fresh fuel",Cx5Car.fuelText(0).contains("km/L"));
  SystemClock.now+=150000;read.invoke(null,2,new byte[]{0});read.invoke(null,17,new byte[0]);read.invoke(null,11,new byte[]{0});
  ok("short frames cannot refresh doors",Cx5Car.doorsText().equals("Sin confirmar"));
  ok("expired temperature",Cx5Car.coolantText().equals("Sin dato"));
  ok("expired fuel",Cx5Car.fuelText(0).equals("Sin dato"));
  read.invoke(null,2,new byte[]{0,0});ok("unchanged valid frame refreshes",Cx5Car.live(2));
  boolean readOnly=true,blocked=true,ranges=true;
  for(int g=0;g<Cx5Options.GROUPS.length;g++)for(int k=0;k<Cx5Options.size(g);k++){
    int code=Cx5Options.code(g,k);
    if(g>=Cx5Options.SAFETY)readOnly&=code<0;
    if(code<0)continue;
    int count=Cx5Options.choices(g,k).length;
    ranges&=!Cx5Options.allowed(code,-1) && !Cx5Options.allowed(code,count);
    for(int v=0;v<count;v++)ranges&=Cx5Options.allowed(code,v);
  }
  for(int v=0;v<256;v++)blocked&=!Cx5Options.allowed(0x14,v);
  ok("driver-assistance groups read-only",readOnly);
  ok("excluded code remains blocked",blocked);
  ok("option boundaries",ranges);
  read.invoke(null,9,new byte[]{0,0});SystemClock.now++;CarSets.sent(0,3,1);
  ok("waiting for confirmation",CarSets.busy()&&CarSets.note(0,3).contains("Esperando"));
  SystemClock.now+=3100;
  ok("timeout preserves actual state",!CarSets.busy()&&CarSets.note(0,3).contains("no lo confirmó")&&Cx5Options.current(0,3)==0);
  read.invoke(null,9,new byte[]{0,64});
  ok("late confirmation",CarSets.note(0,3)==null&&Cx5Options.current(0,3)==1);
  for(String h:new String[]{null,"bytes 101-199/500","bytes 100-199/199","bytes 100-200/500","bytes 100-199/*","bytes 100-99/500"}){
   try{MapRange.parse(h,100,100);throw new AssertionError(h);}catch(IOException expected){ok("reject range "+h,true);}
  }
  ok("bounded range",Arrays.equals(MapRange.parse("bytes 100-199/500",100,100),new long[]{200,500}));
  Method w=Backup.class.getDeclaredMethod("writeFile",File.class,String.class,String.class);w.setAccessible(true);
  File directory=new File(".");
  File f=(File)w.invoke(null,directory,"auto.json","old"); w.invoke(null,directory,"auto.json","new");
  ok("backup replacement",Files.readString(f.toPath()).equals("new"));
  Files.createDirectory(Paths.get("auto.json.tmp"));
  try{w.invoke(null,directory,"auto.json","bad");throw new AssertionError();}catch(java.lang.reflect.InvocationTargetException ex){ok("failed staging keeps previous backup",ex.getCause() instanceof IOException && Files.readString(f.toPath()).equals("new"));}
  Path dest=Paths.get("area.map").toAbsolutePath();Files.writeString(dest,"previous");
  Net.send(new byte[32],null);download(c,dest);
  ok("invalid map keeps old file",!MapDownload.finishedOk && Files.readString(dest).equals("previous"));
  byte[] map=map(); Files.write(Paths.get(dest+".part"),Arrays.copyOf(map,20));
  Net.send(Arrays.copyOfRange(map,20,60),"bytes 20-59/101");Net.send(Arrays.copyOfRange(map,60,101),"bytes 60-100/101");
  download(c,dest);
  ok("resume two ranges then promote",MapDownload.finishedOk && Arrays.equals(Files.readAllBytes(dest),map));
  ok("clear resume state only at completion",!values.containsKey("map_dl_path")&&dest.toString().equals(values.get("map_file")));
 }
}
JAVA
javac -cp "$classes:$sdk" -d . *.java
java -cp ".:$classes:$sdk" com.stradaos.launcher.Check
