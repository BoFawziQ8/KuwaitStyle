#!/usr/bin/env bash
# Lanza la app en el emulador y vuelca cualquier fallo (probador de arranque, 1.0.10).
set -uo pipefail
PKG=com.kuwaitstyle.launcher.debug
APK=apk/KuwaitStyle-debug.apk

adb wait-for-device
for i in $(seq 1 60); do
  [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break
  sleep 3
done
sleep 10
adb shell settings put global device_provisioned 1 || true
adb shell settings put secure user_setup_complete 1 || true
for i in 1 2 3 4 5; do
  if adb install -r "$APK"; then installed=1; break; fi
  sleep 10
done
[ "${installed:-0}" = "1" ] || { echo "install failed"; exit 1; }
adb logcat -c || true

seed() { # $1 lang, $2 map_split, $3 skin
  cat > /tmp/launcher.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="setup_done" value="true" />
    <boolean name="home_never" value="true" />
    <boolean name="music_prayer" value="true" />
    <boolean name="welcome_on" value="false" />
    <boolean name="mosque_auto" value="false" />
    <boolean name="iqama_on" value="true" />
    <string name="lang">$1</string>
    <string name="map_split">$2</string>
    <string name="mosque_id">756</string>
    <string name="mosque_name">القطان</string>
    <string name="mosque_area">حولي</string>
    <string name="mosque_lat">29.338238</string>
    <string name="mosque_lon">48.0269809</string>
    <string name="mosque_timing">{\"fajr\":\"20\",\"fajr_is_fixed\":\"0\",\"fajr_fixed_time\":\"\",\"dhuhr\":\"20\",\"dhuhr_is_fixed\":\"0\",\"dhuhr_fixed_time\":\"\",\"asr\":\"20\",\"asr_is_fixed\":\"0\",\"asr_fixed_time\":\"\",\"maghrib\":\"7\",\"maghrib_is_fixed\":\"0\",\"maghrib_fixed_time\":\"\",\"isha\":\"15\",\"isha_is_fixed\":\"0\",\"isha_fixed_time\":\"\"}</string>
$([ "$3" = "otis" ] && echo '    <string name="skin">otis</string>')
</map>
XML
  adb shell am force-stop "$PKG" || true
  sleep 2
  adb shell "run-as $PKG mkdir -p shared_prefs"
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/launcher.xml'" < /tmp/launcher.xml
}

run_case() { # $1 label
  echo "=== CASE: $1 ==="
  adb shell am force-stop "$PKG" || true
  sleep 2
  adb shell am start -W -n "$PKG/com.stradaos.launcher.Main" || true
  sleep 30
  echo "pid: $(adb shell pidof "$PKG" || true)"
  echo "--- crash buffer ---"
  adb logcat -d -b crash | tail -200
  echo "--- app errors ---"
  adb logcat -d | grep -E "AndroidRuntime|FATAL|$PKG" | tail -200
}

seed ar prayer off;      run_case "ar + split + mosque"
seed ar off off;         run_case "ar + classic"
seed en prayer otis;     run_case "en + split + otis"
echo "DONE"
