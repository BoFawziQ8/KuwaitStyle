# Contributing

Thanks for helping improve KuwaitStyle! 🚗

## Reporting problems
Use the [issue form](../../issues/new/choose). The most useful details:
- The KuwaitStyle version and the head unit's **real Android version** (in *Settings → About*).
- Photos of the screen.
- The diagnostics export (*Settings → System → Export diagnostics*).

## Translating KuwaitStyle

You do not need to code to translate the app:

1. Copy `app/src/main/assets/i18n/en.txt` to `xx.txt` (ISO language code: `tr.txt` for Turkish, `fr.txt` for French…).
2. Each line is `source<TAB>translation`. **Only translate the part after the tab**; keep the part before it exactly as it is — it is the key the app looks up (it is written in Spanish because the engine comes from StradaOS).
3. Keep the placeholders: `{}` (a value such as a number or a name goes there), `{z}/{x}/{y}`, `%s`, `%d` and `\n` (line break). Lines starting with `#` are comments.
4. Open a pull request with that file. Optionally also add `app/src/main/res/values-xx/strings.xml` (copy `values-en`) and the language in `I18n.java` (`CODES`, `NAMES`, the `Locale` in `set()` and the date format in `datePattern()`); otherwise a maintainer will do it.

Missing lines show the source text, so a partial translation helps too. New strings in each release are appended at the end of `en.txt`: just translate those lines.

## Building

Requirements: JDK 17 and the Android SDK.

```bash
./gradlew assembleDebug
# APK in app/build/outputs/apk/debug/
```

## Code rules
- **Android 4.1 (API 16) compatibility:** anything newer goes behind `if (Build.VERSION.SDK_INT >= …)`.
- Java 8 **without lambdas** or `java.util.Objects`/`StandardCharsets` (they do not exist on API 16–18).
- No Google Play Services dependencies, so the app can stay on F-Droid.
- The interface is drawn in code on a 1024×600 "board" that is scaled (see `Main.place()`).

## Layout

```
app/src/main/java/com/stradaos/launcher/
  Main.java          home screen, settings, dialogs
  LiveMapView.java   live map (OSM tiles, cache, dark mode)
  NowPlaying.java    now playing (Android 4.x + player and Bluetooth notifications)
  MediaWatcher.java  now playing on Android 5+ (MediaSession)
  BtBridge.java      direct query to the factory Bluetooth app (Autochips/Clinkway)
  NotifArt.java      Android Auto cover art from the Open Headunit notification
  Prayer.java        astronomical prayer times (offline)
  KuwaitPrayer.java  official Kuwait Awqaf table (assets/prayer_kuwait.csv)
  Weather.java       weather (Open-Meteo)
  Updates.java       new version notices (this repository's Releases)
  CarPhoto.java      remove the background and adjust the vehicle photo
  Net.java           HTTPS with TLS 1.2 and current certificates on Android 4.x
app/src/hiddenapi/   Android 4.x hidden API stub (compile only, not in the APK)
app/src/legacy/      RcDisplay: the only class that extends the hidden API (loaded by reflection)
```

## Publishing a release (maintainers)
1. Bump `versionCode` and `versionName` in `app/build.gradle`.
2. Commit and push to `main`, then push a `vX.Y.Z` tag.
3. GitHub Actions builds and signs the APK and publishes it on the Releases page; the app's update check reads that page (with `update.json` as a fallback).
