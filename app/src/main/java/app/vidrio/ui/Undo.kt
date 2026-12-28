package app.vidrio.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import app.vidrio.data.Layout
import app.vidrio.data.Prefs

/** Los últimos cambios del inicio, para devolverlos. Se olvidan al cerrar el launcher. */
object Undo {
    private const val MOST = 20
    val past = mutableStateListOf<Layout>()
    private var now: Layout? = null
    /** Sube con cada cambio; en cero no se ofrece el botón. */
    var offer by mutableIntStateOf(0)
    /** Quita lo que ya no está instalado. */
    var clean: () -> Unit = {}

    fun reset() { past.clear(); now = null; offer = 0 }
    /** Desde aquí se empieza a comparar. */
    fun start() { now = Prefs.layout }
    fun note(next: Layout) {
        val old = now ?: return start()
        if (old == next) return
        past += old; if (past.size > MOST) past.removeAt(0)
        now = next; offer++
    }
    fun back() {
        val old = past.removeLastOrNull() ?: return
        Prefs.layout = old; clean(); start(); offer = 0
    }
}
