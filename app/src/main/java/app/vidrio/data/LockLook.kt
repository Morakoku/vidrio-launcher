package app.vidrio.data

import org.json.JSONObject

/** [left]: hora, fecha y frase van contra el borde izquierdo. */
enum class LockFace(val title: String, val left: Boolean = false) {
    Big("Grande"), Thin("Fina"), Stacked("En dos filas"), Side("A la izquierda", true), Small("Pequeña"),
    Serif("Con serifa"), Tall("Angosta"), Outline("Solo el borde"), Hands("De agujas"), Words("En palabras", true), Low("Abajo", true),
}
enum class LockTint(val title: String) { White("Blanco"), Photo("Del fondo"), Music("De la carátula") }
enum class LockBack(val title: String) { Home("El del inicio"), Photo("Otra foto"), Several("Varias que cambian"), Cover("La carátula") }
/** Cuándo se le pide a Android que muestre la huella o la clave. */
enum class LockAsk(val title: String) { Touch("Al deslizar o tocar"), Wake("Al encender") }
/** Hora a la vista con la pantalla casi apagada. */
enum class Always(val title: String) { Off("Nunca"), Ten("10 minutos"), Charging("Mientras carga"), Yes("Siempre") }

/** Un aspecto completo para elegir de una vez. No toca los botones, la frase, la foto propia ni la huella. */
data class LockSkin(val title: String, val face: LockFace, val tint: LockTint = LockTint.White, val cover: Boolean = false, val size: Float = 1f, val shade: Float = 0f, val blur: Float = 0f) {
    fun dress(l: LockLook) = l.copy(face = face, tint = tint, size = size, shade = shade, blur = blur, back = if (cover) LockBack.Cover else if (l.back != LockBack.Cover) l.back else if (l.photoAt > 0) LockBack.Photo else if (l.many > 0) LockBack.Several else LockBack.Home)

    companion object {
        val all = listOf(
            LockSkin("Clásica", LockFace.Big), LockSkin("Revista", LockFace.Serif, LockTint.Photo), LockSkin("Cartel", LockFace.Tall, size = 1.2f, shade = .15f),
            LockSkin("Borde", LockFace.Outline, size = 1.1f, shade = .1f), LockSkin("Agujas", LockFace.Hands, blur = .7f, shade = .15f), LockSkin("En palabras", LockFace.Words, LockTint.Photo, shade = .25f),
            LockSkin("Abajo", LockFace.Low), LockSkin("Disco", LockFace.Stacked, LockTint.Music, cover = true), LockSkin("Noche", LockFace.Thin, shade = .65f),
        )
    }
}

private val COUNT = "cero una dos tres cuatro cinco seis siete ocho nueve diez once doce trece catorce quince dieciséis diecisiete dieciocho diecinueve veinte veintiuno veintidós veintitrés veinticuatro veinticinco veintiséis veintisiete veintiocho veintinueve".split(' ')
/** La hora como se dice, en tres renglones: «Son las», «tres», «y cinco». */
fun timeInWords(hour: Int, minute: Int): List<String> {
    val h = (hour + 11) % 12 + 1
    val m = when (minute) {
        0 -> "en punto"; 1 -> "y uno"; 15 -> "y cuarto"; 30 -> "y media"; in 2..29 -> "y " + COUNT[minute]
        else -> "y " + listOf("treinta", "cuarenta", "cincuenta")[minute / 10 - 3] + when (minute % 10) { 0 -> ""; 1 -> " y uno"; else -> " y " + COUNT[minute % 10] }
    }
    return listOf(if (h == 1) "Es la" else "Son las", COUNT[h], m)
}

/** Cómo se ve y qué hace la pantalla de bloqueo. Se guarda entero en un solo ajuste. */
data class LockLook(
    val face: LockFace = LockFace.Big, val size: Float = 1f, val tint: LockTint = LockTint.White,
    val back: LockBack = LockBack.Home, val photoAt: Long = 0, val shade: Float = 0f, val blur: Float = 0f,
    /** Botones de las esquinas: [TORCH], [CAMERA], una aplicación o vacío. */
    val left: String = TORCH, val right: String = CAMERA,
    val note: String = "", val ask: LockAsk = LockAsk.Touch, val always: Always = Always.Off,
    /** Cuántas fotos se turnan y cuándo se eligieron. */
    val many: Int = 0, val manyAt: Long = 0,
) {
    /** Una por renglón en [note]. */
    val phrases: List<String> get() = note.split('\n').filter { it.isNotBlank() }
    fun phrase(day: java.time.LocalDate): String = phrases.let { if (it.isEmpty()) "" else it[Math.floorMod(day.toEpochDay(), it.size.toLong()).toInt()] }

    fun write(): String = JSONObject().put("face", face.name).put("size", size.toDouble()).put("tint", tint.name).put("back", back.name).put("photoAt", photoAt).put("shade", shade.toDouble()).put("blur", blur.toDouble())
        .put("left", left).put("right", right).put("note", note).put("ask", ask.name).put("always", always.name).put("many", many).put("manyAt", manyAt).toString()

    companion object {
        /** Cuántas fotos se pueden turnar. */
        const val MOST = 8
        const val TORCH = "linterna"
        const val CAMERA = "cámara"

        /** [old] es lo que valía antes de que esto existiera. Lo que falte o esté dañado queda como de fábrica. */
        fun read(text: String, old: LockLook = LockLook()): LockLook {
            val j = runCatching { JSONObject(text) }.getOrNull() ?: return old
            fun <T : Enum<T>> pick(all: List<T>, name: String, first: T) = all.firstOrNull { it.name == j.optString(name) } ?: first
            fun part(name: String, first: Float, low: Float, high: Float) = j.optDouble(name, first.toDouble()).toFloat().let { if (it.isNaN()) first else it.coerceIn(low, high) }
            return LockLook(
                pick(LockFace.entries, "face", old.face), part("size", 1f, .7f, 1.2f), pick(LockTint.entries, "tint", old.tint), pick(LockBack.entries, "back", old.back), j.optLong("photoAt"), part("shade", 0f, 0f, .7f), part("blur", 0f, 0f, 1f),
                j.optString("left", old.left), j.optString("right", old.right), j.optString("note"), pick(LockAsk.entries, "ask", old.ask), pick(Always.entries, "always", old.always),
                j.optInt("many").coerceIn(0, MOST), j.optLong("manyAt"),
            )
        }
    }
}
