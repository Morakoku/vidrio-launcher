package app.vidrio.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Ajustes de las animaciones. [amount] en 0 las apaga todas. */
data class Moves(val speed: Float = 1f, val bounce: Float = .3f, val amount: Float = 1f)

val MOVES = listOf(
    "Original" to Moves(),
    "Suave" to Moves(.85f, 0f, .7f),
    "Vivo" to Moves(1.15f, .6f, 1.3f),
    "Gelatina" to Moves(.9f, 1f, 1.5f),
    "Rápido" to Moves(1.7f, 0f, .6f),
    "Sin animaciones" to Moves(1f, 0f, 0f),
)

enum class PageStyle(val title: String) { Slide("Deslizar"), Wave("Ola"), Depth("Profundidad"), Cube("Cubo"), Fade("Desvanecer"), Stack("Pila"), Turn("Abanico") }

/** Cómo están puestas las cosas; es lo que se recupera al deshacer. */
data class Layout(val boards: List<List<String>>, val dock: List<String>, val sizes: Map<String, TileSize>, val widgets: Map<String, Span>, val folders: List<Folder>, val grid: Grid, val blocks: List<String>, val stacks: Map<String, List<String>>, val swipes: Map<String, String>)

object Prefs {
    /** Valores especiales del ecualizador; cualquier otro valor es la aplicación elegida. */
    const val EQ_SYSTEM = "sistema"
    const val EQ_HIDDEN = "-"

    private lateinit var prefs: SharedPreferences

    var dock by mutableStateOf<List<String>>(emptyList()); private set
    var home by mutableStateOf<List<String>>(emptyList()); private set
    /** Las demás páginas del inicio, a la derecha de la principal. */
    var extra by mutableStateOf<List<List<String>>>(emptyList()); private set
    /** Todas las páginas; la primera es la principal. */
    val boards: List<List<String>> get() = listOf(home) + extra
    /** Cuántos puestos ocupa cada widget. */
    var widgets by mutableStateOf<Map<String, Span>>(emptyMap()); private set
    /** Los widgets que van detrás de otro en el mismo puesto, por el nombre del primero. Todos están también en [widgets]. */
    var stacks by mutableStateOf<Map<String, List<String>>>(emptyMap()); private set
    /** Lo que abre cada icono al deslizar hacia arriba: una aplicación, una carpeta o un widget. */
    var swipes by mutableStateOf<Map<String, String>>(emptyMap()); private set
    /** Las aplicaciones que la persona cambió de grupo. */
    var groups by mutableStateOf<Map<String, Group>>(emptyMap()); private set
    /** Nombre e icono puestos a mano. */
    var faces by mutableStateOf<Map<String, Face>>(emptyMap()); private set
    /** Canciones corregidas a mano; la última, al final. */
    var fixes by mutableStateOf<Map<String, Fix>>(emptyMap()); private set
    /** Las ocultas solo se ven con la huella o la clave del celular. */
    var hideLock by mutableStateOf(false); private set
    /** El buscador de internet también muestra aplicaciones. */
    var findApps by mutableStateOf(true); private set
    /** Al escribir una cuenta en el buscador sale su resultado. */
    var findMath by mutableStateOf(true); private set
    /** Secciones del buscador y de la pantalla de bloqueo, en orden; con un guion delante, apagadas. */
    var find by mutableStateOf<List<String>>(emptyList()); private set
    var lockParts by mutableStateOf<List<String>>(emptyList()); private set
    var lockApps by mutableStateOf<List<String>>(emptyList()); private set
    var lockEventName by mutableStateOf(false); private set
    var todos by mutableStateOf<List<Todo>>(emptyList()); private set
    var countName by mutableStateOf(""); private set
    var countDay by mutableStateOf(""); private set
    /** Lo último que se buscó y en qué parte del día se abre cada aplicación. Van aparte para que Android no los copie a la nube. */
    var recents by mutableStateOf<List<String>>(emptyList()); private set
    var hours by mutableStateOf<Map<String, Int>>(emptyMap()); private set
    private lateinit var own: SharedPreferences
    /** Menús, barra y hora con los colores del fondo. */
    var tinted by mutableStateOf(false); private set
    /** Nada del inicio ni de la barra se mueve. */
    var locked by mutableStateOf(false); private set
    /** La pantalla de bloqueo y lo que lleva. */
    var lockScreen by mutableStateOf(false); private set
    var lockMusic by mutableStateOf(true); private set
    var lockNotes by mutableStateOf(true); private set
    var lock by mutableStateOf(LockLook()); private set
    var names by mutableStateOf(false); private set
    var dockNames by mutableStateOf(false); private set
    /** Iconos agrandados del inicio; los que no están son normales. */
    var sizes by mutableStateOf<Map<String, TileSize>>(emptyMap()); private set
    /** Cuántas veces se abrió cada aplicación desde aquí. No sale del celular. */
    var uses by mutableStateOf<Map<String, Int>>(emptyMap()); private set
    /** Estilo elegido; los estilos están en ui/Skins.kt. */
    var skin by mutableStateOf(""); private set
    var grid by mutableStateOf(Grid()); private set
    /** Bloques del inicio en orden; con un guion delante, apagados. Vacío: los del estilo. */
    var blocks by mutableStateOf<List<String>>(emptyList()); private set
    var shape by mutableStateOf(IconShape.Skin); private set
    /** Paquete de iconos; vacío: los dibujos del estilo. */
    var pack by mutableStateOf(""); private set
    var hidden by mutableStateOf<List<String>>(emptyList()); private set
    var folders by mutableStateOf<List<Folder>>(emptyList()); private set
    /** Ciudad del clima; vacía: sin clima. */
    var city by mutableStateOf(""); private set
    private var acts by mutableStateOf<List<String>>(emptyList())
    /** La página de música está a la izquierda del inicio. */
    var musicPage by mutableStateOf(true); private set
    var often by mutableStateOf(true); private set
    var tabs by mutableStateOf(true); private set
    var letters by mutableStateOf(true); private set
    /** Globos rojos con las notificaciones pendientes. */
    var badges by mutableStateOf(true); private set
    var eq by mutableStateOf(""); private set
    var moves by mutableStateOf(Moves()); private set
    var pages by mutableStateOf(PageStyle.Wave); private set
    /** Solo lo que se cambió; lo demás va con lo de fábrica. */
    var plays by mutableStateOf<Map<Moving, Play>>(emptyMap()); private set
    fun play(m: Moving): Play = plays[m] ?: m.kinds[0]
    /** La carátula sin video se acerca y se aleja despacio. */
    var livingCover by mutableStateOf(true); private set
    /** Nulo: lo propio del estilo. */
    var show by mutableStateOf<Show?>(null); private set
    var lyricStyle by mutableStateOf(LyricStyle.BitChord); private set
    var lyricAlign by mutableStateOf(LyricAlign.Start); private set
    var lyricSize by mutableStateOf(1f); private set
    /** La letra toma el color de la carátula. */
    var lyricTint by mutableStateOf(false); private set
    var player by mutableStateOf(PlayerStyle.BitChord); private set
    var bar by mutableStateOf(BarStyle.Line); private set
    var volumeBar by mutableStateOf(true); private set
    /** Los videos de la aplicación de YouTube se ven en la página de música. */
    var youtube by mutableStateOf(true); private set
    var captions by mutableStateOf(false); private set
    /** El video de YouTube sigue en una ventana pequeña al salir de la página de música. */
    var tubeMini by mutableStateOf(true); private set
    /** Y también sobre las demás aplicaciones. */
    var tubeOut by mutableStateOf(false); private set
    /** Ya se preguntó si queda como launcher del celular. */
    var asked by mutableStateOf(false); private set
    /** Cambia cuando la persona elige otro fondo. */
    var wallpaper by mutableStateOf(0L); private set

    fun init(context: Context) {
        prefs = context.getSharedPreferences("vidrio", Context.MODE_PRIVATE)
        own = context.getSharedPreferences("privado", Context.MODE_PRIVATE)
        // Desde la 0.6 el estilo de fábrica es BitChord; a quien ya usaba la aplicación se le cambia una sola vez.
        if (!prefs.getBoolean("bitchord_1", false)) prefs.edit().putBoolean("bitchord_1", true).remove("skin").remove("player").remove("l_style").remove("show").apply()
        dock = list("dock")
        home = list("home")
        extra = prefs.getString("extra", "").orEmpty().split('\n').filter { it.startsWith(">") }.map { p -> p.drop(1).split('|').filter { it.isNotEmpty() } }
        widgets = list("widgets").mapNotNull { s -> s.substringAfterLast('=').split('x').mapNotNull(String::toIntOrNull).takeIf { it.size == 2 && it.min() > 0 }?.let { (w, h) -> s.substringBeforeLast('=') to Span(w, h, true) } }.toMap()
        stacks = pairs("stacks").mapValues { (_, v) -> v.split(',').filter(Board::isWidget) }.filterValues { it.isNotEmpty() }
        swipes = pairs("swipes")
        groups = pairs("groups").mapNotNull { (k, v) -> Group.entries.firstOrNull { it.name == v }?.let { k to it } }.toMap()
        faces = Face.read(prefs.getString("faces", "[]").orEmpty())
        fixes = Fix.read(prefs.getString("fixes", "[]").orEmpty())
        hideLock = prefs.getBoolean("hide_lock", false)
        findApps = prefs.getBoolean("find_apps", true)
        findMath = prefs.getBoolean("find_math", true)
        find = list("find"); lockParts = list("lock_parts"); lockApps = list("lock_apps").take(5)
        lockEventName = prefs.getBoolean("lock_event", false)
        todos = Todo.read(prefs.getString("todos", "[]").orEmpty()).take(Todo.MOST)
        countName = prefs.getString("count_name", "").orEmpty(); countDay = prefs.getString("count_day", "").orEmpty()
        recents = own.getString("recents", "").orEmpty().split('\n').filter { it.isNotEmpty() }
        hours = own.getString("hours", "").orEmpty().split('|').mapNotNull { s -> s.substringAfterLast('=').toIntOrNull()?.let { s.substringBeforeLast('=') to it } }.toMap()
        tinted = prefs.getBoolean("tinted", false)
        locked = prefs.getBoolean("locked", false)
        lockScreen = prefs.getBoolean("lock", false)
        lockMusic = prefs.getBoolean("lock_music", true)
        lockNotes = prefs.getBoolean("lock_notes", true)
        // Antes la linterna y la cámara se prendían o apagaban juntas.
        lock = LockLook.read(prefs.getString("lock_look", "").orEmpty(), if (prefs.getBoolean("lock_tools", true)) LockLook() else LockLook(left = "", right = ""))
        names = prefs.getBoolean("home_names", false)
        dockNames = prefs.getBoolean("dock_names", false)
        sizes = list("sizes").mapNotNull { s -> TileSize.entries.firstOrNull { it.name == s.substringAfterLast('=') }?.let { s.substringBeforeLast('=') to it } }.toMap()
        uses = list("uses").mapNotNull { s -> s.substringAfterLast('=').toIntOrNull()?.let { s.substringBeforeLast('=') to it } }.toMap()
        skin = prefs.getString("skin", "").orEmpty()
        grid = Grid(
            prefs.getInt("g_c", 0).let { if (it == 0) 0 else it.coerceIn(3, 6) }, prefs.getInt("g_r", 0).coerceIn(0, 6), prefs.getInt("g_d", 0).let { if (it == 0) 0 else it.coerceIn(3, 6) },
            prefs.getInt("g_b", 4).coerceIn(2, 5), prefs.getFloat("g_s", 1f).coerceIn(.8f, 1.25f),
        )
        blocks = list("blocks")
        shape = IconShape.entries.firstOrNull { it.name == prefs.getString("shape", "") } ?: IconShape.Skin
        pack = prefs.getString("pack", "").orEmpty()
        hidden = list("hidden")
        acts = list("acts")
        folders = Folder.read(prefs.getString("folders", "[]").orEmpty())
        city = prefs.getString("city", "").orEmpty()
        musicPage = prefs.getBoolean("music_page", true)
        often = prefs.getBoolean("often", true)
        tabs = prefs.getBoolean("tabs", true)
        letters = prefs.getBoolean("letters", true)
        badges = prefs.getBoolean("badges", true)
        eq = prefs.getString("eq", "").orEmpty()
        wallpaper = prefs.getLong("wallpaper", 0L)
        moves = Moves(prefs.getFloat("m_s", 1f).coerceIn(.5f, 2f), prefs.getFloat("m_b", .3f).coerceIn(0f, 1f), prefs.getFloat("m_a", 1f).coerceIn(0f, 1.5f))
        pages = PageStyle.entries.getOrElse(prefs.getInt("m_p", PageStyle.Wave.ordinal)) { PageStyle.Wave }
        livingCover = prefs.getBoolean("m_c", true)
        plays = playsOf(pairs("m_k"))
        show = Show.entries.firstOrNull { it.name == prefs.getString("show", "") }
        lyricStyle = LyricStyle.entries.firstOrNull { it.name == prefs.getString("l_style", "") } ?: LyricStyle.BitChord
        lyricAlign = LyricAlign.entries.firstOrNull { it.name == prefs.getString("l_align", "") } ?: LyricAlign.Start
        lyricSize = prefs.getFloat("l_size", 1f).coerceIn(.8f, 1.3f)
        lyricTint = prefs.getBoolean("l_tint", false)
        player = PlayerStyle.entries.firstOrNull { it.name == prefs.getString("player", "") } ?: PlayerStyle.BitChord
        bar = BarStyle.entries.firstOrNull { it.name == prefs.getString("bar", "") } ?: BarStyle.Line
        volumeBar = prefs.getBoolean("volume", true)
        youtube = prefs.getBoolean("youtube", true)
        captions = prefs.getBoolean("captions", false)
        tubeMini = prefs.getBoolean("tube_mini", true)
        tubeOut = prefs.getBoolean("tube_out", false)
        asked = prefs.getBoolean("asked", false)
    }

    private fun list(key: String) = prefs.getString(key, "").orEmpty().split('|').filter { it.isNotEmpty() }
    private fun pairs(key: String) = list(key).filter { '=' in it }.associate { it.substringBeforeLast('=') to it.substringAfterLast('=') }
    private fun save(key: String, v: List<String>) = prefs.edit().putString(key, v.joinToString("|")).apply()

    fun saveDock(v: List<String>) { dock = v; save("dock", v) }
    fun saveHome(v: List<String>) { home = v.dropLastWhile(Board::isGap); save("home", home) }
    fun saveExtra(v: List<List<String>>) { extra = v.map { it.dropLastWhile(Board::isGap) }; prefs.edit().putString("extra", extra.joinToString("\n") { ">" + it.joinToString("|") }).apply() }
    fun saveBoard(i: Int, v: List<String>) { if (i == 0) saveHome(v) else if (i <= extra.size) saveExtra(extra.toMutableList().apply { set(i - 1, v) }) }
    fun saveWidgets(v: Map<String, Span>) { widgets = v; save("widgets", v.map { "${it.key}=${it.value.w}x${it.value.h}" }) }
    fun saveStacks(v: Map<String, List<String>>) { stacks = v.filterValues { it.isNotEmpty() }; save("stacks", stacks.map { "${it.key}=${it.value.joinToString(",")}" }) }
    fun saveSwipes(v: Map<String, String>) { swipes = v; save("swipes", v.map { "${it.key}=${it.value}" }) }
    fun saveGroup(a: AppInfo, g: Group) { groups = if (g == a.group) groups - a.key else groups + (a.key to g); save("groups", groups.map { "${it.key}=${it.value.name}" }) }
    fun saveFace(key: String, f: Face) { faces = if (f == Face()) faces - key else faces + (key to f); prefs.edit().putString("faces", Face.write(faces)).apply() }
    fun saveFix(key: String, f: Fix) {
        val rest = fixes - key
        fixes = if (f == Fix()) rest else (rest.entries.toList().takeLast(Fix.MOST - 1).associate { it.key to it.value } + (key to f))
        prefs.edit().putString("fixes", Fix.write(fixes)).apply()
    }
    fun saveHideLock(v: Boolean) { hideLock = v; prefs.edit().putBoolean("hide_lock", v).apply() }
    fun saveFindApps(v: Boolean) { findApps = v; prefs.edit().putBoolean("find_apps", v).apply() }
    fun saveFindMath(v: Boolean) { findMath = v; prefs.edit().putBoolean("find_math", v).apply() }
    fun saveFind(v: List<String>) { find = v; save("find", v) }
    fun saveLockParts(v: List<String>) { lockParts = v; save("lock_parts", v) }
    fun saveLockApps(v: List<String>) { lockApps = v; save("lock_apps", v) }
    fun saveLockEventName(v: Boolean) { lockEventName = v; prefs.edit().putBoolean("lock_event", v).apply() }
    fun saveTodos(v: List<Todo>) { todos = v; prefs.edit().putString("todos", Todo.write(v)).apply() }
    fun saveCount(name: String, day: String) { countName = name; countDay = day; prefs.edit().putString("count_name", name).putString("count_day", day).apply() }
    fun saveRecents(v: List<String>) { recents = v; own.edit().putString("recents", v.joinToString("\n")).apply() }
    /** Guarda lo buscado solo si esa sección está encendida. */
    fun searched(text: String) {
        val t = text.replace('\n', ' ').trim().take(120)
        if (t.isNotEmpty() && piecesOf(find, FindPart.entries).any { it.first == FindPart.Recent && it.second }) saveRecents((listOf(t) + recents.filterNot { it.equals(t, true) }).take(8))
    }
    fun saveTinted(v: Boolean) { tinted = v; prefs.edit().putBoolean("tinted", v).apply() }
    fun saveLockScreen(v: Boolean) { lockScreen = v; prefs.edit().putBoolean("lock", v).apply() }
    fun saveLockMusic(v: Boolean) { lockMusic = v; prefs.edit().putBoolean("lock_music", v).apply() }
    fun saveLockNotes(v: Boolean) { lockNotes = v; prefs.edit().putBoolean("lock_notes", v).apply() }
    fun saveLock(v: LockLook) { lock = v; prefs.edit().putString("lock_look", v.write()).apply() }
    fun saveLocked(v: Boolean) { locked = v; prefs.edit().putBoolean("locked", v).apply() }
    var layout: Layout
        get() = Layout(boards, dock, sizes, widgets, folders, grid, blocks, stacks, swipes)
        set(v) { saveHome(v.boards[0]); saveExtra(v.boards.drop(1)); saveDock(v.dock); saveSizes(v.sizes); saveWidgets(v.widgets); saveFolders(v.folders); saveGrid(v.grid); saveBlocks(v.blocks); saveStacks(v.stacks); saveSwipes(v.swipes) }
    fun saveNames(v: Boolean) { names = v; prefs.edit().putBoolean("home_names", v).apply() }
    fun saveDockNames(v: Boolean) { dockNames = v; prefs.edit().putBoolean("dock_names", v).apply() }
    fun saveSizes(v: Map<String, TileSize>) { sizes = v.filterValues { it != TileSize.One }; save("sizes", sizes.map { "${it.key}=${it.value.name}" }) }
    fun used(key: String) { uses = uses + (key to (uses[key] ?: 0) + 1); save("uses", uses.map { "${it.key}=${it.value}" })
        val k = "$key@${java.time.LocalTime.now().hour / 4}"; hours = hours + (k to (hours[k] ?: 0) + 1); own.edit().putString("hours", hours.entries.joinToString("|") { "${it.key}=${it.value}" }).apply()
    }
    /** Olvida cuánto se usaba lo que ya no está instalado y le quita su sitio en la fila del bloqueo. */
    fun keepOnly(here: (String) -> Boolean) {
        val u = uses.filterKeys(here); val h = hours.filterKeys { here(it.substringBeforeLast('@')) }; val l = lockApps.filter(here)
        if (u.size < uses.size) { uses = u; save("uses", u.map { "${it.key}=${it.value}" }) }
        if (h.size < hours.size) { hours = h; own.edit().putString("hours", h.entries.joinToString("|") { "${it.key}=${it.value}" }).apply() }
        if (l.size < lockApps.size) saveLockApps(l)
    }
    fun saveSkin(v: String) { skin = v; prefs.edit().putString("skin", v).apply() }
    fun saveGrid(v: Grid) { grid = v; prefs.edit().putInt("g_c", v.columns).putInt("g_r", v.rows).putInt("g_d", v.drawer).putInt("g_b", v.dock).putFloat("g_s", v.size).apply() }
    fun saveBlocks(v: List<String>) { blocks = v; save("blocks", v) }
    fun saveShape(v: IconShape) { shape = v; prefs.edit().putString("shape", v.name).apply() }
    fun savePack(v: String) { pack = v; prefs.edit().putString("pack", v).apply() }
    fun saveHidden(v: List<String>) { hidden = v; save("hidden", v) }
    fun saveFolders(v: List<Folder>) { folders = v; prefs.edit().putString("folders", Folder.write(v)).apply() }
    fun saveCity(v: String) { city = v; prefs.edit().putString("city", v).apply() }
    fun act(g: Gesture): Act = acts.firstOrNull { it.startsWith(g.name + "=") }?.let { s -> Act.entries.firstOrNull { it.name == s.substringAfter('=') } } ?: g.first
    fun saveAct(g: Gesture, a: Act) { acts = acts.filterNot { it.startsWith(g.name + "=") } + "${g.name}=${a.name}"; save("acts", acts) }
    fun saveMusicPage(v: Boolean) { musicPage = v; prefs.edit().putBoolean("music_page", v).apply() }
    fun saveOften(v: Boolean) { often = v; prefs.edit().putBoolean("often", v).apply() }
    fun saveTabs(v: Boolean) { tabs = v; prefs.edit().putBoolean("tabs", v).apply() }
    fun saveLetters(v: Boolean) { letters = v; prefs.edit().putBoolean("letters", v).apply() }
    /** Falso hasta que se llenó el inicio la primera vez; después puede quedar vacío a propósito. */
    val hasHome: Boolean get() = prefs.contains("home")

    private val types = mapOf(
        "dock" to 's', "home" to 's', "extra" to 's', "widgets" to 's', "locked" to 'b', "lock" to 'b', "lock_music" to 'b', "lock_notes" to 'b', "lock_tools" to 'b', "lock_look" to 's', "sizes" to 's', "skin" to 's', "eq" to 's', "blocks" to 's', "shape" to 's', "pack" to 's', "hidden" to 's', "acts" to 's', "folders" to 's', "city" to 's', "show" to 's', "l_style" to 's', "l_align" to 's', "player" to 's', "bar" to 's', "l_size" to 'f', "l_tint" to 'b', "volume" to 'b', "youtube" to 'b', "captions" to 'b', "tube_mini" to 'b', "tube_out" to 'b',
        "stacks" to 's', "swipes" to 's', "groups" to 's', "faces" to 's', "fixes" to 's', "hide_lock" to 'b', "find_apps" to 'b', "find_math" to 'b', "find" to 's', "lock_parts" to 's', "lock_apps" to 's', "lock_event" to 'b', "todos" to 's', "count_name" to 's', "count_day" to 's', "tinted" to 'b',
        "home_names" to 'b', "dock_names" to 'b', "badges" to 'b', "music_page" to 'b', "often" to 'b', "tabs" to 'b', "letters" to 'b', "m_c" to 'b',
        "m_k" to 's', "g_c" to 'i', "g_r" to 'i', "g_d" to 'i', "g_b" to 'i', "m_p" to 'i', "g_s" to 'f', "m_s" to 'f', "m_b" to 'f', "m_a" to 'f',
    )
    fun export(): String = Backup.write(prefs.all)
    /** Reemplaza la configuración por la del archivo; falso si no es una copia de este launcher. */
    fun restore(context: Context, text: String): Boolean {
        val all = Backup.read(text, types) ?: return false
        prefs.edit().apply {
            types.keys.forEach { remove(it) }
            all.forEach { (k, v) -> when (v) { is Boolean -> putBoolean(k, v); is Int -> putInt(k, v); is Float -> putFloat(k, v); is String -> putString(k, v) } }
        }.apply()
        init(context)
        return true
    }
    fun saveBadges(v: Boolean) { badges = v; prefs.edit().putBoolean("badges", v).apply(); Badges.refresh() }
    fun saveShow(v: Show) { show = v; prefs.edit().putString("show", v.name).apply() }
    fun saveLyricStyle(v: LyricStyle) { lyricStyle = v; prefs.edit().putString("l_style", v.name).apply() }
    fun saveLyricAlign(v: LyricAlign) { lyricAlign = v; prefs.edit().putString("l_align", v.name).apply() }
    fun saveLyricSize(v: Float) { lyricSize = v; prefs.edit().putFloat("l_size", v).apply() }
    fun saveLyricTint(v: Boolean) { lyricTint = v; prefs.edit().putBoolean("l_tint", v).apply() }
    fun savePlayer(v: PlayerStyle) { player = v; prefs.edit().putString("player", v.name).apply() }
    fun saveBar(v: BarStyle) { bar = v; prefs.edit().putString("bar", v.name).apply() }
    fun saveYoutube(v: Boolean) { youtube = v; prefs.edit().putBoolean("youtube", v).apply() }
    fun saveTubeOut(v: Boolean) { tubeOut = v; prefs.edit().putBoolean("tube_out", v).apply() }
    fun saveTubeMini(v: Boolean) { tubeMini = v; prefs.edit().putBoolean("tube_mini", v).apply() }
    fun saveCaptions(v: Boolean) { captions = v; prefs.edit().putBoolean("captions", v).apply() }
    fun saveVolumeBar(v: Boolean) { volumeBar = v; prefs.edit().putBoolean("volume", v).apply() }
    fun saveAsked() { asked = true; prefs.edit().putBoolean("asked", true).apply() }
    fun saveEq(v: String) { eq = v; prefs.edit().putString("eq", v).apply() }
    fun wallpaperChanged() { wallpaper = System.currentTimeMillis(); prefs.edit().putLong("wallpaper", wallpaper).apply() }
    fun saveMoves(v: Moves) { moves = v; prefs.edit().putFloat("m_s", v.speed).putFloat("m_b", v.bounce).putFloat("m_a", v.amount).apply() }
    fun savePages(v: PageStyle) { pages = v; prefs.edit().putInt("m_p", v.ordinal).apply() }
    fun savePlay(m: Moving, v: Play) = savePlays(if (v == m.kinds[0]) plays - m else plays + (m to v))
    fun savePlays(v: Map<Moving, Play>) { plays = v; save("m_k", v.map { "${it.key.name}=${it.value.name}" }) }
    fun saveLivingCover(v: Boolean) { livingCover = v; prefs.edit().putBoolean("m_c", v).apply() }
}
