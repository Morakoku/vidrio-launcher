package app.vidrio.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.semantics.heading
import app.vidrio.data.Prefs
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vidrio.R
import app.vidrio.data.AppInfo
import app.vidrio.data.Apps
import app.vidrio.data.Group
import kotlinx.coroutines.launch

/** Todas las aplicaciones: pestañas arriba, letras a la derecha y el buscador abajo, cerca del pulgar. */
@Composable
fun VaultPage(scene: Scene, apps: List<AppInfo>, grip: Grip, active: Boolean, top: Dp, bottom: Dp, onOptions: () -> Unit, onHold: (AppInfo) -> Unit, onApp: (AppInfo, Rect?) -> Unit) {
    val cols = drawerColumns
    var group by remember { mutableStateOf<Group?>(null) }
    var query by remember { mutableStateOf("") }
    val grid = rememberLazyGridState()
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(active) { if (!active) { focus.clearFocus(); query = ""; group = null; grid.scrollToItem(0) } }
    LaunchedEffect(group, query) { grid.scrollToItem(0) }

    val groups = remember(apps, Prefs.groups) { Group.entries.filter { g -> apps.any { it.shelf == g } } }
    val shown = when { query.isNotBlank() -> Apps.search(apps, query); group != null -> apps.filter { it.shelf == group }; else -> apps }
    val all = group == null && query.isBlank()
    // Las más usadas primero; al principio, las de la barra.
    val often = remember(apps, active, cols) { val by = apps.associateBy { it.key }; (Prefs.uses.entries.sortedByDescending { it.value }.map { it.key } + Prefs.dock + Prefs.home).distinct().mapNotNull { by[it] }.take(cols) }
    val letters = remember(apps) { apps.mapIndexed { i, a -> (a.search.firstOrNull()?.takeIf { it in 'a'..'z' }?.uppercaseChar() ?: '#') to i }.distinctBy { it.first } }

    Column(Modifier.fillMaxSize().padding(top = top + 6.dp)) {
        if (skin.poster) {
            Label("Aplicaciones", 34.sp, Modifier.padding(start = 20.dp, top = 8.dp, bottom = 6.dp).semantics { heading() }, FontWeight.Bold, spacing = -.02f)
            if (Prefs.tabs) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), Arrangement.spacedBy(8.dp)) {
                Chip("Todo", group == null) { group = null; query = "" }
                groups.forEach { g -> Chip(g.title, group == g) { group = g; query = "" } }
            }
        } else if (Prefs.tabs) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            Tab("Todo", group == null) { group = null; query = "" }
            groups.forEach { g -> Tab(g.title, group == g) { group = g; query = "" } }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val unit = minOf(Unit1, (maxWidth - 38.dp) / cols - 5.dp)
            LazyVerticalGrid(
                GridCells.Fixed(cols), Modifier.fillMaxSize(), grid, PaddingValues(12.dp, 18.dp - Head, 26.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(22.dp - Head),
            ) {
                if (shown.isEmpty()) item(span = { GridItemSpan(cols) }) { Label("No tienes una aplicación con ese nombre.", 16.sp, Modifier.padding(10.dp), FontWeight.Normal, lines = 3) }
                if (all && Prefs.often && often.isNotEmpty()) {
                    items(often, key = { "f" + it.key }) { a -> AppCell(a, Modifier.follow(0, 26f) { scene.pos() - 1f }, unit, onLong = { onHold(a) }, grip = grip, onOpen = onApp) }
                    item(key = "raya", span = { GridItemSpan(cols) }) { Box(Modifier.padding(start = 8.dp, end = 8.dp, top = Head).fillMaxWidth().height(1.dp).background(Color(0x24FFFFFF))) }
                }
                itemsIndexed(shown, key = { _, a -> a.key }) { i, a ->
                    val move = if (Motion.off) Modifier else Modifier.animateItem(Motion.swap(Motion.FAST), Motion.move(Motion.FAST), Motion.swap(Motion.QUICK))
                    AppCell(a, move.wave(scene, Prefs.boards.size + 1, i % cols, cols).follow(minOf(i / cols + 1, 6), 26f) { scene.pos() - 1f }, unit, onLong = { onHold(a) }, grip = grip, onOpen = onApp)
                }
            }
            if (all && Prefs.letters && apps.size > 12) Letters(letters.map { it.first }, Modifier.align(Alignment.CenterEnd)) { l -> scope.launch { grid.scrollToItem(letters[l].second + if (!Prefs.often || often.isEmpty()) 0 else often.size + 1) } }
        }
        Row(
            Modifier.padding(16.dp, 6.dp, 16.dp, bottom + 14.dp).fillMaxWidth().height(50.dp).clip(CircleShape).background(Color(0x12FFFFFF)).border(1.dp, Color(0x4DFFFFFF), CircleShape).padding(start = 18.dp),
            Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
        ) {
            Icon(R.drawable.u_buscar, 20.dp)
            BasicTextField(
                query, { query = it }, Modifier.weight(1f), singleLine = true, textStyle = TextStyle(Color.White, 17.sp), cursorBrush = SolidColor(Color.White),
                decorationBox = { inner -> Box(Modifier.heightIn(min = Touch), Alignment.CenterStart) { if (query.isEmpty()) Label("Buscar aplicaciones", 17.sp, color = Color(0xE6FFFFFF), weight = FontWeight.Normal); inner() } },
            )
            Box(Modifier.size(50.dp).semantics { contentDescription = "Opciones" }.clickable(null, null, onClick = onOptions).drawBehind {
                for (i in -1..1) drawCircle(Color.White, 1.9.dp.toPx(), center + Offset(0f, i * 7.dp.toPx()))
            })
        }
    }
}

@Composable
private fun Tab(text: String, on: Boolean, onClick: () -> Unit) {
    val p by animateFloatAsState(if (on) 1f else 0f, Motion.move(Motion.FAST), label = "pestaña")
    Box(
        Modifier.height(48.dp).semantics { selected = on }.clickable(null, null, onClick = onClick).padding(horizontal = 11.dp).drawBehind {
            // La raya crece desde el centro.
            val w = size.width * p; val h = 2.5.dp.toPx()
            drawRoundRect(Color.White, Offset((size.width - w) / 2, size.height - h - 4.dp.toPx()), Size(w, h), CornerRadius(h))
        }, Alignment.Center,
    ) { Label(text, 17.sp, Modifier.graphicsLayer { alpha = .62f + .38f * p }, if (on) FontWeight.SemiBold else FontWeight.Normal, shadow = true) }
}

/** Se desliza el dedo por las letras y la lista salta. */
@Composable
private fun Letters(all: List<Char>, modifier: Modifier, onLetter: (Int) -> Unit) {
    var at by remember { mutableIntStateOf(-1) }
    val pick by rememberUpdatedState(onLetter)
    val now by rememberUpdatedState(all)
    Column(
        modifier.width(30.dp).clearAndSetSemantics { }.pointerInput(Unit) {
            awaitEachGesture {
                val d = awaitFirstDown()
                d.consume()
                fun set(y: Float) { val i = (y / size.height * now.size).toInt().coerceIn(0, now.lastIndex); if (i != at) { at = i; pick(i) } }
                set(d.position.y)
                try {
                    while (true) {
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                        if (!c.pressed) break
                        c.consume(); set(c.position.y)
                    }
                } finally { at = -1 }
            }
        }, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        all.forEachIndexed { i, c ->
            val p by animateFloatAsState(if (at == i) 1f else 0f, Motion.move(Motion.QUICK), label = "letra")
            Label(c.toString(), 11.sp, Modifier.width(30.dp).padding(vertical = 2.dp).graphicsLayer { translationX = -16.dp.toPx() * p; val s = 1f + .9f * p; scaleX = s; scaleY = s }, FontWeight.SemiBold, align = TextAlign.Center, shadow = true)
        }
    }
}
