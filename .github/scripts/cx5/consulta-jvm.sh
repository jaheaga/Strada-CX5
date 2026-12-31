#!/usr/bin/env bash
# Las consultas a mano del escáner (fallas y llantas) con el CarScan de verdad: una colgada no bloquea las siguientes, y una que esperaba
# no se le hace a otro carro. Después de assembleDebug. CLASES y SDK_JAR sirven para correrlo sin Gradle.
set -eu
root=$(cd "${1:-.}" && pwd)
classes=${CLASES:-$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes}
sdk=${SDK_JAR:-${ANDROID_HOME:-$HOME/android-sdk}/platforms/android-35/android.jar}
test -f "$sdk" && test -d "$classes" || { echo "Need API 35 and assembleDebug"; exit 1; }
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
cd "$tmp"
cat > SystemClock.java <<'JAVA'
package android.os;
public class SystemClock { public static volatile long now=1000000; public static long elapsedRealtime(){return now;} public static long uptimeMillis(){return now;} }
JAVA
cat > Consulta.java <<'JAVA'
package com.stradaos.launcher;
import android.content.Context;
import java.util.concurrent.CountDownLatch;
class CarProfile {static final int MODULES=16; static volatile boolean mazda=true; static boolean has(Context c,int w){return mazda;}}
class CarFaults {static volatile int asked; static volatile CountDownLatch hang; static void read(Context c,Elm e,CarScan j){asked++;CountDownLatch h=hang;if(h!=null)try{h.await();}catch(InterruptedException x){}j.result="fallas";}}
class MazdaTires {static volatile int asked; static void read(Elm e,CarScan j){asked++;j.result="llantas";}}
public class Consulta {
 static int bad;
 static void ok(String m,boolean b){System.out.println((b?"PASS ":"FAIL ")+m);if(!b)bad++;}
 static Thread loop(){Thread t=new Thread(){public void run(){try{CarScan.poll(null,null);}catch(java.io.IOException e){}}};t.setDaemon(true);t.start();return t;}
 public static void main(String[] a)throws Exception{
  CarScan j=CarScan.request(true);CarScan.poll(null,null);ok("a normal one answers",j.finished&&"llantas".equals(j.result));
  // se pidió con el CX-5 y, antes de hacerla, el escáner quedó en otro carro
  int before=MazdaTires.asked+CarFaults.asked;j=CarScan.request(false);CarProfile.mazda=false;CarScan.poll(null,null);
  ok("asked on the CX-5 and now on another car: nothing is sent",MazdaTires.asked+CarFaults.asked==before&&j.finished&&j.result==null);
  CarProfile.mazda=true;ok("and it does not block the next",CarScan.request(true)!=null);CarScan.poll(null,null);
  // una se cuelga y Obd reemplaza el hilo
  int asked=CarFaults.asked;CountDownLatch h=CarFaults.hang=new CountDownLatch(1);final CarScan stuck=CarScan.request(false);Thread old=loop();while(CarFaults.asked==asked)Thread.sleep(5);CarFaults.hang=null;
  ok("while it runs, no other",CarScan.request(true)==null);
  loop().join();                                       // el hilo nuevo da su primera vuelta
  CarScan next=CarScan.request(true);ok("the thread was replaced: the hung one no longer blocks",next!=null);
  h.countDown();old.join();
  ok("the hung one comes back late: it does not take the place of the new one",next!=null&&CarScan.request(true)==null&&!next.finished);
  CarScan.poll(null,null);ok("and the new one answers",next!=null&&"llantas".equals(next.result));
  System.out.println(bad==0?"consultas: todo bien":"consultas: "+bad+" fallas");System.exit(bad==0?0:1);
 }
}
JAVA
javac -nowarn -cp "$classes:$sdk" -d . *.java
java -cp ".:$classes:$sdk" com.stradaos.launcher.Consulta
