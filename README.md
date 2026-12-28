<div align="center">

# Vidrio

**Un launcher para Android con tu música en el centro y todo a tu gusto.**

[![Compilación](https://github.com/Morakoku/vidrio-launcher/actions/workflows/android.yml/badge.svg)](https://github.com/Morakoku/vidrio-launcher/actions/workflows/android.yml)
[![Versión](https://img.shields.io/github/v/release/Morakoku/vidrio-launcher?label=versi%C3%B3n)](https://github.com/Morakoku/vidrio-launcher/releases/latest)
[![Licencia GPL-3.0](https://img.shields.io/badge/licencia-GPL--3.0-blue)](LICENSE)
![Android 9 o más](https://img.shields.io/badge/Android-9%20o%20m%C3%A1s-3ddc84)

[Descargar](https://github.com/Morakoku/vidrio-launcher/releases/latest) · [Privacidad](#privacidad) · [Compilar](#compilar) · [English](README.en.md)

<img src="docs/img/portada.webp" alt="Inicio, reproductor de música, pantalla de bloqueo con secciones y buscador">

</div>

Vidrio reemplaza la pantalla de inicio del celular. A la izquierda está la música, con la letra al ritmo de la canción; en el centro, tu inicio; a la derecha, todas las aplicaciones. Funciona con el reproductor que ya usas y no tiene cuentas, anuncios ni estadísticas.

> Está en desarrollo. Se prueba sobre todo en el computador y todavía faltan pruebas en celulares de distintas marcas.

## Qué trae

**Música.** Controla cualquier reproductor. Muestra la letra palabra por palabra cuando existe, la carátula animada y, si suena YouTube, su video. Puedes corregir una canción mal reconocida o adelantar y atrasar la letra.

**Inicio.** Hasta seis páginas, widgets apilables, carpetas, iconos de varios tamaños y cuadrícula ajustable. Deslizar sobre un icono abre otra aplicación o un widget. Los cambios se pueden deshacer.

**Buscador.** Antes de escribir muestra lo que tú elijas y en tu orden: búsquedas recientes, aplicaciones para ese momento, contactos favoritos, atajos, lo que copiaste, próxima cita y más. También resuelve cuentas.

**Pantalla de bloqueo.** Once diseños de hora, frases y fotos que se turnan, y secciones para el clima, los pendientes, la batería o una cuenta regresiva. Va antes de la de Android: la huella y la clave las sigue pidiendo el sistema.

**Iconos.** Paquetes compatibles con otros launchers, temas de Infinix, Tecno e itel (`.xth`, `.zth`), y nombre o icono propio para una sola aplicación.

### Siete estilos

<img src="docs/img/estilos.webp" alt="Estilos Noche, Revista, Blanco y negro, Colores y Compacto">

Además de los de la imagen están BitChord, el inicial, e Infinix.

### La hora, a tu manera

<img src="docs/img/bloqueo.webp" alt="Pantalla de bloqueo con los estilos Revista, Agujas, En palabras, Cartel y Disco">

<details>
<summary><b>Todo lo demás</b></summary>

- Aplicaciones clonadas y del perfil de trabajo, con sus propias notificaciones.
- Aplicaciones ocultas, protegidas con la huella o la clave del celular.
- Hora siempre a la vista: 10 minutos, mientras carga o siempre. Gasta más batería que la del fabricante.
- Video de YouTube en una ventana pequeña, y sobre otras aplicaciones si lo activas.
- Búsqueda por iniciales: «mp» encuentra Mercado Pago.
- Colores tomados del fondo de pantalla.
- Animaciones a elección en cada parte (abrir aplicaciones, carpetas, menús, páginas, bloqueo), con muestra, velocidad y rebote. Hasta 144 Hz.
- Gestos ajustables.
- Copia de seguridad en un archivo.

</details>

## Instalar

1. Descarga el APK desde [la última versión](https://github.com/Morakoku/vidrio-launcher/releases/latest) y ábrelo.
2. Android pedirá permiso para instalar aplicaciones de esa fuente.
3. Al abrir Vidrio, acepta usarlo como pantalla de inicio.
4. Para la música y los globos de notificaciones, da el acceso a notificaciones. Si Android lo bloquea, entra a **Ajustes → Aplicaciones → Vidrio → ⋮ → Permitir ajustes restringidos** y vuelve a intentarlo.

Necesita Android 9 o más. La interfaz está en español.

## Permisos

Cada uno se pide solo cuando usas lo que lo necesita.

| Permiso | Para qué |
| --- | --- |
| Acceso a notificaciones | Ver y controlar la música, y contar avisos. No se lee ningún mensaje |
| Mostrar sobre otras apps | Pantalla de bloqueo y video flotante |
| Contactos | Contactos favoritos en el buscador |
| Calendario | Próxima cita en el buscador y en el bloqueo |

## Privacidad

Los contactos, el calendario, lo que copias y tus búsquedas recientes no salen del celular. Vidrio solo se conecta para esto:

| Función | Qué se envía | A quién |
| --- | --- | --- |
| Letra | Título, artista y duración | BetterLyrics y [LRCLIB](https://lrclib.net) |
| Carátula animada | Título, artista y disco | Apple. También se descarga una lista de la comunidad, sin decir qué suena |
| Video | Título y canal de lo que suena en YouTube | YouTube |
| Clima | La ciudad que escribas, no tu ubicación | [Open-Meteo](https://open-meteo.com) |

Lo que escribes en el buscador va al navegador o a la aplicación que elijas.

## Compilar

Hace falta el JDK 17 y el SDK de Android 37.

```bash
git clone https://github.com/Morakoku/vidrio-launcher.git
cd vidrio-launcher
./gradlew :app:assembleRelease
```

Las pruebas se corren con `./gradlew :app:testDebugUnitTest` y dejan una imagen de cada pantalla en `app/build/pantallas`.

| Carpeta | Qué hay |
| --- | --- |
| `app/vidrio/data` | Aplicaciones, ajustes, clima, temas y secciones |
| `app/vidrio/music` | Sesión de música, letra, carátula y YouTube |
| `app/vidrio/ui` | Pantallas, estilos y animaciones |
| `com/music/bitchord` | Código adaptado de BitChord |

Está hecho en Kotlin con Jetpack Compose. Un estilo nuevo es una entrada en `ui/Skins.kt`; uno de bloqueo, en `data/LockLook.kt`.

## Participar

Si algo falla, [abre un reporte](https://github.com/Morakoku/vidrio-launcher/issues/new) con la marca del celular, la versión de Android y los pasos para repetirlo. Los cambios se reciben por *pull request*.

## Créditos

- [BitChord](https://github.com/TeamBitChord/BitChord), GPL-3.0: reproductor, letra, fondo de colores y mini reproductor, adaptados.
- [IosLauncherAndroid](https://github.com/Pathrinarayanan/IosLauncherAndroid), MIT: punto de partida del proyecto ([licencia](LICENSE-MIT-base)).
- [Open-Meteo](https://open-meteo.com), CC BY 4.0: datos del clima.
- Foto inicial del búho: Pixabay, CC0.

Vidrio es un proyecto independiente. No es una aplicación oficial de BitChord, Infinix, YouTube ni Apple, y sus marcas pertenecen a sus dueños.

## Licencia

[GPL-3.0](LICENSE). Puedes usarlo, cambiarlo y compartirlo si mantienes esa licencia y entregas también el código.
