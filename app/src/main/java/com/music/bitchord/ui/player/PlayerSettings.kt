package com.music.bitchord.ui.player

import android.os.Build
import androidx.compose.runtime.mutableIntStateOf
import app.vidrio.data.LyricStyle
import app.vidrio.data.Prefs
import app.vidrio.ui.Motion

/** Los ajustes que BitChord lee de su propia app, aquí tomados de los de Vidrio. */
internal object PlayerSettings {
    val reduceAnimation: Boolean get() = Motion.off
    val reduceDynamicBlur: Boolean get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
    val lyricsBlur: Boolean get() = Prefs.lyricStyle != LyricStyle.Plain
    val showTotalDuration: Boolean get() = false
    val lyricsOffsetMs = mutableIntStateOf(0)
}
