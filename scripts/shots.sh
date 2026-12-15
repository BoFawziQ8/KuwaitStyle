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
# Las capturas deben salir con datos de Kuwait: el emulador, sin tocar nada, se ubica en California
# (mapa, clima y mensajes de mezquita). Solo GPS, para que la red no vuelva a ponerlo allí.
adb shell settings put secure location_mode 3 || true
adb shell settings put secure location_providers_allowed gps || true
adb emu geo fix 47.9774 29.3759 >/dev/null 2>&1 || true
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
    <boolean name="prayer_loc_auto" value="false" />
    <string name="prayer_lat">29.3759</string>
    <string name="prayer_lon">47.9774</string>
    <string name="lang">$1</string>
$([ "${2:-}" = "otis" ] && echo "    <string name=\"skin\">otis</string>" && echo "    <int name=\"accent\" value=\"$3\" />" || true)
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
    <boolean name="prayer_loc_auto" value="false" />
    <string name="prayer_lat">29.3759</string>
    <string name="prayer_lon">47.9774</string>
    <string name="lang">$1</string>
</map>
XML
  adb shell am force-stop "$PKG" || true
  adb shell "run-as $PKG mkdir -p shared_prefs"
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/launcher.xml'" < /tmp/launcher.xml
}

write_prefs_split() {   # $1 idioma, $2 página de oraciones (0 tiempos / 1 iqama), $3 nombre, $4 zona
  cat > /tmp/launcher.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="setup_done" value="true" />
    <boolean name="home_never" value="true" />
    <boolean name="music_prayer" value="true" />
    <boolean name="welcome_on" value="false" />
    <int name="welcome_dua_mode" value="0" />
    <boolean name="mosque_auto" value="false" />
    <string name="map_split">prayer</string>
    <int name="prayer_page" value="$2" />
    <string name="mosque_id">778</string>
    <string name="mosque_name">$3</string>
    <string name="mosque_area">$4</string>
    <string name="mosque_lat">29.33311389</string>
    <string name="mosque_lon">48.02704167</string>
    <string name="mosque_timing">{"fajr":"20","fajr_is_fixed":"0","fajr_fixed_time":"","dhuhr":"15","dhuhr_is_fixed":"0","dhuhr_fixed_time":"","asr":"15","asr_is_fixed":"0","asr_fixed_time":"","maghrib":"7","maghrib_is_fixed":"0","maghrib_fixed_time":"","isha":"15","isha_is_fixed":"0","isha_fixed_time":""}</string>
    <boolean name="prayer_loc_auto" value="false" />
    <string name="prayer_lat">29.3759</string>
    <string name="prayer_lon">47.9774</string>
    <string name="lang">$1</string>
</map>
XML
  adb shell am force-stop "$PKG" || true
  adb shell "run-as $PKG mkdir -p shared_prefs"
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/launcher.xml'" < /tmp/launcher.xml
}

write_prefs_yt() {   # $1 idioma, $2 flotante (1 = ventana emergente)
  mq_name="Abdulhamid Abdulaziz Al Sanea"; mq_area="Hawalli"; yt_float_val=false
  [ "$1" = "ar" ] && mq_name="عبدالحميد عبدالعزيز الصانع" && mq_area="حولي"
  [ "$2" = "1" ] && yt_float_val=true
  cat > /tmp/launcher.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="setup_done" value="true" />
    <boolean name="home_never" value="true" />
    <boolean name="welcome_on" value="false" />
    <int name="welcome_dua_mode" value="0" />
    <boolean name="mosque_auto" value="false" />
    <string name="mosque_id">778</string>
    <string name="mosque_name">$mq_name</string>
    <string name="mosque_area">$mq_area</string>
    <string name="mosque_lat">29.33311389</string>
    <string name="mosque_lon">48.02704167</string>
    <string name="mosque_timing">{"fajr":"20","fajr_is_fixed":"0","fajr_fixed_time":"","dhuhr":"15","dhuhr_is_fixed":"0","dhuhr_fixed_time":"","asr":"15","asr_is_fixed":"0","asr_fixed_time":"","maghrib":"7","maghrib_is_fixed":"0","maghrib_fixed_time":"","isha":"15","isha_is_fixed":"0","isha_fixed_time":""}</string>
    <boolean name="prayer_loc_auto" value="false" />
    <string name="prayer_lat">29.3759</string>
    <string name="prayer_lon">47.9774</string>
    <boolean name="show_car" value="false" />
    <boolean name="show_player" value="true" />
    <string name="map_split">youtube</string>
    <boolean name="music_prayer" value="false" />
    <boolean name="map_gauge" value="false" />
    <string name="dock_mode">normal</string>
    <string name="player_side">right</string>
    <string name="skin">classic</string>
    <boolean name="yt_float" value="$yt_float_val" />
    <string name="lang">$1</string>
</map>
XML
  adb shell am force-stop "$PKG" || true
  adb shell "run-as $PKG mkdir -p shared_prefs"
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/launcher.xml'" < /tmp/launcher.xml
}

write_prefs_prem() {   # $1 idioma, $2 tema premium, $3 1 = YouTube flotante encima
  mq_name="Abdulhamid Abdulaziz Al Sanea"; mq_area="Hawalli"; yt_lines=""
  [ "$1" = "ar" ] && mq_name="عبدالحميد عبدالعزيز الصانع" && mq_area="حولي"
  if [ "$3" = "1" ]; then
    yt_lines='    <string name="map_split">youtube</string>
    <boolean name="yt_float" value="true" />'
  fi
  cat > /tmp/launcher.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="setup_done" value="true" />
    <boolean name="home_never" value="true" />
    <boolean name="welcome_on" value="false" />
    <int name="welcome_dua_mode" value="0" />
    <boolean name="mosque_auto" value="false" />
    <string name="mosque_id">778</string>
    <string name="mosque_name">$mq_name</string>
    <string name="mosque_area">$mq_area</string>
    <string name="mosque_lat">29.33311389</string>
    <string name="mosque_lon">48.02704167</string>
    <string name="mosque_timing">{"fajr":"20","fajr_is_fixed":"0","fajr_fixed_time":"","dhuhr":"15","dhuhr_is_fixed":"0","dhuhr_fixed_time":"","asr":"15","asr_is_fixed":"0","asr_fixed_time":"","maghrib":"7","maghrib_is_fixed":"0","maghrib_fixed_time":"","isha":"15","isha_is_fixed":"0","isha_fixed_time":""}</string>
    <boolean name="prayer_loc_auto" value="false" />
    <string name="prayer_lat">29.3759</string>
    <string name="prayer_lon">47.9774</string>
    <string name="premium_theme">$2</string>
    <string name="skin">classic</string>
    <string name="lang">$1</string>
$yt_lines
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

in_app() {
  adb shell dumpsys activity top 2>/dev/null | grep -q "stradaos.launcher.Main"
}

home() {
  for i in 1 2 3; do
    adb shell am start -W -n "$PKG/com.stradaos.launcher.Main" >/dev/null || true
    sleep 25
    dismiss_anr
    in_app && return 0
    sleep 5
  done
  return 0
}

home_yt() {
  home
  # La WebView del emulador (Chromium 66) tarda en pintar m.youtube; sin esta espera salía en blanco.
  sleep 20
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
  # La bienvenida se añade encima del inicio, que tarda en montarse: un tiempo fijo dejaba la captura
  # en gris (1.0.11). Se espera a que la vista Welcome exista y haya pasado el fundido de entrada.
  for i in $(seq 1 60); do
    if adb shell dumpsys activity top 2>/dev/null | grep -q "stradaos.launcher.Welcome"; then
      sleep 4
      return
    fi
    [ $((i % 10)) -eq 0 ] && dismiss_anr
    sleep 1
  done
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

# 1.0.9: ventana extra junto al mapa (mapa + oraciones) y la página de iqama con el anillo
write_prefs_split en 0 "Abdulhamid Abdulaziz Al Sanea" "Hawalli"
home
shot split-en.png
write_prefs_split en 1 "Abdulhamid Abdulaziz Al Sanea" "Hawalli"
home
shot split-iqama-en.png
write_prefs_split ar 0 "عبدالحميد عبدالعزيز الصانع" "حولي"
home
shot split-ar.png
write_prefs_split ar 1 "عبدالحميد عبدالعزيز الصانع" "حولي"
home
shot split-iqama-ar.png

write_prefs en otis -15219806
home
shot home-otis-en.png
write_prefs ar otis -15219806
home
shot home-otis-ar.png

# 1.0.16: tema YouTube (mapa + ventana de YouTube con barra de oraciones) y ventana emergente
write_prefs_yt en 0
home_yt
shot youtube-en.png
write_prefs_yt ar 0
home_yt
shot youtube-ar.png
write_prefs_yt en 1
home_yt
shot youtube-popup-en.png
settings_at ajustes:11
shot themes-en.png

# 1.0.17: segunda página de la barra de oración (iqama y mezquita), barra del Corán en temas premium;
# ventana de YouTube flotante sobre un tema premium
write_prefs_yt en 0
home_yt
dismiss_anr; sleep 1
adb shell input tap 760 92; sleep 3
shot youtube-iqama-en.png
write_prefs_yt ar 0
home_yt
dismiss_anr; sleep 1
adb shell input tap 760 92; sleep 3
shot youtube-iqama-ar.png

write_prefs_prem en cards 0
home
shot premium-cards-en.png
write_prefs_prem ar cards 0
home
shot premium-cards-ar.png
write_prefs_prem en cards 1
home_yt
shot premium-youtube-en.png
write_prefs_prem ar cards 1
home_yt
shot premium-youtube-ar.png

echo "--- crashes ---"
adb logcat -d -t 400 | grep -E "FATAL EXCEPTION|AndroidRuntime|com.stradaos.launcher.*(Exception|Error)" | tail -40 || true
echo "--- webview ---"
adb logcat -d -t 400 | grep -iE "chromium|youtube|WebView" | tail -30 || true

ls -l docs/media
