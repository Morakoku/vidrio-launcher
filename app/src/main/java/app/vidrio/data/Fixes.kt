package app.vidrio.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Lo que la persona corrigió de una canción. [title] y [artist] vacíos: los del reproductor. [lyric] vacía: la que se encuentre sola;
 * [NONE]: sin letra; si no, su número en LRCLIB. [shiftMs] mueve la letra: positivo, sale más tarde. [tube] es el video de YouTube elegido.
 */
data class Fix(val title: String = "", val artist: String = "", val lyric: String = "", val shiftMs: Long = 0, val video: Boolean = true, val tube: String = "") {
    companion object {
        const val NONE = "-"
        /** Las más viejas se olvidan. */
        const val MOST = 400
        fun key(title: String, artist: String?) = plain(artist.orEmpty()).trim() + "|" + plain(title).trim()

        fun read(text: String): Map<String, Fix> = runCatching {
            val a = JSONArray(text)
            (0 until a.length()).map { a.getJSONObject(it) }.associate { o ->
                o.getString("k") to Fix(o.optString("t"), o.optString("a"), o.optString("l"), o.optLong("s"), o.optBoolean("v", true), o.optString("y"))
            }
        }.getOrDefault(emptyMap())

        fun write(all: Map<String, Fix>): String = JSONArray(all.map { (k, f) ->
            JSONObject().put("k", k).put("t", f.title).put("a", f.artist).put("l", f.lyric).put("s", f.shiftMs).put("v", f.video).put("y", f.tube)
        }).toString()
    }
}
