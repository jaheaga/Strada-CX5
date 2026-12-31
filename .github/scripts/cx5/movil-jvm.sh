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
 public final java.io.File dir=tmp();
 private static java.io.File tmp(){try{return java.nio.file.Files.createTempDirectory(new java.io.File(".").toPath(),"no_backup").toFile();}catch(java.io.IOException e){throw new RuntimeException(e);}}
 public java.io.File getNoBackupFilesDir(){return dir;}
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
class Guard {static volatile String last="";static void log(String s){last=s;System.out.println("  "+s.substring(0,Math.min(200,s.length())));}}
public class Check {
 static int n;static Phone fono;static volatile Socket cable;static volatile Runnable before;   // lo que pasa justo entre escoger a quién llamar y llamarlo
 static void ok(String msg, boolean status){if(!status){new AssertionError(msg).printStackTrace();for(Map.Entry<Thread,StackTraceElement[]> t:Thread.getAllStackTraces().entrySet())if(!t.getKey().getName().matches("Reference Handler|Finalizer|Signal Dispatcher|Common-Cleaner|Notification Thread|main")){System.err.println("  hilo "+t.getKey().getName());for(StackTraceElement x:t.getValue())System.err.println("    "+x);}if(fono!=null)System.err.println("  llamadas "+fono.calls+", truco «"+fono.trick+"», últimos saludos "+fono.greetings.subList(Math.max(0,fono.greetings.size()-12),fono.greetings.size()));System.exit(1);}System.out.println(++n+" PASS "+msg);}
 static String disk(Context c) throws IOException {StringBuilder s=new StringBuilder();for(File f:c.dir.listFiles())s.append(new String(java.nio.file.Files.readAllBytes(f.toPath()),"UTF-8"));return s.toString();}
 /** Como si la app se abriera otra vez: lo que estaba en memoria se vuelve a leer. */
 static void reread() throws Exception {java.lang.reflect.Field f=MovilClaves.class.getDeclaredField("phones");f.setAccessible(true);f.set(null,null);}
 static void quiet(int ms){try{java.lang.reflect.Field f=MovilConexion.class.getDeclaredField("quiet");f.setAccessible(true);f.set(null,ms);}catch(ReflectiveOperationException e){System.out.println("  sin quiet");}}
 interface Ask {boolean yes() throws Exception;}
 static boolean soon(Ask a) throws Exception {for(int i=0;i<900;i++){if(a.yes())return true;Thread.sleep(20);}return false;}
 static byte[] hex(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(2*i,2*i+2),16);return b;}

 /** El celular, según PROTOCOLO.md y con las librerías de Java: no usa MovilCifra. */
 static class Phone {
  final ServerSocket s=new ServerSocket(0,50,InetAddress.getByName("127.0.0.1"));
  final Map<String,byte[]> keys=new ConcurrentHashMap<String,byte[]>(),saved=new ConcurrentHashMap<String,byte[]>();volatile int renewed;
  final BlockingQueue<JSONObject> heard=new LinkedBlockingQueue<JSONObject>();
  volatile String trick="",name="Celular de prueba",met; volatile Socket c; volatile int calls,photo;volatile boolean slow;final List<String> greetings=new CopyOnWriteArrayList<String>(); OutputStream o; SecretKeySpec out; long sent;
  Phone() throws Exception {Thread t=new Thread(()->{while(true)try{final Socket x=s.accept();calls++;serve(x);x.close();}catch(Exception e){if(s.isClosed())return;}finally{met=null;}});t.setDaemon(true);t.start();}
  static byte[] mac(byte[] k,byte[]... d) throws Exception {Mac m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(k,"HmacSHA256"));for(byte[] x:d)m.update(x);return m.doFinal();}
  static byte[] gcm(int mode,SecretKeySpec k,long n,byte[] d) throws Exception {Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(mode,k,new GCMParameterSpec(128,java.nio.ByteBuffer.allocate(12).putInt(0).putLong(n).array()));return c.doFinal(d);}
  void frame(byte[] b) throws Exception {DataOutputStream d=new DataOutputStream(o);ByteArrayOutputStream x=new ByteArrayOutputStream();new DataOutputStream(x).writeInt(b.length);x.write(b);d.write(x.toByteArray());d.flush();}
  synchronized void say(String t,JSONObject d) throws Exception {frame(gcm(1,out,sent++,new JSONObject().put("t",t).put("n",sent).put("d",d).put("raro",true).toString().getBytes("UTF-8")));}
  void serve(Socket x) throws Exception {
   final String trick=this.trick;                                             // una sola vez: si la prueba lo cambia a mitad del saludo, emparejaría de verdad
   c=x;x.setSoTimeout(20000);DataInputStream in=new DataInputStream(x.getInputStream());o=x.getOutputStream();
   if(trick.equals("mudo")){Thread.sleep(300);return;}
   if(trick.equals("enorme")){new DataOutputStream(o).writeInt(2000000000);o.flush();Thread.sleep(300);return;}
   if(trick.equals("basura")){frame("{\"v\":".getBytes());Thread.sleep(300);return;}
   byte[] b=new byte[in.readInt()];in.readFully(b);JSONObject h=new JSONObject(new String(b,"UTF-8"));
   String id=h.getString("id");boolean ec=h.has("ec");byte[] k=(ec?keys:saved).get(id);greetings.add((ec?"ec ":"guardada ")+id);
   if(trick.equals("cuelga-una")){this.trick="";return;}
   if(trick.equals("foto")){if(ec)photo++;k=keys.get(id);}                      // el de la foto: tiene la clave del QR, no la guardada
   if(k==null&&!trick.equals("impostor"))return;
   if(k==null)k=new byte[32];
   if(trick.equals("lento")){slow=true;Thread.sleep(1500);}
   byte[] a=new byte[32];new java.security.SecureRandom().nextBytes(a);byte[] theirs=Base64.getUrlDecoder().decode(h.getString("azar"));
   JSONObject g=new JSONObject().put("v",trick.equals("v2")?2:1).put("id",id).put("azar",Base64.getUrlEncoder().withoutPadding().encodeToString(a));
   if(ec){java.security.KeyPairGenerator kg=java.security.KeyPairGenerator.getInstance("EC");kg.initialize(new java.security.spec.ECGenParameterSpec(trick.equals("otra-curva")?"secp384r1":"secp256r1"));java.security.KeyPair mine=kg.generateKeyPair();
    byte[] pub=mine.getPublic().getEncoded();if(trick.equals("fuera"))pub[90]^=1;if(trick.equals("cero"))Arrays.fill(pub,27,91,(byte)0);
    if(!trick.equals("sin-ec"))g.put("ec",Base64.getUrlEncoder().withoutPadding().encodeToString(pub));
    if(!trick.equals("otra-curva")){KeyAgreement ka=KeyAgreement.getInstance("ECDH");ka.init(mine.getPrivate());ka.doPhase(java.security.KeyFactory.getInstance("EC").generatePublic(new java.security.spec.X509EncodedKeySpec(Base64.getUrlDecoder().decode(h.getString("ec")))),true);
     k=java.nio.ByteBuffer.allocate(64).put(k).put(ka.generateSecret()).array();}}
   frame(g.toString().getBytes());
   byte[] salt=java.nio.ByteBuffer.allocate(64).put(theirs).put(a).array(),prk=mac(salt,k);
   out=new SecretKeySpec(mac(prk,"stradamobile v1 c>a".getBytes(),new byte[]{1}),"AES");SecretKeySpec inn=new SecretKeySpec(mac(prk,"stradamobile v1 a>c".getBytes(),new byte[]{1}),"AES");sent=0;long got=0;byte[] keep=mac(prk,"stradamobile v1 guardada".getBytes(),new byte[]{1});
   if(trick.equals("aquí-no-guarda")){byte[] f=new byte[in.readInt()];in.readFully(f);gcm(2,inn,0,f);saved.put(id,keep);renewed++;return;}   // guarda y se corta antes de que le llegue su «hola»
   say("hola",new JSONObject().put("app","StradaMobile").put("version","0.1").put("nombre",name).put("funciones",trick.equals("sin-decir-vivo")?new org.json.JSONArray():new org.json.JSONArray().put("vivo")));
   if(trick.equals("allá-no-guarda")){Thread.sleep(200);return;}                // se corta antes de abrir nuestro «hola»
   met=id;
   while(true){byte[] f=new byte[in.readInt()];in.readFully(f);JSONObject m=new JSONObject(new String(gcm(2,inn,got++,f),"UTF-8"));if(got==1&&ec){saved.put(id,keep);renewed++;}heard.add(m);
    if(ec&&got==2&&trick.startsWith("sin-mi-vivo")){this.trick=trick.substring(11);keys.remove(id);return;}}   // guardó, oyó nuestro «vivo», gastó el QR y se cortó antes de mandar el suyo
  }
 }
 static class Ear implements MovilConexion.Oyente {
  final BlockingQueue<String> got=new LinkedBlockingQueue<String>();
  public String[] funciones(){return new String[]{"destino"};}
  public void mensaje(String id,String t,long n,JSONObject d){if(t.startsWith("revienta"))throw new RuntimeException("a propósito");got.add(id+" "+t+" "+n+" "+d.optString("texto"));}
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

  final Context c=new Context();final Phone p=fono=new Phone();final Ear ear=new Ear();MovilConexion.oyente=ear;
  MovilConexion.Red red=new MovilConexion.Red(){public String puerta(){return "127.0.0.1";}public Socket enchufe(){Runnable r=before;before=null;if(r!=null)r.run();Socket s=cable;cable=null;return s!=null?s:new Socket();}public int puerto(){return p.s.getLocalPort();}};
  MovilConexion.start(c,red,"1.5.0");Thread.sleep(300);ok("nothing runs without phones or QR",p.calls==0);
  MovilClaves.Phone o=MovilClaves.offer();String q=MovilClaves.link(o,"Strada Auto·1");
  ok("QR as in the protocol",q.matches("stradamobile://emparejar\\?v=1&id=[0-9a-f]{16}&k=[A-Za-z0-9_-]{43}&n=Strada%20Auto%C2%B71"));
  MovilConexion.start(c,red,"1.5.0");ok("a phone that did not read the QR gets nothing",soon(()->p.calls>=2)&&MovilClaves.all(c).isEmpty()&&p.heard.isEmpty());
  p.keys.put(o.id,new byte[32]);int k0=p.calls;ok("wrong key: not paired",soon(()->p.calls>=k0+2)&&MovilClaves.all(c).isEmpty());
  for(String t:new String[]{"mudo","enorme","basura","v2","sin-ec","fuera","otra-curva","cero"}){p.trick=t;int k=p.calls;if(!soon(()->p.calls>=k+2)||!MovilClaves.all(c).isEmpty())throw new AssertionError(t);}
  p.keys.put(o.id,Base64.getUrlDecoder().decode(q.replaceAll(".*&k=([^&]*).*","$1")));for(String t:new String[]{"sin-ec","fuera","otra-curva","cero"}){p.trick=t;int k=p.calls;if(!soon(()->p.calls>=k+2)||!MovilClaves.all(c).isEmpty())throw new AssertionError(t+" con la clave buena");if(MovilConexion.outdated!=t.equals("sin-ec"))throw new AssertionError("aviso de actualizar, con "+t);}
  p.trick="mudo";MovilConexion.knocked=false;int kn=p.calls;final long t0=System.nanoTime();boolean kk=soon(()->MovilConexion.knocked&&p.calls>=kn+5);double secs=(System.nanoTime()-t0)/1e9;String how=(p.calls-kn)+" tries in "+Math.round(secs*10)/10.0+" s, notice "+MovilConexion.knocked;
  ok("closed before any greeting: it says to look at the phone, and tries again every second and a half ("+how+")",kk&&secs<25);
  long w1=5000,far=5000;for(int i=0;i<9;i++){w1=MovilConexion.after(w1,true);far=MovilConexion.after(far,false);}ok("afterwards, 10 s at most with a phone there; 60 with nobody",w1==10000&&far==60000);
  p.keys.put(o.id,new byte[32]);p.trick="";ok("silent, huge, broken or v2 greetings, or an «ec» missing, off the curve, zero or of another curve: not paired, it keeps trying, and only the missing one says «update the app»",true);
  p.name="Celular\u202E de\nprueba con un nombre larguísimo que no cabe en ninguna parte";p.keys.put(o.id,Base64.getUrlDecoder().decode(q.replaceAll(".*&k=([^&]*).*","$1")));
  ok("reads the QR: paired and connected",soon(()->o.id.equals(MovilConexion.connected()))&&MovilClaves.all(c).size()==1&&MovilClaves.all(c).get(0).name.equals("Celular  de prueba con un nombre larguís"));
  ok("once it greets, that notice goes away",!MovilConexion.knocked);
  ok("the key of the QR is not the one kept, and both kept the same",!disk(c).contains(MovilCifra.b64(o.key))&&soon(()->p.saved.containsKey(o.id))&&Arrays.equals(p.saved.get(o.id),MovilClaves.all(c).get(0).key));
  ok("the keys are only in the folder Android never copies, nothing in the preferences",c.v.isEmpty()&&disk(c).contains(MovilCifra.b64(p.saved.get(o.id)))&&c.dir.list().length==1);
  reread();ok("read again from the disk: the same phone and the same key",MovilClaves.all(c).size()==1&&Arrays.equals(p.saved.get(o.id),MovilClaves.all(c).get(0).key));
  Context old=new Context(){public File getNoBackupFilesDir(){throw new NoSuchMethodError();}};ok("before Android 5: an empty list, and it does not crash",MovilClaves.all(old).isEmpty()&&!MovilClaves.has(old,o.id));reread();
  ok("until the phone speaks again the QR could be repeated",MovilClaves.offered()==o);p.say("vivo",new JSONObject());
  ok("it spoke: the QR is spent",soon(()->MovilClaves.offered()==null)&&!MovilClaves.accept(c,o.id,"otro",new byte[32]));
  JSONObject hi=p.heard.poll(3,TimeUnit.SECONDS);ok("our hello",hi.getString("t").equals("hola")&&hi.getInt("n")==1&&hi.getJSONObject("d").getString("version").equals("1.5.0")&&hi.getJSONObject("d").getJSONArray("funciones").toString().equals("[\"destino\",\"vivo\"]"));
  ok("and at once a «vivo»: here it is kept",p.heard.poll(3,TimeUnit.SECONDS).getString("t").equals("vivo"));
  p.say("inventado",new JSONObject());p.say("revienta",new JSONObject());p.say("destino",new JSONObject().put("texto","Sitio inventado").put("otro",1));
  ok("unknown types do not hurt, nor one that blows up",ear.got.poll(3,TimeUnit.SECONDS).startsWith(o.id+" inventado")&&ear.got.poll(3,TimeUnit.SECONDS).equals(o.id+" destino 5 Sitio inventado"));
  for(int i=0;i<200;i++)MovilConexion.send("viaje",new JSONObject().put("id",i),null);
  boolean order=true;for(int i=0;i<200;i++){JSONObject v=p.heard.poll(3,TimeUnit.SECONDS);order&=v.getInt("n")==i+3&&v.getJSONObject("d").getInt("id")==i;}ok("200 messages, whole and in order",order);
  final java.util.concurrent.atomic.AtomicInteger yes=new java.util.concurrent.atomic.AtomicInteger();MovilConexion.Done d1=()->yes.incrementAndGet();
  MovilConexion.send("viaje",new JSONObject(),d1);MovilConexion.send("viaje",new JSONObject(),d1);int a1=p.heard.poll(3,TimeUnit.SECONDS).getInt("n"),a2=p.heard.poll(3,TimeUnit.SECONDS).getInt("n");
  p.say("listo",new JSONObject().put("n",a1));p.say("listo",new JSONObject().put("n",a1));p.say("listo",new JSONObject());p.say("no",new JSONObject().put("n",a2));p.say("listo",new JSONObject().put("n",a2));p.say("destino",new JSONObject().put("texto","fin"));
  ok("only the confirmed one counts, and once",ear.got.poll(3,TimeUnit.SECONDS).endsWith("fin")&&yes.get()==1);
  p.c.close();ok("the line drops: it comes back alone",soon(()->MovilConexion.connected()==null)&&soon(()->{MovilConexion.start(c,red,"1.5.0");return o.id.equals(MovilConexion.connected())&&p.met!=null;}));
  java.lang.reflect.Field mf=MovilConexion.class.getDeclaredField("MAIL");mf.setAccessible(true);final CountDownLatch stuck=new CountDownLatch(1);((ExecutorService)mf.get(null)).execute(()->{try{stuck.await();}catch(InterruptedException e){}});
  MovilConexion.send("viaje",new JSONObject().put("id","viejo"),null);p.trick="lento";p.slow=false;p.c.close();soon(()->MovilConexion.connected()==null);final int cv=p.calls;MovilConexion.start(c,red,"1.5.0");soon(()->p.slow);Thread.sleep(300);p.heard.clear();stuck.countDown();
  ok("what was left from the session before does not get into the greeting of the next one",soon(()->o.id.equals(MovilConexion.connected())&&p.met!=null)&&p.calls==cv+1&&p.heard.poll(3,TimeUnit.SECONDS).getString("t").equals("hola"));p.trick="";
  final CountDownLatch stuck2=new CountDownLatch(1);((ExecutorService)mf.get(null)).execute(()->{try{stuck2.await();}catch(InterruptedException e){}});
  MovilConexion.send("viaje",new JSONObject().put("id","de antes"),null);p.c.close();soon(()->MovilConexion.connected()==null);soon(()->{MovilConexion.start(c,red,"1.5.0");return o.id.equals(MovilConexion.connected())&&p.met!=null;});p.heard.poll(3,TimeUnit.SECONDS);stuck2.countDown();
  ok("nor into the next session with the same phone",p.heard.poll(700,TimeUnit.MILLISECONDS)==null&&MovilConexion.connected()!=null);
  StringBuilder big=new StringBuilder("revienta\n");for(int i=0;i<5000;i++)big.append('x');Guard.last="";p.say(big.toString(),new JSONObject());
  ok("a type made up by the phone is written short and on one line",soon(()->Guard.last.length()>0)&&Guard.last.length()<150&&!Guard.last.contains("\n"));
  p.frame(new byte[40]);ok("a damaged frame closes the line",soon(()->MovilConexion.connected()==null));
  ok("and it is still paired",MovilClaves.all(c).size()==1);

  ok("back again",soon(()->{MovilConexion.start(c,red,"1.5.0");return MovilConexion.connected()!=null;}));
  final MovilClaves.Phone[] ju=new MovilClaves.Phone[1];before=()->{ju[0]=MovilClaves.offer();MovilConexion.start(c,red,"1.5.0");};p.greetings.clear();p.c.close();soon(()->MovilConexion.connected()==null);MovilConexion.start(c,red,"1.5.0");
  ok("a QR shown just as it was calling the phone from before: it looks for the new one",soon(()->ju[0]!=null&&p.greetings.contains("ec "+ju[0].id))&&MovilConexion.connected()==null);MovilClaves.withdraw();
  before=()->{MovilConexion.delete(c,o.id);};final byte[] so=p.saved.get(o.id);final File kf0=new File(c.dir,"movil.json");final byte[] kb=java.nio.file.Files.readAllBytes(kf0.toPath());soon(()->{MovilConexion.start(c,red,"1.5.0");return before==null;});Thread.sleep(500);
  ok("removed just as it was calling: it does not stay connected",MovilConexion.connected()==null&&p.met==null);java.nio.file.Files.write(kf0.toPath(),kb);reread();
  ok("and back",soon(()->{MovilConexion.start(c,red,"1.5.0");return o.id.equals(MovilConexion.connected())&&p.met!=null;}));
  // hang() cierra desde otro hilo justo cuando connect() ya vio que estaba abierto: Java lo da por cerrado y la conexión queda abierta y muda
  final int[] shut={0};p.c.close();soon(()->MovilConexion.connected()==null);final Socket[] mine=new Socket[1];
  cable=mine[0]=new Socket(){boolean in;public void connect(SocketAddress a,int ms) throws IOException {in=true;super.connect(a,ms);}public boolean isClosed(){boolean r=super.isClosed();if(in&&shut[0]++==0)try{close();}catch(IOException e){}return r;}};
  boolean cut=soon(()->{MovilConexion.start(c,red,"1.5.0");return shut[0]>0;})&&mine[0].isClosed();long tq=System.nanoTime();boolean again=soon(()->{MovilConexion.start(c,red,"1.5.0");return o.id.equals(MovilConexion.connected())&&p.met!=null;});tq=(System.nanoTime()-tq)/1000000;
  ok("let go right while calling: no mute connection is left open ("+tq+" ms to come back)",cut&&again&&tq<3000);
  p.name="Otro";p.trick="allá-no-guarda";                                     // antes del QR: lo escoge al recibir la conexión, y al revés podría emparejar de verdad
  MovilClaves.Phone o2=MovilClaves.offer();MovilConexion.start(c,red,"1.5.0");
  ok("showing a QR lets go of the first phone",soon(()->MovilConexion.connected()==null));
  final byte[] s1=p.saved.remove(o.id);p.keys.put(o2.id,o2.key);
  ok("cut before the phone keeps it: here it is kept, there it is not",soon(()->MovilClaves.has(c,o2.id))&&!p.saved.containsKey(o2.id));final byte[] first=MovilClaves.all(c).get(0).key;p.trick="";
  ok("the greeting is repeated within the two minutes and the last one counts",soon(()->o2.id.equals(MovilConexion.connected())&&p.saved.containsKey(o2.id))&&MovilClaves.all(c).size()==2&&!Arrays.equals(first,p.saved.get(o2.id))&&Arrays.equals(p.saved.get(o2.id),MovilClaves.all(c).get(0).key));
  p.say("vivo",new JSONObject());soon(()->MovilClaves.offered()==null);
  p.trick="foto";p.saved.clear();int fotos=p.photo;p.c.close();int kf=p.calls;ok("a photo of the QR used later gets nothing, and is never offered «ec»",soon(()->{MovilConexion.start(c,red,"1.5.0");return p.calls>=kf+4;})&&MovilConexion.connected()==null&&p.photo==fotos&&MovilClaves.all(c).size()==2);p.trick="";p.saved.put(o2.id,MovilClaves.all(c).get(0).key);
  ok("the real one still comes back",soon(()->{MovilConexion.start(c,red,"1.5.0");return o2.id.equals(MovilConexion.connected());}));
  p.saved.remove(o2.id);p.saved.put(o.id,s1);p.c.close();ok("whichever is there is the one found",soon(()->{MovilConexion.start(c,red,"1.5.0");return o.id.equals(MovilConexion.connected());}));
  File block=new File(c.dir,"movil.json.nuevo");block.mkdir();new File(block,"x").createNewFile();boolean took=MovilConexion.delete(c,o.id);
  ok("removed with the storage full: it says no, it is cut off and it stays on the list to try again",!took&&soon(()->MovilConexion.connected()==null)&&!MovilClaves.has(c,o.id)&&MovilClaves.all(c).size()==2);
  int tried=p.calls;for(int i=0;i<3;i++){MovilConexion.start(c,red,"1.5.0");Thread.sleep(150);}ok("and it cannot come back",p.calls>tried&&MovilConexion.connected()==null);new File(block,"x").delete();block.delete();MovilClaves.retry(c);reread();ok("with room again it is removed for good",MovilClaves.all(c).size()==1&&!disk(c).contains(MovilCifra.b64(s1)));
  MovilConexion.delete(c,o.id);ok("deleted: cut off at once and its key is gone",soon(()->MovilConexion.connected()==null)&&!disk(c).contains(MovilCifra.b64(s1))&&MovilClaves.all(c).size()==1);
  int k1=p.calls;ear.got.clear();for(int i=0;i<3;i++){MovilConexion.start(c,red,"1.5.0");Thread.sleep(150);}ok("a deleted phone cannot come back",p.calls>k1&&MovilConexion.connected()==null&&MovilClaves.all(c).size()==1);
  p.trick="impostor";int k2=p.calls;ok("someone else on the hotspot, without the key, gets nowhere",soon(()->{MovilConexion.start(c,red,"1.5.0");return p.calls>k2+2;})&&MovilConexion.connected()==null&&ear.got.isEmpty());p.trick="";

  p.trick="aquí-no-guarda";final MovilClaves.Phone o6=MovilClaves.offer();p.keys.put(o6.id,o6.key);MovilConexion.start(c,red,"1.5.0");
  ok("cut before we keep it: the phone kept it, here it is not",soon(()->p.saved.containsKey(o6.id))&&!MovilClaves.has(c,o6.id));final byte[] s6=p.saved.get(o6.id);p.trick="";
  ok("it is repeated too, and the new key replaces the phone's",soon(()->o6.id.equals(MovilConexion.connected())&&!Arrays.equals(s6,p.saved.get(o6.id)))&&Arrays.equals(p.saved.get(o6.id),MovilClaves.all(c).get(0).key));
  MovilConexion.delete(c,o6.id);ok("removed right after pairing: that QR does not bring it back",MovilClaves.offered()==null);p.keys.clear();p.saved.clear();
  boolean every=true,forgot=true;long worst=0;for(int i=0;i<40;i++){boolean blip=i%4==3;p.trick="sin-mi-vivo"+(blip?"cuelga-una":"");final MovilClaves.Phone x=MovilClaves.offer();p.keys.put(x.id,x.key);p.greetings.clear();MovilConexion.start(c,red,"1.5.0");
   every&=soon(()->!p.keys.containsKey(x.id));long t1=System.nanoTime();every&=soon(()->p.greetings.contains("guardada "+x.id)&&x.id.equals(p.met)&&x.id.equals(MovilConexion.connected()));worst=Math.max(worst,(System.nanoTime()-t1)/1000000);
   forgot&=MovilClaves.offered()==null;List<String> g=new ArrayList<String>();for(String s:p.greetings)if(s.endsWith(x.id))g.add(s.substring(0,s.indexOf(' ')));
   if(!g.toString().equals(blip?"[ec, guardada, ec, guardada]":"[ec, guardada]"))System.out.println("  corte "+i+": "+g);every&=g.toString().equals(blip?"[ec, guardada, ec, guardada]":"[ec, guardada]")&&Arrays.equals(p.saved.get(x.id),MovilClaves.all(c).get(0).key);MovilConexion.delete(c,x.id);soon(()->MovilConexion.connected()==null);}
  ok("40 cuts after our «vivo» and before the phone's: first the key kept, then «ec», in turns, and it always gets in (slowest "+worst+" ms)",every&&worst<6000);
  ok("getting in with the key kept forgets the one of the QR at once",forgot);p.keys.clear();p.saved.clear();
  p.trick="lento";p.slow=false;final MovilClaves.Phone x5=MovilClaves.offer();p.keys.put(x5.id,x5.key);p.greetings.clear();MovilConexion.start(c,red,"1.5.0");soon(()->p.slow&&p.greetings.contains("ec "+x5.id));for(int i=0;i<3;i++){MovilConexion.start(c,red,"1.5.0");Thread.sleep(100);}
  boolean in5=soon(()->x5.id.equals(MovilConexion.connected())&&p.met!=null&&p.saved.containsKey(x5.id));int g5=0;for(String s:p.greetings)if(s.equals("ec "+x5.id))g5++;ok("coming back to the app while it pairs does not cut it ("+g5+" greeting)",in5&&g5==1);p.trick="";
  p.say("inventado",new JSONObject());Thread.sleep(400);ok("another message does not spend the QR",MovilClaves.offered()==x5);p.say("vivo",new JSONObject());ok("the «vivo» does",soon(()->MovilClaves.offered()==null));
  MovilConexion.delete(c,x5.id);soon(()->MovilConexion.connected()==null);p.keys.clear();p.saved.clear();
  MovilClaves.withdraw();ok("a phone that no longer knows us (it erased the pairing): the page can say so",soon(()->{MovilConexion.start(c,red,"1.5.0");return MovilConexion.refused;})&&MovilConexion.connected()==null&&MovilClaves.has(c,o2.id));
  p.saved.put(o2.id,MovilClaves.all(c).get(0).key);MovilConexion.outdated=true;ok("the notice about an old app does not stop the phones already paired",soon(()->{MovilConexion.start(c,red,"1.5.0");return o2.id.equals(MovilConexion.connected());}));ok("and that goes away when it gets in",!MovilConexion.refused);
  ok("65 seconds of silence, as the protocol says",MovilConexion.quiet==65000);
  for(String t:new String[]{"","sin-decir-vivo"}){quiet(1500);p.trick=t;p.c.close();soon(()->MovilConexion.connected()==null);soon(()->{MovilConexion.start(c,red,"1.5.0");return o2.id.equals(MovilConexion.connected())&&p.met!=null;});
   boolean stays=true;for(int i=0;i<8;i++){p.say("vivo",new JSONObject());Thread.sleep(400);stays&=MovilConexion.connected()!=null;}long ts=System.nanoTime();boolean gone=soon(()->MovilConexion.connected()==null);ts=(System.nanoTime()-ts)/1000000;
   ok("a phone that goes quiet"+(t.length()>0?", even if it never said «vivo»":"")+": it is let go, and not while it speaks ("+ts+" ms)",stays&&gone&&ts<2500);}quiet(65000);p.trick="";
MovilConexion.outdated=false;p.saved.clear();p.c.close();
  p.trick="allá-no-guarda";final MovilClaves.Phone o7=MovilClaves.offer();p.keys.put(o7.id,o7.key);MovilConexion.start(c,red,"1.5.0");soon(()->MovilClaves.has(c,o7.id));SystemClock.now+=120000;p.trick="";int r7=p.renewed,k7=p.calls;
  ok("never repeated after the two minutes",soon(()->{MovilConexion.start(c,red,"1.5.0");return p.calls>=k7+4;})&&p.renewed==r7&&MovilConexion.connected()==null);MovilConexion.delete(c,o7.id);
  MovilClaves.Phone o3=MovilClaves.offer();SystemClock.now+=119000;ok("QR good for two minutes",MovilClaves.offered()!=null&&MovilClaves.offerLeft()==1000);
  SystemClock.now+=1000;ok("and not one more",MovilClaves.offered()==null&&!MovilClaves.accept(c,o3.id,"tarde",new byte[32]));
  MovilClaves.Phone o4=MovilClaves.offer(),o5=MovilClaves.offer();ok("a new QR cancels the old one",!MovilClaves.accept(c,o4.id,"x",new byte[32])&&MovilClaves.offered()==o5);
  MovilClaves.withdraw();MovilConexion.delete(c,o2.id);Thread.sleep(100);for(int i=0;i<3;i++){MovilConexion.start(c,red,"1.5.0");Thread.sleep(200);}
  int k3=p.calls;Thread.sleep(400);ok("no phones left: it stops looking",p.calls==k3&&Thread.getAllStackTraces().keySet().stream().noneMatch(t->t.getName().equals("stradamobile")));
  System.exit(0);
 }
}
JAVA
javac -cp "$classes:$json:$sdk" -d . *.java
java -cp ".:$classes:$json:$sdk" com.stradaos.launcher.Check && echo "móvil: todo bien"
