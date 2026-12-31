#!/usr/bin/env bash
# La copia automática sin datos personales, la completa con contraseña y restaurarlas, sin emulador. Uso: copia-jvm.sh [carpeta], después de compilar.
set -eu
root=$(cd "${1:-.}" && pwd)
python3 "$root/.github/scripts/cx5/copia-claves.py" "$root"
classes=${CLASES:-$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes}
sdk=${ANDROID_HOME:-$HOME/android-sdk}/platforms/android-35/android.jar
test -f "$sdk" && test -d "$classes" || exit 1
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT; cd "$tmp"
if [ -n "${CX_JSON:-}" ]; then cp "$CX_JSON" json.jar; else
 curl -fsSL https://repo.maven.apache.org/maven2/com/vaadin/external/google/android-json/0.0.20131108.vaadin1/android-json-0.0.20131108.vaadin1.jar -o json.jar
fi
echo 'dfb7bae2f404cfe0b72b4d23944698cb716b7665171812a0a4d0f5926c0fac79  json.jar' | sha256sum -c - >/dev/null
cat > Context.java <<'JAVA'
package android.content;
public class Context {
 public java.util.Map<String,SharedPreferences> all=new java.util.HashMap<>();
 public java.io.File getFilesDir(){return new java.io.File("datos");}
 public java.io.File[] getExternalFilesDirs(String s){return new java.io.File[0];}
 public java.io.File getExternalFilesDir(String s){return null;}
 public SharedPreferences getSharedPreferences(String name,int mode){return all.get(name);}
}
JAVA
cat > Copia.java <<'JAVA'
package com.stradaos.launcher;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import android.content.*;
import org.json.*;
class Guard {static void log(String s){System.out.println("  log: "+s);}}
public class Copia {
 static boolean rejectCommit;
 static Object mock(Class<?> type,Map<String,Object> store){
  Map<String,Object> changes=new LinkedHashMap<>();
  return java.lang.reflect.Proxy.newProxyInstance(Copia.class.getClassLoader(),new Class[]{type},(proxy,m,args)->{
   String a=m.getName();
   if(a.equals("edit"))return mock(SharedPreferences.Editor.class,store);
   if(a.equals("getAll"))return new HashMap<>(store);
   if(a.equals("contains"))return store.containsKey(args[0]);
   if(a.startsWith("get"))return store.getOrDefault(args[0],args[1]);
   if(a.startsWith("put"))changes.put((String)args[0],args[1]);
   if(a.equals("remove"))changes.put((String)args[0],null);
   if(a.equals("commit")||a.equals("apply")){boolean no=rejectCommit;rejectCommit=false;changes.forEach((k,v)->{if(v==null)store.remove(k);else store.put(k,v);});return a.equals("apply")?null:!no;}
   return proxy;
  });
 }
 static int bad,n;
 static void mira(boolean ok,String s){n++;if(!ok)bad++;System.out.println((ok?"BIEN  | ":"FALLA | ")+s);}
 static Context ctx(Map<String,Object> s){Context c=new Context();c.all.put("launcher",(SharedPreferences)mock(SharedPreferences.class,s));c.all.put("prestado",(SharedPreferences)mock(SharedPreferences.class,new HashMap<>()));return c;}
 static byte[] hex(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(2*i,2*i+2),16);return b;}
 static Map<String,Object> lleno(){
  Map<String,Object> s=new HashMap<>();
  s.put("theme","dark");s.put("accent",0xFF2D7FF9);s.put("map_live",true);s.put("obd_chart_win",60000L);s.put("odo_base_km",48210.5f);s.put("odo_gps_m",1200f);
  s.put("dock_0","fn:radio");s.put("dock_1","app:com.waze/.Main");s.put("dock_1_name","NOMBRE-BOTON");s.put("dock_2","app:stradaos.acceso/LUGAR-7");s.put("dock_2_name","NOMBRE-ACCESO");
  s.put("aa_dock","[[\"fn:radio\",\"\"],[\"app:com.waze/.Main\",\"NOMBRE-BARRA\"]]");s.put("cx5_radio_favs","[[99100,\"La X\"]]");
  s.put("maint","[{\"t\":\"air\",\"km\":15000,\"mo\":12,\"lkm\":31000,\"ld\":1700000000000,\"ic\":\"air\"},{\"n\":\"NOMBRE-TALLER\",\"km\":10000,\"mo\":12,\"ic\":\"build\",\"ld\":1700000000001},{\"t\":\"oil\",\"n\":\"NOMBRE-ACEITE\",\"km\":8000,\"mo\":6}]");
  s.put("obd_thr_coolant_hi1",105f);s.put("obd_thr_volt_abs2",3f);s.put("obd_alert_cat1",false);s.put("obd_alert_o2_1",false);s.put("backup_id","aaaaaaaa");s.put("user_name","PERSONA");s.put("car_tag","PLACA");s.put("car_name","APODO");s.put("nav_home","{\"n\":\"CASA\"}");s.put("nav_favs","[\"LUGAR\"]");s.put("last_lat","4.6");s.put("city_manual","CIUDAD");
  s.put("tomtom_key","CLAVE");s.put("ai_key","CLAVE2");s.put("obd_addr","00:11:22");s.put("lic_records","LICENCIA");s.put("accesos","[ACCESO]");s.put("un_dato_nuevo","NUEVO");s.put("music_app","https://sitio/PRIVADO");
  return s;
 }
 static final String[] PRIVADO={"NOMBRE","PERSONA","PLACA","APODO","CASA","LUGAR","4.6","CIUDAD","CLAVE","00:11:22","LICENCIA","ACCESO","NUEVO","PRIVADO"};
 static String limpio(String j){for(String p:PRIVADO)if(j.contains(p))return p;return null;}
 static int cuantos(File d){File[] f=d.listFiles();return f==null?0:f.length;}

 static void cifra()throws Exception{
  // vectores publicados: RFC 7914 (sección 11) y los de PBKDF2-HMAC-SHA256 más usados
  mira(Arrays.equals(CopiaCifra.pbkdf2("passwd".getBytes(),"salt".getBytes(),1,64),hex("55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc49ca9cccf179b645991664b39d77ef317c71b845b1e30bd509112041d3a19783")),"la clave sale igual que en el RFC 7914 (1 vuelta)");
  mira(Arrays.equals(CopiaCifra.pbkdf2("Password".getBytes(),"NaCl".getBytes(),80000,64),hex("4ddcd8f60b98be21830cee5ef22701f9641a4418d04c0414aeff08876b34ab56a1d425a1225833549adb841b51c9b3176a272bdebba1d078478f62b397f33c8d")),"la clave sale igual que en el RFC 7914 (80000 vueltas)");
  javax.crypto.SecretKeyFactory f=javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
  byte[] sal=CopiaCifra.random(16),suya=f.generateSecret(new javax.crypto.spec.PBEKeySpec("una clave cualquiera".toCharArray(),sal,5000,256)).getEncoded();
  mira(Arrays.equals(suya,CopiaCifra.pbkdf2("una clave cualquiera".getBytes(),sal,5000,32)),"y sale igual que la que trae Java");
  String dentro="{\"app\":\"StradaOS\",\"user_name\":\"PERSONA ñ 日本\"}";char[] p="camión 2026".toCharArray();
  String c=CopiaCompleta.close(dentro,p,"1.6.0",1767100000000L,100000),d=CopiaCompleta.close(dentro,p,"1.6.0",1767100000000L,100000);
  JSONObject o=new JSONObject(c);
  mira(CopiaCompleta.open(o,p).equals(dentro),"la completa se abre con su contraseña");
  mira(limpio(c)==null&&!c.contains("user_name"),"cerrada no muestra nada de adentro");
  mira(!c.equals(d)&&!o.getString("salt").equals(new JSONObject(d).getString("salt"))&&!o.getString("iv").equals(new JSONObject(d).getString("iv")),"dos copias iguales salen distintas");
  mira(CopiaCompleta.open(o,"camio\u0301n 2026".toCharArray()).equals(dentro),"la tilde escrita de otra forma es la misma contraseña");
  int w=0;for(String x:new String[]{"camion 2026","camión 2027","Camión 2026",""})try{CopiaCompleta.open(o,x.toCharArray());}catch(CopiaCifra.Wrong e){w++;}
  mira(w==4,"con otra contraseña no abre");
  w=0;String data=o.getString("data");
  for(String[] ch:new String[][]{{"version","9"},{"created","1"},{"rounds","100001"},{"data",(data.charAt(0)=='A'?"B":"A")+data.substring(1)}}){JSONObject x=new JSONObject(c);x.put(ch[0],ch[0].equals("rounds")?(Object)100001:ch[0].equals("created")?(Object)1L:ch[1]);try{CopiaCompleta.open(x,p);}catch(CopiaCifra.Wrong e){w++;}}
  mira(w==4,"si cambian el archivo o su encabezado, no abre");
  w=0;for(Object[] ch:new Object[][]{{"rounds",1},{"rounds",2000000000},{"salt","AA"},{"iv",""},{"data","*"},{"kdf","otro"},{"cipher","otro"}}){JSONObject x=new JSONObject(c);x.put((String)ch[0],ch[1]);try{CopiaCompleta.open(x,p);}catch(CopiaCifra.Wrong e){}catch(Exception e){w++;}}
  mira(w==7,"un encabezado raro se rechaza sin intentarlo");
  w=0;for(String x:new String[]{"123456789","","🚗🚗🚗🚗🚗"})try{CopiaCompleta.close(dentro,x.toCharArray(),"1",1,100000);}catch(IllegalArgumentException e){w++;}
  mira(w==3&&CopiaCifra.longEnough("1234567890".toCharArray()),"menos de 10 letras no se acepta");
  mira(CopiaCifra.ROUNDS==600000&&o.getJSONObject("prefs").length()==0&&o.getInt("format")==2,"600000 vueltas, ajustes vacíos y formato 2 para las versiones viejas");
 }

 static void automatica()throws Exception{
  Map<String,Object> s=lleno();Context c=ctx(s);JSONObject o=CopiaAuto.build(c,1767100000000L);String j=o.toString();
  mira(limpio(j)==null,"la automática no lleva nada personal"+(limpio(j)==null?"":": "+limpio(j)));
  mira(j.contains("fn:radio")&&j.contains("com.waze")&&j.contains("La X")&&j.contains("48210.5")&&j.contains("own"),"lleva barra, emisoras, kilometraje y mantenimientos");
  mira(j.contains("obd_thr_coolant_hi1")&&j.contains("obd_thr_volt_abs2")&&j.contains("obd_alert_cat1")&&j.contains("obd_alert_o2_1"),"lleva los avisos del escáner con sus límites");
  mira(o.getInt("format")==2,"formato 2");
  // guardar
  File m=new File("memoria");File d=new File(m,"StradaOS");d.mkdirs();
  Files.writeString(new File(d,"StradaOS-backup-auto.json").toPath(),"{\"app\":\"StradaOS\",\"format\":1,\"prefs\":{\"x\":1}}");
  Files.writeString(new File(d,"StradaOS-backup-ajustes-2026-01-01-aaaaaaaa.json").toPath(),"de otra cosa");
  File f=CopiaAuto.save(c,m,o,"2026-12-01");long t0=1000000000000L;f.setLastModified(t0);
  CopiaAuto.save(c,m,CopiaAuto.build(c,5),"2026-12-02");
  mira(cuantos(d)==3&&f.lastModified()==t0,"sin cambios no se escribe otra");
  s.put("odo_gps_m",9000f);File g=CopiaAuto.save(c,m,CopiaAuto.build(c,6),"2026-12-02");
  mira(g.equals(f)&&cuantos(d)==3&&Files.readString(f.toPath()).contains("9000"),"si solo avanzó el kilometraje, se actualiza la misma");
  for(int i=2;i<=6;i++){s.put("accent",i);CopiaAuto.save(c,m,CopiaAuto.build(c,i),"2026-12-0"+i);}
  String[] l=d.list();Arrays.sort(l);String P="StradaOS-backup-ajustes-2026-",Q="-aaaaaaaa.json";
  mira(Arrays.asList(l).equals(Arrays.asList(P+"01-01"+Q,P+"12-04"+Q,P+"12-05"+Q,P+"12-06"+Q,"StradaOS-backup-auto.json")),"quedan las 3 últimas y lo demás no se toca: "+l.length);
  s.put("accent",77);CopiaAuto.save(c,m,CopiaAuto.build(c,7),"2030-01-01");for(int i=1;i<=3;i++){s.put("accent",80+i);CopiaAuto.save(c,m,CopiaAuto.build(c,7+i),"2026-11-0"+i);}
  l=d.list();Arrays.sort(l);mira(Arrays.asList(l).equals(Arrays.asList(P+"01-01"+Q,P+"11-01"+Q,P+"11-02"+Q,P+"11-03"+Q,"StradaOS-backup-auto.json")),"una fecha dañada no congela la rotación");
  // la misma pantalla, restablecida el mismo día: otra instalación
  Map<String,Object> f0=new HashMap<>();f0.put("theme","light");Context c0=ctx(f0);File n0=CopiaAuto.save(c0,m,CopiaAuto.build(c0,1),"2026-11-03");
  mira(cuantos(d)==6&&!n0.getName().endsWith(Q)&&Files.readString(new File(d,P+"11-03"+Q).toPath()).contains("83"),"una recién restablecida no pisa la copia buena de ese día");
  for(int i=1;i<=6;i++){f0.put("accent",i);CopiaAuto.save(c0,m,CopiaAuto.build(c0,i),"2026-11-1"+i);}
  int mias=0,suyas=0;for(String x:d.list()){if(x.endsWith(Q))mias++;else if(x.contains("ajustes"))suyas++;}
  mira(mias==4&&suyas==3,"ni la rotación se lleva las de antes ("+mias+", "+suyas+")");
  Map<String,Object> f9=new HashMap<>();Context c9=ctx(f9);JSONObject o9=CopiaAuto.build(c9,9999999999999L);File n9=CopiaAuto.save(c9,m,o9,"2026-11-20");
  mias=0;suyas=0;for(String x:d.list()){if(x.endsWith(Q))mias++;else if(x.contains("ajustes"))suyas++;}
  mira(mias==4&&suyas==4,"una tercera instalación tampoco se lleva las de las otras dos ("+mias+", "+suyas+")");
  for(int i=0;i<8;i++){Context x=ctx(new HashMap<>());CopiaAuto.save(x,m,CopiaAuto.build(x,3000000000000L+i),"2026-12-2"+i);}
  Set<String> quien=new HashSet<>();for(String x:d.list())if(x.matches(".*-[0-9a-f]{8}.json"))quien.add(x.substring(x.length()-13));
  mira(quien.size()<=7,"pero no se juntan sin fin: "+quien.size()+" instalaciones");
  // restaurar en la misma pantalla
  JSONObject copia=CopiaAuto.build(ctx(lleno()),1);
  Map<String,Object> hoy=lleno();hoy.put("theme","light");hoy.put("map_tilt",true);hoy.put("user_name","PERSONA2");hoy.put("odo_base_km",50000f);c=ctx(hoy);
  String e1=Backup.apply(c,copia.toString());if(e1!=null)System.out.println("  "+e1);mira(e1==null&&"dark".equals(hoy.get("theme"))&&!hoy.containsKey("map_tilt")&&hoy.get("odo_base_km").equals(48210.5f),"restaurar devuelve los ajustes de ese día");
  mira("PERSONA2".equals(hoy.get("user_name"))&&hoy.containsKey("nav_home")&&hoy.containsKey("tomtom_key")&&hoy.containsKey("lic_records")&&hoy.containsKey("accesos")&&hoy.containsKey("un_dato_nuevo")&&"PLACA".equals(hoy.get("car_tag")),"y no toca nombre, lugares, claves ni lo demás");
  mira(String.valueOf(hoy.get("maint")).contains("NOMBRE-TALLER")&&String.valueOf(hoy.get("maint")).contains("NOMBRE-ACEITE")&&CopiaAuto.unnamed==0&&!String.valueOf(hoy.get("maint")).contains("own"),"los mantenimientos conservan el nombre que tienen aquí");
  mira("NOMBRE-BOTON".equals(hoy.get("dock_1_name"))&&"app:stradaos.acceso/LUGAR-7".equals(hoy.get("dock_2"))&&"NOMBRE-ACCESO".equals(hoy.get("dock_2_name"))&&String.valueOf(hoy.get("aa_dock")).contains("NOMBRE-BARRA"),"los botones conservan su nombre y los accesos propios siguen");
  hoy=lleno();hoy.put("dock_1","fn:web");Backup.apply(ctx(hoy),copia.toString());
  mira(!hoy.containsKey("dock_1_name")&&"app:com.waze/.Main".equals(hoy.get("dock_1")),"si el botón era otro, no se le deja el nombre ajeno");
  Map<String,Object> cel=lleno();cel.put("aa_dock","[[\"app:com.navimods.radio/.A\",\"\",\"fn:celular\"],[\"fn:bt\",\"\",\"OTRO\"]]");JSONObject k3=CopiaAuto.build(ctx(cel),1);hoy=lleno();Backup.apply(ctx(hoy),k3.toString());
  mira("[[\"app:com.navimods.radio/.A\",\"\",\"fn:celular\"],[\"fn:bt\",\"\"]]".equals(String.valueOf(hoy.get("aa_dock")).replace("\\/","/")),"el botón del celular vuelve a su puesto, y nada más se cuela");
  Map<String,Object> con=lleno();con.put("aa_dock","[[\"app:stradaos.acceso/X\",\"\"]]");JSONObject k2=CopiaAuto.build(ctx(con),1);hoy=lleno();hoy.put("dock_2","fn:web");Backup.apply(ctx(hoy),k2.toString());
  mira("fn:web".equals(hoy.get("dock_2"))&&String.valueOf(hoy.get("aa_dock")).contains("NOMBRE-BARRA"),"lo que la copia no pudo llevar se queda como está hoy");
  // en una restablecida
  Map<String,Object> cero=new HashMap<>();
  mira(Backup.apply(ctx(cero),copia.toString())==null&&CopiaAuto.unnamed==2&&String.valueOf(cero.get("maint")).contains("Otro mantenimiento")&&Boolean.TRUE.equals(cero.get("setup_done")),"en una restablecida dice cuántos quedaron sin nombre");
  mira(CopiaAuto.build(ctx(cero),1).getJSONObject("prefs").getJSONObject("maint").getString("v").contains("own"),"y ese nombre de relleno cuenta como propio");
  // dañadas y a la mitad
  int w=0;Map<String,Object> antes=lleno();
  String[] malas={"{\"accent\":{\"t\":\"s\",\"v\":\"x\"}}","{\"theme\":{\"t\":\"s\",\"v\":\"http://x y\"}}","{\"odo_base_km\":{\"t\":\"f\",\"v\":\"NaN\"}}","{\"maint\":{\"t\":\"s\",\"v\":\"no\"}}","{\"theme\":1}","{}","{\"de_otra_version\":{\"t\":\"s\",\"v\":\"x\"}}","{\"de_otra_version\":{\"t\":\"i\",\"v\":1},\"user_name\":{\"t\":\"s\",\"v\":\"x\"}}"};
  for(String x:malas){Map<String,Object> q=lleno();if(Backup.apply(ctx(q),"{\"app\":\"StradaOS\",\"format\":2,\"kind\":\"ajustes\",\"prefs\":"+x+"}")!=null&&q.equals(antes))w++;}
  mira(w==malas.length,"una copia dañada no cambia nada ("+w+" de "+malas.length+")");
  Map<String,Object> q=lleno();q.put("theme","light");antes=new HashMap<>(q);rejectCommit=true;
  mira(Backup.apply(ctx(q),copia.toString())!=null&&q.equals(antes),"si falla al guardar, queda lo que había");
  q=lleno();Backup.apply(ctx(q),"{\"app\":\"StradaOS\",\"format\":2,\"kind\":\"ajustes\",\"prefs\":{\"theme\":{\"t\":\"s\",\"v\":\"light\"},\"user_name\":{\"t\":\"s\",\"v\":\"INTRUSO\"},\"otra\":{\"t\":\"s\",\"v\":\"x\"}}}");
  mira("PERSONA".equals(q.get("user_name"))&&!q.containsKey("otra")&&"light".equals(q.get("theme")),"una copia hecha a mano no puede meter otros datos");
  q=lleno();antes=new HashMap<>(q);
  mira(Backup.apply(ctx(q),"{\"app\":\"StradaOS\",\"format\":3,\"kind\":\"ajustes\",\"prefs\":{\"theme\":{\"t\":\"s\",\"v\":\"light\"}}}")!=null&&q.equals(antes),"una de una versión más nueva se rechaza");
  mira(Backup.apply(ctx(q),CopiaCompleta.close("{}","1234567890".toCharArray(),"1",1,100000))!=null&&q.equals(antes),"la completa cerrada no se aplica sin abrirla");
 }
 public static void main(String[] a)throws Exception{
  cifra();automatica();
  System.out.println("bien "+(n-bad)+" · fallas "+bad);if(bad>0)System.exit(1);
 }
}
JAVA
javac -nowarn -cp "$classes:json.jar:$sdk" -d . *.java 2>&1 | grep -v '^Note' || true
mkdir datos
java -cp ".:$classes:json.jar:$sdk" com.stradaos.launcher.Copia
