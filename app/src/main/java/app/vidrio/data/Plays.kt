package app.vidrio.data

/** Tipos de animación. Los nombres quedan guardados en el celular: no se cambian. */
enum class Play(val title: String) {
    Slide("Deslizar"), Bounce("Rebotar"), Grow("Crecer"), Zoom("Acercar"), Flip("Girar"), Drop("Caer"), Fade("Desvanecer"),
    Reveal("Destapar"), Focus("Enfocar"), Sink("Hundir"), Jelly("Gelatina"), None("Ninguna"),
}

/** Cada parte que se anima con los tipos que le sirven; el primero es el de fábrica. */
enum class Moving(val title: String, vararg all: Play) {
    Open("Abrir aplicaciones", Play.Grow, Play.Reveal, Play.Slide, Play.Zoom, Play.Fade, Play.None),
    Entry("Volver al inicio", Play.Bounce, Play.Slide, Play.Drop, Play.Grow, Play.Zoom, Play.Flip, Play.Fade, Play.None),
    Press("Al tocar un icono", Play.Sink, Play.Jelly, Play.Grow, Play.Fade, Play.None),
    Folder("Carpetas", Play.Grow, Play.Bounce, Play.Slide, Play.Flip, Play.Fade, Play.None),
    Find("Buscador", Play.Slide, Play.Grow, Play.Zoom, Play.Flip, Play.Fade, Play.None),
    Menu("Abrir menús", Play.Slide, Play.Bounce, Play.Grow, Play.Flip, Play.Fade, Play.None),
    Step("De un menú a otro", Play.Slide, Play.Grow, Play.Fade, Play.None),
    Change("Hora, canción y dibujos", Play.Focus, Play.Slide, Play.Flip, Play.Fade, Play.None),
    Badge("Globos de avisos", Play.Bounce, Play.Drop, Play.Fade, Play.None),
    Lock("Pantalla de bloqueo", Play.Slide, Play.Bounce, Play.Drop, Play.Grow, Play.Zoom, Play.Flip, Play.Fade, Play.None),
    Unlock("Al desbloquear", Play.Slide, Play.Zoom, Play.Fade);

    val kinds: List<Play> = all.toList()
}

/** Lo elegido en cada parte. Lo que no existe o no le sirve a esa parte se ignora. */
fun playsOf(saved: Map<String, String>): Map<Moving, Play> = buildMap {
    Moving.entries.forEach { m -> m.kinds.firstOrNull { it.name == saved[m.name] }?.let { if (it != m.kinds[0]) put(m, it) } }
}
