package app.vidrio

import kotlinx.coroutines.launch
import app.vidrio.data.Apps
import app.vidrio.data.Group
import app.vidrio.data.TileSize
import app.vidrio.data.pack
import app.vidrio.data.plain
import app.vidrio.data.webAddress
import app.vidrio.music.CoverVideo
import app.vidrio.music.LyricLine
import app.vidrio.music.Lyrics
import app.vidrio.music.YouTube
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class LogicTest {
    @Test fun leeLetraConTiempos() {
        val l = Lyrics.parse("[ar:Alguien]\n[00:12.50]Hola\n[00:15.00]\n[01:00.25][00:30.00]Coro")
        assertEquals(listOf(LyricLine(0, ""), LyricLine(12_500, "Hola"), LyricLine(15_000, ""), LyricLine(30_000, "Coro"), LyricLine(60_250, "Coro")), l)
        assertEquals(emptyList<LyricLine>(), Lyrics.parse(""))
    }

    @Test fun leeElTiempoDeCadaPalabra() {
        val ttml = """<tt xmlns="http://www.w3.org/ns/ttml" xmlns:itunes="http://music.apple.com/lyric-ttml-internal" itunes:timing="Word"><body><div><p begin="1.000" end="3.000"><span begin="1.000" end="1.500">Hola</span> <span begin="2.000" end="3.000">mundo</span></p></div></body></tt>"""
        val line = Lyrics.parse(ttml).single { it.text.isNotEmpty() }
        assertEquals("Hola mundo", line.text)
        assertEquals(listOf(1000L, 2000L), line.words.map { it.startMs })
        assertEquals(listOf(0, 4, 4, 10), listOf(900L, 1100L, 1900L, 2100L).map { Lyrics.sung(line, 9000, it) })
    }

    @Test fun laLetraNoAvanzaAntesDeTiempo() {
        val line = LyricLine(10_000, "uno dos tres")
        assertEquals(0, Lyrics.sung(line, 14_000, 9_000))
        assertEquals(3, Lyrics.sung(line, 14_000, 10_000))
        assertEquals(12, Lyrics.sung(line, 14_000, 14_000))
        assertEquals(12, Lyrics.sung(line, Long.MAX_VALUE, 30_000))
    }

    @Test fun eligeLaLetraQueDuraLoMismo() {
        val json = """[{"duration":200,"syncedLyrics":"[00:01.00]mala"},{"duration":181,"syncedLyrics":"[00:01.00]buena"},{"duration":180,"syncedLyrics":null}]"""
        assertEquals("[00:01.00]buena", Lyrics.choose(json, 180))
        assertEquals("", Lyrics.choose(json, 300))
    }

    @Test fun soloAceptaElVideoDeLaMismaCancion() {
        val json = """{"results":[{"trackName":"Clocks (Live)","artistName":"Otro","collectionId":1},{"trackName":"Clocks","artistName":"Coldplay","collectionName":"A Rush","collectionId":2}]}"""
        assertEquals(listOf(2L), CoverVideo.albums(json, "Clocks - Remastered", "Coldplay", null))
        assertEquals(emptyList<Long>(), CoverVideo.albums(json, "Yellow", "Coldplay", null))
    }

    /** Usa internet: solo corre con -Dred=1. */
    @Test fun opcionesParaCorregirDeVerdad() = kotlinx.coroutines.runBlocking {
        assumeTrue(System.getProperty("red") == "1")
        val l = Lyrics.options("La Bachata", "Manuel Turizo"); println("LETRAS " + l)
        val v = YouTube.options("La Bachata Manuel Turizo"); println("VIDEOS " + v)
        val text = CoverVideo.get("https://lrclib.net/api/get/${l.first().id}"); println("ELEGIDA " + Lyrics.parse(org.json.JSONObject(text).getString("syncedLyrics")).size)
        assertEquals(true, v.size > 3 && v.all { it.title.isNotEmpty() && it.channel.isNotEmpty() })
    }

    @Test fun cancionCorregida() {
        val all = mapOf(app.vidrio.data.Fix.key("Árbol", "Los Ñ") to app.vidrio.data.Fix("Arbol", "Los N", "123", -750, false, "jNQXAC9IVRw"), "b|a" to app.vidrio.data.Fix(shiftMs = 250))
        assertEquals(all, app.vidrio.data.Fix.read(app.vidrio.data.Fix.write(all))); assertEquals(emptyMap<String, Any>(), app.vidrio.data.Fix.read("roto"))
        val l = Lyrics.parse("[00:10.00]Hola amigo\n[00:12.00]Adiós")
        assertEquals(listOf(9250L, 11250L), l.map { Lyrics.shift(it, -750) }.filter { it.text.isNotEmpty() }.map { it.timeMs })
        val found = Lyrics.read("""[{"id":5,"trackName":"A","artistName":"B","duration":90.4,"syncedLyrics":"[00:01.00]x"},{"id":6,"trackName":"A","artistName":"B","duration":90,"syncedLyrics":null}]""")
        assertEquals(listOf(Lyrics.Found("5", "A", "B", 90)), found)
    }

    @Test fun laHoraEnPalabras() {
        fun say(h: Int, m: Int) = app.vidrio.data.timeInWords(h, m).joinToString(" ")
        assertEquals(listOf("Son las doce en punto", "Es la una y uno", "Son las tres y cuarto", "Son las once y media", "Son las doce y cincuenta y nueve", "Son las diez y cuarenta", "Son las cinco y veintidós", "Son las seis y treinta y uno"),
            listOf(say(0, 0), say(13, 1), say(15, 15), say(23, 30), say(12, 59), say(10, 40), say(17, 22), say(6, 31)))
    }

    @Test fun nombrePuestoAMano() {
        val all = mapOf("a/b#10" to app.vidrio.data.Face("El otro", "foto 12"), "c/d" to app.vidrio.data.Face(art = "original"))
        assertEquals(all, app.vidrio.data.Face.read(app.vidrio.data.Face.write(all)))
    }

    @Test fun agrupaAplicaciones() {
        assertEquals(Group.Talk, Apps.groupOf("com.whatsapp", -1))
        assertEquals(Group.Watch, Apps.groupOf("com.spotify.music", -1))
        assertEquals(Group.Fun, Apps.groupOf("com.ejemplo.x", 0))
        assertEquals("musica", plain("Música"))
    }

    @Test fun acomodaLosIconosSinHuecosNiChoques() {
        val o = TileSize.One.span
        val p = pack(listOf(o, TileSize.Big.span, o, o, TileSize.Wide.span, o, o, o), 4)
        assertEquals(12, p.flatMap { x -> (0 until x.size.w).flatMap { c -> (0 until x.size.h).map { x.col + c to x.row + it } } }.toSet().size)
        assertEquals(3, p.maxOf { it.row + it.size.h })
        // No cabe todo en tres filas: los últimos vuelven a su tamaño.
        val q = pack(List(8) { TileSize.Big.span }, 3)
        assertEquals(true, q.maxOf { it.row + it.size.h } <= 3 && q[0].size == TileSize.Big.span && q[7].size == o)
    }

    /** Muchas jugadas al azar: nada se pierde, nada se repite, nada choca y todo queda donde se puso. */
    @Test fun moverConWidgetsNoPierdeNada() {
        val r = java.util.Random(7); val b = app.vidrio.data.Board
        repeat(3000) {
            val cols = 4 + r.nextInt(3); val rows = 3 + r.nextInt(5)
            val sizes = HashMap<String, app.vidrio.data.Span>()
            var list = emptyList<String>()
            fun span(k: String) = sizes[k] ?: app.vidrio.data.Span(1, 1)
            repeat(3 + r.nextInt(12)) { n -> val k = "k$n"; if (r.nextInt(4) == 0) sizes[k] = app.vidrio.data.Span(1 + r.nextInt(4), 1 + r.nextInt(3), true); b.add(list, ::span, k, span(k), cols, rows)?.let { list = it } }
            val had = list.filterNot(b::isGap)
            if (had.isEmpty()) return@repeat
            val k = had[r.nextInt(had.size)]; val c = r.nextInt(cols); val y = r.nextInt(rows)
            val next = b.arrange(list, ::span, k, span(k), c, y, cols, rows) ?: return@repeat
            assertEquals(had.sorted(), next.filterNot(b::isGap).sorted())
            val p = pack(next.map(::span), rows, cols)
            val cells = p.filterNot { b.isGap(next[it.index]) }.flatMap { x -> (0 until x.size.w).flatMap { a -> (0 until x.size.h).map { x.col + a to x.row + it } } }
            assertEquals(cells.size, cells.toSet().size); assertEquals(true, cells.all { it.second < rows && it.first < cols })
            p.forEach { assertEquals(span(next[it.index]), it.size) }
            assertEquals(had.size - 1, b.lift(next, ::span, k, cols, rows).filterNot(b::isGap).size)
        }
    }

    @Test fun buscaOAbreDirecciones() {
        assertEquals("https://www.google.com/search?q=arepas+cerca+de+m%C3%AD", webAddress("arepas cerca de mí"))
        assertEquals("https://ejemplo.com", webAddress("ejemplo.com"))
        assertEquals("http://a.co/x?y=1", webAddress("http://a.co/x?y=1"))
        assertEquals("https://www.google.com/search?q=3.5+%2B+2", webAddress("3.5 + 2"))
    }

    @Test fun miraPrimeroElDiscoPedidoYDeUltimoLosConciertos() {
        fun s(id: Int, album: String) = """{"trackName":"Clocks","artistName":"Coldplay","collectionName":"$album","collectionId":$id}"""
        val json = """{"results":[${s(1, "Live 2012")},${s(2, "A Rush")},${s(3, "Clocks - Single")},${s(2, "A Rush")}]}"""
        assertEquals(listOf(3L, 2L, 1L), CoverVideo.albums(json, "Clocks", "Coldplay", "Clocks - Single"))
    }

    @Test fun encuentraElDiscoAunqueLaBusquedaOmitaLaCancion() {
        val json = """{"results":[{"trackName":"Neverita","artistName":"Bad Bunny","collectionName":"Un Verano Sin Ti","collectionId":5},{"trackName":"Tití Me Preguntó","artistName":"Rockabye Baby!","collectionName":"Lullaby Renditions of Bad Bunny","collectionId":6}]}"""
        assertEquals(listOf(5L), CoverVideo.albums(json, "Tití Me Preguntó", "Bad Bunny", "Un Verano Sin Ti"))
        assertEquals(emptyList<Long>(), CoverVideo.albums(json, "Tití Me Preguntó", "Bad Bunny", null))
        val u = "https://music.apple.com/co/album"
        val web = """"$u/tit%C3%AD-me-pregunt%C3%B3-mixed/7?i=1" "$u/tit%C3%AD-me-pregunt%C3%B3/5?i=2" "$u/un-verano-sin-ti/5""""
        assertEquals(listOf(5L), CoverVideo.webAlbums(web, "Tití Me Preguntó"))
        val page = """<title>Lullaby Renditions of Bad Bunny</title>"byArtist":[{"@type":"MusicGroup","name":"Rockabye Baby!"}]"""
        assertEquals(false, CoverVideo.isBy(page, "Bad Bunny"))
        assertEquals(true, CoverVideo.isBy(page, "Rockabye Baby!"))
    }

    @Test fun entiendeTitulosDeYoutube() {
        assertEquals(listOf("La Bachata (Official Video)" to "Manuel Turizo"), CoverVideo.songs("Manuel Turizo - La Bachata (Official Video)", "ManuelTurizoVEVO"))
        assertEquals(listOf("Provenza" to "KAROL G"), CoverVideo.songs("Provenza", "KAROL G - Topic"))
        assertEquals(listOf("Flowers - Demo" to "Miley Cyrus", "Demo" to "Flowers"), CoverVideo.songs("Flowers - Demo", "Miley Cyrus"))
        assertEquals("Feid", CoverVideo.mainArtist("Feid x Young Miko"))
        assertEquals("KAROL G", CoverVideo.mainArtist("KAROL G y Shakira")); assertEquals("Mau", CoverVideo.mainArtist("Mau y Ricky, Camilo")); assertEquals("Yandel", CoverVideo.mainArtist("Yandel"))
        assertEquals("Luna", CoverVideo.cleanTitle("Luna ft. ATL Jacob")); assertEquals("Left Behind", CoverVideo.cleanTitle("Left Behind | Video")); assertEquals("Daft", CoverVideo.cleanTitle("Daft"))
        val duo = """{"results":[{"trackName":"Desconocidos","artistName":"Mau y Ricky, Manuel Turizo & Camilo","collectionName":"A","collectionId":7},{"trackName":"Desconocidos","artistName":"Maui","collectionName":"B","collectionId":8}]}"""
        assertEquals(listOf(7L), CoverVideo.albums(duo, "Desconocidos", "Mau y Ricky, Manuel Turizo y Camilo", null))
    }

    @Test fun reconoceEnlacesDeYoutube() {
        val id = "dQw4w9WgXcQ"
        listOf("https://youtu.be/$id?si=abc", "Mira esto https://www.youtube.com/watch?v=$id&t=43s", "https://m.youtube.com/watch?app=desktop&v=$id", "https://youtube.com/shorts/$id?feature=share", "https://music.youtube.com/watch?v=$id", "https://www.youtube.com/live/$id")
            .forEach { assertEquals(it, id, YouTube.idIn(it)) }
        listOf("https://www.youtube.com/@canal", "https://example.com/watch?v=$id", "hola", "https://youtu.be/corto").forEach { assertEquals(it, null, YouTube.idIn(it)) }
        assertEquals(listOf(43_000L, 90_000L, 3_723_000L, 0L, 0L), listOf("https://youtu.be/$id?t=43", "https://youtu.be/$id?si=x&t=1m30s", "https://youtu.be/$id?t=1h2m3s", "https://youtu.be/$id", "https://youtu.be/$id?si=t").map(YouTube::startIn))
    }

    @Test fun eligeElVideoDelMismoCanal() {
        fun v(id: String, t: String, c: String, l: String) = """{"videoRenderer":{"videoId":"$id","title":{"runs":[{"text":"$t"}]},"ownerText":{"runs":[{"text":"$c"}]},"lengthText":{"simpleText":"$l"}}}"""
        val json = """{"contents":{"a":[${v("copiacopia1", "TQG (Official Video)", "Otro canal", "3:37")},${v("largolargo1", "TQG (Official Video)", "KAROL G", "1:03:37")},${v("oficial0001", "TQG (Official Video)", "KAROL G", "3:37")},${v("emojiemoji1", "🔥🔥", "Canal", "0:10")}]}}"""
        assertEquals("oficial0001", YouTube.choose(json, "TQG (Official Video)", "KAROL G", 217_400))
        assertEquals("largolargo1", YouTube.choose(json, "TQG (Official Video)", "KAROL G", 3_817_000))
        assertEquals(null, YouTube.choose(json, "TQG", "KAROL G", 217_400))
        assertEquals("emojiemoji1", YouTube.choose(json, "🔥🔥", "Canal", 10_000))
        assertEquals(null, YouTube.choose(json, "🔥", "Canal", 10_000))
    }

    /** Usa internet: solo corre con -Dred=1. */
    @Test fun encuentraVideosDeYoutubeDeVerdad() = kotlinx.coroutines.runBlocking {
        assumeTrue(System.getProperty("red") == "1")
        assertEquals("jNQXAC9IVRw", YouTube.find("Me at the zoo", "jawed", 19_000))
        assertEquals("jZGpkLElSu8", YouTube.find("KAROL G, Shakira - TQG (Official Video)", "KAROL G", 217_000))
        assertEquals("Me at the zoo", YouTube.about("jNQXAC9IVRw")?.title)
    }

    /** Usa internet: solo corre con -Dred=1. */
    @Test fun encuentraVideosDeVerdad() {
        assumeTrue(System.getProperty("red") == "1")
        println("VIDEO comunidad: " + CoverVideo.community(CoverVideo.get("https://vivimusicanvas.mkmdevilmi.workers.dev/canvas.json"), "Dracula", "Tame Impala"))
        listOf("La Bachata" to "Manuel Turizo", "Provenza" to "KAROL G", "Blinding Lights" to "The Weeknd", "Flowers" to "Miley Cyrus", "Clocks" to "Coldplay", "LUNA" to "Feid", "Tití Me Preguntó" to "Bad Bunny", "DtMF" to "Bad Bunny", "Me Porto Bonito" to "Bad Bunny & Chencho Corleone")
            .forEach { (t, a) -> println("VIDEO $t: " + runCatching { CoverVideo.lookup(t, a, mapOf("DtMF" to "DeBÍ TiRAR MáS FOToS", "Tití Me Preguntó" to "Un Verano Sin Ti")[t])}) }
    }

    @Test fun cuentaLasNotificaciones() {
        val n = listOf(
            app.vidrio.data.Note("chat", "g", summary = true), app.vidrio.data.Note("chat", "g", false, messages = 3), app.vidrio.data.Note("chat", "g", false),
            app.vidrio.data.Note("solo-resumen", "g", summary = true),
            app.vidrio.data.Note("con-total", null, false, total = 58), app.vidrio.data.Note("con-total", null, false, total = 58),
        )
        org.junit.Assert.assertEquals(mapOf("chat" to 4, "solo-resumen" to 1, "con-total" to 58), app.vidrio.data.Badges.tally(n))
    }

    @Test fun bloquesDelInicio() {
        val base = listOf(app.vidrio.data.Block.Clock, app.vidrio.data.Block.Icons)
        val b = app.vidrio.data.blocksOf(emptyList(), base)
        assertEquals(base, b.filter { it.second }.map { it.first })
        assertEquals(app.vidrio.data.Block.entries.toSet(), b.map { it.first }.toSet())
        val c = app.vidrio.data.blocksOf(listOf("Icons", "-Clock", "Borrado"), base)
        assertEquals(listOf(app.vidrio.data.Block.Icons to true, app.vidrio.data.Block.Clock to false), c.take(2))
    }

    @Test fun leeElClima() {
        assertEquals(app.vidrio.data.Weather.Now(16, "Llovizna"), app.vidrio.data.Weather.read("""{"current":{"temperature_2m":15.8,"weather_code":51}}"""))
        assertEquals(emptyList<Any>(), app.vidrio.data.Weather.cities("{}"))
        assertEquals(4.61, app.vidrio.data.Weather.parse(app.vidrio.data.Weather.pack(app.vidrio.data.City("Bogotá", "", 4.6097, -74.0817)))!!.lat, .0001)
    }

    /** Usa internet: solo con -Dred=1. */
    @Test fun climaDeVerdad() {
        assumeTrue(System.getProperty("red") == "1")
        kotlinx.coroutines.runBlocking {
            val c = app.vidrio.data.Weather.search("Bogotá").first()
            assertEquals("Colombia", c.region.substringAfterLast(", "))
            app.vidrio.data.Weather.refresh(app.vidrio.data.Weather.pack(c))
            println("clima: " + app.vidrio.data.Weather.now)
            org.junit.Assert.assertNotNull(app.vidrio.data.Weather.now)
        }
    }

    @Test fun listaDeLaComunidad() {
        val list = """{"items":[{"song":"Flowers","artist":"Miley Cyrus","url":"https://x/2.mp4"}]}"""
        assertEquals("https://x/2.mp4", CoverVideo.community(list, "Flowers (Official Video)", "Miley Cyrus")); assertEquals(null, CoverVideo.community(list, "Flowers", "Otra"))
    }

    /** Usa internet: solo corre con -Dred=1. Artistas escritos como los manda YouTube Music en español. */
    @Test fun videosConArtistasEnEspanol() {
        assumeTrue(System.getProperty("red") == "1")
        listOf("TQG" to "KAROL G y Shakira", "Ella Baila Sola" to "Eslabon Armado y Peso Pluma", "Classy 101" to "Feid y Young Miko", "Hey Mor" to "Ozuna y Feid", "Soltera" to "Shakira", "Veneka" to "Rawayana y Akapellah",
            "Perro Negro (feat. Feid)" to "Bad Bunny", "Die With A Smile" to "Lady Gaga y Bruno Mars", "Birds of a Feather" to "Billie Eilish", "Espresso" to "Sabrina Carpenter", "BAILE INoLVIDABLE" to "Bad Bunny", "Desconocidos" to "Mau y Ricky, Manuel Turizo y Camilo",
            "Si Antes Te Hubiera Conocido" to "KAROL G", "Me Rehúso" to "Danny Ocean", "Gata Only" to "FloyyMenor y Cris MJ", "Luna ft. ATL Jacob" to "Feid", "Starboy (feat. Daft Punk)" to "The Weeknd", "Pepas" to "Farruko")
            .forEach { (t, a) -> val t0 = System.currentTimeMillis(); val r = runCatching { CoverVideo.songs(t, a).firstNotNullOfOrNull { (x, y) -> CoverVideo.lookup(x, y, null) } }
                println("ESP $t | $a: ${r.exceptionOrNull() ?: r.getOrNull()?.takeLast(28)} ${System.currentTimeMillis() - t0}ms") }
    }

    /** Usa internet: solo corre con -Dred=1. Con pausas, como al oír música de verdad. */
    @Test fun videosConPausa() {
        assumeTrue(System.getProperty("red") == "1")
        listOf("Ella Baila Sola" to "Eslabon Armado y Peso Pluma", "Veneka" to "Rawayana y Akapellah", "BAILE INoLVIDABLE" to "Bad Bunny", "Si Antes Te Hubiera Conocido" to "KAROL G", "Gata Only" to "FloyyMenor y Cris MJ", "Starboy (feat. Daft Punk)" to "The Weeknd")
            .forEach { (t, a) -> println("PAUSA $t: " + (runCatching { CoverVideo.lookup(t, a, null) }.let { r -> r.exceptionOrNull()?.toString()?.take(70) ?: r.getOrNull()?.takeLast(28) })); Thread.sleep(6000) }
    }

    @Test fun bloqueoGuardado() {
        val l = app.vidrio.data.LockLook(face = app.vidrio.data.LockFace.Side, size = .9f, left = "", note = "«Hola» | \"ñ\"\n=", always = app.vidrio.data.Always.Ten)
        org.junit.Assert.assertEquals(l, app.vidrio.data.LockLook.read(l.write()))
        val old = app.vidrio.data.LockLook(left = "", right = "")
        org.junit.Assert.assertEquals(old, app.vidrio.data.LockLook.read("", old))
        org.junit.Assert.assertEquals(app.vidrio.data.LockLook(size = 1.2f), app.vidrio.data.LockLook.read("""{"face":"Nada","size":99,"shade":"x"}"""))
    }

    @Test fun cuentasDelBuscador() {
        fun eq(a: String?, b: String) = assertEquals(b, a, app.vidrio.data.solve(b))
        eq("75.000", "25.000 x 3"); eq("10.000", "20 % de 50.000"); eq("10.000", "20% de 50.000"); eq("22", "(3,5+2)*4"); eq("14", "2+3*4"); eq("2,5", "5/2"); eq("0,333333", "1/3"); eq("-3", "2-5"); eq("1.234.567", "1.234.566+1"); eq("3,75", "2.5*1.5"); eq("0", "5-5")
        listOf("hola", "2026", "3-4-2026", "28/12/2026", "300-123-4567", "5/0", "2+", "50%", "-5", "1..2+3", "(2+3", "xbox 360", "+57 300 000 0000").forEach { eq(null, it) }
    }
    @Test fun loCopiado() {
        fun kind(s: String) = app.vidrio.data.copiedKind(s)
        listOf("https://ejemplo.com/x?a=1", "ejemplo.com", "www.a.com/b").forEach { assertEquals(it, app.vidrio.data.Copied.Link, kind(it)) }
        listOf("+57 300 000 0000", "3000000000", "(601) 555-0000").forEach { assertEquals(it, app.vidrio.data.Copied.Phone, kind(it)) }
        listOf("Calle 10 # 5-20, Bogotá", "hola", "1234", "mira https://a.com ya").forEach { assertEquals(it, app.vidrio.data.Copied.Text, kind(it)) }
    }
    @Test fun seccionesEnOrden() {
        val all = app.vidrio.data.FindPart.entries
        assertEquals(all, app.vidrio.data.piecesOf(emptyList(), all).map { it.first }); assertEquals(listOf("Recent", "Apps", "Where"), app.vidrio.data.piecesOf(emptyList(), all).filter { it.second }.map { it.first.name })
        val got = app.vidrio.data.piecesOf(listOf("Song", "-Recent", "NoExiste", "Song"), all)
        assertEquals(all.size, got.size); assertEquals("Song" to true, got[0].first.name to got[0].second); assertEquals("Recent" to false, got[1].first.name to got[1].second)
        assertEquals(got, app.vidrio.data.piecesOf(app.vidrio.data.packPieces(got), all))
    }
    @Test fun diasQueFaltan() {
        val d = java.time.LocalDate.of(2026, 12, 28); fun c(n: String, s: String) = app.vidrio.data.countdown(n, s, d)
        assertEquals("9" to "días para el viaje", c("el viaje", "2027-01-06")); assertEquals("1" to "día", c("", "2026-12-29")); assertEquals("Hoy" to "es el viaje", c("el viaje", "2026-12-28")); assertEquals(null, c("x", "2026-12-27")); assertEquals(null, c("x", ""))
    }
    @Test fun frasesYAplicacionesDelMomento() {
        val l = app.vidrio.data.LockLook(note = "a\nb\nc"); val d = java.time.LocalDate.of(2026, 12, 28)
        assertEquals(setOf("a", "b", "c"), (0L..2L).map { l.phrase(d.plusDays(it)) }.toSet()); assertEquals("", app.vidrio.data.LockLook().phrase(d)); assertEquals(l.copy(many = 3, manyAt = 7), app.vidrio.data.LockLook.read(l.copy(many = 3, manyAt = 7).write()))
        assertEquals(listOf("noche", "mucho"), app.vidrio.data.likely(mapOf("mucho" to 9, "noche" to 4), mapOf("noche@5" to 4, "mucho@2" to 9), 21)); assertEquals("mucho", app.vidrio.data.likely(mapOf("mucho" to 9, "noche" to 4), mapOf("noche@5" to 4, "mucho@2" to 9), 9).first())
    }
    @Test fun climaPorHoras() {
        val all = app.vidrio.data.Weather.readHours("""{"hourly":{"time":["2026-12-28T12:00","2026-12-28T13:00","2026-12-28T14:00","2026-12-28T15:00"],"temperature_2m":[18.6,19,null,17],"weather_code":[0,61,3,3]}}""")
        assertEquals(listOf(19, 19, 17), all.map { it.degrees }); assertEquals("Lluvia", all[1].sky); assertEquals(0, app.vidrio.data.Weather.readHours("{}").size)
        app.vidrio.data.Weather.hours = all; assertEquals(listOf(12, 15), app.vidrio.data.Weather.ahead(java.time.LocalDateTime.of(2026, 12, 28, 12, 30)).map { it.at.hour }); assertEquals(0, app.vidrio.data.Weather.ahead(java.time.LocalDateTime.of(2026, 12, 28, 15, 30)).size); app.vidrio.data.Weather.hours = emptyList()
    }

    @Test fun descuentosYRecargos() {
        fun eq(a: String?, b: String) = assertEquals(b, a, app.vidrio.data.solve(b))
        eq("45.000", "50.000 - 10%"); eq("59.500", "50.000 + 19 %"); eq("40.500", "50.000-10%-10%"); eq("99,8", "100-10%*2"); eq("5.000", "50.000 x 10%"); eq("90", "(50+50)-10%"); eq("120", "100+(20)")
    }
    @Test fun horasDelClimaEnLaHoraDelCelular() {
        val at = java.time.ZonedDateTime.of(2026, 12, 28, 15, 0, 0, 0, java.time.ZoneId.systemDefault())
        val h = app.vidrio.data.Weather.readHours("""{"hourly":{"time":[${at.toEpochSecond()}],"temperature_2m":[20],"weather_code":[0]}}""")
        assertEquals(listOf(at.toLocalDateTime()), h.map { it.at })
    }
    @Test fun copiaConUnAjusteDesconocidoVacio() {
        assertEquals(mapOf("tabs" to true), app.vidrio.data.Backup.read("""{"vidrio":1,"ajustes":{"nuevo":"","tabs":"b:true"}}""", mapOf("tabs" to 'b')))
    }
    /** Las letras vienen de sitios ajenos: ninguna, por rara que sea, puede cerrar el launcher. */
    @Test fun letrasDanadasNoCierranNada() {
        val good = listOf("[00:01.00]hola <00:01.20>mundo\n[00:05.00](eco) sigue\n[99:99.99]\n[x]", "[00:01.00]<00:01.00>Ho<00:01.10>la <00:02.00>\n[00:03.00]", """<tt><body><p begin="1" end="2"><span begin="1" end="1.5">Ho</span><span begin="1.5" end="2">la</span></p></body></tt>""", "[ti:x]\n[offset:-99999999]\n[00:00.00] ( ")
        val r = java.util.Random(7); val bits = "[]<>:.0123456789() \n\r♪&\"/".toList()
        repeat(6000) { n ->
            val b = StringBuilder(good[n % good.size]); repeat(1 + r.nextInt(6)) { val i = r.nextInt(b.length.coerceAtLeast(1)); if (b.isNotEmpty() && r.nextBoolean()) b.deleteCharAt(i) else b.insert(i.coerceAtMost(b.length), bits[r.nextInt(bits.size)]) }
            val l = try { app.vidrio.music.Lyrics.parse(b.toString()) } catch (e: Exception) { throw AssertionError("con: $b", e) }
            l.forEachIndexed { i, x -> try { app.vidrio.music.Lyrics.sung(x, l.getOrNull(i + 1)?.timeMs ?: Long.MAX_VALUE, 1500) } catch (e: Exception) { throw AssertionError("cantando: $b", e) } }
        }
    }

    /** Al cambiar de ciudad sin internet no puede quedar la temperatura de la otra. */
    @Test fun otraCiudadNoHeredaElClima() {
        val w = app.vidrio.data.Weather
        try {
            w.now = app.vidrio.data.Weather.Now(31, "Despejado"); w.of = "Cúcuta;7.89;-72.50"
            val j = kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.Unconfined) { w.refresh("Bogotá;4.61;-74.08") }
            val seen = w.now; j.cancel(); org.junit.Assert.assertTrue("quedó $seen", seen == null)
        } finally { w.now = null; w.of = "" }
    }
}
