#!/usr/bin/env bash
set -eu
root=$(cd "${1:-.}" && pwd)
classes=$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes
sdk=${ANDROID_HOME:-$HOME/android-sdk}/platforms/android-35/android.jar
test -f "$sdk" && test -d "$classes" || exit 1
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cd "$tmp"
if [ -n "${CX_JSON:-}" ]; then cp "$CX_JSON" json.jar; else
 curl -fsSL https://repo.maven.apache.org/maven2/com/vaadin/external/google/android-json/0.0.20131108.vaadin1/android-json-0.0.20131108.vaadin1.jar -o json.jar
fi
echo 'dfb7bae2f404cfe0b72b4d23944698cb716b7665171812a0a4d0f5926c0fac79  json.jar'|sha256sum -c -
cat > Context.java <<'JAVA'
package android.content;
public class Context {
 public SharedPreferences prefs;
 public java.io.File getFilesDir(){return new java.io.File(".");}
 public SharedPreferences getSharedPreferences(String name,int mode){return prefs;}
}
JAVA
cat > Base64.java <<'JAVA'
package android.util;
public class Base64 { public static byte[] decode(String s,int flags){return java.util.Base64.getDecoder().decode(s);} }
JAVA
cat > Restore.java <<'JAVA'
package com.stradaos.launcher;
import java.util.*;
import java.nio.file.*;
import android.content.*;
class Guard {static void log(String s){System.out.println("  log: "+s);}}
public class Restore {
 static Map<String,Object> store=new HashMap<>();
 static Object mock(Class<?> type){
  Map<String,Object> changes=new HashMap<>();
  return java.lang.reflect.Proxy.newProxyInstance(Restore.class.getClassLoader(),new Class[]{type},(proxy,m,args)->{
   String a=m.getName();
   if(a.equals("edit"))return mock(SharedPreferences.Editor.class);
   if(a.equals("getAll"))return new HashMap<>(store);
   if(a.startsWith("get"))return store.getOrDefault(args[0],args[1]);
   if(a.startsWith("put"))changes.put((String)args[0],args[1]);
   if(a.equals("remove"))changes.put((String)args[0],null);
   if(a.equals("commit")){changes.forEach((k,v)->{if(v==null)store.remove(k);else store.put(k,v);});if(rejectCommit){rejectCommit=false;return false;}return true;}
   return proxy;
  });
 }
 static boolean rejectCommit;
 static int failed;
 static void check(String name,String body,boolean valid){
  Context c=new Context();c.prefs=(SharedPreferences)mock(SharedPreferences.class);
  store.clear();store.put("lang","es");store.put("backup_auto",true);
  String msg=Backup.apply(c,"{\"app\":\"StradaOS\",\"format\":1,"+body+"}");
  boolean ok=valid ? msg==null&&"en".equals(store.get("lang")) : msg!=null&&"es".equals(store.get("lang"))&&store.size()==2;
  if(!ok)failed++;
  System.out.println((ok?"PASS ":"FAIL ")+name+" => "+msg+" "+store);
 }
 public static void main(String[] args)throws Exception{
  String good="\"prefs\":{\"lang\":{\"t\":\"s\",\"v\":\"en\"}}";
  check("valid restore",good,true);
  check("wrong language type","\"prefs\":{\"lang\":{\"t\":\"b\",\"v\":true}}",false);
  check("missing preference object","\"prefs\":{\"x\":1}",false);
  check("unknown tag","\"prefs\":{\"x\":{\"t\":\"unknown\"}}",false);
  check("invalid photo encoding",good+",\"photo\":\"***\"",false);
  check("wrong map heading type","\"prefs\":{\"map_heading\":{\"t\":\"s\",\"v\":\"yes\"}}",false);
  Files.createDirectory(Paths.get("car_custom.png"));
  check("photo write fails",good+",\"photo\":\"YWJj\"",false);
  Path old=Paths.get("iconos","old.png");Files.createDirectories(old.getParent());Files.writeString(old,"keep");
  check("icon write fails",good+",\"icons\":{\""+"a".repeat(260)+".png\":\"YWJj\"}",false);
  if(!Files.exists(old))throw new AssertionError("lost icon on failed staging");
  Files.delete(Paths.get("car_custom.png"));
  Path photo=Paths.get("car_custom.png");
  Files.writeString(photo,"original");
  String assets=good+",\"icons\":{\"new.png\":\"YWJj\"},\"photo\":\"YWJj\"";
  rejectCommit=true;
  check("commit failure",assets,false);
  if(!Files.exists(old)||!Files.readString(photo).equals("original")||Files.exists(Paths.get("iconos/new.png")))throw new AssertionError("rollback failure");
  check("valid asset swap",assets,true);
  if(Files.exists(old)||!Files.readString(photo).equals("abc")||!Files.readString(Paths.get("iconos/new.png")).equals("abc"))throw new AssertionError("asset swap failure");
  check("nonfinite float","\"prefs\":{\"x\":{\"t\":\"f\",\"v\":\"NaN\"}}",false);
  check("old format without images",good,true);
  if(!Files.exists(Paths.get("iconos/new.png")))throw new AssertionError("legacy restore removed icon");
  if(Files.list(Paths.get(".")).anyMatch(path->path.getFileName().toString().startsWith(".restore-")))throw new AssertionError("stale staging directory");
  if(failed>0)throw new AssertionError(failed+" restore checks failed");
 }
}
JAVA
javac -cp "$classes:json.jar:$sdk" -d . *.java
java -cp ".:$classes:json.jar:$sdk" com.stradaos.launcher.Restore
