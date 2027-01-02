#!/usr/bin/env bash
# «Presté el carro»: el PIN, la espera, lo que sobrevive a un reinicio y las cuentas del recorrido.
# Después de assembleDebug. CLASES, SDK_JAR y JSON_JAR sirven para correrlo sin Gradle.
set -eu
root=$(cd "${1:-.}" && pwd)
classes=${CLASES:-$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes}
sdk=${SDK_JAR:-${ANDROID_HOME:-$HOME/android-sdk}/platforms/android-35/android.jar}
test -f "$sdk" && test -d "$classes" || { echo "Need API 35 and assembleDebug"; exit 1; }
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
json=${JSON_JAR:-$tmp/json.jar}
test -f "$json" || curl -sSL -o "$json" https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar
echo "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  $json" | sha256sum -c - >/dev/null
cd "$tmp"
cat > SystemClock.java <<'JAVA'
package android.os;
public class SystemClock { public static long now=5000000; public static long elapsedRealtime(){return now;} }
JAVA
cat > Context.java <<'JAVA'
package android.content;
import java.util.*;
public class Context { public final java.io.File dir=tmp();
 private static java.io.File tmp(){try{return java.nio.file.Files.createTempDirectory(new java.io.File(".").toPath(),"no_backup").toFile();}catch(java.io.IOException e){throw new RuntimeException(e);}}
 public java.io.File getNoBackupFilesDir(){return dir;}

 // un archivo de preferencias por nombre, como en Android; clear() se aplica antes que los put
 public Map<String,Map<String,Object>> files=new HashMap<String,Map<String,Object>>();
 /** Lo que de verdad quedó escrito. Lleno, no se escribe nada, pero la memoria sí cambia, como en Android. */
 public Map<String,Map<String,Object>> disk=new HashMap<String,Map<String,Object>>();public volatile boolean full;
 public void reboot(){files.clear();for(Map.Entry<String,Map<String,Object>> e:disk.entrySet())files.put(e.getKey(),new HashMap<String,Object>(e.getValue()));}
 public synchronized SharedPreferences getSharedPreferences(final String name,int mode){
  if(!files.containsKey(name))files.put(name,new HashMap<String,Object>());
  final Map<String,Object> v=files.get(name);
  return (SharedPreferences)java.lang.reflect.Proxy.newProxyInstance(Context.class.getClassLoader(),new Class[]{SharedPreferences.class},(p,m,a)->{
   String n=m.getName();
   if(n.equals("contains"))return v.containsKey(a[0]);
   if(n.equals("edit")){
    final boolean[] wipe={false};final Map<String,Object> put=new HashMap<String,Object>();final Set<String> gone=new HashSet<String>();final Object[] self=new Object[1];
    return self[0]=java.lang.reflect.Proxy.newProxyInstance(Context.class.getClassLoader(),new Class[]{SharedPreferences.Editor.class},(q,k,b)->{
     String o=k.getName();
     if(o.equals("clear"))wipe[0]=true;else if(o.equals("remove"))gone.add((String)b[0]);else if(o.startsWith("put"))put.put((String)b[0],b[1]);
     else{if(wipe[0])v.clear();for(String g:gone)v.remove(g);for(Map.Entry<String,Object> x:put.entrySet())if(x.getValue()==null)v.remove(x.getKey());else v.put(x.getKey(),x.getValue());if(!full)disk.put(name,new HashMap<String,Object>(v));return o.equals("commit")?(Object)!full:null;}
     return self[0];});}
   if(n.startsWith("get"))return v.containsKey(a[0])?v.get(a[0]):a[1];
   throw new RuntimeException(n);});
 }
}
JAVA
cat > Check.java <<'JAVA'
package com.stradaos.launcher;
import android.content.*;
import android.os.SystemClock;
class TemaProvider {static int told; static void lentChanged(Context c){told++;} static void meetingChanged(Context c){}}
class Guard {static void log(String s){throw new RuntimeException(s);}}
public class Check {
 static int n;
 /** Los celulares emparejados, escritos como los guarda MovilClaves y leídos otra vez. */
 static void phones(Context c,String... ids) throws Exception {StringBuilder s=new StringBuilder("[");for(String i:ids)s.append(s.length()>1?",":"").append("{\"id\":\"").append(i).append("\",\"n\":\"\",\"t\":1,\"k\":\"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA\"}");
  java.nio.file.Files.write(new java.io.File(c.getNoBackupFilesDir(),"movil.json").toPath(),s.append("]").toString().getBytes());java.lang.reflect.Field f=MovilClaves.class.getDeclaredField("phones");f.setAccessible(true);f.set(null,null);}
 /** La unidad se apagó hace «ago» ms y vuelve a encender. */
 static void cold(Context c, SharedPreferences main, long ago) throws Exception {
  for(Object[] f:new Object[][]{{"loaded",false},{"movedAt",Long.MIN_VALUE},{"m",0d},{"ms",0L},{"savedAt",0L},{"rodeAt",0L},{"rode",0L},{"rodeM",0d},{"split",false}}){java.lang.reflect.Field x=CarTrip.class.getDeclaredField((String)f[0]);x.setAccessible(true);x.set(null,f[1]);}
  main.edit().putLong("car_trip_at",System.currentTimeMillis()-ago).apply();SystemClock.now=50000;restart();Prestado.on(c);}
 static StackTraceElement at(String c,String m){return new StackTraceElement("com.stradaos.launcher."+c,m,"",1);}
 static void ok(String msg, boolean status){if(!status) throw new AssertionError(msg);System.out.println(++n+" PASS "+msg);}
 /** Como si Android cerrara la app: se pierde lo que estaba en memoria y se vuelve a leer del archivo. */
 static void restart() throws Exception {for(String f:new String[]{"p"}){java.lang.reflect.Field x=Prestado.class.getDeclaredField(f);x.setAccessible(true);x.set(null,null);}
  java.lang.reflect.Field o=Prestado.class.getDeclaredField("on");o.setAccessible(true);o.set(null,false);}
 public static void main(String[] a) throws Exception {
  Context c=new Context();SharedPreferences main=c.getSharedPreferences("launcher",0);
  main.edit().putString("user_name","Prueba").putString("car_tag","ABC").apply();
  ok("starts off",!Prestado.on(c)&&Prestado.takeSummary(c)==null);
  ok("bad PINs refused",!Prestado.start(c,"",null,false)&&!Prestado.start(c,"123",null,false)&&!Prestado.start(c,"123456789",null,false)&&!Prestado.start(c,null,null,false)&&!Prestado.start(c,"12a4",null,false)&&!Prestado.start(c,"١٢٣٤",null,false)&&!Prestado.on(c));
  ok("starts and tells",Prestado.start(c,"4071",null,false)&&Prestado.on(c)&&TemaProvider.told==1);
  ok("deletes nothing",main.getString("user_name","").equals("Prueba"));
  ok("the PIN is not written anywhere",!c.files.toString().contains("4071"));
  ok("nothing in the file that backups copy",c.files.get("launcher").size()==2);
  ok("starting again cannot change the PIN",!Prestado.start(c,"0000",null,false));
  restart();ok("survives a restart",Prestado.on(c));
  for(int i=0;i<4;i++)if(Prestado.tryPin(c,"000"+i)!=Prestado.WRONG)throw new AssertionError();
  ok("four wrong tries: no wait yet",Prestado.holdMs(c)==0);
  ok("the fifth makes it wait a minute",Prestado.tryPin(c,"9999")==Prestado.WRONG&&Prestado.holdMs(c)==60000);
  ok("while waiting not even the right PIN is looked at",Prestado.tryPin(c,"4071")==Prestado.HOLD&&Prestado.on(c));
  restart();SystemClock.now+=30000;ok("closing the app does not shorten it",Prestado.holdMs(c)==30000);
  restart();SystemClock.now=1000;ok("restarting the unit goes on from what was left, counting only since it is on",Prestado.holdMs(c)==29000);
  for(int i=0;i<20;i++){restart();SystemClock.now=0;Prestado.holdMs(c);}ok("restarting again and again does not shorten it",Prestado.holdMs(c)==29000&&Prestado.tryPin(c,"4071")==Prestado.HOLD);
  SystemClock.now+=29000;ok("after waiting, one more try and a longer wait",Prestado.holdMs(c)==0&&Prestado.tryPin(c,"1111")==Prestado.WRONG&&Prestado.holdMs(c)==120000);
  long max=0;for(int i=0;i<12;i++){SystemClock.now+=Prestado.holdMs(c);Prestado.tryPin(c,"2222");max=Math.max(max,Prestado.holdMs(c));}
  ok("never more than ten minutes",max==600000);
  CarTrip.reset(main);
  CarTrip.add(main,100);for(int i=0;i<60;i++){SystemClock.now+=10000;CarTrip.add(main,150);}
  SystemClock.now+=3600000;CarTrip.add(main,150);for(int i=0;i<30;i++){SystemClock.now+=10000;CarTrip.add(main,150);}
  SystemClock.now+=25000;CarTrip.add(main,1);restart();
  SystemClock.now+=600000;ok("the right PIN ends it",Prestado.tryPin(c,"4071")==Prestado.OK&&!Prestado.on(c)&&TemaProvider.told==2);
  Prestado.Summary s=Prestado.takeSummary(c);
  ok("summary: 2 trips, 13,8 km, 15 min",s.trips==2&&Math.abs(s.km-13.751f)<0.01&&s.ms/60000==15);
  ok("told only once",Prestado.takeSummary(c)==null);
  ok("the PIN is kept for next time, only its hash",Prestado.hasPin(c)&&!c.files.toString().contains("4071"));
  ok("lend again with the same PIN",Prestado.start(c,null,null,false)&&Prestado.tryPin(c,"4072")==Prestado.WRONG&&Prestado.tryPin(c,"4071")==Prestado.OK&&Prestado.takeSummary(c)!=null);
  ok("another PIN, eight digits",Prestado.start(c,"12345678",null,false)&&Prestado.tryPin(c,"4071")==Prestado.WRONG&&Prestado.tryPin(c,"1234567")==Prestado.WRONG&&Prestado.tryPin(c,"12345678")==Prestado.OK);
  CarTrip.add(main,500);ok("driving afterwards is not counted",!c.files.get("prestado").containsKey("m"));
  phones(c,"aa","bb");
  Prestado.start(c,"4071","aa",false);phones(c,"aa","bb","cc");
  ok("started on the screen: ends with a phone from before, not a newer one",Prestado.canEnd(c,"aa")&&Prestado.canEnd(c,"bb")&&!Prestado.canEnd(c,"cc")&&!Prestado.canEnd(c,"b")&&!Prestado.canEnd(c,"aa,bb")&&!Prestado.canEnd(c,""));
  ok("while lent no phone is removed",!MovilClaves.delete(c,"bb")&&MovilClaves.all(c).size()==3);
  MovilClaves.Phone o=MovilClaves.offer();ok("nor paired",!MovilClaves.accept(c,o.id,"x",new byte[32])&&MovilClaves.all(c).size()==3);
  restart();ok("and that survives a restart",Prestado.canEnd(c,"bb")&&!Prestado.canEnd(c,"cc"));
  Prestado.end(c);ok("the summary is only for the phone that was there",Prestado.summaryFor(c,"aa")!=null&&Prestado.summaryFor(c,"bb")==null&&Prestado.summaryFor(c,"cc")==null);
  Prestado.summaryTold(c,Prestado.summaryFor(c,"aa").number);ok("and it is told once",Prestado.summaryFor(c,"aa")==null);
  phones(c,"aa","bb");Prestado.start(c,null,null,false);Prestado.end(c);
  ok("with none connected, one from before",Prestado.summaryFor(c,"bb")!=null&&Prestado.summaryFor(c,"cc")==null);
  ok("removing works again",MovilClaves.delete(c,"bb")&&MovilClaves.all(c).size()==1);
  ok("asked by a phone: that one or the PIN",Prestado.start(c,null,"aa",true)&&Prestado.canEnd(c,"aa")&&!Prestado.canEnd(c,"cc")&&Prestado.tryPin(c,"4071")==Prestado.OK&&!Prestado.on(c));
  ok("whose phone: no by default",Prestado.start(c,null,null,false)&&!Prestado.guest(c));Prestado.end(c);
  ok("the borrower's phone: for this loan, also after a restart",Prestado.start(c,null,null,false,true)&&Prestado.guest(c));restart();ok("kept",Prestado.guest(c));Prestado.end(c);ok("over: back to no, and the next one starts with no",!Prestado.guest(c)&&Prestado.start(c,null,null,false)&&!Prestado.guest(c));Prestado.end(c);Prestado.takeSummary(c);
  Prestado.asked(c,"aa",true,"");ok("asked by a phone: whose it is stays at no",Prestado.on(c)&&!Prestado.guest(c));Prestado.end(c);Prestado.takeSummary(c);
  java.util.Set<Long> nums=new java.util.HashSet<Long>();boolean pos=Prestado.number(c)==0;for(int i=0;i<300;i++){Prestado.start(c,null,null,false);long x=Prestado.number(c);restart();pos&=x>0&&Prestado.number(c)==x&&Prestado.row(c)[2].equals(x);nums.add(x);Prestado.end(c);pos&=Prestado.number(c)==0;}Prestado.takeSummary(c);
  ok("300 loans, 300 numbers; the same one after a restart and 0 without a loan",pos&&nums.size()==300);
  MovilViajes.open(c);CarTrip.reset(main);CarTrip.add(main,1000);SystemClock.now+=20000;CarTrip.add(main,1000);boolean own=c.files.get("movil_viajes").containsKey("ahora");MovilViajes.cut();
  Prestado.start(c,null,null,false);for(int i=0;i<5;i++){SystemClock.now+=20000;CarTrip.add(main,1000);}ok("what the borrower drives is not kept as a trip; the owner's is",own&&!c.files.get("movil_viajes").containsKey("ahora")&&!c.files.get("movil_viajes").containsKey("cola"));Prestado.end(c);Prestado.takeSummary(c);
  Prestado.start(c,null,null,false);CarTrip.reset(main);SystemClock.now+=20000;CarTrip.add(main,1000);SystemClock.now+=20000;CarTrip.add(main,1000);
  cold(c,main,3600000);CarTrip.add(main,1000);SystemClock.now+=20000;CarTrip.add(main,1000);cold(c,main,600000);CarTrip.add(main,1000);SystemClock.now+=20000;CarTrip.add(main,10);Prestado.end(c);
  ok("off for an hour is another trip of the loan; off for ten minutes, the same",Prestado.takeSummary(c).trips==2);
  Prestado.start(c,null,null,false);c.files.get("prestado").remove("number");restart();long late=Prestado.number(c);restart();ok("a loan begun with an older version gets its number, and keeps it",Prestado.on(c)&&late>0&&Prestado.number(c)==late);Prestado.end(c);Prestado.takeSummary(c);
  java.util.Set<String> has=new java.util.HashSet<String>();for(java.lang.reflect.Method x:Main.class.getDeclaredMethods())has.add("Main."+x.getName());
  for(String l:new String[]{"OPEN"}){java.lang.reflect.Field f=PrestadoPuerta.class.getDeclaredField(l);f.setAccessible(true);for(String x:(String[])f.get(null))if(!has.contains(x))throw new AssertionError("ya no existe "+x);}ok("every window of the lists still exists",true);
  StackTraceElement d=at("Dlg","show"),t=at("TB","show");
  ok("the search opens; the photo, maintenance, app menus and a tap inside a window do not",PrestadoPuerta.opens(PrestadoPuerta.who(new StackTraceElement[]{d,t,at("Main","openNavSearch")}))
   &&!PrestadoPuerta.opens(PrestadoPuerta.who(new StackTraceElement[]{d,t,at("Main","photoMenu"),at("Main","openNavSearch")}))
   &&!PrestadoPuerta.opens("Main.taskMenu")&&!PrestadoPuerta.opens("Main.dockMenu")&&!PrestadoPuerta.opens("Main.openDrawer0")&&!PrestadoPuerta.opens("Main$12.onLongClick")&&!PrestadoPuerta.opens(""));
  for(String x:new String[]{"com.dofun.carsetting","com.dofun.market","com.tw.carapps","com.tw.twfileexplore","com.android.settings","com.syu.settings","com.sprd.engineermode","com.android.packageinstaller"})if(!PrestadoApps.byName(x))throw new AssertionError("se abre "+x);
  for(String x:new String[]{"com.waze","com.google.android.apps.maps","com.tw.radio","com.tw.music","com.tw.eq","com.navimods.radio","com.topwayllamadas.app","com.zjinnova.zlink"})if(PrestadoApps.byName(x))throw new AssertionError("no se abre "+x);ok("hidden by name: settings, stores and files of each brand; maps, radio and music are not",true);
  // sin espacio para escribir
  Prestado.start(c,null,null,false);c.full=true;Prestado.end(c);ok("ended with the storage full: it ends, and it is known that it was not written",!Prestado.on(c)&&Prestado.unsaved());
  c.full=false;Prestado.save();c.reboot();restart();ok("it is written as soon as it can be: after a restart it is still ended",!Prestado.on(c)&&!Prestado.unsaved()&&Prestado.takeSummary(c)!=null);
  c.full=true;boolean began=Prestado.start(c,"9999",null,false);c.full=false;c.getSharedPreferences("prestado",0).edit().putInt("x",1).commit();c.reboot();restart();ok("a loan that could not begin does not show up later, nor changes the PIN",!began&&!Prestado.on(c)&&Prestado.start(c,null,null,false)&&Prestado.tryPin(c,"9999")==Prestado.WRONG&&Prestado.tryPin(c,"4071")==Prestado.OK);Prestado.takeSummary(c);
  // la confirmación atrasada de otro préstamo
  phones(c,"aa");Prestado.start(c,null,"aa",false);Prestado.end(c);long first=Prestado.summaryFor(c,"aa").number;Prestado.start(c,null,"aa",false);Prestado.end(c);Prestado.summaryTold(c,first);
  ok("a late answer about one loan does not clear the summary of the next",Prestado.summaryFor(c,"aa")!=null);Prestado.summaryTold(c,Prestado.summaryFor(c,"aa").number);ok("its own does",Prestado.summaryFor(c,"aa")==null);
  // prestar en un hilo y emparejar o quitar en el otro
  final Context k=c;final long until=System.currentTimeMillis()+4000;phones(c,"aa");
  Thread lend=new Thread(){public void run(){while(System.currentTimeMillis()<until){Prestado.start(k,null,null,false);Prestado.end(k);}}},pair=new Thread(){public void run(){while(System.currentTimeMillis()<until){MovilClaves.delete(k,"zz");MovilClaves.accept(k,"zz","",new byte[32]);}}};
  lend.setDaemon(true);pair.setDaemon(true);lend.start();pair.start();lend.join(9000);pair.join(3000);ok("lending while a phone is being paired does not lock up",!lend.isAlive()&&!pair.isAlive());
  Prestado.start(c,null,null,false);Prestado.end(c);ok("no driving, zero trips",!Prestado.on(c)&&Prestado.takeSummary(c).trips==0);
 }
}
JAVA
javac -cp "$classes:$json:$sdk" -d . *.java
java -cp ".:$classes:$json:$sdk" com.stradaos.launcher.Check
echo "prestado: todo bien"
