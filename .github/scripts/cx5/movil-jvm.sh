#!/usr/bin/env bash
# StradaMobile, lado de la pantalla: contra un celular de mentira que habla el protocolo v1, escrito aparte del código que se prueba.
# Después de assembleDebug; CLASES, SDK_JAR y JSON_JAR, para correrlo sin Gradle.
set -eu
root=$(cd "${1:-.}" && pwd)
classes=${CLASES:-$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes}
sdk=${SDK_JAR:-${ANDROID_HOME:-$HOME/android-sdk}/platforms/android-35/android.jar}
test -f "$sdk" && test -d "$classes" || { echo "Need API 35 and assembleDebug"; exit 1; }
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
json=${JSON_JAR:-$tmp/json.jar}   # org.json de verdad: el de android.jar no hace nada. Solo para la prueba
test -f "$json" || curl -sSL -o "$json" https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar
echo "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  $json" | sha256sum -c - >/dev/null
cd "$tmp"
cat > SystemClock.java <<'JAVA'
package android.os;
public class SystemClock { public static volatile long now=5000000; public static long elapsedRealtime(){return now;} }
JAVA
cat > Context.java <<'JAVA'
package android.content;
import java.util.*;
import java.util.concurrent.*;
public class Context {
 public final Map<String,Object> v=new ConcurrentHashMap<String,Object>();
 public SharedPreferences getSharedPreferences(String name,int mode){
  return (SharedPreferences)java.lang.reflect.Proxy.newProxyInstance(Context.class.getClassLoader(),new Class[]{SharedPreferences.class},(p,m,a)->{
   String n=m.getName();
   if(n.equals("contains"))return v.containsKey(a[0]);
   if(n.equals("edit")){final Object[] self=new Object[1];return self[0]=java.lang.reflect.Proxy.newProxyInstance(Context.class.getClassLoader(),new Class[]{SharedPreferences.Editor.class},(q,k,b)->{
     String o=k.getName();if(o.equals("remove"))v.remove(b[0]);else if(o.startsWith("put"))v.put((String)b[0],b[1]);else return o.equals("commit")?(Object)Boolean.TRUE:null;return self[0];});}
   if(n.startsWith("get"))return v.containsKey(a[0])?v.get(a[0]):a[1];
   throw new RuntimeException(n);});
 }
}
JAVA
cat > Check.java <<'JAVA'
package com.stradaos.launcher;
import android.content.Context;
import android.os.SystemClock;
import org.json.JSONObject;
import java.io.*;import java.net.*;import java.util.*;import java.util.concurrent.*;
import javax.crypto.*;import javax.crypto.spec.*;
class Guard {static void log(String s){System.out.println("  "+s);}}
public class Check {
 static int n;
 static void ok(String msg, boolean status){if(!status) throw new AssertionError(msg);System.out.println(++n+" PASS "+msg);}
 interface Ask {boolean yes() throws Exception;}
 static boolean soon(Ask a) throws Exception {for(int i=0;i<300;i++){if(a.yes())return true;Thread.sleep(20);}return false;}
 static byte[] hex(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(2*i,2*i+2),16);return b;}

 /** El celular, según PROTOCOLO.md y con las librerías de Java: no usa MovilCifra. */
 static class Phone {
  final ServerSocket s=new ServerSocket(0,50,InetAddress.getByName("127.0.0.1"));
  final Map<String,byte[]> keys=new ConcurrentHashMap<String,byte[]>();
  final BlockingQueue<JSONObject> heard=new LinkedBlockingQueue<JSONObject>();
  volatile String trick="",name="Celular de prueba",met; volatile Socket c; volatile int calls; OutputStream o; SecretKeySpec out; long sent;
  Phone() throws Exception {Thread t=new Thread(()->{while(true)try{final Socket x=s.accept();calls++;serve(x);x.close();}catch(Exception e){if(s.isClosed())return;}finally{met=null;}});t.setDaemon(true);t.start();}
  static byte[] mac(byte[] k,byte[]... d) throws Exception {Mac m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(k,"HmacSHA256"));for(byte[] x:d)m.update(x);return m.doFinal();}
  static byte[] gcm(int mode,SecretKeySpec k,long n,byte[] d) throws Exception {Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(mode,k,new GCMParameterSpec(128,java.nio.ByteBuffer.allocate(12).putInt(0).putLong(n).array()));return c.doFinal(d);}
  void frame(byte[] b) throws Exception {DataOutputStream d=new DataOutputStream(o);ByteArrayOutputStream x=new ByteArrayOutputStream();new DataOutputStream(x).writeInt(b.length);x.write(b);d.write(x.toByteArray());d.flush();}
  synchronized void say(String t,JSONObject d) throws Exception {frame(gcm(1,out,sent++,new JSONObject().put("t",t).put("n",sent).put("d",d).put("raro",true).toString().getBytes("UTF-8")));}
  void serve(Socket x) throws Exception {
   c=x;x.setSoTimeout(20000);DataInputStream in=new DataInputStream(x.getInputStream());o=x.getOutputStream();
   if(trick.equals("mudo")){Thread.sleep(300);return;}
   if(trick.equals("enorme")){new DataOutputStream(o).writeInt(2000000000);o.flush();Thread.sleep(300);return;}
   if(trick.equals("basura")){frame("{\"v\":".getBytes());Thread.sleep(300);return;}
   byte[] b=new byte[in.readInt()];in.readFully(b);JSONObject h=new JSONObject(new String(b,"UTF-8"));
   String id=h.getString("id");byte[] k=keys.get(id);if(k==null&&!trick.equals("impostor"))return;
   if(k==null)k=new byte[32];
   byte[] a=new byte[32];new java.security.SecureRandom().nextBytes(a);byte[] theirs=Base64.getUrlDecoder().decode(h.getString("azar"));
   frame(new JSONObject().put("v",trick.equals("v2")?2:1).put("id",id).put("azar",Base64.getUrlEncoder().withoutPadding().encodeToString(a)).toString().getBytes());
   byte[] salt=java.nio.ByteBuffer.allocate(64).put(a).put(theirs).array(),prk=mac(salt,k);
   out=new SecretKeySpec(mac(prk,"stradamobile v1 a>c".getBytes(),new byte[]{1}),"AES");SecretKeySpec inn=new SecretKeySpec(mac(prk,"stradamobile v1 c>a".getBytes(),new byte[]{1}),"AES");sent=0;long got=0;
   say("hola",new JSONObject().put("app","StradaMobile").put("version","0.1").put("nombre",name).put("funciones",new org.json.JSONArray().put("vivo")));met=id;
   while(true){byte[] f=new byte[in.readInt()];in.readFully(f);heard.add(new JSONObject(new String(gcm(2,inn,got++,f),"UTF-8")));}
  }
 }
 static class Ear implements MovilConexion.Oyente {
  final BlockingQueue<String> got=new LinkedBlockingQueue<String>();
  public String[] funciones(){return new String[]{"destino"};}
  public void mensaje(String id,String t,long n,JSONObject d){if(t.equals("revienta"))throw new RuntimeException("a propósito");got.add(id+" "+t+" "+n+" "+d.optString("texto"));}
  public void cambio(){}
 }
 public static void main(String[] args) throws Exception {
  ok("HKDF, RFC 5869 case 1",Arrays.equals(MovilCifra.hkdf(hex("0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b"),hex("000102030405060708090a0b0c"),hex("f0f1f2f3f4f5f6f7f8f9"),42),hex("3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865")));
  byte[] r=new byte[32];boolean same=true;for(int i=0;i<200;i++){new Random(i).nextBytes(r);String b=MovilCifra.b64(r);same&=b.equals(Base64.getUrlEncoder().withoutPadding().encodeToString(r))&&Arrays.equals(MovilCifra.unb64(b,32),r);}
  ok("base64url like Java's",same&&MovilCifra.unb64("ab!d",3)==null&&MovilCifra.unb64("abc",32)==null&&MovilCifra.unb64(null,32)==null);
  MovilCifra car=new MovilCifra(r,r,new byte[32],true),ph=new MovilCifra(r,r,new byte[32],false);byte[] m1=car.seal("uno".getBytes()),m2=car.seal("uno".getBytes());
  ok("same text, different frame",!Arrays.equals(m1,m2));
  boolean bad=false;try{ph.open(m2);}catch(Exception e){bad=true;}ok("a skipped frame does not open",bad);
  ph=new MovilCifra(r,r,new byte[32],false);ph.open(m1);bad=false;try{ph.open(m1);}catch(Exception e){bad=true;}ok("a repeated frame does not open",bad);
  ph=new MovilCifra(r,r,new byte[32],false);m1[2]^=1;bad=false;try{ph.open(m1);}catch(Exception e){bad=true;}ok("a changed frame does not open",bad);
  bad=false;try{new MovilCifra(r,r,new byte[32],true).open(m2);}catch(Exception e){bad=true;}ok("our own frame sent back does not open",bad);

  final Context c=new Context();final Phone p=new Phone();final Ear ear=new Ear();MovilConexion.oyente=ear;
  MovilConexion.Red red=new MovilConexion.Red(){public String puerta(){return "127.0.0.1";}public Socket enchufe(){return new Socket();}public int puerto(){return p.s.getLocalPort();}};
  MovilConexion.start(c,red,"1.5.0");Thread.sleep(300);ok("nothing runs without phones or QR",p.calls==0);
  MovilClaves.Phone o=MovilClaves.offer();String q=MovilClaves.link(o,"Strada Auto·1");
  ok("QR as in the protocol",q.matches("stradamobile://emparejar\\?v=1&id=[0-9a-f]{16}&k=[A-Za-z0-9_-]{43}&n=Strada%20Auto%C2%B71"));
  MovilConexion.start(c,red,"1.5.0");ok("a phone that did not read the QR gets nothing",soon(()->p.calls>=2)&&MovilClaves.all(c).isEmpty()&&p.heard.isEmpty());
  p.keys.put(o.id,new byte[32]);int k0=p.calls;ok("wrong key: not paired",soon(()->p.calls>=k0+2)&&MovilClaves.all(c).isEmpty());
  for(String t:new String[]{"mudo","enorme","basura","v2"}){p.trick=t;int k=p.calls;if(!soon(()->p.calls>=k+2)||!MovilClaves.all(c).isEmpty())throw new AssertionError(t);}
  p.trick="";ok("silent, huge, broken or v2 greetings: not paired and it keeps trying",true);
  p.name="Celular\u202E de\nprueba con un nombre larguísimo que no cabe en ninguna parte";p.keys.put(o.id,Base64.getUrlDecoder().decode(q.replaceAll(".*&k=([^&]*).*","$1")));
  ok("reads the QR: paired and connected",soon(()->o.id.equals(MovilConexion.connected()))&&MovilClaves.all(c).size()==1&&MovilClaves.all(c).get(0).name.equals("Celular  de prueba con un nombre larguís"));
  ok("the QR is spent",MovilClaves.offered()==null&&!MovilClaves.accept(c,o.id,"otro"));
  JSONObject hi=p.heard.poll(3,TimeUnit.SECONDS);ok("our hello",hi.getString("t").equals("hola")&&hi.getInt("n")==1&&hi.getJSONObject("d").getString("version").equals("1.5.0")&&hi.getJSONObject("d").getJSONArray("funciones").toString().equals("[\"destino\",\"vivo\"]"));
  p.say("inventado",new JSONObject());p.say("revienta",new JSONObject());p.say("destino",new JSONObject().put("texto","Sitio inventado").put("otro",1));
  ok("unknown types do not hurt, nor one that blows up",ear.got.poll(3,TimeUnit.SECONDS).startsWith(o.id+" inventado")&&ear.got.poll(3,TimeUnit.SECONDS).equals(o.id+" destino 4 Sitio inventado"));
  for(int i=0;i<200;i++)MovilConexion.send("viaje",new JSONObject().put("id",i),null);
  boolean order=true;for(int i=0;i<200;i++){JSONObject v=p.heard.poll(3,TimeUnit.SECONDS);order&=v.getInt("n")==i+2&&v.getJSONObject("d").getInt("id")==i;}ok("200 messages, whole and in order",order);
  final java.util.concurrent.atomic.AtomicInteger yes=new java.util.concurrent.atomic.AtomicInteger();MovilConexion.Done d1=()->yes.incrementAndGet();
  MovilConexion.send("viaje",new JSONObject(),d1);MovilConexion.send("viaje",new JSONObject(),d1);int a1=p.heard.poll(3,TimeUnit.SECONDS).getInt("n"),a2=p.heard.poll(3,TimeUnit.SECONDS).getInt("n");
  p.say("listo",new JSONObject().put("n",a1));p.say("listo",new JSONObject().put("n",a1));p.say("listo",new JSONObject());p.say("no",new JSONObject().put("n",a2));p.say("listo",new JSONObject().put("n",a2));p.say("destino",new JSONObject().put("texto","fin"));
  ok("only the confirmed one counts, and once",ear.got.poll(3,TimeUnit.SECONDS).endsWith("fin")&&yes.get()==1);
  p.c.close();ok("the line drops: it comes back alone",soon(()->MovilConexion.connected()==null)&&soon(()->{MovilConexion.start(c,red,"1.5.0");return o.id.equals(MovilConexion.connected())&&p.met!=null;}));
  p.frame(new byte[40]);ok("a damaged frame closes the line",soon(()->MovilConexion.connected()==null));
  ok("and it is still paired",MovilClaves.all(c).size()==1);

  ok("back again",soon(()->{MovilConexion.start(c,red,"1.5.0");return MovilConexion.connected()!=null;}));
  MovilClaves.Phone o2=MovilClaves.offer();MovilConexion.start(c,red,"1.5.0");
  ok("showing a QR lets go of the first phone",soon(()->MovilConexion.connected()==null));
  p.keys.remove(o.id);p.keys.put(o2.id,o2.key);p.name="Otro";ok("second phone paired",soon(()->o2.id.equals(MovilConexion.connected()))&&MovilClaves.all(c).size()==2);
  p.keys.remove(o2.id);p.keys.put(o.id,o.key);p.c.close();ok("whichever is there is the one found",soon(()->{MovilConexion.start(c,red,"1.5.0");return o.id.equals(MovilConexion.connected());}));
  MovilConexion.delete(c,o.id);ok("deleted: cut off at once and its key is gone",soon(()->MovilConexion.connected()==null)&&!c.v.toString().contains(MovilCifra.b64(o.key))&&MovilClaves.all(c).size()==1);
  int k1=p.calls;ear.got.clear();for(int i=0;i<3;i++){MovilConexion.start(c,red,"1.5.0");Thread.sleep(150);}ok("a deleted phone cannot come back",p.calls>k1&&MovilConexion.connected()==null&&MovilClaves.all(c).size()==1);
  p.trick="impostor";int k2=p.calls;ok("someone else on the hotspot, without the key, gets nowhere",soon(()->{MovilConexion.start(c,red,"1.5.0");return p.calls>k2+2;})&&MovilConexion.connected()==null&&ear.got.isEmpty());p.trick="";

  MovilClaves.Phone o3=MovilClaves.offer();SystemClock.now+=119000;ok("QR good for two minutes",MovilClaves.offered()!=null&&MovilClaves.offerLeft()==1000);
  SystemClock.now+=1000;ok("and not one more",MovilClaves.offered()==null&&!MovilClaves.accept(c,o3.id,"tarde"));
  MovilClaves.Phone o4=MovilClaves.offer(),o5=MovilClaves.offer();ok("a new QR cancels the old one",!MovilClaves.accept(c,o4.id,"x")&&MovilClaves.offered()==o5);
  MovilClaves.withdraw();MovilConexion.delete(c,o2.id);Thread.sleep(100);for(int i=0;i<3;i++){MovilConexion.start(c,red,"1.5.0");Thread.sleep(200);}
  int k3=p.calls;Thread.sleep(400);ok("no phones left: it stops looking",p.calls==k3&&Thread.getAllStackTraces().keySet().stream().noneMatch(t->t.getName().equals("stradamobile")));
  System.exit(0);
 }
}
JAVA
javac -cp "$classes:$json:$sdk" -d . *.java
java -cp ".:$classes:$json:$sdk" com.stradaos.launcher.Check && echo "móvil: todo bien"
