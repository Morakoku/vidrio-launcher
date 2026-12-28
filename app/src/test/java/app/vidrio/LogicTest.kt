package app.vidrio

import app.vidrio.data.Apps
import app.vidrio.data.Group
import app.vidrio.data.TileSize
import app.vidrio.data.pack
import app.vidrio.data.plain
import app.vidrio.data.webAddress
import app.vidrio.music.CoverVideo
import app.vidrio.music.LyricLine
import app.vidrio.music.Lyrics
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
        assertEquals("https://guaki.online", webAddress("guaki.online"))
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
}
