package app.vidrio.data

import android.content.ComponentName
import app.vidrio.ui.Homes
import org.json.JSONArray
import org.json.JSONObject

/** Una carpeta ocupa un puesto del inicio o de la barra como si fuera una aplicación; [key] es su nombre ahí. */
data class Folder(val id: Int, val name: String, val apps: List<String>) {
    val component get() = ComponentName(PACKAGE, id.toString())
    val key: String get() = "$PACKAGE/$id"

    /** Cómo se dibuja: con sus primeras nueve aplicaciones en pequeño. */
    fun tile(byKey: Map<String, AppInfo>) = AppInfo(name, component, Group.Tools, Glyph.Folder(apps.mapNotNull { byKey[it] }), system = true)

    companion object {
        const val PACKAGE = "carpeta"

        fun read(text: String): List<Folder> = runCatching {
            val a = JSONArray(text)
            (0 until a.length()).map { a.getJSONObject(it) }.map { o -> Folder(o.getInt("id"), o.getString("n"), o.getJSONArray("a").let { l -> (0 until l.length()).map(l::getString) }) }
        }.getOrDefault(emptyList())

        fun write(all: List<Folder>): String = JSONArray(all.map { JSONObject().put("id", it.id).put("n", it.name).put("a", JSONArray(it.apps)) }).toString()
    }
}

/** Cambia un puesto del inicio o de la barra sin mover los demás. */
object Folders {
    fun of(key: String): Folder? = Prefs.folders.firstOrNull { it.key == key }

    /** Pone una carpeta en el puesto de esa aplicación y la mete adentro. */
    fun make(app: String, dock: Boolean): Folder {
        val f = Folder((Prefs.folders.maxOfOrNull { it.id } ?: 0) + 1, "Carpeta", listOf(app))
        Prefs.saveFolders(Prefs.folders + f)
        if (dock) Prefs.saveDock(Prefs.dock.map { if (it == app) f.key else it }) else Homes.replace(app, f.key)
        return f
    }

    fun change(f: Folder) = Prefs.saveFolders(Prefs.folders.map { if (it.id == f.id) f else it })

    /** Al entrar en la carpeta, la aplicación deja vacío su puesto del inicio. */
    fun toggle(f: Folder, app: String) {
        val inside = app in f.apps
        change(f.copy(apps = if (inside) f.apps - app else f.apps + app))
        if (!inside) Homes.remove(app)
    }

    /** Las aplicaciones vuelven al lugar de la carpeta; en la barra solo cabe la primera. */
    fun undo(f: Folder) {
        Homes.unfold(f)
        if (f.key in Prefs.dock) Prefs.saveDock(Prefs.dock.mapNotNull { k -> if (k == f.key) f.apps.firstOrNull { it !in Prefs.dock } else k })
        Prefs.saveFolders(Prefs.folders.filter { it.id != f.id })
    }
}
