package app.vidrio.data

import android.Manifest
import android.app.AlarmManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.CalendarContract
import android.provider.ContactsContract.CommonDataKinds.Phone as Numbers
import android.provider.Settings
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import android.text.format.DateFormat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A dónde se manda lo escrito en el buscador. */
enum class Where(val title: String, val hint: String) { Web("Web", "Buscar en internet"), Tube("YouTube", "Buscar en YouTube"), Maps("Mapas", "Buscar un lugar"), Store("Tienda", "Buscar una aplicación") }

data class Event(val title: String, val begin: Long)
data class Power(val level: Int, val charging: Boolean, /** Cuánto falta para llenarse; 0 si no se sabe. */ val leftMs: Long)
data class Person(val name: String, val number: String, val photo: ImageBitmap?)

/** Lo que se le pregunta o se le pide al celular desde el buscador y la pantalla de bloqueo. Nada de esto sale de aquí. */
object Phone {
    /** Sube cuando la persona responde a un permiso, para volver a mirar. */
    var asked by mutableIntStateOf(0); internal set
    fun can(c: Context, permission: String) = asked >= 0 && c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    fun open(c: Context, vararg ways: Intent): Boolean = ways.any { i -> runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
    private fun view(address: String) = Intent(Intent.ACTION_VIEW, Uri.parse(address))

    fun find(c: Context, where: Where, text: String): Boolean {
        val q = Uri.encode(text)
        return when (where) {
            Where.Web -> open(c, view(webAddress(text)))
            Where.Tube -> open(c, view("https://www.youtube.com/results?search_query=$q"))
            Where.Maps -> open(c, view("geo:0,0?q=$q"), view("https://www.google.com/maps/search/$q"))
            Where.Store -> open(c, view("market://search?c=apps&q=$q"), view("https://play.google.com/store/search?c=apps&q=$q"))
        }
    }

    /** Deja el número marcado; llamar lo decide la persona. */
    fun dial(c: Context, number: String) = open(c, Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))
    fun chat(c: Context, number: String): Boolean {
        val country = c.getSystemService(TelephonyManager::class.java)?.let { it.simCountryIso.ifEmpty { it.networkCountryIso } }.orEmpty().ifEmpty { Locale.getDefault().country }.uppercase()
        val full = if (number.trim().startsWith("+")) number else PhoneNumberUtils.formatNumberToE164(number, country) ?: number
        return open(c, view("https://wa.me/" + full.filter(Char::isDigit)))
    }
    fun wifi(c: Context) = open(c, *listOfNotNull(if (Build.VERSION.SDK_INT >= 29) Intent(Settings.Panel.ACTION_WIFI) else null, Intent(Settings.ACTION_WIFI_SETTINGS)).toTypedArray())
    fun bluetooth(c: Context) = open(c, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    fun settings(c: Context) = open(c, Intent(Settings.ACTION_SETTINGS))
    fun calendar(c: Context, at: Long) = open(c, Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build(), at)))

    fun copy(c: Context, text: String) { c.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Resultado", text)) }
    /** Mirar si hay algo no lo lee; leerlo hace que Android avise. */
    fun hasCopied(c: Context) = runCatching { c.getSystemService(ClipboardManager::class.java).primaryClipDescription?.hasMimeType("text/*") }.getOrNull() == true
    fun copied(c: Context): String = runCatching { c.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.coerceToText(c)?.toString() }.getOrNull().orEmpty().trim()

    /** Uno de los RINGER_MODE de Android: con sonido, en vibrar o en silencio. */
    fun rings(c: Context): Int = c.getSystemService(AudioManager::class.java).ringerMode
    /** Entre sonar y vibrar. El silencio total Android no lo deja sin otro permiso. */
    fun ring(c: Context): Int { runCatching { c.getSystemService(AudioManager::class.java).ringerMode = if (rings(c) == AudioManager.RINGER_MODE_NORMAL) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL }; return rings(c) }

    fun alarm(c: Context): Long? = c.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime?.takeIf { it > System.currentTimeMillis() }

    fun power(c: Context): Power? {
        val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val on = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        return if (level < 0) null else Power(level, on, if (on) c.getSystemService(BatteryManager::class.java).computeChargeTimeRemaining().coerceAtLeast(0) else 0)
    }

    /** La próxima cita de aquí a dos días, sin contar las de todo el día. */
    suspend fun event(c: Context): Event? = withContext(Dispatchers.IO) {
        if (!can(c, Manifest.permission.READ_CALENDAR)) return@withContext null
        val now = System.currentTimeMillis()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, now); ContentUris.appendId(it, now + 2 * 86_400_000L) }.build()
        runCatching {
            c.contentResolver.query(uri, arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN), "${CalendarContract.Instances.ALL_DAY}=0 AND ${CalendarContract.Instances.BEGIN}>=${now - 600_000}", null, "${CalendarContract.Instances.BEGIN} ASC")
                ?.use { r -> if (r.moveToFirst()) Event(r.getString(0).orEmpty().ifBlank { "Cita" }, r.getLong(1)) else null }
        }.getOrNull()
    }

    /** Los contactos marcados como favoritos. */
    suspend fun people(c: Context, most: Int = 4): List<Person> = withContext(Dispatchers.IO) {
        if (!can(c, Manifest.permission.READ_CONTACTS)) return@withContext emptyList()
        runCatching {
            c.contentResolver.query(Numbers.CONTENT_URI, arrayOf(Numbers.LOOKUP_KEY, Numbers.DISPLAY_NAME, Numbers.NUMBER, Numbers.NORMALIZED_NUMBER, Numbers.PHOTO_THUMBNAIL_URI), "${Numbers.STARRED}=1", null, "${Numbers.IS_SUPER_PRIMARY} DESC, ${Numbers.DISPLAY_NAME} ASC")?.use { r ->
                val seen = LinkedHashMap<String, Person>()
                while (r.moveToNext() && seen.size < most) seen.getOrPut(r.getString(0).orEmpty()) {
                    Person(r.getString(1).orEmpty(), r.getString(3) ?: r.getString(2).orEmpty(), r.getString(4)?.let { u -> runCatching { c.contentResolver.openInputStream(Uri.parse(u))?.use(BitmapFactory::decodeStream)?.asImageBitmap() }.getOrNull() })
                }
                seen.values.toList()
            }
        }.getOrNull().orEmpty()
    }

    private val spanish = Locale.forLanguageTag("es")
    fun clock(c: Context, at: Long): String = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(c)) "H:mm" else "h:mm a", spanish))
    fun hour(c: Context, at: java.time.LocalDateTime): String = at.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(c)) "H:mm" else "h a", spanish))
    /** «3:00 p. m.», «mañana, 6:30 a. m.» o «jueves, 6:30 a. m.». */
    fun moment(c: Context, at: Long, today: LocalDate = LocalDate.now()): String {
        val day = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()
        return (if (day == today) "" else if (day == today.plusDays(1)) "mañana, " else day.format(DateTimeFormatter.ofPattern("EEEE", spanish)) + ", ") + clock(c, at)
    }
    fun span(ms: Long): String { val m = (ms + 30_000) / 60_000; return if (m < 60) "$m min" else "${m / 60} h" + if (m % 60 > 0) " ${m % 60} min" else "" }
}
