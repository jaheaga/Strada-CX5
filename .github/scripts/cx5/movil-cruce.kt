// La pantalla de StradaAuto y StradaMobile, cada una con su código de verdad. Se corre con movil-cruce.sh; todos los datos son inventados.
// Está en este paquete para poder usar nuestras clases, que no son públicas.
package com.stradaos.launcher
import strada.estado.porMirar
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

class Mem : Almacen { val t = ConcurrentHashMap<String, String>(); @Volatile var llena = ""; val negadas = java.util.concurrent.atomic.AtomicInteger()
    override fun leer(nombre: String) = t[nombre]; override fun guardar(nombre: String, texto: String) { if (llena != "" && nombre.endsWith(llena)) { negadas.incrementAndGet(); throw NoSeGuardo(java.io.IOException("sin espacio")) }; t[nombre] = texto }
    override fun apartar(nombre: String): String { val a = generateSequence(1) { it + 1 }.map { nombre + Almacen.APARTE + it }.first { !t.containsKey(it) }; t[a] = t.remove(nombre)!!; return a }
    override fun borrar(nombre: String) { t.remove(nombre) }; override fun nombres() = t.keys.toList() }
var fallas = 0; var bien = 0
fun ok(q: String, si: Boolean) { println((if (si) "BIEN  | " else "FALLA | ") + q); if (si) bien++ else fallas++ }
fun disco(c: Context) = c.noBackupFilesDir.listFiles()!!.joinToString { it.readText() }
suspend fun hasta(segundos: Int = 6, q: () -> Boolean): Boolean { repeat(segundos * 50) { if (q()) return true; delay(20) }; return false }
fun fin() { println("bien $bien · fallas $fallas"); System.exit(if (fallas == 0) 0 else 1) }

/** Nuestro lado. Lo del préstamo lo decide Prestado de verdad; lo demás, que en la app necesita la pantalla, solo se anota. */
class Pantalla(val c: Context, val puerto: Int, val host: String = "127.0.0.1") : MovilConexion.Oyente, MovilConexion.Red {
    val oidos = CopyOnWriteArrayList<String>()
    override fun funciones() = arrayOf("destinos", "copiloto", "estado", "viajes", "reuniones")
    override fun cambio() {}
    override fun puerta() = host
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
    when (a[1]) { "todo" -> todo(a[0], amb); "clave" -> clave(a[0], amb); "viajes" -> viajes(amb); "nucleo-quieto" -> quieto(amb); else -> silencio(a[0], a[1]) }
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
    movil.destinos.mandar(o.id, Destino("Sitio inventado", 4.7, -74.1, "Prueba"))
    ok("destino: llega y el celular recibe el «listo»", hasta { p.oidos.any { it.startsWith("destino") && it.contains("Sitio inventado") } } && hasta { movil.destinos.pendientes.de(o.id).isEmpty() })
    val m = MovilDestino.read(JSONObject(p.oidos.first { it.startsWith("destino") }.substringAfter(' ')))
    ok("y nuestro lector lo entiende", m != null && MovilDestino.uri("com.waze", m) == "waze://?ll=4.700000,-74.100000&navigate=yes")
    movil.copiloto.musica(Orden.PAUSA); movil.copiloto.volumen(1)
    ok("música y volumen", hasta { p.oidos.any { it.startsWith("musica") && it.contains("pausa") } && p.oidos.any { it.startsWith("volumen") && it.contains("1") } })
    manda("estado", estado(c))
    ok("estado: todos los datos, y las puertas con sus códigos", hasta { movil.estado.ultimo.de(o.id)?.carro?.let { it.gasolina == 62.0 && it.autonomia == 340.0 && it.puertas == listOf("conductor", "baul") && it.mantenimientos!!.size == 1 } == true })
    run {
        // Con el código de MovilEstado: vencida, cerca (la marca x[4]) y lejana.
        val due = listOf(arrayOf<Any?>(-0.1, null, "Frenos", "¡Ya toca!", false), arrayOf<Any?>(0.4, null, "Lavar el carro", "1 día", true), arrayOf<Any?>(0.9, null, "SOAT", "20 días", false))
        fun ultimo() = movil.estado.ultimo.de(o.id)?.carro
        manda("estado", estado(c).put("mantenimientos", MovilEstado.texts(due, false)).put("pronto", MovilEstado.texts(due, true)))
        ok("pronto: llegan los que dice la pantalla, idénticos", hasta { ultimo()?.pronto == listOf("Frenos: ¡Ya toca!", "Lavar el carro: 1 día") } && ultimo()!!.mantenimientos!!.containsAll(ultimo()!!.pronto!!))
        ok("pronto: manda sobre los textos", ultimo()!!.porMirar() == listOf("Frenos: ¡Ya toca!", "Lavar el carro: 1 día"))
        manda("estado", estado(c).put("mantenimientos", MovilEstado.texts(due.takeLast(1), false)).put("pronto", MovilEstado.texts(due.takeLast(1), true)))
        ok("pronto vacío: nada que mirar", hasta { ultimo()?.pronto == emptyList<String>() } && ultimo()!!.porMirar().isEmpty())
        val sin = estado(c).put("pronto", JSONArray()); sin.remove("mantenimientos"); manda("estado", sin)
        ok("pronto vacío y sin mantenimientos: no quedan los viejos", hasta { ultimo()?.mantenimientos == null })
        manda("estado", estado(c))
        ok("sin pronto: se leen los textos", hasta { ultimo()?.let { it.pronto == null && it.porMirar() == listOf("Cambio de aceite: 300 km") } == true })
    }
    manda("musica", JSONObject().put("titulo", "Canción").put("artista", "Grupo").put("sonando", true)); ok("canción completa", hasta { movil.copiloto.suena.value?.titulo == "Canción" })
    manda("musica", JSONObject().put("titulo", "Emisora").put("sonando", true)); ok("11: sin artista", hasta { movil.copiloto.suena.value?.titulo == "Emisora" })
    manda("musica", JSONObject()); ok("11: no suena nada", hasta { movil.copiloto.suena.value?.titulo == null })
    var listos = 0
    fun viaje(km: Double, fin: Long) = JSONObject().put("id", "abc").put("inicio", 1000L).put("fin", fin).put("km", km).put("minutos", 12L)
    MovilConexion.send("viaje", viaje(4.4, 5000)) { listos++ }; ok("viaje: lo guarda y contesta «listo»", hasta { listos == 1 && movil.viajes.historial.de(o.id).size == 1 })
    MovilConexion.send("viaje", viaje(9.9, 9000)) { listos++ }; ok("9: el mismo viaje, ya completo, reemplaza", hasta { movil.viajes.historial.de(o.id).singleOrNull()?.km == 9.9 })
    manda("apagando", JSONObject().put("estado", estado(c))); ok("apagando", hasta { movil.estado.ultimo.de(o.id)?.apagado == true })
    movil.central.ajustar { it.con(Funcion.ARCHIVOS, true) }
    val r = movil.archivos.mandar(o.id, "../../x.apk", 3, "0") { ByteArray(3) }
    ok("19: un archivo, por ahora «apagada»", r is Respuesta.Rechazo && r.razon == Razon.APAGADA && p.oidos.any { it.startsWith("archivo") })

    println("== el PIN y el préstamo, con nuestro Prestado de verdad")
    suspend fun resumen(): Boolean { val s = Prestado.summaryFor(c, o.id) ?: return false; var t = false
        MovilConexion.send("resumenPrestado", JSONObject().put("desde", s.from).put("hasta", s.to).put("km", 12.6).put("minutos", s.ms / 60000).put("viajes", 2)) { Prestado.summaryTold(c, s.number); t = true }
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
    movil.destinos.mandar(o.id, Destino("Después")); ok("después de todo, un destino llega", hasta { p.oidos.any { it.contains("Después") } && movil.destinos.pendientes.de(o.id).isEmpty() })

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

/** Los viajes de verdad (MovilViajes) contra un celular que no los puede guardar. */
suspend fun viajes(amb: CoroutineScope) {
    println("== viajes que el celular no puede guardar")
    val alm = Mem(); var movil = strada.Movil(alm, RelojJvm, amb, "prueba", plazo = 3000); var puerto = CompletableDeferred<Int>(); var escucha = amb.launch { escuchar(movil.central, 0) { puerto.complete(it) } }
    val c = Context(); MovilViajes.open(c); val o = MovilClaves.offer(); movil.central.leerQr(MovilClaves.link(o, "x")); Pantalla(c, puerto.await()).busca(); hasta { MovilConexion.connected() == o.id && MovilClaves.offered() == null }
    val listos = java.util.concurrent.atomic.AtomicInteger()
    // lo mismo que MovilEstado.trips, que necesita la pantalla
    fun manda() { val l = MovilViajes.pending(o.id, true); for (i in 0 until l.length()) { val v = l.getJSONObject(i); val id = v.getString("id"); MovilConexion.send("viaje", v) { MovilViajes.done(o.id, id); listos.incrementAndGet() } } }
    fun faltan() = MovilViajes.pending(o.id, false).let { l -> (0 until l.length()).map { l.getJSONObject(it).getString("id") } }
    fun alla() = movil.viajes.historial.de(o.id).map { it.id }
    fun reinicia() { MovilConexion.stop(); for (f in listOf("p", "now")) MovilViajes::class.java.getDeclaredField(f).apply { isAccessible = true }.set(null, null); MovilViajes.open(c) }
    // dos viajes con la misma fecha equivocada
    repeat(2) { MovilViajes.rode(4000f, 600_000, true, o.id, 1_000_000); MovilViajes.cut() }; val ids = faltan()
    alm.llena = ".viajes"; manda(); ok("no los pudo guardar: no dice «listo» y aquí siguen los dos", hasta { alm.negadas.get() >= 1 } && !hasta(2) { listos.get() > 0 } && faltan() == ids && ids.toSet().size == 2 && alla().isEmpty())
    reinicia(); ok("la unidad se reinicia y siguen", faltan() == ids)
    hasta { movil.central.carros.value.conectado == null }; Pantalla(c, puerto.await()).busca(); hasta { MovilConexion.connected() == o.id }; val antes = alm.negadas.get(); manda()
    ok("se mandan otra vez y, si tampoco puede, siguen", hasta { alm.negadas.get() > antes } && !hasta(2) { listos.get() > 0 } && faltan() == ids)
    // el celular también se reinicia, ya con espacio
    reinicia(); escucha.cancelAndJoin(); alm.llena = ""; movil = strada.Movil(alm, RelojJvm, amb, "prueba", plazo = 3000); puerto = CompletableDeferred(); escucha = amb.launch { escuchar(movil.central, 0) { puerto.complete(it) } }
    Pantalla(c, puerto.await()).busca(); hasta { MovilConexion.connected() == o.id }; val copia = MovilViajes.pending(o.id, false); manda()
    ok("con espacio los guarda, dice «listo» y salen de aquí", hasta { listos.get() == 2 && faltan().isEmpty() } && alla().sorted() == ids.sorted())
    for (i in 0 until copia.length()) MovilConexion.send("viaje", copia.getJSONObject(i)) { listos.incrementAndGet() }     // como si el «listo» se hubiera perdido
    ok("si se perdió el «listo» y llegan repetidos, allá quedan dos", hasta { listos.get() == 4 } && alla().sorted() == ids.sorted())
}

/** Un tubo entre la pantalla y el celular que corta en un punto exacto. Las tramas de cada lado: 1 el saludo, 2 su «hola». */
class Tubo(val real: Int) {
    @Volatile var corta = ""; private val s = java.net.ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1")); val puerto get() = s.localPort; @Volatile var saludos = CopyOnWriteArrayList<String>()
    init { hilo { while (true) { val a = s.accept(); val m = corta; if (m == "sin el vivo del celular") corta = ""; hilo { une(a, Socket("127.0.0.1", real), m) } } } }
    private fun hilo(f: () -> Unit) = Thread { try { f() } catch (_: Exception) {} }.apply { isDaemon = true }.start()
    private fun une(carro: Socket, cel: Socket, modo: String) {
        hilo { pasa(carro, cel, if (modo == "el celular no guarda") 2 else 0, true) }; hilo { pasa(cel, carro, when (modo) { "la pantalla no guarda" -> 2; "sin el vivo del celular" -> 3; else -> 0 }, false) }
    }
    /** La trama número «pierde» no llega, y medio segundo después se corta. */
    private fun pasa(de: Socket, a: Socket, pierde: Int, saludo: Boolean) = try {
        val i = java.io.DataInputStream(de.getInputStream()); val o = java.io.DataOutputStream(a.getOutputStream()); var n = 0
        while (true) { val b = ByteArray(i.readInt()); i.readFully(b); n++
            if (n == 1 && saludo) saludos += String(b)
            if (n == pierde) { Thread.sleep(500); break }
            o.write(java.nio.ByteBuffer.allocate(4 + b.size).putInt(b.size).put(b).array()); o.flush() }
    } finally { de.close(); a.close() }
}

/** Punto 20: la clave del QR solo sirve para emparejar. */
suspend fun clave(falso: String, amb: CoroutineScope) {
    println("== la clave que se guarda no es la del QR (punto 20)")
    val alm = Mem(); val movil = strada.Movil(alm, RelojJvm, amb, "prueba", plazo = 3000); val puerto = CompletableDeferred<Int>(); amb.launch { escuchar(movil.central, 0) { puerto.complete(it) } }
    val c = Context(); val tubo = Tubo(puerto.await()); val p = Pantalla(c, tubo.puerto)
    fun aqui(id: String) = MovilClaves.all(c).find { it.id == id }?.key
    fun alla(id: String) = movil.central.carros.value.parejas.find { it.id == id }?.clave
    fun listos(id: String) = MovilConexion.connected() == id && movil.central.carros.value.conectado == id
    fun igual(o: MovilClaves.Phone) = aqui(o.id) != null && aqui(o.id).contentEquals(alla(o.id)) && !aqui(o.id).contentEquals(o.key)
    fun suelta(id: String) { MovilConexion.delete(c, id); runBlocking { movil.central.borrar(id) } }

    val o = MovilClaves.offer(); movil.central.leerQr(MovilClaves.link(o, "x")); p.busca()
    ok("nuestra pantalla y su app: la misma clave nueva en los dos lados", hasta { listos(o.id) } && igual(o) && tubo.saludos.last().contains("\"ec\""))
    ok("su app avisa que guardó, y el QR deja de valer aquí", hasta { MovilClaves.offered() == null })
    ok("la del QR no queda escrita en ninguno de los dos, y la nuestra solo donde Android no copia", !disco(c).contains(MovilCifra.b64(o.key)) && disco(c).contains(MovilCifra.b64(aqui(o.id)!!)) && !c.files.toString().contains(MovilCifra.b64(aqui(o.id)!!)) && !alm.t.toString().contains(MovilCifra.b64(o.key)))
    MovilConexion.stop(); hasta { movil.central.carros.value.conectado == null }; tubo.saludos.clear(); p.busca()
    ok("al volver se conectan con la guardada, sin «ec»", hasta { listos(o.id) } && tubo.saludos.isNotEmpty() && tubo.saludos.none { it.contains("\"ec\"") })

    // la foto del QR, después: haciéndose pasar por el celular y haciéndose pasar por la pantalla
    MovilConexion.stop(); val f = Falso(falso, MovilClaves.link(o, "x")); hasta { f.dijo("espera") }; val q = Pantalla(c, MovilConexion.PORT); q.busca()
    ok("foto del QR, de celular falso: nuestra pantalla no se conecta", hasta { f.dijo("no hay clave guardada") } && MovilConexion.connected() == null); f.cierra(); MovilConexion.stop()
    for (ec in listOf(false, true)) {
        val entro = try { val s = Sesion.comoCarro(llamar("127.0.0.1", tubo.real), o.id, o.key, emparejando = ec); s.enviar(Hola("Intruso", "1")); s.recibir(); s.recibir(); true } catch (_: Exception) { false }
        ok("foto del QR, de pantalla falsa${if (ec) ", pidiendo emparejar otra vez" else ""}: su app no la deja", !entro && movil.central.carros.value.conectado == null)
    }
    p.busca(); ok("y los de verdad siguen conectándose", hasta { listos(o.id) }); suelta(o.id)

    for (modo in listOf("el celular no guarda", "la pantalla no guarda")) {
        MovilConexion.stop(); hasta { movil.central.carros.value.conectado == null }; tubo.corta = modo; val x = MovilClaves.offer(); movil.central.leerQr(MovilClaves.link(x, "x")); p.busca()
        val medio = hasta { if (modo == "el celular no guarda") aqui(x.id) != null && alla(x.id) == null else aqui(x.id) == null && alla(x.id) != null }; val vieja = aqui(x.id) ?: alla(x.id)
        tubo.corta = ""; val junto = hasta { listos(x.id) && igual(x) }
        ok("corte entre los dos guardados, $modo: queda a medias, se repite y vale la última", medio && junto && !aqui(x.id).contentEquals(vieja))
        ok("y el QR deja de valer", hasta { MovilClaves.offered() == null }); suelta(x.id)
    }

    println("== el celular no reconoce su red y cuelga sin saludar, hasta que tocan «Permitir esta red»")
    val permitida = java.util.concurrent.atomic.AtomicBoolean(false); val colgadas = java.util.concurrent.atomic.AtomicInteger(); val otroPuerto = CompletableDeferred<Int>()
    amb.launch { escuchar(movil.central, 0, { _, _ -> permitida.get().also { si -> if (!si) colgadas.incrementAndGet() } }) { otroPuerto.complete(it) } }
    MovilConexion.stop(); hasta { movil.central.carros.value.conectado == null }; val red = Pantalla(c, otroPuerto.await()); val y = MovilClaves.offer(); movil.central.leerQr(MovilClaves.link(y, "x")); red.busca()
    ok("al emparejar insiste sola y dice que miren el celular", hasta { colgadas.get() >= 4 && MovilConexion.knocked })
    var desde = System.nanoTime(); permitida.set(true); val entro = hasta { listos(y.id) && igual(y) }; println("     al permitirla tardó ${(System.nanoTime() - desde) / 1_000_000} ms")
    ok("al permitirla se empareja sola, y el aviso se quita", entro && !MovilConexion.knocked)
    MovilConexion.stop(); hasta { movil.central.carros.value.conectado == null }; permitida.set(false); val antes = colgadas.get(); red.busca(); hasta(12) { colgadas.get() >= antes + 2 }
    desde = System.nanoTime(); permitida.set(true); val volvio = hasta(15) { listos(y.id) }; val ms = (System.nanoTime() - desde) / 1_000_000; println("     ya emparejado tardó $ms ms")
    ok("ya emparejado también vuelve sola, en menos de 12 segundos", volvio && ms < 12_000); suelta(y.id)

    println("== corte después de que el celular oyó nuestro «vivo» y antes de que llegue el suyo (punto 22)")
    var entraron = 0; var enOrden = 0; var olvidadas = 0; var peor = 0L; val veces = 30
    repeat(veces) {
        MovilConexion.stop(); hasta { movil.central.carros.value.conectado == null }; tubo.saludos.clear(); tubo.corta = "sin el vivo del celular"
        val x = MovilClaves.offer(); movil.central.leerQr(MovilClaves.link(x, "x")); p.busca()
        hasta { tubo.saludos.size >= 2 }; val t = System.nanoTime(); if (hasta(15) { tubo.saludos.size >= 2 && listos(x.id) && igual(x) }) entraron++
        peor = maxOf(peor, (System.nanoTime() - t) / 1_000_000); if (hasta(1) { MovilClaves.offered() == null }) olvidadas++
        val orden = tubo.saludos.map { it.contains("\"ec\"") }; if (orden == listOf(true, false)) enOrden++ else println("     vez ${it + 1}: ec=$orden"); suelta(x.id)
    }
    println("     lo que más tardó en entrar, desde el segundo saludo: $peor ms")
    ok("$veces cortes: entra siempre ($entraron)", entraron == veces); ok("y siempre al primer reintento, con la guardada ($enOrden)", enOrden == veces); ok("y ahí mismo olvida la del QR ($olvidadas)", olvidadas == veces)

    println("== un emparejamiento de la alfa 1 o la 2")
    MovilConexion.stop(); hasta { movil.central.carros.value.conectado == null }; val v = MovilClaves.offer(); movil.central.leerQr(MovilClaves.link(v, "x")); p.busca(); hasta { listos(v.id) && MovilClaves.offered() == null }
    MovilConexion.stop(); hasta { movil.central.carros.value.conectado == null }
    val viejo = Mem(); alm.t.forEach { (n, d) -> viejo.t[n] = if (n.endsWith(".pareja")) d.replace(Regex(",\"v\":2"), "") else d }   // así quedaba guardado antes de la alfa 3
    val cambio = viejo.t[v.id + ".pareja"] != alm.t[v.id + ".pareja"]
    val nuevo = strada.Movil(viejo, RelojJvm, amb, "prueba", plazo = 3000); val puertoN = CompletableDeferred<Int>(); amb.launch { escuchar(nuevo.central, 0) { puertoN.complete(it) } }; val pn = Pantalla(c, puertoN.await())
    ok("su app no usa esa clave y pide emparejar otra vez", cambio && nuevo.central.carros.value.let { it.general.repetir && it.parejas.isEmpty() })
    pn.busca(); ok("nuestra pantalla no entra, y lo dice", hasta(25) { MovilConexion.refused } && MovilConexion.connected() == null && nuevo.central.carros.value.conectado == null)
    val w = MovilClaves.offer(); nuevo.central.leerQr(MovilClaves.link(w, "x")); pn.busca()
    ok("al emparejar otra vez entra, y los dos avisos se quitan", hasta(10) { MovilConexion.connected() == w.id && nuevo.central.carros.value.conectado == w.id } && !MovilConexion.refused && !nuevo.central.carros.value.general.repetir)
    MovilConexion.delete(c, v.id); MovilConexion.delete(c, w.id); MovilConexion.stop()

    println("== el filtro de la misma subred, con su propia cuenta")
    for ((prefijo, entra) in listOf(24 to false, 8 to true)) {                 // 127.0.0.1 le habla a 127.0.1.1: con 24 son dos redes; con 8, la misma
        val pu = CompletableDeferred<Int>(); val vistas = CopyOnWriteArrayList<String>(); val escucha = amb.launch { escuchar(movil.central, 0, { a, b -> vistas += "$a $b"; mismaRed(a, b, prefijo) }) { pu.complete(it) } }
        val ps = Pantalla(c, pu.await(), "127.0.1.1"); val z = MovilClaves.offer(); movil.central.leerQr(MovilClaves.link(z, "x")); ps.busca()
        if (entra) ok("en la misma subred se empareja y queda conectada", hasta { listos(z.id) && igual(z) }) else ok("desde otra subred no entra, y la ventana del código lo dice", hasta { vistas.size >= 3 && MovilConexion.knocked } && MovilConexion.connected() == null)
        if (vistas.none { it.contains("127.0.1.1") && it.contains("127.0.0.1") }) ok("direcciones de la prueba: $vistas", false)
        MovilConexion.stop(); suelta(z.id); MovilClaves.withdraw(); escucha.cancelAndJoin()
    }

    println("== su pantalla de mentira y nuestro celular de mentira")
    val pan = PantallaDeMentira(amb); val par = pan.mostrarQr(); val g = Falso(falso, Qr.escribir(par)); hasta { g.dijo("espera") }
    val con = pan.conectar("127.0.0.1", par.id); ok("se emparejan con «ec»", hasta { con.celular.hola != null && g.dijo("oye hola") } && !con.celular.pareja.clave.contentEquals(par.clave))
    g.di("""destino {"texto":"Sitio"}"""); hasta { con.celular.destinos.size == 1 }; con.cortar(); delay(300)
    val otra = pan.conectar("127.0.0.1", par.id); ok("y se reconectan con la guardada", otra.sesion.porGuardar == null && run { g.di("""destino {"texto":"Otro"}"""); hasta { otra.celular.destinos.size == 2 } }); g.cierra()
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
    ok("8: " + (if (modo == "--callado") "prometió «vivo» y enmudeció" else "nunca dijo «vivo», y callado") + ": se corta a los $corte s", corte in 63..67)
    f.cierra()
}
