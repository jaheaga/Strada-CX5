// La pantalla de StradaAuto y StradaMobile, cada una con su código de verdad. Se corre con movil-cruce.sh; todos los datos son inventados.
// Está en este paquete para poder usar nuestras clases, que no son públicas.
package com.stradaos.launcher
import android.content.Context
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
var fallas = 0; var bien = 0; @Volatile var sinPin = false
fun ok(q: String, si: Boolean) { println((if (si) "BIEN  | " else "FALLA | ") + q); if (si) bien++ else fallas++ }
suspend fun hasta(q: () -> Boolean): Boolean { repeat(300) { if (q()) return true; delay(20) }; return false }

fun main(a: Array<String>) = runBlocking {
    val amb = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    println("== la pantalla de StradaAuto contra el núcleo de StradaMobile")
    val movil = strada.Movil(Mem(), RelojJvm, amb, "prueba", plazo = 3000); val puerto = CompletableDeferred<Int>()
    amb.launch { escuchar(movil.central, 0) { puerto.complete(it) } }; val p = puerto.await()
    val c = Context(); val oidos = CopyOnWriteArrayList<String>()
    MovilConexion.oyente = object : MovilConexion.Oyente {
        override fun funciones() = arrayOf("destinos", "copiloto", "estado", "viajes", "reuniones")
        override fun mensaje(id: String, t: String, n: Long, d: JSONObject) { oidos += "$t $d"; val no = if (t == "prestado" && sinPin && d.optBoolean("si") && !d.has("pin")) "sin pin" else null; MovilConexion.send(if (no == null) "listo" else "no", JSONObject().put("n", n).put("razon", no), null) }
        override fun cambio() {}
    }
    val red = object : MovilConexion.Red { override fun puerta() = "127.0.0.1"; override fun enchufe() = Socket(); override fun puerto() = p }
    val o = MovilClaves.offer(); val qr = MovilClaves.link(o, "Carro de prueba · 1")
    val (l, par) = movil.central.leerQr(qr)
    ok("lee nuestro QR, con el nombre", l == Lectura.BIEN && par!!.nombre == "Carro de prueba · 1")
    MovilConexion.start(c, red, "1.5.0")
    ok("se emparejan y se conectan", hasta { MovilConexion.connected() == o.id && movil.central.carros.value.conectado == o.id } && MovilClaves.all(c).size == 1)
    movil.destinos.mandar(Destino("Sitio inventado", 4.7, -74.1, "Prueba"))
    ok("destino: llega y el celular recibe el «listo»", hasta { oidos.any { it.startsWith("destino") && it.contains("Sitio inventado") } } && hasta { movil.destinos.pendientes.de(o.id).isEmpty() })
    val m = MovilDestino.read(JSONObject(oidos.first { it.startsWith("destino") }.substringAfter(' ')))
    ok("y nuestro lector lo entiende", m != null && m.point() && MovilDestino.uri("com.waze", m) == "waze://?ll=4.700000,-74.100000&navigate=yes")
    movil.copiloto.musica(Orden.PAUSA); movil.copiloto.volumen(1)
    ok("música y volumen", hasta { oidos.any { it.startsWith("musica") && it.contains("pausa") } && oidos.any { it.startsWith("volumen") && it.contains("1") } })
    val estado = JSONObject().put("prestado", false).put("gasolina", 62).put("autonomia", 340).put("km", 12345).put("puertas", MovilEstado.doors(0x88)).put("luces", true)
        .put("mantenimientos", JSONArray().put("Cambio de aceite: 300 km")).put("hora", System.currentTimeMillis())
    MovilConexion.send("estado", estado, null)
    ok("estado: todos los datos", hasta { movil.estado.ultimo.de(o.id)?.carro?.let { it.gasolina == 62.0 && it.autonomia == 340.0 && it.puertas == listOf("conductor", "baul") && it.mantenimientos!!.size == 1 } == true })
    MovilConexion.send("musica", JSONObject().put("titulo", "Canción").put("artista", "Grupo").put("sonando", true), null)
    ok("canción completa", hasta { movil.copiloto.suena.value?.titulo == "Canción" })
    MovilConexion.send("musica", JSONObject().put("titulo", "Emisora").put("sonando", true), null)
    ok("canción sin artista (precisión 11)", hasta { movil.copiloto.suena.value?.titulo == "Emisora" })
    MovilConexion.send("musica", JSONObject(), null); ok("no suena nada: {} (precisión 11)", hasta { movil.copiloto.suena.value?.titulo == null })
    var listos = 0
    fun viaje(km: Double, fin: Long) = JSONObject().put("id", "abc").put("inicio", 1000L).put("fin", fin).put("km", km).put("minutos", 12L)
    MovilConexion.send("viaje", viaje(4.4, 5000)) { listos++ }
    ok("viaje: lo guarda y contesta «listo»", hasta { listos == 1 && movil.viajes.historial.de(o.id).size == 1 })
    MovilConexion.send("viaje", viaje(9.9, 9000)) { listos++ }
    ok("el mismo viaje, ya completo, reemplaza (precisión 9)", hasta { movil.viajes.historial.de(o.id).singleOrNull()?.km == 9.9 })
    MovilConexion.send("apagando", JSONObject().put("estado", estado), null); ok("apagando", hasta { movil.estado.ultimo.de(o.id)?.apagado == true })
    movil.prestamo.prestar(o.id, true); ok("prestar desde el celular", hasta { oidos.any { it.startsWith("prestado") && it.contains("true") } && !movil.prestamo.estado.de(o.id).porAvisar })
    movil.prestamo.prestar(o.id, false); var res = false
    MovilConexion.send("resumenPrestado", JSONObject().put("desde", 1L).put("hasta", 2L).put("km", 12.6).put("minutos", 33L).put("viajes", 2)) { res = true }
    ok("resumen del préstamo, con «listo»", hasta { res && movil.prestamo.estado.de(o.id).resumen?.viajes == 2 })
    movil.prestamo.prestar(o.id, true); hasta { !movil.prestamo.estado.de(o.id).porAvisar }
    MovilConexion.send("estado", estado, null); delay(500)
    ok("el dueño terminó con el PIN: el celular vuelve a mandar destinos (precisión 10)", hasta { !movil.central.callado(o.id) })
    sinPin = true; movil.prestamo.prestar(o.id, true); delay(300)
    ok("sin ningún PIN no queda prestado en el celular (precisión 18)", hasta { !movil.central.callado(o.id) }); sinPin = false
    ok("nada quedó ilegible y sigue conectado", MovilConexion.connected() == o.id)
    MovilConexion.delete(c, o.id); ok("borrado aquí: se corta allá", hasta { movil.central.carros.value.conectado == null })
    val o2 = MovilClaves.offer(); movil.central.leerQr(MovilClaves.link(o2, "x")); MovilConexion.start(c, red, "1.5.0"); hasta { MovilConexion.connected() == o2.id }
    movil.central.borrar(o2.id); ok("borrado allá: se corta aquí y no vuelve", hasta { MovilConexion.connected() == null } && run { MovilConexion.start(c, red, "1"); delay(800); MovilConexion.connected() == null })

    println("== la pantalla de mentira de StradaMobile contra nuestro celular de mentira")
    val pan = PantallaDeMentira(amb); val q = pan.mostrarQr()
    val py = ProcessBuilder("python3", "-u", a[0], Qr.escribir(q), "Celular de prueba").redirectErrorStream(true).start(); val dijo = CopyOnWriteArrayList<String>()
    Thread { py.inputStream.bufferedReader().forEachLine { dijo += it } }.apply { isDaemon = true }.start()
    ok("arranca", hasta { dijo.any { it.contains("espera") } })
    val con = pan.conectar("127.0.0.1", q.id); ok("se conectan", hasta { con.celular.hola?.app == "StradaMobile" && dijo.any { it.contains("oye hola") } })
    fun di(s: String) { py.outputStream.write((s + "\n").toByteArray()); py.outputStream.flush() }
    di("""destino {"lat":4.7,"lon":-74.1,"texto":"Sitio"}"""); ok("nuestro destino", hasta { con.celular.destinos.singleOrNull()?.texto == "Sitio" } && hasta { dijo.any { it.contains("oye listo") } })
    di("""musica {"orden":"siguiente"}"""); di("""volumen {"paso":-1}"""); ok("música y volumen", hasta { con.celular.ordenes == listOf("SIGUIENTE", "VOLUMEN-1") })
    con.viaje(Viaje("v1", 1, 2, 3.0, 4.0)); ok("viaje: nuestro «listo» lo saca de la cola", hasta { con.celular.viajesPorMandar.isEmpty() })
    di("""prestado {"si":true}"""); di("""prestado {"si":false}"""); ok("préstamo y resumen", hasta { dijo.any { it.contains("oye resumenPrestado") } })
    py.destroy(); println("bien $bien · fallas $fallas"); System.exit(if (fallas == 0) 0 else 1)
}
