#!/usr/bin/env bash
# After assembleDebug run from the project root or pass the project path.
set -eu
root=$(cd "${1:-.}" && pwd)
classes=${CLASES:-$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes}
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
public class Handler {
 // lo que se deja para después espera en la lista, con su hora, hasta que la prueba lo corra
 public static java.util.List<Object[]> later=new java.util.ArrayList<Object[]>();
 public Handler(Looper l){} public boolean post(Runnable r){r.run();return true;}
 public boolean postDelayed(Runnable r,long ms){later.add(new Object[]{SystemClock.now+ms,r});return true;}
 public void removeCallbacks(Runnable r){for(java.util.Iterator<Object[]> i=later.iterator();i.hasNext();)if(i.next()[1]==r)i.remove();}
 public void handleMessage(Message m){}
 public static void pass(long ms){
  long end=SystemClock.now+ms;
  while(true){Object[] n=null;for(Object[] o:later)if((Long)o[0]<=end&&(n==null||(Long)o[0]<(Long)n[0]))n=o;
   if(n==null)break;later.remove(n);SystemClock.now=Math.max(SystemClock.now,(Long)n[0]);((Runnable)n[1]).run();}
  SystemClock.now=end;
 }
}
JAVA
cat > Message.java <<'JAVA'
package android.os;
public class Message {public int what,arg1,arg2;public Object obj;}
JAVA
cat > Build.java <<'JAVA'
package android.os;
public class Build {public static class VERSION {public static int SDK_INT=31;}}
JAVA
cat > PackageManager.java <<'JAVA'
package android.content.pm;
public class PackageManager {public static boolean tw=true; public static class NameNotFoundException extends Exception {}
 public PackageInfo getPackageInfo(String p,int f)throws NameNotFoundException{if(!tw)throw new NameNotFoundException();return null;}}
JAVA
cat > ContentResolver.java <<'JAVA'
package android.content;
public class ContentResolver {}
JAVA
cat > Settings.java <<'JAVA'
package android.provider;
public class Settings {public static class System {public static String id="558";public static String getString(android.content.ContentResolver c,String k){return id;}}}
JAVA
cat > TWUtil.java <<'JAVA'
package android.tw.john;
import android.os.*;
// la unidad: anota lo que le llega; las órdenes las cuenta aparte de las preguntas
public class TWUtil {
 public static java.util.List<String> orders=new java.util.ArrayList<String>(); public static int asked;
 public static Handler heard;
 public int open(short[] c){return 0;} public void start(){}
 public void addHandler(String n,Handler h){heard=h;}
 public int write(int w,int a){if(w==0x101&&a==255)asked++;else orders.add(w+","+a);return 1;}
 public int write(int w,int a,int b){orders.add(w+","+a+","+b);return 1;}
 public int write(int w,int a,int b,Object o){orders.add(w+","+a+","+b+",obj");return 1;}
}
JAVA
cat > Process.java <<'JAVA'
package android.os;
public class Process {public static void setThreadPriority(int i){}}
JAVA
cat > Log.java <<'JAVA'
package android.util;
public class Log {public static int i(String a,String b){return 0;} public static int w(String a,String b){return 0;}}
JAVA
cat > Context.java <<'JAVA'
package android.content;
public class Context {
 public SharedPreferences prefs;
 public Context getApplicationContext(){return this;}
 public android.content.pm.PackageManager getPackageManager(){return new android.content.pm.PackageManager();}
 public ContentResolver getContentResolver(){return new ContentResolver();}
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
 // los 52 bytes que contestó la unidad el 29 dic. 2026
 static final String ROCK="0A1412121410 0A0C0E0F100E10101216 0D 16161616161616161616161616161616 01071B0005000500000809000000000000 0007".replace(" ","");
 static byte[] hex(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(2*i,2*i+2),16);return b;}
 static byte[] eq(int... change){byte[] b=hex(ROCK);for(int i=0;i<change.length;i+=2)b[change[i]]=(byte)change[i+1];return b;}
 static void reply(byte[] b){android.os.Message m=new android.os.Message();m.what=0x101;m.obj=b;android.tw.john.TWUtil.heard.handleMessage(m);}
 static void equalizer()throws Exception{
  List<String> sent=android.tw.john.TWUtil.orders; Context c=new Context(); c.prefs=(SharedPreferences)mock(SharedPreferences.class); int[] painted={0};
  Runnable page=()->painted[0]++;
  EqState r=EqState.parse(eq());
  ok("eq real bytes",r.name().equals("Rock")&&Arrays.equals(r.db,new int[]{6,4,4,6,2,-4,-2,0,1,2,0,2,2,4,8,-1})&&r.frontRear==8&&r.leftRight==9);
  boolean bad=EqState.parse(null)==null;
  for(int n=0;n<120;n++)bad&=(EqState.parse(Arrays.copyOf(eq(),n))!=null)==(n==52);
  ok("eq only 52 bytes",bad);
  bad=true;for(int p=0;p<256;p++)bad&=(EqState.parse(eq(0,p))!=null)==(p==1||p>=6&&p<=13);
  ok("eq unknown profile is no reading",bad);
  ok("eq bad gain or balance is no reading",EqState.parse(eq(3,29))==null&&EqState.parse(eq(42,19))==null&&EqState.parse(eq(43,255))==null);
  ok("eq custom profile",EqState.parse(eq(0,1,1,12)).custom()&&EqState.parse(eq(0,1,1,12)).db[0]==0);
  bad=true;int good=0;
  for(int a=-2;a<=300;a++)for(int v=-300;v<=300;v++)if(EqLink.allowed(a,v)){good++;bad&=a==0&&v>=6&&v<=13||(a==42||a==43)&&v>=0&&v<=18;}
  ok("eq whitelist: only 0, 42 and 43 in range",bad&&good==8+19+19);
  Method low=EqLink.class.getDeclaredMethod("write",int.class,int.class);
  ok("eq low-level write is private",java.lang.reflect.Modifier.isPrivate(low.getModifiers()));
  // sin la página, sin el chip o en otro carro no sale ni la pregunta
  Tw.present=true;
  ok("eq closed page refuses",!EqLink.set(c,true,0,6)&&sent.isEmpty());
  for(String v:new String[]{"","Ts10.1.1-100-558-A7C89D-260130","Ts10.1.1-100-558-A7C-260130","6666"}){TwEq.version=v;EqLink.open(c,page);android.os.Handler.pass(3000);EqLink.close(page);}
  TwEq.version="Ts10.1.1-100-558-A7C69D-260130";
  android.provider.Settings.System.id="559";EqLink.open(c,page);ok("eq other car refuses",!EqLink.set(c,true,0,6));EqLink.close(page);
  android.provider.Settings.System.id="558";Tw.present=false;EqLink.open(c,page);EqLink.close(page);Tw.present=true;
  ok("eq other chip or car: not even a question",android.tw.john.TWUtil.asked==0&&sent.isEmpty());
  EqLink.open(c,page);
  ok("eq opening only asks",android.tw.john.TWUtil.asked==1&&sent.isEmpty()&&!EqLink.set(c,true,0,6)&&sent.isEmpty());
  android.os.Handler.pass(5000);
  ok("eq silence is told",EqLink.note().contains("no contestó")&&sent.isEmpty());
  reply(eq());android.os.Handler.pass(60000);
  ok("eq open page sends nothing by itself",EqLink.state.profile==10&&EqLink.note().isEmpty()&&sent.isEmpty());
  // con todo confirmado: de cada número y valor solo pasa lo de la lista, y del balance un paso o el centro
  Set<String> want=new TreeSet<String>(),out=new TreeSet<String>();
  for(int p=6;p<=13;p++)if(p!=10)want.add("257,0,"+p);
  Collections.addAll(want,"257,42,7","257,42,9","257,43,8","257,43,10");
  for(int a=-1;a<=256;a++)for(int v=-1;v<=256;v++){
   if(EqLink.set(c,true,a,v)){EqLink.close(page);EqLink.open(c,page);reply(eq());}
   SystemClock.now+=1000;
  }
  out.addAll(sent);ok("eq every arg1 0-255 rejected except three "+out,out.equals(want)&&sent.size()==want.size());
  sent.clear();
  ok("eq refused while moving",!EqLink.set(c,false,0,6)&&sent.isEmpty());
  ok("eq one tap one order",EqLink.set(c,true,0,6)&&!EqLink.set(c,true,0,7)&&sent.size()==1&&EqLink.state.profile==10&&EqLink.note().contains("Esperando"));
  reply(eq());ok("eq old answer does not confirm",EqLink.busy()&&EqLink.state.profile==10);
  reply(eq(0,6));ok("eq confirmed by the unit",!EqLink.busy()&&EqLink.state.profile==6&&EqLink.note().isEmpty());
  ok("eq minimum gap",!EqLink.set(c,true,0,7)&&sent.size()==1);
  SystemClock.now+=1000;int before=android.tw.john.TWUtil.asked;
  EqLink.set(c,true,43,10);android.os.Handler.pass(2100);
  ok("eq asks back and tells it was not confirmed",android.tw.john.TWUtil.asked==before+2&&EqLink.state.leftRight==9&&EqLink.note().contains("no lo confirmó")&&sent.size()==2);
  reply(eq(0,6,43,10));ok("eq late confirmation",EqLink.note().isEmpty()&&EqLink.state.leftRight==10);
  SystemClock.now+=1000;EqLink.set(c,true,43,9);EqLink.close(page);before=android.tw.john.TWUtil.asked;int p0=painted[0];
  reply(eq());android.os.Handler.pass(10000);
  ok("eq leaving the page drops everything",EqLink.state==null&&painted[0]==p0&&android.tw.john.TWUtil.asked==before&&sent.size()==3&&!EqLink.set(c,true,0,6));
  StringBuilder k=new StringBuilder();for(byte b:EqCoef.band(1000,2.2,3))k.append(String.format("%02X",b));
  ok("eq coefficients match the factory sample",k.toString().equals("0818575AF0980A240771A6C50F67F5DCF87601E1"));
 }
 // qué carro es: caja CAN, marca del VIN y lo escogido a mano. Los VIN son inventados
 static void profile()throws Exception{
  {java.lang.reflect.Field t=CarProfile.class.getDeclaredField("topway");t.setAccessible(true);Context c=new Context();String was=android.provider.Settings.System.id;
   t.set(null,null);boolean yes=true;for(String b:new String[]{null,"","558","12"}){android.provider.Settings.System.id=b;yes&=CarProfile.headUnit(c);}ok("the car screen is known as one even before the box answers",yes);
   android.content.pm.PackageManager.tw=false;t.set(null,null);ok("a phone is not",!CarProfile.headUnit(c));android.content.pm.PackageManager.tw=true;t.set(null,null);android.provider.Settings.System.id=was;}
  int O=CarProfile.OTHER,M=CarProfile.CX5,L=CarProfile.LOGAN,Z=CarProfile.MAZDA_ANY,A=CarProfile.AUTO; String mz=CarProfile.MAZDA,rn=CarProfile.RENAULT,fo=CarProfile.FOREIGN;
  Object[][] table={ // caja, marca, escogido -> carro, ¿órdenes?
   {"558",null,A,M,true},{"558",mz,A,M,true},{"558",null,L,M,true},{"558",null,O,M,true},
   {"558",rn,A,L,false},{"558",rn,M,L,false},{"558",fo,A,O,false},{"558",fo,M,M,false},
   {null,null,A,O,false},{null,null,M,M,false},{null,null,L,L,false},{null,null,O,O,false},
   {null,mz,A,Z,false},{null,mz,L,L,false},{null,mz,O,O,false},{"559",mz,L,L,false},{null,mz,9,Z,false},{null,mz,M,M,false},{null,null,Z,O,false},{"559",mz,A,Z,false},{null,rn,A,L,false},{null,rn,M,M,false},{null,fo,L,L,false},
   {"559",null,A,O,false},{"559",null,M,M,false},{"",mz,M,M,false},{"0558",mz,M,M,false},{"558 ",mz,M,M,false}};
  for(Object[] t:table)ok("profile "+Arrays.toString(t),CarProfile.which((String)t[0],(String)t[1],(Integer)t[2])==(Integer)t[3]
   &&CarProfile.orders((String)t[0],(String)t[1])==(Boolean)t[4]&&(CarProfile.caps((String)t[0],(String)t[1],(Integer)t[2])!=0)==(Boolean)t[4]);
  boolean hand=true,box=true;
  for(String b:new String[]{null,"","0","55","557","558","559","5580"})for(String v:new String[]{null,mz,rn,fo,""}){
   int auto=CarProfile.caps(b,v,A);
   for(int ch=-3;ch<9;ch++){int now=CarProfile.caps(b,v,ch);hand&=now==auto;box&=now==0||"558".equals(b)&&(v==null||v.equals(mz));}
  }
  ok("profile choosing by hand never changes what the car allows",hand);
  ok("profile nothing without 558 or against the VIN",box);
  ok("profile brands",mz.equals(CarProfile.maker("JM7XX00X0X0000001"))&&mz.equals(CarProfile.maker("3MZXX00X0X0000001"))&&rn.equals(CarProfile.maker("9FBXX00X0X0000001"))
   &&rn.equals(CarProfile.maker("VF1XX00X0X0000001"))&&fo.equals(CarProfile.maker("JMBXX00X0X0000001"))&&fo.equals(CarProfile.maker("WVWXX00X0X0000001")));
  boolean bad=true;
  for(String v:new String[]{null,"","JM7","JM7XX00X0X000000","JM7XX00X0X00000011","DEMOSTRADAOS00001","XX000000010000001","WVWXX00X0X00000A1","jm7XX00X0X0000001"})bad&=CarProfile.maker(v)==null;
  ok("profile broken or mixed VIN says nothing",bad);
  bad=true;for(String w:new String[]{"ZZZ","LFV","5YJ","9XX","MM0","J1A"})bad&=CarProfile.maker(w+"XX00X0X0000001")==null;
  ok("profile a make nobody listed says nothing",bad);
  // con la app: lo que de verdad sale hacia la unidad y hacia el escáner
  List<String> sent=android.tw.john.TWUtil.orders; sent.clear(); values.clear();
  Context c=new Context(); c.prefs=(SharedPreferences)mock(SharedPreferences.class);
  int code=MazdaOptions.code(0,3); ok("profile test uses a real option",MazdaOptions.allowed(code,1));
  Elm e=new Elm(); e.reject="";
  for(String id:new String[]{null,"559"})for(int ch=A;ch<=L;ch++){
   android.provider.Settings.System.id=id; CarProfile.choose(c,ch); MazdaCar.start(c); MazdaCar.ask(); MazdaCar.askDoors();
   android.os.Handler.pass(5000);
   ok("profile no 558, chosen "+ch+": nothing leaves",!MazdaCar.set(code,1)&&!MazdaCar.bose(MazdaCar.CENTERPOINT,true)&&sent.isEmpty()&&!CarProfile.has(c,-1));
   MazdaGearbox.poll(c,e);SystemClock.now+=200000;MazdaGearbox.poll(c,e);
  }
  ok("profile no 558: the scanner asks nothing of the Mazda",e.sent.isEmpty());
  android.provider.Settings.System.id="558"; CarProfile.choose(c,L); MazdaCar.start(c);
  ok("profile 558 allows orders",MazdaCar.set(code,1)&&MazdaCar.bose(MazdaCar.CENTERPOINT,true)&&sent.size()==2&&CarProfile.current(c)==M);
  int[] told={0}; CarProfile.onChange=()->told[0]++;
  CarProfile.heard(c,"JM7XX00X0X0000001"); ok("profile Mazda VIN changes nothing",MazdaCar.set(code,1)&&told[0]==0&&sent.size()==3);
  CarProfile.heard(c,"9FBXX00X0X0000001"); MazdaCar.ask(); android.os.Handler.pass(5000);
  ok("profile Renault VIN stops everything",told[0]==1&&CarProfile.conflict(c)&&!MazdaCar.set(code,1)&&!MazdaCar.bose(MazdaCar.CENTERPOINT,true)&&sent.size()==3&&CarProfile.current(c)==L);
  int asked=android.tw.john.TWUtil.asked; EqLink.open(c,()->{}); ok("profile Renault VIN: nor the equalizer",android.tw.john.TWUtil.asked==asked);
  CarProfile.heard(c,null); CarProfile.heard(c,"JM7"); CarProfile.heard(c,"ZZZXX00X0X0000001"); ok("profile a bad reading keeps what was known",CarProfile.conflict(c));
  ok("profile with the box, nothing is stored",!values.containsKey("maker")&&!values.toString().contains("9FBXX"));
  // caso A: era el escáner del Logan de al lado; se desconecta y el CX-5 vuelve completo, y pregunta enseguida
  asked=sent.size(); CarProfile.ended(c); ok("profile the other scanner left: the CX-5 is back",!CarProfile.conflict(c)&&told[0]==2&&CarProfile.has(c,CarProfile.BOSE)&&CarProfile.current(c)==M);
  MazdaCar.forget(); MazdaCar.start(c); android.os.Handler.pass(900); ok("profile and asks the car at once",sent.size()>=asked+5);
  sent.clear(); CarProfile.ended(c); ok("profile leaving twice says nothing",told[0]==2);
  // caso B: una marca sin lista no frena nada
  CarProfile.heard(c,"ZZZXX00X0X0000001"); ok("profile unknown make does not block",!CarProfile.conflict(c)&&MazdaCar.set(code,1)&&told[0]==2);
  // «Este es mi carro»: quita el freno del VIN, nunca reemplaza a la caja
  sent.clear(); CarProfile.heard(c,"WVWXX00X0X0000001"); ok("profile another make blocks",CarProfile.conflict(c)&&!MazdaCar.set(code,1)&&told[0]==3);
  CarProfile.mine(c); ok("profile this is my car",!CarProfile.conflict(c)&&MazdaCar.set(code,1)&&told[0]==4);
  CarProfile.ended(c); CarProfile.heard(c,"WVWXX00X0X0000001"); ok("profile and stays after the scanner reconnects",!CarProfile.conflict(c));
  CarProfile.ended(c); CarProfile.heard(c,"9FBXX00X0X0000001"); ok("profile but not for a third make",CarProfile.conflict(c));
  CarProfile.ended(c); CarProfile.heard(c,"KMHXX00X0X0000001"); ok("profile nor for another one of the same list",CarProfile.conflict(c)&&!MazdaCar.set(code,1));
  CarProfile.ended(c); CarProfile.mine(c); CarProfile.heard(c,"WVWXX00X0X0000001"); ok("profile tapping it without scanner does not forget the first one",!CarProfile.conflict(c));
  sent.clear(); for(String id:new String[]{null,"559",""}){android.provider.Settings.System.id=id; CarProfile.mine(c); CarProfile.choose(c,M); ok("profile this is my car, box "+id+": nothing leaves",!CarProfile.orders(c)&&!CarProfile.has(c,-1)&&!MazdaCar.set(code,1)&&!MazdaCar.bose(MazdaCar.CENTERPOINT,true)&&sent.isEmpty());}
  CarProfile.ended(c); CarProfile.choose(c,A);
  // sin caja: un Mazda cualquiera no es un CX-5, y lo último que se supo sí queda
  android.provider.Settings.System.id=null; CarProfile.heard(c,"JM7XX00X0X0000001"); CarProfile.ended(c);
  ok("profile a Mazda without the box: no tank, only the brand kept",CarProfile.current(c)==Z&&CarProfile.tank(c)==0&&CarProfile.card(c)&&mz.equals(values.get("maker"))&&!values.toString().contains("0000001"));
  // la unidad del Logan leyó un día el CX-5: escoger el Logan sirve
  ok("profile a stored Mazda on automatic",CarProfile.found(c)&&!CarProfile.byBox(c)); CarProfile.choose(c,L);
  ok("profile the choice wins over the stored make",CarProfile.current(c)==L&&!CarProfile.found(c)&&CarProfile.tank(c)==50&&!CarProfile.orders(c));
  CarProfile.choose(c,M); ok("profile picked as CX-5 it has its tank, still no orders",CarProfile.tank(c)==58&&!CarProfile.has(c,-1)&&!MazdaCar.set(code,1)); CarProfile.choose(c,A);
  CarProfile.onChange=null; android.provider.Settings.System.id="558"; values.clear();
 }
 public static void main(String[] args)throws Exception{
  equalizer();
  profile();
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
  ok("gearbox valid",CarReply.value("621E1C04D4",0x1e1c,1)==212);
  ok("no fabricated byte",CarReply.value("621E1C04\rNO DATA",0x1e1c,1)==-1);
  ok("correct fourth tire",CarReply.value("62C901ABACADAE",0xc901,3)==174);
  ok("reject wrong DID",CarReply.value("62D923AA",0xd922)==-1);
  Context c=new Context(); c.prefs=(SharedPreferences)mock(SharedPreferences.class);
  CarScan job; Elm e=new Elm();job=CarScan.request(true);CarScan.poll(c,e);
  ok("adapter rejected before reads",!e.sent.contains("22D922") && job.result.contains("escáner"));
  ok("engine restored after rejection",e.sent.containsAll(Arrays.asList("ATSH7DF","ATCRA","ATAR")));
  e=new Elm();e.reject="ATCRA72E";job=CarScan.request(true);CarScan.poll(c,e);
  ok("filter rejection",!e.sent.contains("22D922") && e.sent.contains("ATSH7DF"));
  e=new Elm();e.reject="";job=CarScan.request(true);CarScan.poll(c,e);ok("valid 34 psi",job.result.contains("34 psi"));
  
  values.put("found","");
  e=new Elm(){String cmd(String cmd,int t)throws IOException{return cmd.equals("1902FF")?"5902":super.cmd(cmd,t);}};
  job=CarScan.request(false);CarScan.poll(c,e);
  ok("truncated fault report never clean",job.result.contains("No contestaron")&&!job.result.contains("Sin fallas guardadas"));
  ok("engine restored after incomplete scan",e.sent.contains("ATSH7DF"));
  e=new Elm(){String cmd(String cmd,int t)throws IOException{return cmd.equals("1902FF")?"5902FF":super.cmd(cmd,t);}};
  job=CarScan.request(false);CarScan.poll(c,e);ok("complete report clean",job.result.contains("Sin fallas guardadas"));
  e=new Elm(){String cmd(String cmd,int t)throws IOException{if(cmd.equals("22D922"))throw new IOException("test");return super.cmd(cmd,t);}};
  e.reject="";
  try{job=CarScan.request(true);CarScan.poll(c,e);throw new AssertionError();}catch(IOException expected){ok("restore after failed data read",e.sent.contains("ATSH7DF"));}
  e=new Elm();e.reject="ATSH7DF";
  try{job=CarScan.request(true);CarScan.poll(c,e);throw new AssertionError();}catch(IOException expected){ok("failed engine restoration reaches reconnect path",Collections.frequency(e.sent,"ATSH7DF")==2);}
  job=CarScan.request(false);
  ok("one request at a time",job!=null && CarScan.request(true)==null);
  job.cancel();CarScan next=CarScan.request(true);job.cancel();
  ok("stale cancellation cannot cancel retry",next!=null&&CarScan.request(false)==null);
  SystemClock.now+=45001;e=new Elm();CarScan.poll(c,e);
  ok("expired request sends nothing",next.finished&&next.result==null&&e.sent.isEmpty());
  job=CarScan.request(false);
  e=new Elm(){String cmd(String cmd,int t)throws IOException{if(cmd.equals("1902FF"))SystemClock.now+=180001;return super.cmd(cmd,t);}};
  CarScan.poll(c,e);
  ok("stop after worker deadline",Collections.frequency(e.sent,"1902FF")==1 && e.sent.contains("ATSH7DF") && job.finished && job.result==null);
  final CarScan tire=CarScan.request(true);
  e=new Elm(){String cmd(String cmd,int t)throws IOException{if(cmd.equals("22D922")){tire.cancel();if(CarScan.request(false)!=null)throw new AssertionError("overlap");}return super.cmd(cmd,t);}};
  e.reject="";CarScan.poll(c,e);
  ok("cancel during read restores engine",!e.sent.contains("22D926")&&e.sent.contains("ATSH7DF")&&tire.finished&&tire.result==null);
  final CarScan moving=CarScan.request(false);
  e=new Elm(){String cmd(String cmd,int t)throws IOException{if(cmd.startsWith("ATCRA"))moving.moving=true;return super.cmd(cmd,t);}};
  CarScan.poll(c,e);
  ok("movement stops next diagnostic read",!e.sent.contains("1902FF")&&e.sent.contains("ATSH7DF")&&moving.result.contains("Se detuvo"));
  values.put("car_trip_at",System.currentTimeMillis()-29*60000);values.put("car_trip_m",10000f);
  CarTrip.load(c.prefs);ok("restore before deadline",CarTrip.km()==10);
  SystemClock.now+=120000;ok("trip expires across reboot",CarTrip.km()==0);
  CarTrip.add(c.prefs,1000);ok("fresh trip",CarTrip.km()==1 && CarTrip.minutes()==0);
  SystemClock.now+=60000;CarTrip.add(c.prefs,1000);ok("normal travel",CarTrip.km()==2 && CarTrip.minutes()==1);
  SystemClock.now+=181000;CarTrip.add(c.prefs,1000);ok("exclude long stop",CarTrip.minutes()==1);
  long z0=4000000;
  ok("song asked again too soon: postponed, not lost",ZlinkSuena.wait(z0,z0-10000)==0&&ZlinkSuena.wait(z0,z0-9000)==1000);
  ok("zlink nothing sounding",ZlinkSuena.tick(0,true,false,z0)==null);
  ok("zlink says it sounds",ZlinkSuena.said("MAIN_AUDIO_START","auto_wireless")&&ZlinkSuena.tick(0,true,true,z0+2000)==1&&ZlinkSuena.tick(1,true,true,z0+4000)==null);
  ok("zlink screen rebuilt: shown again",ZlinkSuena.tick(0,true,true,z0+6000)==1);
  ok("zlink gap between songs is not a pause",ZlinkSuena.tick(1,true,false,z0+8000)==null&&ZlinkSuena.tick(1,true,true,z0+10000)==null);
  ok("zlink paused",ZlinkSuena.tick(1,true,false,z0+12000)==null&&ZlinkSuena.tick(1,true,false,z0+14000)==0&&ZlinkSuena.tick(1,true,false,z0+16000)==null);
  ok("zlink paused: a map phrase is not music",ZlinkSuena.tick(1,true,true,z0+16500)==null&&ZlinkSuena.tick(1,true,false,z0+17000)==null);
  ok("zlink sounds again",ZlinkSuena.said("MAIN_AUDIO_START","auto_wireless")&&ZlinkSuena.tick(1,true,true,z0+18000)==1);
  ok("zlink pause touched: believed while android goes quiet",ZlinkSuena.tapped(z0+18100)==0&&ZlinkSuena.tick(1,true,true,z0+18200)==null&&ZlinkSuena.tick(1,true,false,z0+18300)==null);
  ok("zlink play touched: shown as soon as it sounds",ZlinkSuena.tapped(z0+18400)==null&&ZlinkSuena.tick(1,true,true,z0+18500)==1);
  ok("zlink play touched and nothing sounded: a later phrase is not music",ZlinkSuena.tapped(z0+18600)==0&&ZlinkSuena.tapped(z0+18700)==null&&ZlinkSuena.tick(1,true,false,z0+18800)==null&&ZlinkSuena.tick(1,true,true,z0+34000)==null&&ZlinkSuena.tick(1,true,false,z0+36000)==null);
  ZlinkSuena.asleep(z0+36100);ZlinkSuena.awake(z0+96100);ok("zlink a short nap keeps the phone",ZlinkSuena.linked());z0+=100000;
  ok("zlink real song wins",ZlinkSuena.tick(2,true,true,z0+20000)==null&&ZlinkSuena.linked());
  ZlinkSuena.said("MAIN_AUDIO_STOP","auto_wireless");boolean voice=false;
  for(int i=1;i<=60;i++)voice|=ZlinkSuena.tick(0,true,i%9<6,z0+20000+i*2000)!=null;ok("zlink map voice is not music",!voice);
  z0+=200000;Integer z=null;int zat=0;for(int i=0;i<=12;i++){z=ZlinkSuena.tick(0,true,true,z0+i*2000);if(z!=null&&zat==0)zat=i*2000;if(zat>0)break;}ok("sound that goes on, after "+zat,zat==20000);
  ok("zlink connects while the card already says it: told again",ZlinkSuena.said("DISCONNECT",null)&&ZlinkSuena.tick(1,true,true,z0+20500)==1&&ZlinkSuena.tick(1,true,true,z0+20600)==null&&!ZlinkSuena.said("REFRESH_JEPG","auto_wireless")&&ZlinkSuena.tick(1,true,true,z0+21000)==1);
  ok("zlink left, asks again",ZlinkSuena.said("DISCONNECT",null)&&!ZlinkSuena.linked());
  ok("zlink left and silent: removed",ZlinkSuena.tick(1,false,false,z0+22000)==-1&&ZlinkSuena.tick(0,false,false,z0+24000)==null);
  ok("zlink other source: removed",ZlinkSuena.said("MAIN_AUDIO_START","")&&ZlinkSuena.tick(0,true,true,z0+26000)==1&&ZlinkSuena.tick(1,false,true,z0+28000)==-1);
  ZlinkSuena.said("CONNECTED",null);ZlinkSuena.asleep(z0);ZlinkSuena.awake(z0+3600000);ok("zlink a long nap forgets it",!ZlinkSuena.linked());
  ZlinkSuena.said("DISCONNECT",null);
  ok("edge strips: only a known reverse, a call or something in front",BordeVivo.allowed(ReversaSabida.UNKNOWN,false,false)&&BordeVivo.allowed(ReversaSabida.OFF,false,false)&&!BordeVivo.allowed(ReversaSabida.ON,false,false)&&!BordeVivo.allowed(ReversaSabida.UNKNOWN,true,false)&&!BordeVivo.allowed(ReversaSabida.OFF,false,true));
  long a0=5000000;
  TwSuena.lies(false,a0);ok("bt paused, nothing else known",!TwSuena.lies(false,a0+5000));
  TwSuena.moved(a0+1000);ok("bt last second arriving after a real pause",!TwSuena.lies(false,a0+1100));
  TwSuena.moved(a0+6000);ok("bt says paused but time moves on",TwSuena.lies(false,a0+6500)&&!TwSuena.lies(false,a0+9100));
  TwSuena.gone();a0+=100000;TwSuena.moved(a0);boolean early=false;long at=0;
  for(int i=1;i<=20;i++){TwSuena.tick(true,true,a0+i*2000);if(TwSuena.on()&&at==0)at=i*2000;}
  ok("bt no time but audio goes on, after "+at,at>=23000&&at<=26000&&TwSuena.lies(false,a0+40000));
  TwSuena.tick(true,false,a0+42000);ok("bt a gap between songs is not a pause",TwSuena.on());
  ok("bt audio stopped",TwSuena.tick(true,false,a0+44000)&&!TwSuena.on());
  TwSuena.gone();a0+=100000;TwSuena.moved(a0);
  for(int i=1;i<=30;i++){TwSuena.tick(true,i<=6,a0+i*2000);early|=TwSuena.on();}
  ok("bt real pause, audio says yes for 12 more seconds",!early);
  for(int i=31;i<=90;i++){TwSuena.tick(true,i%9<6,a0+i*2000);early|=TwSuena.on();}
  ok("bt paused with 4 s of map voice plus 8 s of linger, again and again",!early);
  for(int i=91;i<=120;i++){TwSuena.tick(false,true,a0+i*2000);early|=TwSuena.on();}
  ok("bt other source, call or app",!early);
  for(int i=121;i<=133;i++)TwSuena.tick(true,true,a0+i*2000);ok("bt sounding again",TwSuena.on());
  a0+=266000;TwSuena.tapped(a0+500);ok("bt pause touched: off and told once",!TwSuena.on()&&TwSuena.tick(true,true,a0+2000)&&!TwSuena.tick(true,true,a0+4000));
  for(int i=3;i<=10;i++){TwSuena.tick(true,true,a0+i*2000);early|=TwSuena.on();}ok("bt touch believed for 20 s",!early);
  TwSuena.tick(true,true,a0+22000);ok("bt still sounding after that",TwSuena.on());
  TwSuena.tick(true,true,a0+122000);ok("bt home hidden for a while, audio still there",TwSuena.on());
  ok("bt home hidden and now silent: cleared at the first look",TwSuena.tick(true,false,a0+222000)&&!TwSuena.on());
  for(int i=0;i<=11;i++)TwSuena.tick(true,true,a0+224000+i*2000);ok("bt on once more",TwSuena.on());
  TwSuena.tick(false,true,a0+248000);ok("bt source changed",!TwSuena.on());TwSuena.gone();
  SystemClock.now+=240000;CarTrip.add(c.prefs,1900);ok("four minutes behind another app while driving",CarTrip.minutes()==5);
  SystemClock.now+=600000;CarTrip.add(c.prefs,20);ok("exclude ten minutes parked",CarTrip.minutes()==5);
  SystemClock.now+=900000;CarTrip.add(c.prefs,2000);ok("exclude long stop with a short drive after it",CarTrip.minutes()==5);
  SystemClock.now+=240000;CarTrip.add(c.prefs,50000);ok("impossible jump adds no time",CarTrip.minutes()==5);
  SystemClock.now+=60000;CarTrip.add(c.prefs,500);ok("counts normally again",CarTrip.minutes()==6);
  // el escáner da una velocidad cada segundo mientras otra app está delante; los kilómetros llegan juntos al volver
  CarTrip.speed(25,SystemClock.now);int m0=CarTrip.minutes();float k0=CarTrip.km();
  for(int i=0;i<242;i++){SystemClock.now+=1000;CarTrip.speed(i%60<20?0:25,SystemClock.now);}
  CarTrip.add(c.prefs,1100);ok("slow town traffic behind another app, 1.1 km in 4 min",CarTrip.minutes()-m0==4&&CarTrip.km()-k0>1);
  m0=CarTrip.minutes();for(int i=0;i<600;i++){SystemClock.now+=1000;CarTrip.speed(0,SystemClock.now);}
  for(int i=0;i<61;i++){SystemClock.now+=1000;CarTrip.speed(12,SystemClock.now);}
  CarTrip.add(c.prefs,200);ok("ten minutes parked and one crawling",CarTrip.minutes()-m0==1);
  m0=CarTrip.minutes();for(int i=0;i<600;i++){SystemClock.now+=1000;CarTrip.speed(0,SystemClock.now);}
  for(int i=0;i<301;i++){SystemClock.now+=1000;CarTrip.speed(80,SystemClock.now);}
  CarTrip.add(c.prefs,6700);ok("ten minutes parked, then fast: only the driving",CarTrip.minutes()-m0==5);
  m0=CarTrip.minutes();k0=CarTrip.km();for(int i=0;i<2700;i++){SystemClock.now+=1000;CarTrip.speed(60,SystemClock.now);}
  CarTrip.add(c.prefs,45000);ok("forty-five minutes behind another app is the same trip",CarTrip.minutes()-m0==45&&CarTrip.km()-k0>44);
  for(int i=0;i<2400;i++){SystemClock.now+=1000;CarTrip.speed(0,SystemClock.now);}
  SystemClock.now+=1000;CarTrip.speed(20,SystemClock.now);CarTrip.add(c.prefs,30);ok("forty minutes parked is another trip",CarTrip.minutes()==0&&CarTrip.km()<0.1);
  // detrás de otra app: 10 min andando, 40 parado y 12 andando
  for(int i=0;i<600;i++){SystemClock.now+=1000;CarTrip.speed(36,SystemClock.now);}
  for(int i=0;i<2400;i++){SystemClock.now+=1000;CarTrip.speed(0,SystemClock.now);}
  for(int i=0;i<=720;i++){SystemClock.now+=1000;CarTrip.speed(36,SystemClock.now);}
  CarTrip.add(c.prefs,13200);ok("a long stop behind another app starts a trip with what came after it",CarTrip.minutes()==12&&Math.abs(CarTrip.km()-7.2)<0.1);
  // dos paradas de 20 min no suman una de 40
  m0=CarTrip.minutes();k0=CarTrip.km();
  for(int k=0;k<2;k++){for(int i=0;i<1200;i++){SystemClock.now+=1000;CarTrip.speed(0,SystemClock.now);}for(int i=0;i<=300;i++){SystemClock.now+=1000;CarTrip.speed(36,SystemClock.now);}}
  CarTrip.add(c.prefs,6000);ok("two twenty-minute stops are still the same trip",CarTrip.minutes()-m0==10&&CarTrip.km()-k0>5.9);
  // el escáner se calló después de andar un poco, y el GPS avisa horas más tarde
  for(int i=0;i<60;i++){SystemClock.now+=1000;CarTrip.speed(36,SystemClock.now);}
  SystemClock.now+=7200000;CarTrip.add(c.prefs,25);ok("hours later without scanner is another trip",CarTrip.minutes()==0&&CarTrip.km()<0.1);
  // carretera: el escáner se calla 35 min y el GPS sigue contando; no hubo parada
  for(int i=0;i<60;i++){SystemClock.now+=1000;CarTrip.speed(80,SystemClock.now);} CarTrip.add(c.prefs,1300);
  m0=CarTrip.minutes();k0=CarTrip.km(); for(int i=0;i<420;i++){SystemClock.now+=5000;CarTrip.add(c.prefs,110);}
  CarTrip.speed(80,SystemClock.now+1000);SystemClock.now+=1000;CarTrip.add(c.prefs,22);
  ok("scanner silent for 35 min while the GPS counts is the same trip",CarTrip.minutes()-m0==35&&CarTrip.km()-k0>46);
  // lo mismo, con el último metro del GPS hace 10 min
  for(int i=0;i<300;i++){SystemClock.now+=5000;CarTrip.add(c.prefs,110);} SystemClock.now+=600000;m0=CarTrip.minutes();k0=CarTrip.km();
  CarTrip.speed(80,SystemClock.now);SystemClock.now+=1000;CarTrip.speed(80,SystemClock.now);CarTrip.add(c.prefs,22);
  ok("a ten-minute stop during that silence is not a new trip",CarTrip.minutes()-m0==0&&CarTrip.km()>k0);
  int[] told={0};ReversaSabida.onChange=()->told[0]++;
  ReversaSabida.forget();ReversaSabida.message(true,false);ok("started with the screen off: a late «out» is not believed",ReversaSabida.state()==ReversaSabida.UNKNOWN&&told[0]==0);ReversaSabida.awake(0);
  long t0=1000000;
  for(int i=0;i<20;i++)ReversaSabida.speed(90,t0,t0+i*400);
  ok("one bad reading repeated is one reading",ReversaSabida.state()==ReversaSabida.UNKNOWN);
  t0+=60000;for(int i=0;i<8;i++)ReversaSabida.speed(90,t0+i*1000,t0+i*1000+2000);
  ok("two-second-old readings do not count",ReversaSabida.state()==ReversaSabida.UNKNOWN);
  t0+=60000;for(int i=0;i<30;i++)ReversaSabida.speed(i%5==4?29:60,t0+i*1000,t0+i*1000+100);
  ok("a slow reading starts over",ReversaSabida.state()==ReversaSabida.UNKNOWN);
  t0+=60000;for(int i=0;i<30;i++)ReversaSabida.speed(30,t0+i*1000,t0+i*1000+100);
  for(int i=30;i<40;i++)ReversaSabida.speed(Float.NaN,t0+i*1000,t0+i*1000+100);
  ok("30 km/h or no reading is not enough",ReversaSabida.state()==ReversaSabida.UNKNOWN);
  t0+=60000;for(int i=0;i<10;i++)ReversaSabida.speed(60,t0+i*4000,t0+i*4000+100);
  ok("readings too far apart start over",ReversaSabida.state()==ReversaSabida.UNKNOWN);
  ReversaSabida.message(false,false);ok("0x020B alone cannot say it is off",ReversaSabida.state()==ReversaSabida.UNKNOWN&&told[0]==0);
  t0+=60000;for(int i=0;i<5;i++)ReversaSabida.speed(40,t0+i*1000,t0+i*1000+100);
  ok("four seconds are not enough",ReversaSabida.state()==ReversaSabida.UNKNOWN);
  ReversaSabida.speed(40,t0+5000,t0+5100);ok("five seconds over 30 mean not in reverse",ReversaSabida.state()==ReversaSabida.OFF&&told[0]==1);
  ReversaSabida.message(false,true);ok("any notice of reverse counts at once",ReversaSabida.state()==ReversaSabida.ON&&told[0]==2);
  ReversaSabida.message(true,true);ReversaSabida.message(false,false);
  for(int i=10;i<20;i++)ReversaSabida.speed(60,t0+i*1000,t0+i*1000+100);
  ok("0x9F1C wins over speed and 0x020B",ReversaSabida.state()==ReversaSabida.ON&&told[0]==2);
  ReversaSabida.message(true,false);ok("0x9F1C takes it out",ReversaSabida.state()==ReversaSabida.OFF&&told[0]==3);
  ReversaSabida.forget();ok("screen off forgets and tells",ReversaSabida.state()==ReversaSabida.UNKNOWN&&told[0]==4);
  ReversaSabida.message(true,false);ReversaSabida.message(false,false);ok("a late «out» while asleep is not believed",ReversaSabida.state()==ReversaSabida.UNKNOWN&&told[0]==4);
  for(int i=20;i<30;i++)ReversaSabida.speed(60,t0+i*1000,t0+i*1000+100);ok("nor speed",ReversaSabida.state()==ReversaSabida.UNKNOWN);
  ReversaSabida.message(true,true);ReversaSabida.awake(t0);ok("reverse noticed while waking survives the screen on",ReversaSabida.state()==ReversaSabida.ON&&told[0]==5);
  ReversaSabida.message(true,false);ok("and «out» after the screen on is believed",ReversaSabida.state()==ReversaSabida.OFF&&told[0]==6);
  ReversaSabida.forget();ReversaSabida.awake(t0);ok("waking by itself says nothing",ReversaSabida.state()==ReversaSabida.UNKNOWN&&told[0]==7);
  t0+=60000;for(int i=0;i<30;i++)ReversaSabida.speeds(Float.NaN,0,10,90,t0+i*1000,t0+i*1000+100);
  ok("scanner alone never decides",ReversaSabida.state()==ReversaSabida.UNKNOWN);
  t0+=60000;for(int i=0;i<30;i++)ReversaSabida.speeds(0,t0+i*1000,10,90,t0+i*1000,t0+i*1000+100);
  ok("frozen scanner speed with the GPS stopped",ReversaSabida.state()==ReversaSabida.UNKNOWN);
  t0+=60000;for(int i=0;i<30;i++)ReversaSabida.speeds(90,t0+i*1000,10,0,t0+i*1000,t0+i*1000+100);
  ok("GPS and scanner must agree",ReversaSabida.state()==ReversaSabida.UNKNOWN);
  t0+=60000;for(int i=0;i<7;i++)ReversaSabida.speeds(60,t0+i*1000,10,58,t0+i*1000,t0+i*1000+100);
  ok("both agree",ReversaSabida.state()==ReversaSabida.OFF&&told[0]==8);ReversaSabida.forget();ReversaSabida.awake(t0);
  t0+=60000;for(int i=0;i<7;i++)ReversaSabida.speeds(60,t0+i*1000,10,0,t0-60000,t0+i*1000+100);
  ok("GPS alone, with an old scanner reading",ReversaSabida.state()==ReversaSabida.OFF);ReversaSabida.forget();ReversaSabida.awake(t0);told[0]=4;t0+=60000;
  for(float acc:new float[]{0,-1,41,Float.NaN}){t0+=60000;for(int i=0;i<30;i++)ReversaSabida.speeds(60,t0+i*1000,acc,0,0,t0+i*1000+100);ok("GPS with accuracy "+acc+" does not decide",ReversaSabida.state()==ReversaSabida.UNKNOWN);}
  t0+=60000;for(int i=0;i<7;i++)ReversaSabida.speeds(60,t0+i*1000,40,0,0,t0+i*1000+100);ok("GPS at 40 m does",ReversaSabida.state()==ReversaSabida.OFF);ReversaSabida.forget();ReversaSabida.awake(t0);
  // la hora de medida que trae el GPS: 0 = la buena; las demás, lo que podría entregar una unidad
  String[] clocks={"right","missing","fixed","behind, another clock","ahead, another clock","twenty seconds late"};
  for(int k=0;k<6;k++){t0+=60000;ReversaSabida.awake(t0);
   for(int i=1;i<=20;i++){long now=t0+i*1000+100,ms=now-100;if(k==1)ms=0;if(k==2)ms=t0+500;if(k==3)ms=now-600000;if(k==4)ms=now+1700000000000L;if(k==5)ms=t0-20000+i*1000;
    ReversaSabida.speeds(60,HoraGps.measured(ms*1000000,now),10,0,0,now);}
   ok("GPS clock "+clocks[k],ReversaSabida.state()==(k==0?ReversaSabida.OFF:ReversaSabida.UNKNOWN));if(k==0)ReversaSabida.forget();}
  t0+=60000;ReversaSabida.awake(t0);for(int i=0;i<6;i++)ReversaSabida.speeds(60,t0-1500+i*1000,10,0,0,t0+100+Math.max(0,i*1000-1500));
  ok("readings measured with the screen off do not count",ReversaSabida.state()==ReversaSabida.UNKNOWN);ReversaSabida.awake(t0+5000);t0+=60000;
  ReversaSabida.message(false,true);boolean k1=ReversaSabida.state()==ReversaSabida.ON;ReversaSabida.message(false,false);ok("0x020B on and off goes back to unknown, awake",k1&&ReversaSabida.state()==ReversaSabida.UNKNOWN&&!ReversaSabida.asleep());
  t0+=60000;for(int i=0;i<7;i++)ReversaSabida.speeds(60,t0+i*1000,10,0,0,t0+i*1000+100);ok("and driving settles it again",ReversaSabida.state()==ReversaSabida.OFF);ReversaSabida.forget();ReversaSabida.awake(t0);told[0]=4;t0+=60000;
  ReversaSabida.speed(60,t0+20000,t0+20100);ok("one reading after waking is not enough",ReversaSabida.state()==ReversaSabida.UNKNOWN);
  ReversaSabida.message(true,true);ReversaSabida.forget();ok("reverse is also forgotten",ReversaSabida.state()==ReversaSabida.UNKNOWN&&told[0]==6);
  Method read=MazdaCar.class.getDeclaredMethod("read",int.class,byte[].class);read.setAccessible(true);
  read.invoke(null,2,new byte[]{0,0});read.invoke(null,17,new byte[]{(byte)150});read.invoke(null,11,new byte[]{0,100});
  ok("fresh doors",MazdaCar.doorsText().equals("Cerradas"));
  ok("fresh temperature",MazdaCar.coolantText().contains("110"));
  ok("fresh fuel",MazdaCar.fuelText(0).contains("km/L"));
  SystemClock.now+=150000;read.invoke(null,2,new byte[]{0});read.invoke(null,17,new byte[0]);read.invoke(null,11,new byte[]{0});
  ok("short frames cannot refresh doors",MazdaCar.doorsText().equals("Sin confirmar"));
  ok("expired temperature",MazdaCar.coolantText().equals("Sin dato"));
  ok("expired fuel",MazdaCar.fuelText(0).equals("Sin dato"));
  read.invoke(null,2,new byte[]{0,0});ok("unchanged valid frame refreshes",MazdaCar.live(2));
  boolean readOnly=true,blocked=true,ranges=true;
  for(int g=0;g<MazdaOptions.GROUPS.length;g++)for(int k=0;k<MazdaOptions.size(g);k++){
    int code=MazdaOptions.code(g,k);
    if(g>=MazdaOptions.SAFETY)readOnly&=code<0;
    if(code<0)continue;
    int count=MazdaOptions.choices(g,k).length;
    ranges&=!MazdaOptions.allowed(code,-1) && !MazdaOptions.allowed(code,count);
    for(int v=0;v<count;v++)ranges&=MazdaOptions.allowed(code,v);
  }
  for(int v=0;v<256;v++)blocked&=!MazdaOptions.allowed(0x14,v);
  ok("driver-assistance groups read-only",readOnly);
  ok("excluded code remains blocked",blocked);
  ok("option boundaries",ranges);
  read.invoke(null,9,new byte[]{0,0});SystemClock.now++;CarSets.sent(0,3,1);
  ok("waiting for confirmation",CarSets.busy()&&CarSets.note(0,3).contains("Esperando"));
  SystemClock.now+=3100;
  ok("timeout preserves actual state",!CarSets.busy()&&CarSets.note(0,3).contains("no lo confirmó")&&MazdaOptions.current(0,3)==0);
  read.invoke(null,9,new byte[]{0,64});
  ok("late confirmation",CarSets.note(0,3)==null&&MazdaOptions.current(0,3)==1);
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
