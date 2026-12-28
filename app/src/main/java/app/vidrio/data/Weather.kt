package app.vidrio.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.vidrio.music.CoverVideo
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class City(val name: String, val region: String, val lat: Double, val lon: Double)

/** Clima de Open-Meteo, gratis y sin cuenta. Usa la ciudad que escribe la persona, no la ubicación del celular. */
object Weather {
    data class Hour(val at: java.time.LocalDateTime, val degrees: Int, val sky: String)
    data class Now(val degrees: Int, val sky: String)

    private const val AGENT = "Vidrio launcher"
    var now by mutableStateOf<Now?>(null); internal set
    var hours by mutableStateOf<List<Hour>>(emptyList()); internal set
    /** De qué ciudad es lo que hay y cuándo llegó. */
    internal var of = ""
    private var at = 0L
    private const val OLD_MS = 3 * 3_600_000L
    /** Cinco horas, de dos en dos, desde [now]. */
    fun ahead(now: java.time.LocalDateTime): List<Hour> = hours.filter { it.at.plusHours(1).isAfter(now) }.filterIndexed { i, _ -> i % 2 == 0 }.take(5).takeIf { it.size > 1 }.orEmpty()

    fun parse(saved: String): City? = saved.split(';').takeIf { it.size == 3 }?.let { (n, a, b) -> City(n, "", a.toDoubleOrNull() ?: return null, b.toDoubleOrNull() ?: return null) }
    /** Con dos decimales basta: es el centro de la ciudad. */
    fun pack(c: City): String = String.format(Locale.US, "%s;%.2f;%.2f", c.name.replace(';', ' '), c.lat, c.lon)

    suspend fun search(text: String): List<City> = withContext(Dispatchers.IO) {
        if (text.trim().length < 2) return@withContext emptyList()
        cities(CoverVideo.get("https://geocoding-api.open-meteo.com/v1/search?count=6&language=es&format=json&name=" + URLEncoder.encode(text.trim(), "UTF-8"), AGENT))
    }

    fun cities(json: String): List<City> {
        val a = JSONObject(json).optJSONArray("results") ?: return emptyList()
        return (0 until a.length()).map { a.getJSONObject(it) }.map { City(it.getString("name"), listOf(it.optString("admin1"), it.optString("country")).filter(String::isNotEmpty).joinToString(", "), it.getDouble("latitude"), it.getDouble("longitude")) }
    }

    fun read(json: String): Now = JSONObject(json).getJSONObject("current").let { Now(it.getDouble("temperature_2m").roundToInt(), sky(it.getInt("weather_code"))) }

    fun readHours(json: String): List<Hour> = JSONObject(json).optJSONObject("hourly")?.let { h ->
        val t = h.getJSONArray("time"); val d = h.getJSONArray("temperature_2m"); val s = h.getJSONArray("weather_code")
        (0 until t.length()).filter { !d.isNull(it) && !s.isNull(it) }.map { Hour(when (val x = t.get(it)) { is Number -> java.time.Instant.ofEpochSecond(x.toLong()).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime(); else -> java.time.LocalDateTime.parse(x.toString()) }, d.getDouble(it).roundToInt(), sky(s.getInt(it))) }
    }.orEmpty()

    /** Si falla la red, prueba otras tres veces y deja el último dato mientras no sea viejo. */
    suspend fun refresh(saved: String) {
        val c = parse(saved) ?: run { clear(); return }
        // Lo que había era de otra ciudad.
        if (of.isNotEmpty() && of != saved) clear()
        repeat(4) { n ->
            val got = withContext(Dispatchers.IO) { runCatching { CoverVideo.get("https://api.open-meteo.com/v1/forecast?latitude=${c.lat}&longitude=${c.lon}&current=temperature_2m,weather_code&hourly=temperature_2m,weather_code&forecast_hours=14&timezone=auto&timeformat=unixtime", AGENT).let { read(it) to readHours(it) } }.getOrNull() }
            if (got != null) { now = got.first; hours = got.second; of = saved; at = System.currentTimeMillis(); return }
            if (at > 0 && System.currentTimeMillis() - at > OLD_MS) clear()
            delay(30_000L * (n + 1))
        }
    }
    private fun clear() { now = null; hours = emptyList(); of = ""; at = 0 }

    /** Códigos de la Organización Meteorológica Mundial. */
    fun sky(code: Int): String = when (code) {
        0 -> "Despejado"; 1, 2 -> "Algo nublado"; 3 -> "Nublado"; 45, 48 -> "Niebla"; in 51..57 -> "Llovizna"; in 61..67, in 80..82 -> "Lluvia"
        in 71..77, 85, 86 -> "Nieve"; in 95..99 -> "Tormenta"; else -> ""
    }
}
