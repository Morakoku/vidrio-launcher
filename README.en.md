<div align="center">

# Vidrio

**An Android launcher with your music at its heart, and everything set up your way.**

[Download](https://github.com/Morakoku/vidrio-launcher/releases/latest) · [Español](README.md)

<img src="docs/img/portada.webp" alt="Home screen, music player, lock screen sections and search">

</div>

Vidrio replaces your phone's home screen. Music lives on the left, with lyrics in time with the song; your home screen is in the middle; all your apps are on the right. It works with the player you already use and has no accounts, ads or analytics.

> In development. The interface is in Spanish only. Most testing happens on a computer, and more real phones still need to be tried.

- **Music:** controls any player, with synced lyrics, animated artwork and YouTube video.
- **Home:** up to six pages, stackable widgets, folders, resizable icons and undo.
- **Search:** you choose and order what appears before typing: recent searches, apps for this moment, favourite contacts, shortcuts, next event and more.
- **Lock screen:** eleven clock designs, rotating photos and phrases, weather, to-dos and countdowns. Android still handles your fingerprint and PIN.
- **Look:** seven styles, icon packs, and Infinix, Tecno and itel themes.
- **Motion:** pick the animation for each part, from opening apps to the lock screen, with a preview.

Requires Android 9 or later.

## Privacy

Contacts, calendar, copied text and recent searches stay on the phone. Song details are sent to BetterLyrics, LRCLIB, Apple and YouTube to find lyrics, artwork and video. The city you type is sent to Open-Meteo for the weather. See the [full table](README.md#privacidad).

## Build

JDK 17 and Android SDK 37 are required.

```bash
./gradlew :app:assembleRelease
```

## Credits and license

Player and lyrics adapted from [BitChord](https://github.com/TeamBitChord/BitChord) (GPL-3.0). Started from [IosLauncherAndroid](https://github.com/Pathrinarayanan/IosLauncherAndroid) (MIT). Weather data by [Open-Meteo](https://open-meteo.com) (CC BY 4.0). Vidrio is independent and not affiliated with BitChord, Infinix, YouTube or Apple.

Licensed under [GPL-3.0](LICENSE).
