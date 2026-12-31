#!/usr/bin/env bash
# «Alertas con sonido»: con el código de verdad y un motor de voz de mentira que anota lo que dice. Después de assembleDebug.
# Primero, que nada suene por fuera de Sonidos (y que esa revisión sí encuentre una voz y un tono colados).
set -eu
here=$(cd "$(dirname "$0")" && pwd); root=$(cd "${1:-.}" && pwd)
classes=${CLASES:-$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes}
sdk=${SDK_JAR:-${ANDROID_HOME:-$HOME/android-sdk}/platforms/android-35/android.jar}
test -f "$sdk" && test -d "$classes" || { echo "Need API 35 and assembleDebug"; exit 1; }
python3 "$here/voces-unico.py" "$root"
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
J=app/src/main/java/com/stradaos/launcher
colado() { rm -rf "$tmp/r"; mkdir -p "$tmp/r/$J"; cp "$root/$J"/*.java "$tmp/r/$J/"; echo "class Colado { void x(){ $1 } }" > "$tmp/r/$J/Colado.java"
  if python3 "$here/voces-unico.py" "$tmp/r" >/dev/null; then echo "FAIL no se nota: $1"; exit 1; else echo "PASS se nota: $1"; fi; }
colado 'tts.speak("x", 0, null);'; colado 'voz . speak ( texto, 0, null, "a");'; colado 'tg.startTone(1, 2);'; colado 'new android.media.ToneGenerator(1, 2);'; colado 'nm.setSound(uri);'; colado 'Beep.play(c, Sonidos.TEST, 1, 2);'; colado 'e.putBoolean("voces_on", true);'
mkdir "$tmp/j"; cd "$tmp/j"
cat > SystemClock.java <<'JAVA'
package android.os;
public class SystemClock {public static long t=1000000; public static long elapsedRealtime(){return t;} public static long uptimeMillis(){return t;}}
JAVA
cat > Looper.java <<'JAVA'
package android.os;
public class Looper {static final Looper M=new Looper();public static Looper getMainLooper(){return M;} public static Looper myLooper(){return M;}}
JAVA
cat > Handler.java <<'JAVA'
package android.os;
public class Handler {public Handler(){} public Handler(Looper l){} static final java.util.LinkedList<Runnable> Q=new java.util.LinkedList<>(); public static void drain(){while(!Q.isEmpty())Q.removeFirst().run();} public boolean post(Runnable r){Q.add(r);return true;} public boolean postDelayed(Runnable r,long ms){return true;} public void removeCallbacks(Runnable r){}}
JAVA
cat > Build.java <<'JAVA'
package android.os;
public class Build {public static class VERSION {public static int SDK_INT=19;}}
JAVA
cat > Log.java <<'JAVA'
package android.util;
public class Log {public static int i(String a,String b){return 0;} public static int w(String a,String b){return 0;} public static int e(String a,String b){return 0;} public static int d(String a,String b){return 0;}}
JAVA
cat > AudioManager.java <<'JAVA'
package android.media;
public class AudioManager {
 public interface OnAudioFocusChangeListener {void onAudioFocusChange(int f);}
 public static final int STREAM_MUSIC=3,STREAM_NOTIFICATION=5; public static int asked;
 public int requestAudioFocus(OnAudioFocusChangeListener l,int s,int d){asked++;return 1;}
 public int abandonAudioFocus(OnAudioFocusChangeListener l){return 1;}
}
JAVA
cat > AudioTrack.java <<'JAVA'
package android.media;
public class AudioTrack {public static int n; public AudioTrack(int a,int b,int c,int d,int e,int f){} public int write(short[] s,int a,int b){return b;} public void play(){n++;} public void stop(){} public void release(){}}
JAVA
cat > ToneGenerator.java <<'JAVA'
package android.media;
public class ToneGenerator {public static int n; public ToneGenerator(int a,int b){} public boolean startTone(int t,int ms){n++;return true;} public void stopTone(){} public void release(){}}
JAVA
cat > TextToSpeech.java <<'JAVA'
package android.speech.tts;
import java.util.*;
public class TextToSpeech {
 public interface OnInitListener {void onInit(int s);}
 public static class Engine {}
 public static List<String> said=new ArrayList<>(); public static int made,stops; public static OnInitListener late; public static boolean slow;
 public TextToSpeech(android.content.Context c,OnInitListener l){made++;late=l;if(!slow)new android.os.Handler().post(()->l.onInit(0));}
 public int setLanguage(Locale l){return 1;} public int isLanguageAvailable(Locale l){return 1;}
 public int setOnUtteranceProgressListener(UtteranceProgressListener l){return 0;}
 public int speak(String s,int q,HashMap<String,String> p){said.add(s);return 0;}
 public int playSilence(long ms,int q,HashMap<String,String> p){return 0;}
 public boolean isSpeaking(){return false;} public int stop(){stops++;return 0;} public void shutdown(){}
}
JAVA
cat > Context.java <<'JAVA'
package android.content;
public class Context {
 public static final int MODE_PRIVATE=0; public static final String AUDIO_SERVICE="audio"; public SharedPreferences prefs;
 public Context getApplicationContext(){return this;} public SharedPreferences getSharedPreferences(String n,int m){return prefs;}
 public Object getSystemService(String n){return new android.media.AudioManager();}
}
JAVA
cat > Voces.java <<'JAVA'
package com.stradaos.launcher;
import java.util.*;
import java.lang.reflect.*;
import android.content.*;
import android.media.*;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
class Fyt {static boolean detect(Context c){return false;}}
class Prestado {static boolean lent; static boolean on(Context c){return lent;} static boolean on(){return lent;}}
public class Voces {
 static int bad; static Map<String,Object> v=new HashMap<>(); static Context c=new Context();
 static void ok(String m,boolean b){System.out.println((b?"PASS ":"FAIL ")+m);if(!b)bad++;}
 static Object mock(Class<?> t){return Proxy.newProxyInstance(Voces.class.getClassLoader(),new Class[]{t},(p,m,a)->{
  String n=m.getName(); if(n.equals("edit"))return mock(SharedPreferences.Editor.class);
  if(n.equals("getAll"))return v; if(n.equals("contains"))return v.containsKey(a[0]);
  if(n.startsWith("get"))return v.getOrDefault(a[0],a[1]); if(n.startsWith("put"))v.put((String)a[0],a[1]); if(n.equals("remove"))v.remove(a[0]);
  return n.equals("commit")?(Object)true:n.equals("apply")?null:p;});}
 static Object call(Class<?> k,String n,Class<?>[] t,Object... a)throws Exception{Method m=k.getDeclaredMethod(n,t);m.setAccessible(true);return m.invoke(null,a);}
 static final Map<String,Runnable> ALERTS=new LinkedHashMap<>(); static int turn;
 interface X{void run()throws Exception;} static Runnable r(X x){return()->{try{x.run();}catch(Exception e){throw new RuntimeException(e);}};}
 static void poi(int type)throws Exception{Constructor<?> k=RoadInfo.Poi.class.getDeclaredConstructors()[0];k.setAccessible(true);RoadInfo.Poi p=(RoadInfo.Poi)k.newInstance(new Object[k.getParameterCount()]);p.type=type;
  call(RoadInfo.class,"announce",new Class[]{Context.class,SharedPreferences.class,RoadInfo.Poi.class},c,c.prefs,p);android.os.Handler.drain();}
 /** Cuánto sonó: palabras, pitidos y tonos. */
 static int sounds(){return TextToSpeech.said.size()+AudioTrack.n+ToneGenerator.n;}
 static int heard(Runnable x){SystemClock.t+=3600000;int b=sounds();x.run();android.os.Handler.drain();return sounds()-b;}
 static boolean turn()throws Exception{int b=TextToSpeech.said.size();call(Nav.class,"speakRaw",new Class[]{Context.class,String.class},c,"Gira a la derecha "+(++turn));android.os.Handler.drain();return TextToSpeech.said.size()==b+1&&TextToSpeech.said.get(b).startsWith("Gira");}
 static void all(boolean on){for(String k:new String[]{Sonidos.SCANNER,Sonidos.SPEED,Sonidos.WELCOME,CarAlerts.DOOR,CarAlerts.BRAKE,CarAlerts.BELT,CarAlerts.LIGHTS})v.put(k,on);v.put(Sonidos.LIMIT,on?2:0);v.put(Sonidos.ROAD,on?2:0);}
 public static void main(String[] z)throws Exception{
  c.prefs=(SharedPreferences)mock(SharedPreferences.class);I18n.loc=new Locale("es");Field ap=Obd.class.getDeclaredField("app");ap.setAccessible(true);ap.set(null,c);
  Class<?>[] say={Context.class,String.class,String.class};
  ALERTS.put(Sonidos.SCANNER,()->Obd.say("p",Obd.CRIT,"Motor"));
  for(String k:new String[]{CarAlerts.DOOR,CarAlerts.BRAKE,CarAlerts.BELT,CarAlerts.LIGHTS})ALERTS.put(k,()->{CarAlerts.speak(c,k,"Aviso");});
  ALERTS.put(Sonidos.SPEED,()->Beep.play(c,Sonidos.SPEED,Beep.TWO,260));
  ALERTS.put(Sonidos.LIMIT,()->Beep.play(c,Sonidos.LIMIT,Beep.ONE,220));
  ALERTS.put(Sonidos.ROAD,r(()->poi(RoadInfo.CAM)));
  ALERTS.put(Sonidos.WELCOME,()->new Welcome.Voice(c,"Hola.",I18n.loc).speak());
  AudioManager.asked=0;
  for(String k:ALERTS.keySet())ok("out of the box, silent: "+k,heard(ALERTS.get(k))==0);
  ok("out of the box, the turn speaks",turn());ok("and the music was lowered only for the turn",AudioManager.asked==1);
  all(true);AudioManager.asked=0;
  for(String k:ALERTS.keySet())ok("everything chosen, main switch off, silent: "+k,heard(ALERTS.get(k))==0);
  ok("and the music is not lowered",AudioManager.asked==0);ok("main switch off, the turn speaks",turn());
  all(false);v.put("voces_on",true);
  for(String k:ALERTS.keySet())ok("main switch on, that one off, silent: "+k,heard(ALERTS.get(k))==0);
  for(String k:ALERTS.keySet()){all(false);v.put(k,k.equals(Sonidos.LIMIT)||k.equals(Sonidos.ROAD)?1:true);
   ok("on: sounds "+k,heard(ALERTS.get(k))>0);
   for(String o:ALERTS.keySet())if(!o.equals(k)&&heard(ALERTS.get(o))!=0)ok("only that one: "+k+" also lets "+o,false);}
  all(false);v.put("nav_voice",false);ok("navigation voice off, the turn does not speak, main switch on",!turn());
  v.put(Sonidos.ROAD,2);int s=TextToSpeech.said.size();poi(RoadInfo.CAM);ok("navigation voice off, the road alert speaks: it is an alert",TextToSpeech.said.size()==s+1);
  v.put(Sonidos.ROAD,1);int b=AudioTrack.n;s=TextToSpeech.said.size();poi(RoadInfo.CAM);ok("road alert with a beep: beeps and does not speak",AudioTrack.n==b+1&&TextToSpeech.said.size()==s);
  v.put("nav_voice",true);v.put("voces_on",false);v.put(Sonidos.ROAD,2);s=TextToSpeech.said.size();poi(RoadInfo.CAM);ok("main switch off, navigation voice on: the road alert is silent",TextToSpeech.said.size()==s);
  ok("and the turn still speaks",turn());int st=TextToSpeech.stops;Nav.hushAlert();ok("switching the alerts off does not cut a turn",TextToSpeech.stops==st);
  v.put("voces_on",true);poi(RoadInfo.CAM);st=TextToSpeech.stops;v.put("voces_on",false);Nav.hushAlert();ok("but it does cut a road alert",TextToSpeech.stops==st+1);
  ok("testing the beep works with everything off",heard(()->Beep.play(c,Sonidos.TEST,Beep.TWO,260))==1);ok("testing the voice too",heard(()->CarAlerts.speak(c,Sonidos.TEST,"Prueba"))==1);
  v.put("beep_route",1);ok("the old route for beeps also obeys",heard(()->Beep.play(c,Sonidos.SPEED,Beep.TWO,260))==0);v.put("voces_on",true);all(true);ok("and sounds when allowed",heard(()->Beep.play(c,Sonidos.SPEED,Beep.TWO,260))==1);v.remove("beep_route");
  // el motor de voz tarda y mientras tanto lo apagan
  CarAlerts.stop();TextToSpeech.slow=true;CarAlerts.speak(c,CarAlerts.DOOR,"Tarde");s=TextToSpeech.said.size();v.put("voces_on",false);TextToSpeech.late.onInit(0);android.os.Handler.drain();ok("switched off while the voice was loading: silent",TextToSpeech.said.size()==s);TextToSpeech.slow=false;
  v.put("voces_on",true);Prestado.lent=true;ok("lent: no beep",heard(()->Beep.play(c,Sonidos.SPEED,Beep.TWO,260))==0);Prestado.lent=false;
  // el escáner habla, y con dos alertas seguidas al abrir la voz se abre un solo motor
  all(true);Field ot=Obd.class.getDeclaredField("tts");ot.setAccessible(true);ot.set(null,null);SystemClock.t+=3600000;s=TextToSpeech.said.size();int m0=TextToSpeech.made;
  Obd.say("u1",Obd.CRIT,"Uno");Obd.say("u2",Obd.CRIT,"Dos");android.os.Handler.drain();ok("the scanner speaks, with a single engine",TextToSpeech.made==m0+1&&TextToSpeech.said.subList(s,TextToSpeech.said.size()).equals(Arrays.asList("Uno")));
  Obd.say("u3",Obd.CRIT,"Tres");ok("and speaks the next one with that same engine",TextToSpeech.made==m0+1&&TextToSpeech.said.contains("Tres"));
  // un motor que contesta después de cerrado no daña al siguiente
  CarAlerts.stop();TextToSpeech.slow=true;CarAlerts.speak(c,CarAlerts.DOOR,"Viejo");TextToSpeech.OnInitListener old=TextToSpeech.late;CarAlerts.stop();old.onInit(0);CarAlerts.speak(c,CarAlerts.DOOR,"Nuevo");TextToSpeech.OnInitListener next=TextToSpeech.late;old.onInit(-1);s=TextToSpeech.said.size();next.onInit(0);ok("a late answer from a closed engine is ignored",TextToSpeech.said.size()==s+1&&TextToSpeech.said.get(s).equals("Nuevo"));TextToSpeech.slow=false;
  st=TextToSpeech.stops;v.put(Sonidos.ROAD,2);poi(RoadInfo.CAM);Sonidos.hush(CarAlerts.BELT);ok("switching one off does not cut another",TextToSpeech.stops==st);
  // copias: ninguna lo enciende
  ok("no backup carries the main switch",Backup.skip("voces_on")&&CopiaDatos.type("voces_on")==0);
  ok("the chosen ones do travel",CopiaDatos.type(Sonidos.SCANNER)=='b'&&CopiaDatos.type(Sonidos.ROAD)=='i'&&!Backup.skip(Sonidos.WELCOME));
  // el número no cambia de unidad en silencio
  SharedPreferences p=c.prefs;ok("untouched margin is 5 in either unit",EnSuUnidad.margin(p,false)==5&&EnSuUnidad.margin(p,true)==5&&!v.containsKey("road_limit_margin_unit"));
  v.put("road_limit_margin",10);v.put("speed_offset","+5");EnSuUnidad.note(p,false);ok("old +10 km/h is seen as 6 mph, not 10",EnSuUnidad.margin(p,true)==6&&EnSuUnidad.margin(p,false)==10&&v.get("road_limit_margin").equals(10));
  ok("old +5 km/h correction is seen as +3 mph",EnSuUnidad.offset(p,true).equals("+3")&&EnSuUnidad.offset(p,false).equals("+5"));
  v.put("road_limit_margin",3);ok("changed in an older version: worth what it showed",EnSuUnidad.margin(p,true)==3);
  EnSuUnidad.margin(p,true,5);ok("chosen in mph and seen in km/h",EnSuUnidad.margin(p,false)==8&&EnSuUnidad.margin(p,true)==5);
  EnSuUnidad.offset(p,false,"-3");ok("a negative one",EnSuUnidad.offset(p,true).equals("-2")&&EnSuUnidad.offset(p,false).equals("-3"));
  EnSuUnidad.offset(p,false,"+2%");ok("a percentage is the same",EnSuUnidad.offset(p,true).equals("+2%"));EnSuUnidad.offset(p,false,"0");ok("none is none",EnSuUnidad.offset(p,true).equals("0"));
  ok("the list always has the current one",Arrays.asList(EnSuUnidad.with(new String[]{"3","5"},"8")).indexOf("8")==0&&EnSuUnidad.with(new String[]{"3","5"},"5").length==2);
  ok("both units travel in backups",CopiaDatos.type("road_limit_margin_unit")=='s'&&CopiaDatos.type("speed_offset_unit")=='s');
  System.out.println("bad "+bad);System.exit(bad==0?0:1);
 }
}
JAVA
javac -nowarn -cp "$classes:$sdk" -d . *.java 2>&1 | grep -v '^Note' || true
java -Xmx192m -cp ".:$classes:$sdk" com.stradaos.launcher.Voces
