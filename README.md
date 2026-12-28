# Vidrio

Launcher para celulares Android con el diseño y el reproductor de [BitChord](https://github.com/TeamBitChord/BitChord), para controlar cualquier reproductor de música. No es una aplicación oficial de BitChord.

- **Inicio:** hora, diez iconos que se pueden agrandar, tarjeta de música con la letra sincronizada y una barra esmerilada con cuatro iconos y el buscador, que abre directo el navegador.
- **A la izquierda, la música:** el reproductor de BitChord, con carátula animada o portada, letra palabra por palabra, controles, volumen y un botón que abre el ecualizador elegido.
- **A la derecha, las aplicaciones:** las más usadas, pestañas por grupo, letras de la A a la Z y buscador abajo.
- **Iconos:** dibujo plateado sobre vidrio si la aplicación trae silueta; si no, su icono en un marco blanco.
- **Estilos:** BitChord (el inicial: fondo derretido, letra grande, iconos redondos) e Infinix (esmerilado). Cada uno es una entrada en `ui/Skins.kt`.
- **Globos rojos:** notificaciones pendientes por aplicación; se apagan en Opciones.
- **Inicio por bloques:** hora, iconos, música, buscador y espacio libre se prenden, se apagan y se ordenan; cuadrícula de 3 a 6 columnas y de 1 a 6 filas.
- **Carpetas, menú al dejar presionado** (atajos, información, desinstalar) **y aplicaciones ocultas.**
- **Iconos:** tamaño, forma, paquetes compatibles con Nova y temas de Infinix, Tecno e itel (`.xth`, `.zth` o el zip de sus iconos), que se abren desde su archivo.
- **Mover aplicaciones:** se deja presionada y se arrastra por el inicio, a la barra, desde todas las aplicaciones o a «Quitar del inicio». Los puestos vacíos se conservan. Quieta un momento encima de otra, hace una carpeta.
- **Hasta seis páginas de inicio:** se lleva un icono al borde derecho y se abre otra. Se ordenan y se quitan en Opciones → Inicio → Páginas del inicio.
- **Widgets de Android:** se ponen desde Opciones → Widgets. Dejándolos presionados se mueven, cambian de tamaño o se quitan. En la copia de seguridad no se pueden llevar a otro celular: Android da a cada uno un número propio.
- **Bloquear el inicio** y **deshacer** los últimos 20 cambios.
- **Pantalla de bloqueo** (apagada al instalar): hora, música con letra, cuántas notificaciones hay, linterna y cámara. Va antes de la de Android y no la reemplaza: la huella y la clave las sigue pidiendo el celular. Necesita el permiso «Mostrar sobre otras apps».
- **Gestos** a elección, **clima** por ciudad y **copia de seguridad** en un archivo.
- **Animaciones:** velocidad, rebote, intensidad y cambio de página ajustables.

## Qué sale del celular

Para buscar la letra se envían el título, el artista y la duración a BetterLyrics (`lyrics-api.boidu.dev`) y, si no la tiene, a [LRCLIB](https://lrclib.net). Para buscar la carátula animada se envían a Apple (iTunes Search y la página pública del disco). También se descarga entera una lista de videos hecha por la comunidad (`vivimusicanvas`), sin decirle qué canción suena. Si eliges una ciudad para el clima, se envían su nombre y sus coordenadas a [Open-Meteo](https://open-meteo.com). Las notificaciones solo se cuentan en el celular: su texto no se guarda ni se envía. No hay cuentas, anuncios ni estadísticas.

## Compilar

```bash
./gradlew :app:assembleRelease
```

## Créditos

- Parte de [IosLauncherAndroid](https://github.com/Pathrinarayanan/IosLauncherAndroid), licencia MIT (`LICENSE-MIT-base`).
- El estilo toma como referencia XOS 16 de Infinix. Los dibujos son propios.
- Reproductor, letra, fondo de colores y mini reproductor: código de [BitChord](https://github.com/TeamBitChord/BitChord), licencia GPL-3.0, adaptado en `com/music/bitchord` y `ui/BitChord.kt`.
- Clima: datos de Open-Meteo, licencia CC BY 4.0.
- Fondo inicial: foto de un búho de Pixabay, dominio público (CC0).

## Licencia

[GPL-3.0](LICENSE). Quien reciba la aplicación tiene derecho a recibir también su código.
