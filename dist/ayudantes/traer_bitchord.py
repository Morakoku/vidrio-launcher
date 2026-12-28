"""Copia piezas de BitChord (GPL-3.0) al launcher, quitando lo que depende de su propia app."""
import re, os
B='dist/bitchord-fuente/'; J='kotlin/com/music/bitchord/'
U=B+'sharedUi/src/jvmSharedMain/'+J; S=B+'shared/src/jvmSharedMain/'+J; A=B+'sharedUi/src/androidMain/'+J
O='app/src/main/java/com/music/bitchord/'
HEAD='// Tomado de BitChord (https://github.com/TeamBitChord/BitChord), licencia GPL-3.0. Adaptado para Vidrio en diciembre de 2026.\n'
def span(L,i):
    """Declaración que empieza en la línea i: con su comentario y anotaciones, hasta que cierran sus llaves."""
    a=i
    while a and (L[a-1].startswith('@') or L[a-1].startswith(')') and any(l.startswith('@') for l in L[max(0,a-6):a])): a-=1
    if a and L[a-1].strip().endswith('*/'):
        a-=1
        while not L[a].lstrip().startswith('/**'): a-=1
    d=0; b=i; seen=False
    while True:
        s=re.sub(r'//.*|"(\\.|[^"\\])*"|\'(\\.|[^\'\\])\'','',L[b])
        d+=sum(s.count(c) for c in '({[')-sum(s.count(c) for c in ')}]')
        n=L[b+1] if b+1<len(L) else ''
        if d<=0 and not re.search(r'(=|,|\.|&&|\|\||->|\+|else)\s*$',s) and not re.match(r'\s+(\.|\?|:|else|if|&&|\|\||\+)|\s*\{',n) and not (n.startswith(' ') and n.strip() and not s.rstrip().endswith('}') and d==0 and s.rstrip().endswith(('=','if')) ): break
        b+=1
    return a,b+1
def at(L,name):
    r=re.compile(r'^(?:(?:internal|private|public|actual|expect|suspend|const|data|sealed|enum|inline)\s+)*(?:fun|val|var|class|object|interface)\s+(?:<[^>]+>\s+)?(?:[\w<>.?, ]+\.)?'+re.escape(name)+r'\b')
    k=[i for i,l in enumerate(L) if r.match(l)]
    assert k,name
    return k
def drop(t,*names):
    for n in names:
        L=t.split('\n')
        for i in reversed(at(L,n)): a,b=span(L,i); del L[a:b]
        t='\n'.join(L)
    return t
def pick(t,*names):
    L=t.split('\n'); head=[l for l in L if l.startswith(('package ','import '))]; out=[]
    for n in dict.fromkeys(names):
        for i in at(L,n): a,b=span(L,i); out+=['']+L[a:b]
    return head[0]+'\n\n'+'\n'.join(head[1:])+'\n'+'\n'.join(out)+'\n'
def common(t):
    t=re.sub(r'val (\w+) by PlayerSettings\.(\w+)\.collectAsStateWithLifecycle\(\)',r'val \1 = PlayerSettings.\2',t)
    t=re.sub(r'\b(PlayerSettings\.\w+)\.collectAsStateWithLifecycle\(\)',r'\1',t)
    t=re.sub(r'^import (com\.music\.bitchord\.R\b|org\.jetbrains\.compose\.resources|com\.music\.bitchord\.sharedui|androidx\.lifecycle\.compose\.collect|coil3|dev\.chrisbanes).*\n','',t,flags=re.M)
    t=t.replace('Res.string.','R.string.bc_').replace('Res.array.','R.array.bc_').replace('Res.drawable.','R.drawable.').replace('DrawableResource','Int').replace('vectorResource(','ImageVector.vectorResource(')
    t=re.sub(r'^(internal |private |public )?(actual|expect) ',r'\1',t,flags=re.M)
    add=[i for k,i in [('stringResource(','androidx.compose.ui.res.stringResource'),('stringArrayResource(','androidx.compose.ui.res.stringArrayResource'),('painterResource(','androidx.compose.ui.res.painterResource'),('ImageVector.','androidx.compose.ui.graphics.vector.ImageVector'),('ImageVector.vectorResource(','androidx.compose.ui.res.vectorResource'),(' R.','app.vidrio.R'),('(R.','app.vidrio.R')] if k in t]
    for i in dict.fromkeys(add):
        if f'import {i}\n' not in t: t=t.replace('\nimport ',f'\nimport {i}\nimport ',1) if '\nimport ' in t else re.sub(r'^(package .*\n)',rf'\1\nimport {i}\n',t,count=1)
    # Fuera los import que ya no se usan.
    body=re.sub(r'^import .*\n','',t,flags=re.M)
    def keep(m):
        n=(m[2] or m[1].split('.')[-1])
        return m[0] if n in('*','getValue','setValue','plus','times','minus') or re.search(r'\b'+re.escape(n)+r'\b',body) else ''
    return re.sub(r'^import ([\w.*]+)(?: as (\w+))?\n',keep,t,flags=re.M)
def put(rel,t):
    os.makedirs(os.path.dirname(O+rel),exist_ok=True); open(O+rel,'w').write(HEAD+common(t))
rd=lambda p:open(p).read()
def sub(t,a,b,n=1):
    assert t.count(a)>=1,a[:90]; return t.replace(a,b,n) if n else t.replace(a,b)

# ---- letra: modelo y lectores ----
for f in ['LyricLine','LyricAlignments','LyricGaps','LyricSections','BackgroundVocals','EnhancedLrc','TtmlLyrics','SyllableRuns']: put(f'data/lyrics/{f}.kt',rd(S+f'data/lyrics/{f}.kt'))
t=rd(S+'data/lyrics/LrcLib.kt')
a=t.index('    /**\n     * `[mm:ss.xx] words`.'); h=t.index('object LrcLib'); t=t[:t.index('\nimport')+1]+'\nimport kotlin.math.abs\n\nobject LrcLib {\n\n'+t[a:]
c=t.index('    /**\n     * YouTube Music titles are noisy'); d=t.index('    /**\n     * The `<mm:ss.xx>` runs'); t=t[:c]+t[d:]
c=t.index('    private val NOISE'); t=t[:c]+'}\n'
put('data/lyrics/LrcLib.kt',t)
t=rd(S+'data/lyrics/ProviderLyrics.kt'); put('data/lyrics/KaraokeLrc.kt',pick(t,'KaraokeLrc'))

# ---- reproducción, vibración, gráficos ----
put('playback/PlaybackPosition.kt',rd(U+'playback/PlaybackPosition.kt')); put('ui/ForegroundState.kt',rd(U+'ui/ForegroundState.kt'))
put('ui/haptics/Haptics.kt',drop(rd(U+'ui/haptics/Haptics.kt'),'Haptics','rememberHaptics'))
put('ui/haptics/HapticsAndroid.kt',re.sub(r'\bactual ','',rd(A+'ui/haptics/Haptics.android.kt')))
put('ui/graphics/ColorUtils.kt',rd(U+'ui/graphics/ColorUtils.kt')); put('ui/graphics/FadingEdges.kt',rd(U+'ui/graphics/FadingEdges.kt')); put('ui/graphics/FadeCurve.kt',rd(U+'ui/graphics/FadeCurve.kt'))
put('ui/icons/BitChordIcons.kt',rd(U+'ui/icons/BitChordIcons.kt'))

# ---- reproductor ----
P=U+'ui/player/'
for f in ['LyricClock','LyricFocus','LyricsControlsGesture','PlayerChrome','PlayerSkipMotion','ExpandedPlayPauseMotion','PlayerPlayPauseMotion','ThinSlider']: put(f'ui/player/{f}.kt',rd(P+f+'.kt'))
t=rd(B+'shared/src/commonMain/'+J+'data/settings/TrackAnalysisState.kt'); put('data/settings/MixBlend.kt',pick(t,'MixBlend'))
t=rd(P+'PlayerLyrics.kt')
t=drop(t,'LyricsTranslationUiState','LyricsDisplayMode','TranslationToggleButton','RomanizationToggleButton','LyricsTranslationUi','rememberLyricsTranslation','LyricsTranslationMotion','LyricsStatusWithChange')
t=sub(t,'Font(Res.font.vazirmatn_regular)','null as FontFamily?').replace('FontFamily(vazirmatn)','vazirmatn')
put('ui/player/PlayerLyrics.kt',t)
t=rd(A+'ui/player/PlayerPlatformUi.android.kt'); t=t.replace('Boolean\n    get() = Build','Boolean get() = Build')
put('ui/player/PlayerPlatformUi.kt',pick(t,'uptimeMillis','renderEffectBlurSupported','supportsLyricStripMarquee','clipShiftedDown'))
t=rd(P+'PlayerControls.kt')
t=pick(t,'SCRUBBER_LABEL_LIFT','PlayerScrubber','MixingLabel','MIXING_LABEL_REST','BADGE_SIZE_BUMP','bleedHorizontally','TransportRow','VOLUME_ROW_HEIGHT','VolumeRow','CIRCLE_DISC_DODGE_GAIN','CIRCLE_DISC_ALPHA','BOTTOM_ROW_BRIGHT','BrightChromeInk','SCRUBBER_LABELS_DODGED','brightRowInk','SoftenedChromeInk','brightRowChrome','SLIDERS_DODGED','SliderChromeInk','SoftenedSliderInk','sliderChromeInk','SLIDER_TRACK_ALPHA','SliderInk','sliderInk','CircleGlyph','discFill','glassRim','TransportGlyph','BottomGlyph','BOTTOM_ACTION_SIZE','BOTTOM_ICON_SIZE','BOTTOM_ACTIVE_TILE_SIZE','BOTTOM_ACTIVE_TILE_CORNER','BOTTOM_ACTIVE_TILE_ALPHA','PlaybackOriginCaption','PLAYER_SKIP_ICON_SIZE','PLAYER_SKIP_TOUCH_SIZE','PLAYER_PRESS_CIRCLE_DIAMETER','PLAYER_SKIP_HEIGHT_SCALE','MARQUEE_DP_PER_SEC','MARQUEE_GAP','MARQUEE_REST_MS','MARQUEE_ARTIST_STAGGER_MS','MarqueeText','marqueeFade','MarqueeLine','formatTime')
t=t.replace('Icons.AutoMirrored.Rounded.VolumeDown','painterResource(Res.drawable.bc_volume_down)').replace('Icons.AutoMirrored.Rounded.VolumeUp','painterResource(Res.drawable.bc_volume_up)').replace('SmartMixBlend.collect','smartMixBlend.collect')
t=re.sub(r'val mixBlend = PlayerSettings\.smartMixBlend.*','val mixBlend = remember { mutableStateOf<com.music.bitchord.data.settings.MixBlend?>(null) }',t)
t=sub(t,'{ MixViewRequest.open = true }','{}')
put('ui/player/PlayerControls.kt',t)
put('ui/player/KeepScroll.kt',pick(rd(P+'PlayerQueue.kt'),'keepScrollInList','fadingEdges','PLAYER_LIST_EDGE_FADE'))
put('ui/player/Gutter.kt',pick(rd(P+'NowPlayingScreen.kt'),'PLAYER_GUTTER','THUMB_SIZE','HEADER_HEIGHT','ART_TITLE_GAP','ART_BOX_TOP_PAD','HERO_FADE_FRACTION','CONTROL_GAP_SPREAD_MAX','PORTRAIT_COVER_HEIGHT_RATIO','PortraitClipScrim','ArtworkScaleEasing','MESH_REFRESH_MS','LYRICS_CONTROLS_IDLE_MS','artworkBottomFade').replace('private ','internal '))
t=rd(A+'ui/graphics/ArtworkPixels.android.kt'); t=pick(t,'imageBitmapOf').replace('\nimport android','\nimport android',1)+'\n'+'\n'.join(pick(rd(U+'ui/graphics/ArtworkPixels.kt'),'argbPixels').split('\n')[4:]); put('ui/graphics/ArtworkPixels.kt',re.sub(r'\nimport coil3.*','',t))
t=rd(U+'ui/components/'+[f for f in os.listdir(U+'ui/components') if 'LINE_FADE =' in rd(U+'ui/components/'+f)][0]); put('ui/components/LineFade.kt',pick(t,'LINE_FADE'))
t=rd(P+'ArtworkMeshBackdrop.kt')
t=pick(t,'ArtworkMesh','ArtworkMeshBackdrop','drawMesh','FullArtworkScrim','FallbackBackdrop','FULL_BLUR_PASSES','boxBlurred','boxBlurPass','MESH_GRID','MESH_TEX','MESH_BLUR_RADIUS','MESH_BLUR_PASSES','MESH_FADE_MS','MESH_LIVE_FADE_MS','MESH_SAMPLE','MESH_VIBRANCE','MESH_FLOOR',*[n for n in re.findall(r'^private fun (?:\w+\.)?(\w+)\(',t,flags=re.M) if n not in('artworkPixelsRequest','clipMeshFor','boxBlurPass','boxBlurred','FullBlurTrackFade','FullBlurImage')],'blendedMesh','DrawnMesh')
# Sin la mezcla automática entre canciones: aquí solo hay una carátula a la vez.
i=t.index('@Composable\ninternal fun ArtworkMeshBackdrop('); k=t.index('        // Enough of a scrim to keep white text'); m=t[i:k]
t=t[:i]+'''@Composable
private fun MeshCanvas(mesh: ArtworkMesh?, modifier: Modifier, seam: () -> Dp, fallback: Color, live: Boolean) {
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val following by rememberUpdatedState(live)
    var shown by remember { mutableStateOf(mesh) }
    var incoming by remember { mutableStateOf<ArtworkMesh?>(null) }
    var fadingToFallback by remember { mutableStateOf(false) }
    val fade = remember { Animatable(0f) }

    LaunchedEffect(mesh, reduceAnimation) {
        val next = mesh
        // A change arriving mid-fade: fade from exactly what is on screen.
        val interrupted = incoming != null
        incoming?.let { pending ->
            val base = shown
            shown = if (base != null && !fadingToFallback) blendedMesh(base, pending, fade.value) else pending
        }
        incoming = null
        fadingToFallback = false
        val current = shown
        if (next === current) return@LaunchedEffect
        if (current == null || reduceAnimation) {
            shown = next
            return@LaunchedEffect
        }
        incoming = next
        fadingToFallback = next == null
        fade.snapTo(0f)
        fade.animateTo(
            1f,
            if (interrupted || following) tween(MESH_LIVE_FADE_MS, easing = LinearEasing)
            else tween(MESH_FADE_MS, easing = FastOutSlowInEasing),
        )
        shown = next
        incoming = null
        fadingToFallback = false
    }

    Canvas(modifier = modifier.fillMaxSize().background(fallback)) {
        val seamY = seam().toPx().coerceIn(0f, size.height)
        shown?.let { drawMesh(it, seamY, alpha = if (fadingToFallback) 1f - fade.value else 1f) }
        incoming?.let { drawMesh(it, seamY, alpha = fade.value) }

'''+t[k:]
t=sub(t,'    fallback: Color = FallbackBackdrop,\n) {\n    ArtworkMeshBackdrop(mesh, modifier, seam, fallback, mix = null)','    fallback: Color = FallbackBackdrop,\n    live: Boolean = false,\n) {\n    MeshCanvas(mesh, modifier, seam, fallback, live)')
t=re.sub(r'\nprivate data class DrawnMesh\([^)]*\)\n','\n',t)
t+='''
/** Lee los colores de la carátula. [seed] fija la disposición para cada disco. */
fun artworkMeshOf(image: ImageBitmap, seed: Int): ArtworkMesh? = meshOf(image, seed)

/** La carátula desenfocada una sola vez, a tamaño de miniatura. */
fun blurredArtwork(small: ImageBitmap): ImageBitmap = small.boxBlurred(FULL_BLUR_PASSES)

/** The player's backdrop wherever there is no sleeve to hang a mesh off: the lyrics. */
@Composable
fun FullArtworkBlurBackdrop(image: ImageBitmap?, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(FallbackBackdrop)) {
        Crossfade(image, animationSpec = tween(320, easing = FastOutSlowInEasing), label = "preparedBackdropImage") { bitmap ->
            if (bitmap != null) Image(BitmapPainter(bitmap), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Canvas(Modifier.fillMaxSize()) { drawRect(brush = FullArtworkScrim) }
    }
}
'''
t=t.replace('\nimport androidx.compose.animation.core.Animatable\n','\nimport androidx.compose.animation.Crossfade\nimport androidx.compose.animation.core.Animatable\n')
put('ui/player/ArtworkMeshBackdrop.kt',t)

# ---- mini reproductor: medidas y gestos ----
t=rd(B+'app/src/main/java/com/music/bitchord/ui/components/MiniPlayer.kt')
t=pick(t,'GLYPH_SLOT','GLYPH_SIZE','TRANSPORT_GAP','ROW_PADDING_VERTICAL','ROW_PADDING_HORIZONTAL','ART_CORNER','TRACK_SWIPE_THRESHOLD','PULL_BIAS','PULL_LIFT_EASE','PULL_LIFT_RATE','pullLift','MiniPlayerPull','miniPlayerGestures','MiniPlayerNextGlyph','NEXT_GLYPH_SIZE')
t=re.sub(r'private val (GLYPH_S|TRANSPORT|ROW_|ART_)',r'internal val \1',t).replace('R.string.widget_next','Res.string.widget_next')
put('ui/components/MiniPlayer.kt',t)
