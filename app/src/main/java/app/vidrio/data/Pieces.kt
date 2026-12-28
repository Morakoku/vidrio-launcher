package app.vidrio.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Lo que puede salir en el buscador antes de escribir, de arriba abajo. [on]: encendida de fábrica. */
enum class FindPart(override val title: String, override val on: Boolean = false) : Piece {
    Recent("Búsquedas recientes", true), Today("Hoy: cita, clima y batería"), Actions("Atajos de tus aplicaciones"), People("Personas de siempre"), Clip("Lo que copiaste"),
    Tools("Botones rápidos"), Song("Lo que suena"), Apps("Aplicaciones para este momento", true), Where("Elegir dónde buscar", true),
}
/** Lo que puede salir en la pantalla de bloqueo debajo de la hora. Todo apagado: lo ve cualquiera. */
enum class LockPart(override val title: String, override val on: Boolean = false) : Piece {
    Hours("Clima por horas"), Event("Próxima cita"), Alarm("Próxima alarma"), Battery("Batería"), Count("Cuenta regresiva"), Todo("Pendientes"), Apps("Fila de aplicaciones"), Tools("Botones rápidos"),
}
interface Piece { val title: String; val on: Boolean; val name: String }

/** El orden y lo encendido según lo guardado; lo que sea nuevo va al final, como venga de fábrica. */
fun <T : Piece> piecesOf(saved: List<String>, all: List<T>): List<Pair<T, Boolean>> {
    val known = saved.mapNotNull { s -> all.firstOrNull { it.name == s.removePrefix("-") }?.let { it to !s.startsWith("-") } }.distinctBy { it.first }
    return known + all.filter { p -> known.none { it.first == p } }.map { it to it.on }
}
fun packPieces(v: List<Pair<Piece, Boolean>>) = v.map { (p, on) -> if (on) p.name else "-" + p.name }

/** Un pendiente y si ya está hecho. */
data class Todo(val text: String, val done: Boolean = false) {
    companion object {
        const val MOST = 5
        fun read(s: String): List<Todo> = runCatching { JSONArray(s).let { a -> (0 until a.length()).map { a.getJSONObject(it) }.map { Todo(it.getString("t"), it.optBoolean("d")) } } }.getOrDefault(emptyList())
        fun write(v: List<Todo>): String = JSONArray(v.map { JSONObject().put("t", it.text).put("d", it.done) }).toString()
    }
}

/** Cuántos días faltan y qué se dice al lado; nulo si no hay fecha o ya pasó. */
fun countdown(name: String, day: String, today: LocalDate): Pair<String, String>? {
    val left = runCatching { ChronoUnit.DAYS.between(today, LocalDate.parse(day)) }.getOrNull()?.takeIf { it >= 0 } ?: return null
    val what = name.trim()
    return when (left) { 0L -> "Hoy" to if (what.isEmpty()) "es el día" else "es $what"; 1L -> "1" to if (what.isEmpty()) "día" else "día para $what"; else -> left.toString() to if (what.isEmpty()) "días" else "días para $what" }
}

/** Qué se puede hacer con lo que la persona copió. */
enum class Copied { Link, Phone, Text }
fun copiedKind(text: String): Copied {
    val t = text.trim()
    return if (t.length < 2000 && Regex("""https?://\S+|(?:[\w-]+\.)+[a-z]{2,}(?:/\S*)?""", RegexOption.IGNORE_CASE).matches(t)) Copied.Link
    else if (t.length <= 24 && Regex("""\+?[\d\s().-]+""").matches(t) && t.count(Char::isDigit) in 7..15) Copied.Phone else Copied.Text
}

/**
 * El resultado de una cuenta escrita como en Colombia o Venezuela: «25.000 x 3», «20 % de 50.000», «(3,5+2)*4».
 * Nulo si no es una cuenta completa.
 */
fun solve(text: String): String? {
    val s = text.lowercase().trim()
    // Una fecha o un teléfono con guiones no son cuentas.
    if (s.length !in 3..80 || Regex("""\d+([-/])\d+\1\d+""").matches(s)) return null
    val clean = s.replace("% de", "%*").replace(Regex("""%\s+de\s+"""), "%*").replace('×', '*').replace('x', '*').replace('÷', '/').replace(':', '/').replace('−', '-').replace(" ", "")
    if (!Regex("""[\d.,+\-*/()%]+""").matches(clean) || !Regex("""[\d)%][+\-*/][\d(.,+-]""").containsMatchIn(clean)) return null
    var i = 0
    fun number(): Double {
        val from = i
        while (i < clean.length && (clean[i].isDigit() || clean[i] == '.' || clean[i] == ',')) i++
        val n = clean.substring(from, i)
        // El punto separa miles si detrás van justo tres cifras; si no, es decimal.
        val plain = if (Regex("""[1-9]\d{0,2}(\.\d{3})+(,\d+)?""").matches(n)) n.replace(".", "").replace(',', '.') else n.replace(',', '.')
        return plain.toDouble()
    }
    lateinit var sum: () -> Double
    /** Lo último leído fue un porcentaje suelto: sumado o restado es una parte de lo que va, como en una calculadora. */
    var lone = false
    fun atom(): Double {
        val c = clean[i]
        lone = false
        var v = if (c == '-') { i++; -atom() } else if (c == '+') { i++; atom() } else if (c == '(') { i++; sum().also { require(clean[i] == ')'); i++ } } else number()
        while (i < clean.length && clean[i] == '%') { v /= 100; i++; lone = true }
        return v
    }
    fun product(): Double { var v = atom(); while (i < clean.length && clean[i] in "*/") { val o = clean[i++]; val b = atom(); v = if (o == '*') v * b else v / b; lone = false }; return v }
    sum = { var v = product(); while (i < clean.length && clean[i] in "+-") { val o = clean[i++]; val b = product().let { if (lone) v * it else it }; v = if (o == '+') v + b else v - b; lone = false }; v }
    val v = runCatching { sum().also { require(i == clean.length && it.isFinite() && kotlin.math.abs(it) < 1e15) } }.getOrNull() ?: return null
    return java.text.DecimalFormat("#,##0.######", java.text.DecimalFormatSymbols(java.util.Locale.ROOT).apply { groupingSeparator = '.'; decimalSeparator = ',' }).format(v + 0.0).let { if (it == "-0") "0" else it }
}

/** Las aplicaciones más probables a esta hora: pesa más lo que se abre en esta parte del día. */
fun likely(uses: Map<String, Int>, hours: Map<String, Int>, hour: Int): List<String> = uses.keys.sortedByDescending { k -> (hours["$k@${hour / 4}"] ?: 0) * 4 + uses.getValue(k) }
