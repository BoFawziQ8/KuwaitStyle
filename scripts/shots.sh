#!/usr/bin/env bash
# Capturas del README desde un emulador con la versión de prueba (prueba=saltar/ajustes).
set -euo pipefail

PKG=com.kuwaitstyle.launcher.debug
APK=apk/KuwaitStyle-debug.apk

adb wait-for-device
for i in $(seq 1 60); do
  [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '')" = "1" ] && break
  sleep 3
done
sleep 20
adb shell settings put global device_provisioned 1 || true
adb shell settings put secure user_setup_complete 1 || true
installed=0
for i in 1 2 3 4 5; do
  if adb install -r "$APK"; then installed=1; break; fi
  sleep 15
done
[ "$installed" = "1" ] || { echo "No se pudo instalar el APK"; exit 1; }
adb shell settings put global hide_error_dialogs 1 || true
for perm in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION READ_EXTERNAL_STORAGE WRITE_EXTERNAL_STORAGE; do
  adb shell pm grant "$PKG" "android.permission.$perm" || true
done
adb shell wm size
adb shell wm density

write_prefs() {
  cat > /tmp/launcher.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="setup_done" value="true" />
    <boolean name="home_never" value="true" />
    <boolean name="music_prayer" value="true" />
    <boolean name="welcome_on" value="false" />
    <int name="welcome_dua_mode" value="0" />
    <boolean name="mosque_auto" value="false" />
    <string name="lang">$1</string>
$([ "$2" = "otis" ] && echo "    <string name=\"skin\">otis</string>" && echo "    <int name=\"accent\" value=\"$3\" />")
</map>
XML
  adb shell am force-stop "$PKG" || true
  adb shell "run-as $PKG mkdir -p shared_prefs"
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/launcher.xml'" < /tmp/launcher.xml
}

write_prefs_dua() {
  cat > /tmp/launcher.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="setup_done" value="true" />
    <boolean name="home_never" value="true" />
    <boolean name="welcome_on" value="true" />
    <boolean name="welcome_voice" value="false" />
    <int name="welcome_dua_mode" value="3" />
    <boolean name="mosque_auto" value="false" />
    <string name="lang">$1</string>
</map>
XML
  adb shell am force-stop "$PKG" || true
  adb shell "run-as $PKG mkdir -p shared_prefs"
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/launcher.xml'" < /tmp/launcher.xml
}

dismiss_anr() {
  for i in 1 2 3 4 5; do
    adb shell dumpsys window 2>/dev/null | grep -q "Application Not Responding" || return 0
    size=$(adb shell wm size | tr -d '' | grep -oE '[0-9]+x[0-9]+' | tail -1)
    w=${size%x*}; h=${size#*x}
    adb shell input tap $((w * 35 / 100)) $((h * 54 / 100))
    sleep 4
  done
}

shot() {
  dismiss_anr
  adb exec-out screencap -p > "docs/media/$1"
}

home() {
  adb shell am start -W -n "$PKG/com.stradaos.launcher.Main" >/dev/null
  sleep 25
  dismiss_anr
}

settings() {
  adb shell am start -W -n "$PKG/com.stradaos.launcher.Main" --es prueba oracion >/dev/null
  sleep 14
  dismiss_anr
}

settings_at() {
  adb shell am start -W -n "$PKG/com.stradaos.launcher.Main" --es prueba "$1" >/dev/null
  sleep 14
  dismiss_anr
}

welcome() {
  adb shell am force-stop "$PKG" || true
  adb shell am start -W -n "$PKG/com.stradaos.launcher.Main" --es prueba bienvenida >/dev/null
  sleep 6
  dismiss_anr
}

write_prefs en
home
shot home-en.png
settings
shot settings-en.png
settings_at oracion-azan
shot adhan-en.png
settings_at oracion-hoy
shot prayer-en.png
settings_at mapa-estilo
shot map-en.png
settings_at mapa-nav
shot nav-en.png
settings_at acerca
shot about-en.png

write_prefs_dua en
adb shell run-as "$PKG" cat shared_prefs/launcher.xml || true
welcome
shot dua-en.png
settings_at inicio-dua
shot start-en.png
adb shell input swipe 512 520 512 120 300; sleep 2
adb shell input swipe 512 520 512 120 300; sleep 2
shot start2-en.png

write_prefs ar
home
shot home-ar.png
settings
shot settings-ar.png
settings_at oracion-azan
shot adhan-ar.png
settings_at oracion-hoy
shot prayer-ar.png
settings_at mapa-estilo
shot map-ar.png
settings_at mapa-nav
shot nav-ar.png
settings_at acerca
shot about-ar.png

write_prefs_dua ar
welcome
shot dua-ar.png
settings_at inicio-dua
shot start-ar.png
adb shell input swipe 512 520 512 120 300; sleep 2
adb shell input swipe 512 520 512 120 300; sleep 2
shot start2-ar.png

write_prefs en otis -15219806
home
shot home-otis-en.png
write_prefs ar otis -15219806
home
shot home-otis-ar.png

ls -l docs/media
