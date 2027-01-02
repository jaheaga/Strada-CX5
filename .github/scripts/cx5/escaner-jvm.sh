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
json=${JSON_JAR:-$tmp/json.jar}   # org.json de verdad: el de android.jar no hace nada
test -f "$json" || curl -sSL -o "$json" https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar
echo "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  $json" | sha256sum -c - >/dev/null
cd "$tmp"
# el reloj de Android corre 5 veces más rápido: los 30 s de espera son 6
cat > SystemClock.java <<'JAVA'
package android.os;
public class SystemClock {
 static final long t0=System.nanoTime(); public static volatile long skip;   // la prueba puede adelantarlo
 public static long elapsedRealtime(){return skip+1000000+(System.nanoTime()-t0)/200000;}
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
class Beep {static final int ONE=1,TWO=2; static volatile int n; static void play(Context c,String who,int k,int ms){n++;} static void stop(){}}   // con Fyt.yes, el pitido pasa por aquí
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
  // volvió sin las revoluciones: las demás cambian de verdad y ya nadie contesta esa
  q=new ObdQuieto();run(q,1000,40,2412,0,0);long w=q.on()?41000:0;boolean soon=false;
  for(int i=0;i<4;i++){w+=2000;q.feed(0x05,b(80+i),w);q.feed(0x0D,b(30+i),w);q.feed(0x42,b(50,i),w);soon|=q.check(w);}ok("rpm not answered for a few seconds: not yet",w>0&&!soon&&q.on());
  int k=0;for(;k<30&&q.on();k++){w+=2000;q.feed(0x05,b(90+k),w);q.feed(0x0D,b(40+k),w);q.feed(0x42,b(51,k),w);q.check(w);}ok("the scanner is back without rpm: it does not stay frozen forever ("+k+")",!q.on());
  q=new ObdQuieto();run(q,1000,40,2412,0,0);w=41000;for(int i=0;i<60;i++){w+=2000;q.feed(0x0C,b(0x09,0x6C),w);q.feed(0x05,b(80+i),w);q.feed(0x0D,b(30+i),w);q.feed(0x42,b(50,i),w);q.check(w);}ok("rpm still repeated: still frozen",q.on());
  q=new ObdQuieto();run(q,1000,40,2412,0,0);w=41000;for(int i=0;i<60;i++){w+=2000;q.feed(0x05,b(80+i/20),w);q.feed(0x42,b(50,i/15),w);q.feed(0x0F,b(60+i/18),w);q.check(w);}ok("two changes of each one are not enough",q.on());
  q=new ObdQuieto();run(q,1000,40,2412,0,0);w=41000;for(int i=0;i<60;i++){w+=2000;boolean x=i==30;q.feed(0x05,b(x?1:80),w);q.feed(0x42,b(50,x?1:0),w);q.feed(0x0D,b(x?9:0),w);q.check(w);}ok("nor one damaged round without rpm",q.on());
 }
 static void engineOff()throws Exception{
  Method e=Obd.class.getDeclaredMethod("evaluate");e.setAccessible(true);
  synchronized(Obd.alerts){Obd.alerts.clear();}
  for(Obd.Sensor s:Obd.ALL){s.value=Float.NaN;s.badSince=0;}
  Obd.RPM.push(0);Obd.SPEED.push(0);Obd.INTAKE.push(62);Obd.INTAKE.badSince=1;e.invoke(null);
  ok("hot intake with the engine off: no alert",!alert("intake")&&Obd.INTAKE.level==Obd.OK);
  Obd.RPM.push(700);calm(e,600,40,0,()->{Obd.RPM.push(700);Obd.INTAKE.push(62);});ok("nor at speed with the engine running",!alert("intake")&&Obd.INTAKE.level==Obd.OK);
  synchronized(Obd.alerts){Obd.alerts.clear();}
  Obd.LTFT.push(0);Obd.COOLANT.push(120);Obd.COOLANT.badSince=1;Thread.sleep(12500);Obd.RPM.push(700);e.invoke(null);ok("a reading over a minute old does not alert",!alert("coolant"));
 }
 /** Una revisión por segundo del carro, a esa velocidad (NaN = nadie la dice). Devuelve a los cuántos segundos avisó, o -1. */
 static int calm(Method e,int secs,float kmh,int level,Runnable data)throws Exception{
  for(int i=0;i<secs;i++){android.os.SystemClock.skip+=1000;if(kmh==kmh)Obd.SPEED.push(kmh);data.run();e.invoke(null);
   for(String k:new String[]{"intake","volt"})synchronized(Obd.alerts){for(Obd.Alert a:Obd.alerts)if(a.key.equals(k)&&a.level>=level&&level>0)return i;}}
  return -1;
 }
 static void clear(){synchronized(Obd.alerts){Obd.alerts.clear();}for(Obd.Sensor s:Obd.ALL){s.value=Float.NaN;s.badSince=0;s.level=0;}android.os.SystemClock.skip+=60000;}
 static void calmRules()throws Exception{
  Method e=Obd.class.getDeclaredMethod("evaluate");e.setAccessible(true);Method q=Obd.class.getDeclaredMethod("advice",Obd.Sensor.class,int.class);q.setAccessible(true);
  Obd.reloadPrefs(new Context(){{prefs=(SharedPreferences)mock(SharedPreferences.class);}});
  Runnable hot=()->{Obd.RPM.push(900);Obd.INTAKE.push(61);},burning=()->{Obd.RPM.push(900);Obd.INTAKE.push(80);};
  Runnable cooked=()->{burning.run();Obd.COOLANT.push(108);};
  for(int own=0;own<2;own++){String w=own==0?"air: ":"air, with old settings and limits: ";
   Map<String,Object> b=new HashMap<>(values);
   if(own==1){values.put("obd_alert_intake",true);for(String k:new String[]{"hi1","hi2"})values.put("obd_thr_intake_"+k,30f);Obd.reloadPrefs(new Context(){{prefs=(SharedPreferences)mock(SharedPreferences.class);}});}
   clear();ok(w+"61 C parked for an hour says nothing",calm(e,3600,0,1,hot)<0&&Obd.INTAKE.level==Obd.OK);
   clear();ok(w+"nor 80 C on the road for an hour",calm(e,3600,80,1,burning)<0&&Obd.INTAKE.level==Obd.OK&&Obd.INTAKE.value==80);
   clear();boolean air=calm(e,8,80,1,cooked)>=0;until(5000,()->{try{calm(e,1,80,1,cooked);}catch(Exception x){}return alert("coolant");});
   ok(w+"an overheated engine still alerts, and only the engine",alert("coolant")&&Obd.COOLANT.level==Obd.CRIT&&!alert("intake")&&!air);
   ok(w+"it cannot even alert",!Obd.INTAKE.alerts());
   values.clear();values.putAll(b);}
  Obd.reloadPrefs(new Context(){{prefs=(SharedPreferences)mock(SharedPreferences.class);}});int t;
  Runnable car=()->{Obd.RPM.push(900);Obd.VOLT.push(12.6f);},low=()->{Obd.RPM.push(900);Obd.VOLT.push(12.1f);},flat=()->{Obd.RPM.push(900);Obd.VOLT.push(11.5f);},high=()->{Obd.RPM.push(900);Obd.VOLT.push(15.4f);};
  clear();ok("battery: the CX-5 at 12.6 V for an hour says nothing",calm(e,3600,0,1,car)<0&&Obd.VOLT.level==Obd.OK);
  clear();t=calm(e,900,0,1,low);ok("battery: 12.1 V alerts after five minutes ("+t+")",t>=295&&t<=305&&Obd.VOLT.level==Obd.WARN);
  ok("battery: a mild one does not send you to a garage",!((String)q.invoke(null,Obd.VOLT,Obd.WARN)).contains("taller")&&((String)q.invoke(null,Obd.VOLT,Obd.CRIT)).contains("taller"));
  synchronized(Obd.alerts){for(Obd.Alert a:Obd.alerts)if(a.key.equals("volt"))ok("battery: and says since when",android.os.SystemClock.elapsedRealtime()-a.first>=295000);}
  clear();calm(e,200,0,1,low);t=calm(e,30,0,2,flat);ok("battery: a dip is not serious yet",t<0);
  clear();t=calm(e,900,0,1,flat);ok("battery: 11.5 V is serious after one minute ("+t+")",t>=55&&t<=65&&Obd.VOLT.level==Obd.CRIT);
  clear();calm(e,290,0,1,low);android.os.SystemClock.skip+=600000;t=calm(e,900,0,1,low);ok("battery: a silent scanner does not count as waiting ("+t+")",t>=295);
  clear();for(int i=0;i<4;i++)calm(e,10,0,1,high);until(17000,()->{try{calm(e,1,0,1,high);}catch(Exception x){}return alert("volt");});ok("battery: overcharging still alerts as before",alert("volt")&&Obd.VOLT.level==Obd.WARN);
  Map<String,Object> v=new HashMap<>(values);values.remove("obd_voice");SharedPreferences p=(SharedPreferences)mock(SharedPreferences.class);
  values.remove("voces_on");String sc=Sonidos.SCANNER;ok("sound: off out of the box",!Sonidos.can(p,sc));values.put("obd_voice",true);ok("sound: who had chosen yes keeps it, but the main switch is off",Sonidos.chosen(p,sc)==1&&!Sonidos.can(p,sc));
  Fyt.yes=true;Beep.n=0;Obd.say("prueba0",Obd.CRIT,"x");ok("sound: main switch off, not even the beep",Beep.n==0);values.put("voces_on",true);
  Fyt.yes=true;Beep.n=0;Obd.say("prueba1",Obd.CRIT,"x");ok("sound: on, a serious alert beeps",Beep.n==1);
  values.put("obd_voice",false);ok("sound: who had chosen no keeps it",!Sonidos.can(p,sc));Obd.say("prueba2",Obd.CRIT,"x");ok("sound: off, not even the beep",Beep.n==1);Fyt.yes=false;values.clear();values.putAll(v);
 }
 public static void main(String[] args)throws Exception{
  if(args.length==0)rules();
  Context c=new Context();c.prefs=(SharedPreferences)mock(SharedPreferences.class);
  values.put("obd_own","[{\"id\":\"a1\",\"name\":\"Caja\",\"head\":\"7E1\",\"cmd\":\"21D9\",\"eq\":\"B\",\"unit\":\"°C\",\"min\":0,\"max\":100,\"on\":true}]");
  Obd.start(c);
  ok("simulated car is live",until(8000,()->Obd.status==Obd.LIVE&&Obd.RPM.has()&&Obd.INTAKE.has()&&Obd.MAF.has()));
  values.put("voces_on",true);values.put("obd_voice",true);Fyt.yes=true;Beep.n=0;Obd.say("prueba1",Obd.CRIT,"x");ok("not lent: a serious alert beeps",Beep.n==1);
  Field lent=Prestado.class.getDeclaredField("on");lent.setAccessible(true);lent.set(null,true);Obd.say("prueba2",Obd.CRIT,"x");ok("lent: nothing sounds",Beep.n==1);
  lent.set(null,false);Obd.say("prueba3",Obd.WARN,"x");ok("given back: sounds again",Beep.n==2);Fyt.yes=false;values.remove("obd_voice");
  until(5000,()->{try{return (Double)field("tripL")>0;}catch(Exception e){return false;}});values.remove("obd_trip_l");
  try{Obd.class.getDeclaredMethod("tripSave").invoke(null);}catch(NoSuchMethodException e){}Object fuel=values.get("obd_trip_l");
  ok("switching off: the last seconds of fuel are kept",fuel!=null&&Math.abs((Float)fuel-(Double)field("tripL"))<0.001);
  Thread.sleep(7500);ok("changing data stays live",Obd.status==Obd.LIVE&&Obd.RPM.has());
  if(Own.on(c.prefs).length==0){ok("own data list is read",false);System.exit(1);}
  Obd.Sensor own=Own.on(c.prefs)[0];ok("own data: read from another module while the engine keeps answering",until(8000,()->own.has()&&own.value==17)&&Obd.status==Obd.LIVE&&Obd.RPM.has());
  Fyt.yes=true;Beep.n=0;values.put("obd_thr_"+own.key+"_hi1",5f);Obd.reloadPrefs(c);own.holdS=0;ok("own data over the limit someone set: shown, without a sound",until(8000,()->alert(own.key))&&Beep.n==0);Fyt.yes=false;values.remove("obd_thr_"+own.key+"_hi1");Obd.reloadPrefs(c);
  Obd.COOLANT.hi1=20;Obd.COOLANT.holdS=0;ok("a real overheating alert before",until(5000,()->alert("coolant")));Thread.sleep(1500);
  Obd.LOAD.hi1=1;Obd.LOAD.holdS=3;ok("load over its limit, still waiting",until(3000,()->Obd.LOAD.badSince!=0)&&!alert("load"));Thread.sleep(700);
  Elm.Demo.repeat=true;Thread.sleep(1500);Obd.RPM.hi1=500;Obd.RPM.holdS=1;
  ok("the frozen reading does raise the false alarm at first",until(5000,()->alert("rpm")));
  until(9000,()->Obd.status!=Obd.LIVE);
  ok("frozen data is not shown as live",Obd.status==Obd.WAITING&&Obd.statusMsg.contains("sin datos nuevos"));
  ok("frozen values are blank",!Obd.RPM.has()&&!Obd.VOLT.has()&&!Obd.LOAD.has()&&!Obd.INTAKE.has()&&!own.has());
  Thread.sleep(2500);double l=(Double)field("tripL"),km=(Double)field("tripKm");
  until(15000,()->logged("conectado: ")>=2);Thread.sleep(3000);
  ok("no fuel or distance added while frozen",l==(Double)field("tripL")&&km==(Double)field("tripKm"));
  ok("no alerts while frozen",!alert("rpm"));Obd.RPM.hi1=5200;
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
  calmRules();
  synchronized(Obd.LOG){for(String s:Obd.LOG)System.out.println("  "+s);}
  System.out.println(bad==0?"escáner: todo bien":"escáner: "+bad+" fallas");System.exit(bad==0?0:1);
 }
}
JAVA
javap -p -c -cp "$classes:$sdk" com.stradaos.launcher.ViajeSeguro | grep -q 'Obd.tripSave' && echo "PASS switching off calls it" || { echo "FAIL switching off does not save the fuel"; exit 1; }
javac -nowarn -cp "$json:$classes:$sdk" -d . *.java 2>&1 | grep -v '^Note' || true
java -Xmx192m -cp ".:$json:$classes:$sdk" com.stradaos.launcher.Escaner ${SOLO_AUTO:+x}
