// La pantalla de StradaAuto y StradaMobile, cada una con su código de verdad. Se corre con movil-cruce.sh; todos los datos son inventados.
// Está en este paquete para poder usar nuestras clases, que no son públicas.
package com.stradaos.launcher
import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import strada.central.*
import strada.protocolo.*
import strada.simulador.PantallaDeMentira
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

class Mem : Almacen { val t = ConcurrentHashMap<String, String>(); override fun leer(nombre: String) = t[nombre]; override fun guardar(nombre: String, texto: String) { t[nombre] = texto }; override fun borrar(nombre: String) { t.remove(nombre) }; override fun nombres() = t.keys.toList() }
var fallas = 0; var bien = 0
fun ok(q: String, si: Boolean) { println((if (si) "BIEN  | " else "FALLA | ") + q); if (si) bien++ else fallas++ }
suspend fun hasta(q: () -> Boolean): Boolean { repeat(300) { if (q()) return true; delay(20) }; return false }
fun fin() { println("bien $bien · fallas $fallas"); System.exit(if (fallas == 0) 0 else 1) }

/** Nuestro lado. Lo del préstamo lo decide Prestado de verdad; lo demás, que en la app necesita la pantalla, solo se anota. */
class Pantalla(val c: Context, val puerto: Int) : MovilConexion.Oyente, MovilConexion.Red {
    val oidos = CopyOnWriteArrayList<String>()
    override fun funciones() = arrayOf("destinos", "copiloto", "estado", "viajes", "reuniones")
    override fun cambio() {}
    override fun puerta() = "127.0.0.1"
    override fun enchufe() = Socket()
    override fun puerto() = puerto
    override fun mensaje(id: String, t: String, n: Long, d: JSONObject) {
        oidos += "$t $d"
        val no = when (t) { "prestado" -> Prestado.asked(c, id, d.optBoolean("si"), d.optString("pin", "")); "mensaje" -> "todavia no"; "archivo" -> "apagada"; else -> null }
        MovilConexion.send(if (no == null) "listo" else "no", JSONObject().put("n", n).put("razon", no), null)
    }
    fun busca() { MovilConexion.oyente = this; MovilConexion.start(c, this, "1.5.0") }
}

fun estado(c: Context) = JSONObject().put("prestado", Prestado.on(c)).put("gasolina", 62).put("autonomia", 340).put("km", 12345).put("puertas", MovilEstado.doors(0x88)).put("luces", true)
    .put("mantenimientos", JSONArray().put("Cambio de aceite: 300 km")).put("hora", System.currentTimeMillis())
fun manda(t: String, d: JSONObject) = MovilConexion.send(t, d, null)

fun main(a: Array<String>) = runBlocking {
    val amb = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    when (a[1]) { "todo" -> todo(a[0], amb); "nucleo-quieto" -> quieto(amb); else -> silencio(a[0], a[1]) }
    fin()
}

suspend fun todo(falso: String, amb: CoroutineScope) {
    println("== la pantalla de StradaAuto contra el núcleo de StradaMobile")
    val movil = strada.Movil(Mem(), RelojJvm, amb, "prueba", nombre = "Celular de prueba", plazo = 3000); val puerto = CompletableDeferred<Int>()
    amb.launch { escuchar(movil.central, 0) { puerto.complete(it) } }
    val c = Context(); val p = Pantalla(c, puerto.await())
    val o = MovilClaves.offer()
    val (l, par) = movil.central.leerQr(MovilClaves.link(o, "Carro de prueba · 1"))
    ok("lee nuestro QR, con el nombre", l == Lectura.BIEN && par!!.nombre == "Carro de prueba · 1")
    p.busca()
    ok("se emparejan y se conectan", hasta { MovilConexion.connected() == o.id && movil.central.carros.value.conectado == o.id } && MovilClaves.all(c).size == 1)
    ok("12: aquí sale el nombre del celular", MovilClaves.all(c)[0].name == "Celular de prueba")
    movil.destinos.mandar(Destino("Sitio inventado", 4.7, -74.1, "Prueba"))
    ok("destino: llega y el celular recibe el «listo»", hasta { p.oidos.any { it.startsWith("destino") && it.contains("Sitio inventado") } } && hasta { movil.destinos.pendientes.de(o.id).isEmpty() })
    val m = MovilDestino.read(JSONObject(p.oidos.first { it.startsWith("destino") }.substringAfter(' ')))
    ok("y nuestro lector lo entiende", m != null && MovilDestino.uri("com.waze", m) == "waze://?ll=4.700000,-74.100000&navigate=yes")
    movil.copiloto.musica(Orden.PAUSA); movil.copiloto.volumen(1)
    ok("música y volumen", hasta { p.oidos.any { it.startsWith("musica") && it.contains("pausa") } && p.oidos.any { it.startsWith("volumen") && it.contains("1") } })
    manda("estado", estado(c))
    ok("estado: todos los datos, y las puertas con sus códigos", hasta { movil.estado.ultimo.de(o.id)?.carro?.let { it.gasolina == 62.0 && it.autonomia == 340.0 && it.puertas == listOf("conductor", "baul") && it.mantenimientos!!.size == 1 } == true })
    manda("musica", JSONObject().put("titulo", "Canción").put("artista", "Grupo").put("sonando", true)); ok("canción completa", hasta { movil.copiloto.suena.value?.titulo == "Canción" })
    manda("musica", JSONObject().put("titulo", "Emisora").put("sonando", true)); ok("11: sin artista", hasta { movil.copiloto.suena.value?.titulo == "Emisora" })
    manda("musica", JSONObject()); ok("11: no suena nada", hasta { movil.copiloto.suena.value?.titulo == null })
    var listos = 0
    fun viaje(km: Double, fin: Long) = JSONObject().put("id", "abc").put("inicio", 1000L).put("fin", fin).put("km", km).put("minutos", 12L)
    MovilConexion.send("viaje", viaje(4.4, 5000)) { listos++ }; ok("viaje: lo guarda y contesta «listo»", hasta { listos == 1 && movil.viajes.historial.de(o.id).size == 1 })
    MovilConexion.send("viaje", viaje(9.9, 9000)) { listos++ }; ok("9: el mismo viaje, ya completo, reemplaza", hasta { movil.viajes.historial.de(o.id).singleOrNull()?.km == 9.9 })
    manda("apagando", JSONObject().put("estado", estado(c))); ok("apagando", hasta { movil.estado.ultimo.de(o.id)?.apagado == true })
    movil.central.ajustar { it.con(Funcion.ARCHIVOS, true) }
    val r = movil.archivos.mandar("../../x.apk", 3, "0") { ByteArray(3) }
    ok("19: un archivo, por ahora «apagada»", r is Respuesta.Rechazo && r.razon == Razon.APAGADA && p.oidos.any { it.startsWith("archivo") })

    println("== el PIN y el préstamo, con nuestro Prestado de verdad")
    suspend fun resumen(): Boolean { val s = Prestado.summaryFor(c, o.id) ?: return false; var t = false
        MovilConexion.send("resumenPrestado", JSONObject().put("desde", s.from).put("hasta", s.to).put("km", 12.6).put("minutos", s.ms / 60000).put("viajes", 2)) { Prestado.summaryTold(c); t = true }
        return hasta { t && movil.prestamo.estado.de(o.id).resumen?.viajes == 2 } && Prestado.summaryFor(c, o.id) == null }
    movil.prestamo.prestar(o.id, true)
    ok("18: pantalla sin PIN y celular sin PIN: «sin pin», y nadie queda prestado", hasta { movil.prestamo.estado.de(o.id).rechazo == Razon.SIN_PIN } && !Prestado.on(c) && !movil.central.callado(o.id))
    movil.prestamo.prestar(o.id, true, "24680")
    ok("18: con PIN sí empieza, y aquí solo queda la huella", hasta { Prestado.on(c) && movil.central.callado(o.id) && !movil.prestamo.estado.de(o.id).porAvisar } && !c.files.toString().contains("24680"))
    val nuevo = MovilClaves.offer(); ok("17: prestado no se empareja ni se quita", !MovilClaves.accept(c, nuevo.id, "otro", ByteArray(32)) && !MovilConexion.delete(c, o.id) && MovilClaves.all(c).size == 1); MovilClaves.withdraw()
    movil.prestamo.prestar(o.id, false)
    ok("17: el celular que lo empezó lo termina", hasta { !Prestado.on(c) && !movil.central.callado(o.id) }); ok("resumen, con «listo» y una sola vez", resumen())
    movil.prestamo.prestar(o.id, true); ok("18: la pantalla ya tiene PIN: empieza sin que el celular lo mande", hasta { Prestado.on(c) && !movil.prestamo.estado.de(o.id).porAvisar })
    var mal = 0; repeat(5) { if (Prestado.tryPin(c, "1111$it") == Prestado.WRONG) mal++ }
    ok("18: cinco malos, y a esperar: ni el bueno se mira", mal == 5 && Prestado.tryPin(c, "24680") == Prestado.HOLD && Prestado.on(c) && Prestado.holdMs(c) == 60000L)
    SystemClock.now += 60000; val uno = Prestado.tryPin(c, "99999"); val dos = Prestado.holdMs(c); SystemClock.now += dos
    ok("18: otro malo espera el doble; después, el bueno termina en la pantalla lo que empezó el celular", uno == Prestado.WRONG && dos == 120000L && Prestado.tryPin(c, "24680") == Prestado.OK && !Prestado.on(c))
    ok("10: hasta que la pantalla lo cuenta, el celular sigue callado", movil.central.callado(o.id))
    manda("estado", estado(c)); ok("10: se entera y vuelve a hablar", hasta { !movil.central.callado(o.id) && !movil.prestamo.estado.de(o.id).activo }); ok("y recibe su resumen", resumen())
    Prestado.start(c, null, MovilConexion.connected(), false); manda("estado", estado(c)); ok("10: lo prestaron en la pantalla: el celular se calla", hasta { movil.central.callado(o.id) })
    movil.prestamo.prestar(o.id, false); ok("17: y, como estaba emparejado desde antes, lo puede terminar", hasta { !Prestado.on(c) && !movil.central.callado(o.id) })
    movil.destinos.mandar(Destino("Después")); ok("después de todo, un destino llega", hasta { p.oidos.any { it.contains("Después") } && movil.destinos.pendientes.de(o.id).isEmpty() })

    MovilConexion.delete(c, o.id); ok("borrado aquí: se corta allá", hasta { movil.central.carros.value.conectado == null })
    val o2 = MovilClaves.offer(); movil.central.leerQr(MovilClaves.link(o2, "x")); p.busca(); hasta { MovilConexion.connected() == o2.id }
    movil.central.borrar(o2.id); ok("borrado allá: se corta aquí y no vuelve", hasta { MovilConexion.connected() == null } && run { p.busca(); delay(800); MovilConexion.connected() == null })

    println("== la pantalla de mentira de StradaMobile contra nuestro celular de mentira")
    val pan = PantallaDeMentira(amb); val q = pan.mostrarQr(); val f = Falso(falso, Qr.escribir(q))
    ok("arranca", hasta { f.dijo("espera") })
    val con = pan.conectar("127.0.0.1", q.id); ok("se conectan", hasta { con.celular.hola?.nombre == "Celular de prueba" && f.dijo("oye hola") })
    f.di("""destino {"lat":4.7,"lon":-74.1,"texto":"Sitio"}"""); ok("nuestro destino", hasta { con.celular.destinos.singleOrNull()?.texto == "Sitio" } && hasta { f.dijo("oye listo") })
    f.di("""musica {"orden":"siguiente"}"""); f.di("""volumen {"paso":-1}"""); ok("música y volumen", hasta { con.celular.ordenes == listOf("SIGUIENTE", "VOLUMEN-1") })
    con.viaje(Viaje("v1", 1, 2, 3.0, 4.0)); ok("viaje: nuestro «listo» lo saca de la cola", hasta { con.celular.viajesPorMandar.isEmpty() })
    f.di("""prestado {"si":true}"""); ok("18: su pantalla también dice «sin pin»", hasta { f.dijo("sin pin") })
    f.di("""prestado {"si":true,"pin":"24680"}"""); f.di("""prestado {"si":false}"""); ok("préstamo con PIN y resumen", hasta { f.dijo("oye resumenPrestado") })
    f.cierra()
}

/** Nuestro celular de mentira (movil-falso.py). */
class Falso(guion: String, qr: String, vararg mas: String) {
    private val p = ProcessBuilder("python3", "-u", guion, qr, "Celular de prueba", *mas).redirectErrorStream(true).start(); private val todo = CopyOnWriteArrayList<String>()
    init { Thread { p.inputStream.bufferedReader().forEachLine { todo += it } }.apply { isDaemon = true }.start() }
    fun dijo(s: String) = todo.any { it.contains(s) }
    fun di(s: String) { p.outputStream.write((s + "\n").toByteArray()); p.outputStream.flush() }
    fun cierra() = p.destroy()
}

/** Los dos callados, menos por «vivo»: 75 s después siguen conectados, en la misma conexión. */
suspend fun quieto(amb: CoroutineScope) {
    val movil = strada.Movil(Mem(), RelojJvm, amb, "prueba"); val puerto = CompletableDeferred<Int>(); amb.launch { escuchar(movil.central, 0) { puerto.complete(it) } }
    val c = Context(); val p = Pantalla(c, puerto.await()); val o = MovilClaves.offer(); movil.central.leerQr(MovilClaves.link(o, "x")); p.busca()
    hasta { movil.central.carros.value.conectado == o.id }; var cortes = 0
    amb.launch { movil.central.carros.collect { if (it.conectado == null) cortes++ } }
    delay(75_000); ok("8: 75 s sin decir nada, y nadie corta", cortes == 0 && MovilConexion.connected() == o.id && movil.central.carros.value.conectado == o.id)
}

/** Un celular que se queda mudo: si había prometido «vivo» se corta a los 65 s; si es una app vieja, no. */
suspend fun silencio(guion: String, modo: String) {
    val c = Context(); val o = MovilClaves.offer(); val f = Falso(guion, MovilClaves.link(o, "x"), modo); hasta { f.dijo("espera") }
    val p = Pantalla(c, MovilConexion.PORT); p.busca(); hasta { MovilConexion.connected() == o.id }
    val t = System.nanoTime(); var corte = -1L
    while (corte < 0 && (System.nanoTime() - t) / 1_000_000_000 < 75) { delay(100); if (MovilConexion.connected() == null) corte = (System.nanoTime() - t) / 1_000_000_000 }
    if (modo == "--callado") ok("8: prometió «vivo» y enmudeció: se corta a los $corte s", corte in 63..67) else ok("8: una app vieja, sin «vivo», 75 s callada: no se corta", corte < 0)
    f.cierra()
}
