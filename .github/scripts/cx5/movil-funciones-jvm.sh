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
cat > Check.java <<'JAVA'
package com.stradaos.launcher;
import android.content.Context;
import org.json.*;
public class Check {
 static int n;
 static void ok(String msg, boolean status){if(!status) throw new AssertionError(msg);System.out.println(++n+" PASS "+msg);}
 static MovilDestino.Place p(String j){return MovilDestino.read(new JSONObject(j));}
 /** La unidad se apaga y vuelve; erase: además se borraron los datos de StradaAuto. */
 static void restart(Context c, boolean erase) throws Exception {if(erase)c.v.clear();for(String f:new String[]{"p","now"}){java.lang.reflect.Field x=MovilViajes.class.getDeclaredField(f);x.setAccessible(true);x.set(null,null);}MovilViajes.open(c);}
 public static void main(String[] a) throws Exception {
  MovilDestino.Place x=p("{\"lat\":4.7123456,\"lon\":-74.1,\"texto\":\"Sitio, uno\",\"titulo\":\"A&B (1)\"}");
  ok("Waze goes to the point",MovilDestino.uri("com.waze",x).equals("waze://?ll=4.712346,-74.100000&navigate=yes"));
  ok("Google Maps starts the route",MovilDestino.uri("com.google.android.apps.maps",x).equals("google.navigation:q=4.712346,-74.100000"));
  ok("other apps get the place, escaped",MovilDestino.uri("net.osmand",x).equals("geo:4.712346,-74.100000?q=4.712346,-74.100000(A%26B%20%281%29)"));
  x=p("{\"texto\":\"Calle 1 # 2-3 & más\"}");ok("only text",MovilDestino.uri("com.waze",x).equals("waze://?q=Calle%201%20%23%202-3%20%26%20m%C3%A1s&navigate=yes")&&MovilDestino.uri("x",x).startsWith("geo:0,0?q=Calle%201"));
  ok("nowhere to go",p("{}")==null&&p("{\"lat\":4.7}")==null&&p("{\"lat\":91,\"lon\":0}")==null&&p("{\"lat\":0,\"lon\":0}")==null&&p("{\"lat\":\"NaN\",\"lon\":1}")==null&&p("{\"texto\":\" \\n \"}")==null);
  x=p("{\"lat\":400,\"lon\":1,\"texto\":\"algo\"}");ok("bad point with text: the text is used",x!=null&&!x.point());
  StringBuilder l=new StringBuilder();for(int i=0;i<5000;i++)l.append('x');ok("endless text is cut",p("{\"texto\":\""+l+"\"}").text.length()==300);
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
  MovilViajes.rode(1000,60000,true,"aa",w);MovilViajes.rode(1000,60000,false,"aa",w-5000000);MovilViajes.cut();t=MovilViajes.pending("aa",false);ok("the clock went back: another trip, never one that ends before it starts",t.length()==2&&t.getJSONObject(0).getLong("fin")>=t.getJSONObject(0).getLong("inicio")&&t.getJSONObject(1).getLong("fin")>=t.getJSONObject(1).getLong("inicio"));
  ok("meeting apps, short names; an unknown one as it comes",MovilReunion.brief("Microsoft Teams").equals("Teams")&&MovilReunion.brief("Google Meet").equals("Meet")&&MovilReunion.brief("ZOOM Cloud Meetings").equals("Zoom")&&MovilReunion.brief("Webex").equals("Webex"));
  java.util.Set<String> ids=new java.util.HashSet<String>();boolean form=true;for(int i=0;i<500;i++){restart(c,i%50==0);MovilViajes.rode(1000,60000,true,"aa",1000000);String s=MovilViajes.pending("aa",true).getJSONObject(0).getString("id");form&=s.matches("[0-9a-f]{16}");ids.add(s);MovilViajes.cut();MovilViajes.done("aa",null);}
  ok("500 trips that start at the same wrong date, also after erasing the data: 500 ids",ids.size()==500&&form);
  MovilViajes.rode(1000,60000,true,"aa",w);id=MovilViajes.pending("aa",true).getJSONObject(0).getString("id");restart(c,false);MovilViajes.rode(1000,60000,false,"aa",w+1000);t=MovilViajes.pending("aa",true);ok("the same trip keeps its id when the unit restarts",t.length()==1&&t.getJSONObject(0).getString("id").equals(id));
  System.exit(0);
 }
}
JAVA
javac -cp "$classes:$json:$sdk" -d . *.java
java -cp ".:$classes:$json:$sdk" com.stradaos.launcher.Check && echo "funciones: todo bien"
