#!/usr/bin/env bash
# El escáner que repite lo mismo con el motor apagado (CX-5, 29 dic. 2026), con el Obd y el auto simulado de verdad.
# Después de assembleDebug. CLASES y SDK_JAR sirven para correrlo sin Gradle.
set -eu
root=$(cd "${1:-.}" && pwd)
classes=${CLASES:-$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes}
sdk=${SDK_JAR:-${ANDROID_HOME:-$HOME/android-sdk}/platforms/android-35/android.jar}
test -f "$sdk" && test -d "$classes" || { echo "Need API 35 and assembleDebug"; exit 1; }
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cd "$tmp"
# el reloj de Android corre 5 veces más rápido: los 30 s de espera son 6
cat > SystemClock.java <<'JAVA'
package android.os;
public class SystemClock {
 static final long t0=System.nanoTime();
 public static long elapsedRealtime(){return 1000000+(System.nanoTime()-t0)/200000;}
 public static long uptimeMillis(){return elapsedRealtime();}
}
JAVA
cat > Looper.java <<'JAVA'
package android.os;
public class Looper {static final Looper M=new Looper();public static Looper getMainLooper(){return M;} public static Looper myLooper(){return null;}}
JAVA
cat > Handler.java <<'JAVA'
package android.os;
public class Handler {public Handler(){} public Handler(Looper l){} public boolean post(Runnable r){r.run();return true;} public boolean postDelayed(Runnable r,long ms){return true;} public void removeCallbacks(Runnable r){}}
JAVA
cat > Build.java <<'JAVA'
package android.os;
public class Build {public static class VERSION {public static int SDK_INT=31;}}
JAVA
cat > Log.java <<'JAVA'
package android.util;
public class Log {public static int i(String a,String b){return 0;} public static int w(String a,String b){return 0;}}
JAVA
cat > Context.java <<'JAVA'
package android.content;
public class Context {
 public static final int MODE_PRIVATE=0; public SharedPreferences prefs;
 public Context getApplicationContext(){return this;}
 public SharedPreferences getSharedPreferences(String name,int mode){return prefs;}
}
JAVA
cat > Escaner.java <<'JAVA'
package com.stradaos.launcher;
import java.util.*;
import java.lang.reflect.*;
import android.content.*;
class DtcInfo {static class Entry{String es,en,advice="";int severity;} static Entry get(Context c,String s){return new Entry();} static void autoExplain(Context c,String s){}}
class Fyt {static volatile boolean yes; static boolean detect(Context c){return yes;}}
class Beep {static final int ONE=1,TWO=2; static volatile int n; static void play(Context c,int k,int ms){n++;}}   // con Fyt.yes, el pitido pasa por aquí
class FytSound {static void hold(long ms,Object o){}}
class CarProfile {static final int CAN=1; static boolean has(Context c,int w){return true;} static void heard(Context c,String vin){} static void ended(Context c){}}
class CarScan {static void poll(Context c,Elm e){}}
class MazdaGearbox {static void poll(Context c,Elm e){}}
public class Escaner {
 static int bad;
 static void ok(String m,boolean b){System.out.println((b?"PASS ":"FAIL ")+m);if(!b)bad++;}
 static Map<String,Object> values=new java.util.concurrent.ConcurrentHashMap<>();
 static Object mock(Class<?> type){
  return Proxy.newProxyInstance(Escaner.class.getClassLoader(),new Class[]{type},(p,m,a)->{
   String n=m.getName();
   if(n.equals("edit"))return mock(SharedPreferences.Editor.class);
   if(n.startsWith("get"))return values.getOrDefault(a[0],a[1]);
   if(n.startsWith("put"))values.put((String)a[0],a[1]);
   if(n.equals("remove"))values.remove(a[0]);
   return n.equals("commit")?(Object)true:n.equals("apply")?null:p;
  });
 }
 static boolean until(int ms,java.util.function.BooleanSupplier s)throws Exception{for(long e=System.currentTimeMillis()+ms;System.currentTimeMillis()<e;Thread.sleep(50))if(s.getAsBoolean())return true;return s.getAsBoolean();}
 static Object field(String n)throws Exception{Field f=Obd.class.getDeclaredField(n);f.setAccessible(true);return f.get(null);}
 static boolean alert(String key){synchronized(Obd.alerts){for(Obd.Alert a:Obd.alerts)if(a.key.equals(key))return true;}return false;}
 static int logged(String s){int n=0;synchronized(Obd.LOG){for(String l:Obd.LOG)if(l.contains(s))n++;}return n;}
 static byte[] b(int... v){byte[] r=new byte[v.length];for(int i=0;i<v.length;i++)r[i]=(byte)v[i];return r;}
 /** Una vuelta cada segundo: revoluciones, carga, MAF, avance y voltaje. */
 static boolean run(ObdQuieto q,long from,int secs,int rpm4,int jitter,int pidJitter){
  boolean on=false;
  for(int i=0;i<secs;i++){long t=from+i*1000L;int j=i%2*jitter;
   int r=rpm4+(pidJitter==0x0C?j:0);
   q.feed(0x0C,b(r>>8,r),t);q.feed(0x04,b(74+(pidJitter==0x04?j:0)),t);q.feed(0x10,b(1,20+(pidJitter==0x10?j:0)),t);
   q.feed(0x0E,b(140),t);q.feed(0x42,b(0x34,0xBC),t);q.feed(0x0F,b(100),t);
   q.check(t);on|=q.on();}
  return on;
 }
 static void rules(){
  ok("identical answers with the engine supposedly running",run(new ObdQuieto(),1000,40,2412,0,0));
  ok("not before 30 seconds",!run(new ObdQuieto(),1000,30,2412,0,0));
  for(int p:new int[]{0x0C,0x04,0x10})ok("steady idle where only PID "+Integer.toHexString(p)+" moves by one",!run(new ObdQuieto(),1000,1200,2412,1,p));
  ok("ignition on, engine off",!run(new ObdQuieto(),1000,1200,0,0,0));
  ObdQuieto q=new ObdQuieto();for(int i=0;i<300;i++){q.feed(0x0C,b(9,0x6C),1000+i*1000);q.feed(0x04,b(74),1000+i*1000);q.check(1000+i*1000);}
  ok("two kinds of data are not enough",!q.on());
  q=new ObdQuieto();for(int i=0;i<4;i++)run(q,1000+i*60000L,10,2412,0,0);
  ok("silence between answers is not repetition",!q.on());
  q=new ObdQuieto();run(q,1000,40,2412,0,0);q.feed(0x0C,b(9,0x6D),42000);q.check(42000);ok("one odd answer does not wake it",q.on());
  q.feed(0x04,b(80),43000);ok("rpm and another one together do",q.check(43000)&&!q.on());
  q=new ObdQuieto();run(q,1000,40,2412,0,0);q.feed(0x04,b(80),42000);q.feed(0x10,b(1,99),43000);q.check(43000);ok("two changes without rpm do not",q.on());
  q=new ObdQuieto();run(q,1000,40,2412,0,0);q.feed(0x04,b(80),42000);q.check(42000);q.feed(0x0C,b(9,0x6D),600000);q.check(600000);ok("two odd answers minutes apart do not",q.on());
  q.feed(0x04,b(90),602000);ok("and it still wakes afterwards",q.check(602000)&&!q.on());
  q=new ObdQuieto();run(q,1000,40,2412,0,0);int n=0;for(long t=41000;t<24*3600000L;t+=2000)if(q.retry(t))n++;
  ok("one reconnection at most in a day",n==1);
  ok("raw answers for the log",q.raws().contains("0C=096C x"));
 }
 static void engineOff()throws Exception{
  Method e=Obd.class.getDeclaredMethod("evaluate");e.setAccessible(true);
  synchronized(Obd.alerts){Obd.alerts.clear();}
  for(Obd.Sensor s:Obd.ALL){s.value=Float.NaN;s.badSince=0;}
  Obd.INTAKE.hi1=60;Obd.INTAKE.hi2=75;
  Obd.RPM.push(0);Obd.SPEED.push(0);Obd.INTAKE.push(62);Obd.INTAKE.badSince=1;e.invoke(null);
  ok("hot intake with the engine off: no alert",!alert("intake")&&Obd.INTAKE.level==Obd.OK);
  Obd.RPM.push(700);Obd.INTAKE.badSince=1;e.invoke(null);ok("hot intake with the engine running still alerts",alert("intake"));
  synchronized(Obd.alerts){Obd.alerts.clear();}
  Thread.sleep(12500);Obd.RPM.push(700);Obd.INTAKE.badSince=1;e.invoke(null);ok("a reading over a minute old does not alert",!alert("intake"));
 }
 public static void main(String[] args)throws Exception{
  if(args.length==0)rules();
  Context c=new Context();c.prefs=(SharedPreferences)mock(SharedPreferences.class);
  Obd.start(c);
  ok("simulated car is live",until(8000,()->Obd.status==Obd.LIVE&&Obd.RPM.has()&&Obd.INTAKE.has()&&Obd.MAF.has()));
  values.put("obd_voice",true);Fyt.yes=true;Beep.n=0;Obd.say("prueba1",Obd.CRIT,"x");ok("not lent: a serious alert beeps",Beep.n==1);
  Field lent=Prestado.class.getDeclaredField("on");lent.setAccessible(true);lent.set(null,true);Obd.say("prueba2",Obd.CRIT,"x");ok("lent: nothing sounds",Beep.n==1);
  lent.set(null,false);Obd.say("prueba3",Obd.WARN,"x");ok("given back: sounds again",Beep.n==2);Fyt.yes=false;values.remove("obd_voice");
  Thread.sleep(7500);ok("changing data stays live",Obd.status==Obd.LIVE&&Obd.RPM.has());
  Obd.COOLANT.hi1=20;Obd.COOLANT.holdS=0;ok("a real overheating alert before",until(5000,()->alert("coolant")));Thread.sleep(1500);
  Obd.LOAD.hi1=1;Obd.LOAD.holdS=3;ok("load over its limit, still waiting",until(3000,()->Obd.LOAD.badSince!=0)&&!alert("load"));Thread.sleep(700);
  Elm.Demo.repeat=true;Obd.INTAKE.hi1=20;Obd.INTAKE.holdS=1;
  ok("the frozen reading does raise the false alarm at first",until(5000,()->alert("intake")));
  until(9000,()->Obd.status!=Obd.LIVE);
  ok("frozen data is not shown as live",Obd.status==Obd.WAITING&&Obd.statusMsg.contains("sin datos nuevos"));
  ok("frozen values are blank",!Obd.RPM.has()&&!Obd.VOLT.has()&&!Obd.LOAD.has()&&!Obd.INTAKE.has());
  Thread.sleep(2500);double l=(Double)field("tripL"),km=(Double)field("tripKm");
  until(15000,()->logged("conectado: ")>=2);Thread.sleep(3000);
  ok("no fuel or distance added while frozen",l==(Double)field("tripL")&&km==(Double)field("tripKm"));
  ok("no alerts while frozen",!alert("intake"));
  ok("the real alert from before is kept",alert("coolant"));
  ok("and the one that was waiting its time when the data froze",alert("load"));
  ok("one gentle reconnection, still frozen",logged("se reconecta el escáner")==1&&logged("conectado: ")==2&&Obd.status==Obd.WAITING&&!Obd.RPM.has());
  ok("nobody is told the connection was lost",logged("Se perdió")==0);
  ok("one line with the raw answers",logged("el escáner repite lo mismo")==1);
  Elm.Demo.repeat=false;
  ok("resumes by itself",until(9000,()->Obd.status==Obd.LIVE&&Obd.RPM.has()));
  ok("and says so once",logged("vuelven a llegar datos nuevos")==1);
  Obd.stop();Thread.sleep(500);
  engineOff();
  synchronized(Obd.LOG){for(String s:Obd.LOG)System.out.println("  "+s);}
  System.out.println(bad==0?"escáner: todo bien":"escáner: "+bad+" fallas");System.exit(bad==0?0:1);
 }
}
JAVA
javac -nowarn -cp "$classes:$sdk" -d . *.java 2>&1 | grep -v '^Note' || true
java -Xmx192m -cp ".:$classes:$sdk" com.stradaos.launcher.Escaner ${SOLO_AUTO:+x}
