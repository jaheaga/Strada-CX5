#!/usr/bin/env bash
# StradaMobile: destinos, viajes por celular, y que nada de lo que llega pueda darle una orden al carro.
# Después de assembleDebug; CLASES, SDK_JAR y JSON_JAR, para correrlo sin Gradle.
set -eu
root=$(cd "${1:-.}" && pwd)
classes=${CLASES:-$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes}
sdk=${SDK_JAR:-${ANDROID_HOME:-$HOME/android-sdk}/platforms/android-35/android.jar}
test -f "$sdk" && test -d "$classes" || { echo "Need API 35 and assembleDebug"; exit 1; }
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
json=${JSON_JAR:-$tmp/json.jar}
test -f "$json" || curl -sSL -o "$json" https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar
echo "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  $json" | sha256sum -c - >/dev/null
# lo que llega entra por Movil: ninguna de estas clases conoce lo que escribe en el carro o en la unidad
cd "$classes/com/stradaos/launcher"
bad=$(javap -p -c -cp "$classes:$sdk" Movil*.class | grep -E 'com/stradaos/launcher/(CarSets|CarSettings|MazdaBose|MazdaOptions|MazdaModules|EqLink|TwEq|TwLink|TwRadio|Tw|Elm|Scan)[.;$]|MazdaCar\.(ask|query|send|set|start|write)|android/tw/' || true)
[ -z "$bad" ] || { echo "StradaMobile puede llegar al carro:"; echo "$bad"; exit 1; }
[ "$(javap -p -c -cp "$classes:$sdk" Movil*.class | grep -c 'MazdaCar.doors')" -gt 0 ] || { echo "la revisión no está mirando nada"; exit 1; }
echo "  PASS nothing StradaMobile touches can send an order to the car"
cd "$tmp"
sed -n '/^cat > Context.java/,/^JAVA$/p;/^cat > SystemClock.java/,/^JAVA$/p' "$root/.github/scripts/cx5/movil-jvm.sh" > stubs.sh; bash stubs.sh
cat > Looper.java <<'JAVA'
package android.os;
public class Looper { public static Looper getMainLooper(){return null;} }
JAVA
cat > Handler.java <<'JAVA'
package android.os;
/** El hilo de la pantalla está ocupado: lo que se le pide espera hasta que la prueba lo suelte. */
public class Handler { public static java.util.List<Runnable> queue=new java.util.ArrayList<Runnable>(); public Handler(Looper l){} public final boolean post(Runnable r){return queue.add(r);} }
JAVA
cat > Check.java <<'JAVA'
package com.stradaos.launcher;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
class TemaProvider {static void lentChanged(Context c){} static void meetingChanged(Context c){}}
public class Check {
 static int n;
 static void ok(String msg, boolean status){if(!status) throw new AssertionError(msg);System.out.println(++n+" PASS "+msg);}
 static MovilDestino.Place p(String j){return MovilDestino.read(new JSONObject(j));}
 /** La unidad se apaga y vuelve; erase: además se borraron los datos de StradaAuto. */
 static void restart(Context c, boolean erase) throws Exception {if(erase)c.v.clear();for(String f:new String[]{"p","now"}){java.lang.reflect.Field x=MovilViajes.class.getDeclaredField(f);x.setAccessible(true);x.set(null,null);}java.lang.reflect.Field s=MovilViajes.class.getDeclaredField("savedAt");s.setAccessible(true);s.set(null,0L);MovilViajes.open(c);}
 public static void main(String[] a) throws Exception {
  MovilDestino.Place x=p("{\"lat\":4.7123456,\"lon\":-74.1,\"texto\":\"Sitio, uno\",\"titulo\":\"A&B (1)\"}");
  ok("Waze goes to the point",MovilDestino.uri("com.waze",x).equals("waze://?ll=4.712346,-74.100000&navigate=yes"));
  ok("Google Maps starts the route",MovilDestino.uri("com.google.android.apps.maps",x).equals("google.navigation:q=4.712346,-74.100000"));
  ok("other apps get the place, escaped",MovilDestino.uri("net.osmand",x).equals("geo:4.712346,-74.100000?q=4.712346,-74.100000(A%26B%20%281%29)"));
  x=p("{\"texto\":\"Calle 1 # 2-3 & más\"}");ok("only text",MovilDestino.uri("com.waze",x).equals("waze://?q=Calle%201%20%23%202-3%20%26%20m%C3%A1s&navigate=yes")&&MovilDestino.uri("x",x).startsWith("geo:0,0?q=Calle%201"));
  ok("nowhere to go",p("{}")==null&&p("{\"lat\":4.7}")==null&&p("{\"lat\":91,\"lon\":0}")==null&&p("{\"lat\":0,\"lon\":0}")==null&&p("{\"lat\":\"NaN\",\"lon\":1}")==null&&p("{\"texto\":\" \\n \"}")==null);
  x=p("{\"lat\":400,\"lon\":1,\"texto\":\"algo\"}");ok("bad point with text: the text is used",x!=null&&!x.point());
  StringBuilder l=new StringBuilder();for(int i=0;i<5000;i++)l.append('x');ok("endless text is cut",p("{\"texto\":\""+l+"\"}").text.length()==300);
  final int un=ReversaSabida.UNKNOWN,off=ReversaSabida.OFF,on=ReversaSabida.ON;
  ok("reverse off: it opens",new MovilDestino.Turn().step(off,0)==MovilDestino.GO);
  ok("reverse not known: it opens at once",new MovilDestino.Turn().step(un,0)==MovilDestino.GO);
  MovilDestino.Turn u=new MovilDestino.Turn();ok("in reverse it waits, and opens when it comes out",u.step(on,0)==MovilDestino.WAIT&&u.step(on,60000)==MovilDestino.WAIT&&u.step(off,61000)==MovilDestino.GO);
  u=new MovilDestino.Turn();ok("also when nobody knows any more",u.step(on,0)==MovilDestino.WAIT&&u.step(un,5000)==MovilDestino.GO);
  u=new MovilDestino.Turn();ok("more than three minutes in reverse: it asks when it comes out",u.step(on,0)==MovilDestino.WAIT&&u.step(on,181000)==MovilDestino.WAIT&&u.step(off,181500)==MovilDestino.ASK&&u.step(un,300000)==MovilDestino.ASK);
  ok("while it asks, reverse goes in: it closes, and asks again when it comes out",u.step(on,310000)==MovilDestino.WAIT&&u.step(off,320000)==MovilDestino.ASK);
  ok("after half an hour it is dropped, asking or not",u.step(on,1900000)==MovilDestino.DROP&&u.step(un,1900000)==MovilDestino.DROP&&u.step(off,1900000)==MovilDestino.DROP);
  ok("the camera on screen counts as reverse only while the unit says nothing, and not for ever",CamaraVista.mix(un,true,0)==on&&CamaraVista.mix(un,true,CamaraVista.OLD)==un&&CamaraVista.mix(un,false,0)==un&&CamaraVista.mix(off,true,0)==off&&CamaraVista.mix(on,false,0)==on);
  ok("the notice is short",MovilDestino.name(p("{\"texto\":\""+l+"\"}")).length()==60&&MovilDestino.name(p("{\"texto\":\"Casa\"}")).equals("Casa"));
  final Context c=new Context();long w=1000000;
  MovilViajes.rode(5000,60000,true,"aa",w);ok("without phones nothing is kept",c.v.isEmpty());
  MovilViajes.open(c);
  MovilViajes.rode(5000,600000,true,null,w);MovilViajes.rode(100,60000,true,"aa",w+=10000);MovilViajes.rode(2000,60000,true,"aa",w+=10000);MovilViajes.rode(2040,60000,false,"bb",w+=10000);
  ok("alone or too short: not a trip",MovilViajes.pending("aa",false).length()==0);
  JSONArray t=MovilViajes.pending("aa",true);ok("the current one, only for its phone",t.length()==1&&t.getJSONObject(0).getDouble("km")==4.0&&t.getJSONObject(0).getInt("minutos")==2&&MovilViajes.pending("bb",true).length()==0);
  String id=t.getJSONObject(0).getString("id");MovilViajes.rode(1000,60000,true,"bb",w+=10000);
  t=MovilViajes.pending("aa",false);ok("finished: same id",t.length()==1&&t.getJSONObject(0).getString("id").equals(id)&&!t.getJSONObject(0).has("de"));
  MovilViajes.cut();ok("each phone sees only its own",MovilViajes.pending("aa",true).length()==1&&MovilViajes.pending("bb",true).length()==1);
  MovilViajes.done("bb",id);ok("another phone cannot clear it",MovilViajes.pending("aa",false).length()==1);
  MovilViajes.done("aa",id);ok("told once it is confirmed",MovilViajes.pending("aa",false).length()==0);
  for(int i=0;i<80;i++)MovilViajes.rode(1000,60000,true,"bb",w+=10000);MovilViajes.cut();ok("sixty at most, the newest",MovilViajes.pending("bb",false).length()==60);
  MovilViajes.done("bb",null);ok("removed phone: its trips go too",MovilViajes.pending("bb",true).length()==0);
  MovilViajes.rode(1000,60000,true,"aa",w);MovilViajes.rode(1000,60000,false,"aa",w-5000000);MovilViajes.cut();t=MovilViajes.pending("aa",false);ok("the clock went back: the same trip, and it never ends before it starts",t.length()==1&&t.getJSONObject(0).getDouble("km")==2.0&&t.getJSONObject(0).getLong("fin")>=t.getJSONObject(0).getLong("inicio"));
  ok("meeting apps, short names; an unknown one as it comes",MovilReunion.brief("Microsoft Teams").equals("Teams")&&MovilReunion.brief("Google Meet").equals("Meet")&&MovilReunion.brief("ZOOM Cloud Meetings").equals("Zoom")&&MovilReunion.brief("Webex").equals("Webex"));
  java.util.Set<String> ids=new java.util.HashSet<String>();boolean form=true;for(int i=0;i<500;i++){restart(c,i%50==0);MovilViajes.rode(1000,60000,true,"aa",1000000);String s=MovilViajes.pending("aa",true).getJSONObject(0).getString("id");form&=s.matches("[0-9a-f]{16}");ids.add(s);MovilViajes.cut();MovilViajes.done("aa",null);}
  ok("500 trips that start at the same wrong date, also after erasing the data: 500 ids",ids.size()==500&&form);
  MovilViajes.rode(1000,60000,true,"aa",w);id=MovilViajes.pending("aa",true).getJSONObject(0).getString("id");restart(c,false);MovilViajes.rode(1000,60000,false,"aa",w+1000);t=MovilViajes.pending("aa",true);ok("the same trip keeps its id when the unit restarts",t.length()==1&&t.getJSONObject(0).getString("id").equals(id));
  // ── arranque en frío: CarTrip de verdad y MovilViajes, juntos ──
  c.v.clear();cold(c,-1);final long hour=3600000;
  CarTrip.add(prefs(c),1000);MovilViajes.rode(0,0,false,"aa",System.currentTimeMillis());step(1000);step(3000);JSONObject y=MovilViajes.pending("aa",true).getJSONObject(0);
  cold(c,10*60000);step(1000);t=MovilViajes.pending("aa",true);ok("ten minutes at the gas station with the unit off: the same trip",t.length()==1&&t.getJSONObject(0).getString("id").equals(y.getString("id"))&&t.getJSONObject(0).getDouble("km")>y.getDouble("km"));y=t.getJSONObject(0);
  cold(c,14*hour);step(2000);MovilViajes.rode(0,0,false,"aa",System.currentTimeMillis());step(2000);t=MovilViajes.pending("aa",true);
  ok("the next morning is another trip, and yesterday's does not change",t.length()==2&&t.getJSONObject(0).toString().equals(y.toString())&&!t.getJSONObject(1).getString("id").equals(y.getString("id"))&&t.getJSONObject(1).getDouble("km")==4.0);
  ok("the card starts from zero, as always",Math.abs(CarTrip.km()-4)<0.01);
  // ── una parada larga con otra app delante: los metros de antes y los de después llegan juntos ──
  c.v.clear();cold(c,-1);step(1000);MovilViajes.rode(0,0,false,"aa",System.currentTimeMillis());
  for(int i=0;i<=12;i++){android.os.SystemClock.now+=10000;CarTrip.speed(60,android.os.SystemClock.now);}   // 2 km
  android.os.SystemClock.now+=40*60000;for(int i=0;i<=6;i++){android.os.SystemClock.now+=10000;CarTrip.speed(60,android.os.SystemClock.now);}   // 1 km
  CarTrip.add(prefs(c),3000);MovilViajes.rode(0,0,false,"aa",System.currentTimeMillis());t=MovilViajes.pending("aa",true);
  ok("driving before and after a long stop, told at once: each trip gets its own, the same as the card",t.length()==2&&Math.abs(t.getJSONObject(0).getDouble("km")-3)<0.11&&Math.abs(t.getJSONObject(1).getDouble("km")-1)<0.11&&Math.abs(CarTrip.km()-1)<0.11);
  // ── el reloj corregido a mitad de viaje ──
  c.v.clear();restart(c,true);long e=1000000000000L;MovilViajes.rode(1000,60000,true,"aa",e);android.os.SystemClock.now+=600000;MovilViajes.rode(5000,600000,false,"aa",e+600000);
  for(long jump:new long[]{16L*365*24*hour,-5*hour}){e+=jump;android.os.SystemClock.now+=60000;MovilViajes.rode(1000,60000,false,"aa",e+660000);t=MovilViajes.pending("aa",true);
   ok("clock corrected "+(jump>0?"forwards":"backwards")+" during a trip: the same trip, 11 minutes long",t.length()==1&&t.getJSONObject(0).getLong("fin")==e+660000&&Math.abs(t.getJSONObject(0).getLong("inicio")-e)<=60000);e+=60000;}
  // ── un renglón dañado ──
  MovilViajes.cut();MovilViajes.rode(3000,60000,true,"aa",e);MovilViajes.cut();JSONArray q=new JSONArray((String)c.v.get("cola"));int good=q.length();JSONArray bad=new JSONArray().put("basura").put(new JSONObject().put("de","aa").put("id","roto"));for(int i=0;i<good;i++)bad.put(q.get(i));
  c.v.put("cola",bad.toString());restart(c,false);ok("a damaged entry is skipped and does not block the rest",good==2&&MovilViajes.pending("aa",false).length()==2);
  ok("and it is set aside, not erased",String.valueOf(c.v.get("aparte")).contains("roto")&&!String.valueOf(c.v.get("cola")).contains("roto"));
  c.v.put("cola","[{\"id\":\"cor");restart(c,false);MovilViajes.rode(3000,60000,true,"aa",e);MovilViajes.cut();ok("a whole damaged list: kept aside, and it goes on",MovilViajes.pending("aa",false).length()==1&&String.valueOf(c.v.get("aparte")).contains("cor"));
  // lo que un celular pidió antes de que lo quitaran y todavía no se había hecho
  java.nio.file.Files.write(new java.io.File(c.getNoBackupFilesDir(),"movil.json").toPath(),"[{\"id\":\"aa\",\"n\":\"\",\"t\":1,\"k\":\"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=\"}]".getBytes());
  java.lang.reflect.Constructor<Movil> mk=Movil.class.getDeclaredConstructor(Context.class);mk.setAccessible(true);Movil link=mk.newInstance(c);JSONObject meet=new JSONObject("{\"activa\":true,\"app\":\"Zoom\"}");
  link.mensaje("aa","reunion",1,meet);while(!android.os.Handler.queue.isEmpty())android.os.Handler.queue.remove(0).run();boolean did=MovilReunion.row()[0].equals(1);MovilReunion.set(c,false,"","");
  Prestado.on(c);java.lang.reflect.Field lent=Prestado.class.getDeclaredField("on");lent.setAccessible(true);lent.set(null,true);link.mensaje("aa","reunion",2,meet);while(!android.os.Handler.queue.isEmpty())android.os.Handler.queue.remove(0).run();
  ok("lent: the owner's meeting is not shown",Prestado.on(c)&&MovilReunion.row()[0].equals(0));lent.set(null,false);
  link.mensaje("aa","reunion",2,meet);MovilViajes.rode(5000,600000,true,"aa",1000000);boolean had=MovilViajes.pending("aa",true).length()>0,gone=MovilConexion.delete(c,"aa");ok("removing a phone also removes its trips",had&&gone&&MovilViajes.pending("aa",true).length()==0);while(!android.os.Handler.queue.isEmpty())android.os.Handler.queue.remove(0).run();
  ok("what a phone asked is done, but not if it was removed while it waited",did&&gone&&MovilReunion.row()[0].equals(0));
  java.util.List<Object[]> due=new java.util.ArrayList<Object[]>();
  ok("maintenance: none is an empty list, not a missing one",MovilEstado.texts(due,true).toString().equals("[]"));
  due.add(new Object[]{-.1,"oil","Aceite","¡Ya toca!",true});due.add(new Object[]{.06,"m0","Seguro","20 días",true});due.add(new Object[]{.9,"m1","SOAT","11 meses",false});due.add(new Object[]{0d,"m2","Otro","¡Ya toca!",false});
  ok("maintenance: all of them, and the near or due ones with the same text",MovilEstado.texts(due,false).length()==4&&MovilEstado.texts(due,true).toString().equals("[\"Aceite: ¡Ya toca!\",\"Seguro: 20 días\",\"Otro: ¡Ya toca!\"]"));
  System.exit(0);
 }
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("launcher",0);}
 static Context cc;
 static void step(float m){for(int i=0;i<3;i++){android.os.SystemClock.now+=20000;CarTrip.add(prefs(cc),m/3);}}
 /** La unidad estuvo apagada «ago» ms; -1 = nunca se había usado. */
 static void cold(Context c,long ago) throws Exception {cc=c;
  for(Object[] f:new Object[][]{{"loaded",false},{"movedAt",Long.MIN_VALUE},{"m",0d},{"ms",0L},{"savedAt",0L},{"rodeAt",0L},{"rode",0L},{"rodeM",0d},{"split",false}}){java.lang.reflect.Field x=CarTrip.class.getDeclaredField((String)f[0]);x.setAccessible(true);x.set(null,f[1]);}
  if(ago>=0)c.v.put("car_trip_at",System.currentTimeMillis()-ago);android.os.SystemClock.now=50000;restart(c,false);}
}
JAVA
javac -cp "$classes:$json:$sdk" -d . *.java
java -cp ".:$classes:$json:$sdk" com.stradaos.launcher.Check && echo "funciones: todo bien"
