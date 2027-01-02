#!/usr/bin/env bash
# Los datos propios del escáner (StradaOS 2.61) con un escáner de mentira que recuerda cabecera y filtro: que siempre vuelva al motor, que solo
# lea, y que las listas del Mazda se importen y den lo que dice el catálogo. Después de assembleDebug; CLASES, SDK_JAR y JSON_JAR, para correrlo sin Gradle.
set -eu
root=$(cd "${1:-.}" && pwd)
classes=${CLASES:-$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes}
sdk=${SDK_JAR:-${ANDROID_HOME:-$HOME/android-sdk}/platforms/android-35/android.jar}
test -f "$sdk" && test -d "$classes" || { echo "Faltan API 35, assembleDebug"; exit 1; }
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
json=${JSON_JAR:-$tmp/json.jar}   # org.json de verdad
test -f "$json" || curl -sSL -o "$json" https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar
echo "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  $json" | sha256sum -c - >/dev/null
cd "$tmp"
cat > SystemClock.java <<'JAVA'
package android.os;
public class SystemClock {public static volatile long skip; static final long t0=System.nanoTime(); public static long elapsedRealtime(){return skip+1000000+(System.nanoTime()-t0)/50000;}}
JAVA
cat > Obd.java <<'JAVA'
package com.stradaos.launcher;
import java.util.*;
import android.content.SharedPreferences;
class Obd {
 static final int OK=0,OWN=99; static final List<String> LOG=new ArrayList<>();
 static void beat(){} static void log(String s){LOG.add(s);}
 static class Sensor {String key;boolean own,oneDecimal;float value=Float.NaN;int level;long at,badSince,pushes;
  Sensor(String k,String n,String u,int pid,boolean x,float a,float b){key=k;} void load(SharedPreferences p){} void clearHistory(){} boolean has(){return !Float.isNaN(value);}
  void push(float v){value=v;at=android.os.SystemClock.elapsedRealtime();pushes++;}}
}
JAVA
cat > Datos.java <<'JAVA'
package com.stradaos.launcher;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import android.content.*;
public class Datos {
 static int bad; static void ok(String m,boolean b){System.out.println((b?"BIEN  ":"FALLA ")+m);if(!b)bad++;}
 static Map<String,Object> values=new HashMap<>();
 static Object mock(Class<?> t){return Proxy.newProxyInstance(Datos.class.getClassLoader(),new Class[]{t},(p,m,a)->{String n=m.getName();
  if(n.equals("edit"))return mock(SharedPreferences.Editor.class);if(n.startsWith("get"))return values.getOrDefault(a[0],a[1]);if(n.startsWith("put"))values.put((String)a[0],a[1]);if(n.equals("remove"))values.remove(a[0]);
  return n.equals("apply")?null:n.equals("commit")?(Object)true:p;});}
 /** El escáner: contesta según la cabecera y el filtro que tenga puestos. */
 static class Fake {
  String head="7DF",cf="7E8",cm="7F8",fc="0"; List<String> sent=new ArrayList<>(); Set<String> dead=new HashSet<>(); int deaf; boolean noFilter,noFlow; Map<String,String> car=new HashMap<>(); ByteArrayOutputStream line=new ByteArrayOutputStream(); byte[] buf={}; int at;
  String answer(String c){sent.add(c);
   if(dead.contains(c)&&deaf>0){deaf--;return "";}
   if(c.startsWith("ATSH")){head=c.substring(4);return "OK";}
   if(c.startsWith("ATCF")&&!c.startsWith("ATCFC")){if(noFilter)return "?";cf=c.substring(4);return "OK";}
   if(c.startsWith("ATCM")){if(noFilter)return "?";cm=c.substring(4);return "OK";}
   if(c.startsWith("ATFC")&&noFlow)return "?";
   if(c.startsWith("ATFCSM")){fc=c.substring(6);return "OK";}
   if(c.startsWith("AT"))return "OK";
   if(c.equals("222000")&&head.equals("726"))return fc.equals("1")?"00A\r0:622000010203\r1:04050607000000":"00A\r0:622000010203";
   String from=head.equals("7DF")?"7E8":String.format("%03X",Integer.parseInt(head,16)+8);int m=Integer.parseInt(cm,16);
   if((Integer.parseInt(from,16)&m)!=(Integer.parseInt(cf,16)&m))return "NO DATA";
   if(c.equals("0100"))return "41 00 BE 3F A8 13";
   return car.getOrDefault((head.equals("7DF")?"7E0":head)+c,"7F 22 31");}
  boolean home(){return head.equals("7DF")&&cf.equals("7E8")&&cm.equals("7F8")&&fc.equals("0");}
  Elm elm()throws Exception{Elm e=new Elm();set(e,"can",true);
   set(e,"in",new InputStream(){public int available(){return buf.length-at;}public int read(){return at<buf.length?buf[at++]&255:-1;}});
   set(e,"out",new OutputStream(){public void write(int b){if(b!='\r'){line.write(b);return;}String c=line.toString();line.reset();byte[] r=(answer(c)+"\r>").getBytes();byte[] n=Arrays.copyOfRange(buf,at,buf.length+r.length);System.arraycopy(r,0,n,buf.length-at,r.length);buf=n;at=0;}});return e;}
 }
 static void set(Object o,String n,Object v)throws Exception{Field f=Elm.class.getDeclaredField(n);f.setAccessible(true);f.set(o,v);}
 static OwnPid pid(String h,String c,String f){OwnPid x=new OwnPid();x.name=h+c;x.header=h;x.cmd=c;x.formula=f;x.unit="";x.min=0;x.max=100;x.on=true;x.id="";return x;}
 static boolean cut(Elm e,String h,String c){try{e.ask(h,c);return false;}catch(IOException x){return true;}}
 static boolean near(double a,double b){return Math.abs(a-b)<0.006;}
 public static void main(String[] a)throws Exception{
  SharedPreferences p=(SharedPreferences)mock(SharedPreferences.class);
  // las listas
  List<OwnPid> all=new ArrayList<>();int files=0;
  for(File f:new TreeSet<>(Arrays.asList(new File(a[0],"docs/datos-mazda-cx5").listFiles())))if(f.getName().endsWith(".csv")){files++;
   String t=Own.readText(new FileInputStream(f));OwnPid.Import r=OwnPid.torque(t,all);
   ok(f.getName()+": entra completa ("+r.ok.size()+") y cabe encendida",r.torque&&r.bad==0&&r.writes==0&&r.repeated==0&&r.ok.size()>0&&r.ok.size()<=Own.MAX_ON);all.addAll(r.ok);}
  ok("dos listas, 21 datos",files==2&&all.size()==21);
  boolean read=true;for(OwnPid x:all)read&=x.cmd.matches("22[0-9A-F]{4}")&&x.header.matches("7(20|26|60|E0|E1)");ok("todas son lecturas del servicio 22",read);
  Object[][] want={{"726224028","FF",100},{"72622402A","31 38",12.6},{"72622402B","1E 84 80",0},{"72622402B","1E 74 E0",-4},{"726224029","41",25},{"726224027","00 02",48},{"7E0221310","32 C8",90},{"7E0220415","00 C8",200},{"7E0220415","FF FF",-1},
   {"7E0220519","00 0A",40},{"7E1221E1C","04 D4",77.25},{"7E1221E12","46",70},{"7202261B1","20",32},{"72022DD01","00 C3 50",50000},{"720222A05","B4",2.4714},{"720222A0A","4B",25},{"760222B00","80",1},{"760222B00","7F",0}};
  for(Object[] w:want){double v=Double.NaN;for(OwnPid x:all)if((x.header+x.cmd).equals(w[0])){String[] h=((String)w[1]).split(" ");byte[] d=new byte[h.length];for(int i=0;i<d.length;i++)d[i]=(byte)Integer.parseInt(h[i],16);v=OwnPid.eval(x.formula,d);}
   ok(w[0]+" con «"+w[1]+"» da "+w[2],near(v,((Number)w[2]).doubleValue()));}
  for(String c:new String[]{"1003","2701","2E402A00","3101FF00","14FFFFFF","04","3E00","ATZ"})ok("no deja pedir "+c,OwnPid.refuse("726",c)!=null);
  // ida y vuelta
  Fake f=new Fake();f.car.put("72622402A","62 40 2A 31 38");f.car.put("7E1221E1C","62 1E 1C 04 D4");Elm e=f.elm();
  OwnPid.Reply r=e.ask("726","22402A");ok("la batería (726) contesta",r.data!=null&&near(OwnPid.eval("INT16(A:B)/1000",r.data),12.6));ok("y queda otra vez en el motor",f.home());
  r=e.ask("7E1","221E1C");ok("la caja (7E1) también",r.data!=null&&f.home());
  r=e.ask("760","222B00");ok("un módulo que no tiene el dato: sin número, y vuelve",r.data==null&&f.home());
  for(String c:new String[]{"ATSH7DF","ATCF7E8","ATCM7F8"}){f=new Fake();f.car.put("72622402A","62 40 2A 31 38");e=f.elm();f.dead.add(c);
   f.deaf=1;ok(c+" sin confirmar una vez: se repite y vuelve",!cut(e,"726","22402A")&&f.home());
   f.deaf=2;ok(c+" sin confirmar dos veces: se reconecta, no sigue a ciegas",cut(e,"726","22402A")&&e.ownDied);}
  f=new Fake();f.dead.add("ATSH7DF");f.deaf=2;e=f.elm();ok("con la caja se cuida igual",cut(e,"7E1","221E1C"));
  f=new Fake();f.noFilter=true;e=f.elm();r=e.ask("726","22402A");ok("escáner sin filtros: lo dice, sin cortar, y sigue en el motor",Elm.NO_FILTER.equals(r.why)&&f.home()&&!e.ownDied);
  f=new Fake();e=f.elm();r=e.ask("726","222000");ok("una respuesta larga llega entera y todo vuelve",r.data!=null&&r.data.length==7&&!r.cut&&f.home());
  f.dead.add("ATFCSM0");f.deaf=1;ok("ATFCSM0 sin confirmar una vez: se repite y vuelve",!cut(e,"726","222000")&&f.home());
  f.deaf=2;ok("ATFCSM0 sin confirmar dos veces: se reconecta",cut(e,"726","222000")&&e.ownDied);
  f=new Fake();f.noFlow=true;e=f.elm();r=e.ask("726","222000");ok("escáner sin control de flujo: la respuesta sale cortada, no se corta la conexión",r.cut&&f.home()&&!e.ownDied);
  Own.save(p,new ArrayList<>(Arrays.asList(pid("7E1","221E1C","A"))));Own.reset(p);
  f=new Fake();f.car.put("7E1221E1C","62 1E 1C 04 D4");e=f.elm();android.os.SystemClock.skip+=60000;Own.step(e,p,"x");Obd.Sensor s=Own.on(p)[0];ok("el dato llega a su lugar",s.value==4);
  f.car.clear();android.os.SystemClock.skip+=40000;Own.step(e,p,"x");ok("si deja de contestar 30 s, se borra",!s.has());
  for(int i=0;i<3;i++){f=new Fake();f.dead.add("ATSH7DF");f.deaf=2;e=f.elm();android.os.SystemClock.skip+=700000;try{Own.step(e,p,"x");}catch(IOException x){}}
  ok("tropiezos sueltos, cada 12 minutos, no los dejan en pausa",!Own.paused);android.os.SystemClock.skip+=700000;
  // si no confirma dos veces en total, se dejan en pausa
  Own.save(p,new ArrayList<>(Arrays.asList(pid("7E1","221E1C","A"))));Own.reset(p);int cuts=0;
  for(int i=0;i<4;i++){f=new Fake();f.dead.add("ATSH7DF");f.deaf=2;e=f.elm();android.os.SystemClock.skip+=60000;try{Own.step(e,p,"x");}catch(IOException x){cuts++;ok("no se confunde con un corte del escáner",e.ownStuck);}}
  ok("a la segunda quedan en pausa y el motor sigue",cuts==2&&Own.paused);
  Own.retry(p);ok("«volver a intentar» los despierta",!Own.paused);
  System.out.println(bad==0?"datos propios: todo bien":"datos propios: "+bad+" fallas");System.exit(bad==0?0:1);
 }
}
JAVA
javac -nowarn -cp "$json:$classes:$sdk" -d . *.java 2>&1 | grep -v '^Note' || true
java -Dfile.encoding=UTF-8 -Xmx192m -cp ".:$json:$classes:$sdk" com.stradaos.launcher.Datos "$root"
