package app.vidrio.data

import org.json.JSONObject

/** La configuración en un archivo de texto. No incluye la foto de fondo ni cuánto se usa cada aplicación. */
object Backup {
    private val skip = setOf("wallpaper", "uses")

    fun write(all: Map<String, *>): String = JSONObject().put("vidrio", 1).put("ajustes", JSONObject().apply {
        all.filterKeys { it !in skip }.forEach { (k, v) ->
            // Con su tipo: al leerlo, «1» podría ser entero, decimal o texto.
            when (v) { is Boolean -> put(k, "b:$v"); is Int -> put(k, "i:$v"); is Float -> put(k, "f:$v"); is String -> put(k, "s:$v") }
        }
    }).toString(2)

    /** Los ajustes del archivo, o nulo si no es una copia de este launcher. [types] dice qué tipo espera cada ajuste. */
    fun read(text: String, types: Map<String, Char>): Map<String, Any>? = runCatching {
        val o = JSONObject(text)
        require(o.getInt("vidrio") == 1)
        val a = o.getJSONObject("ajustes")
        a.keys().asSequence().filter { it !in skip }.mapNotNull { k ->
            val s = a.getString(k); val v = s.drop(2)
            if (s.isEmpty() || types[k] != s[0]) return@mapNotNull null
            val x: Any? = when (s[0]) { 'b' -> v.toBooleanStrictOrNull(); 'i' -> v.toIntOrNull(); 'f' -> v.toFloatOrNull()?.takeIf { it.isFinite() }; else -> v }
            x?.let { k to it }
        }.toMap()
    }.getOrNull()
}
