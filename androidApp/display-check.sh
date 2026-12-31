#!/usr/bin/env bash
# Run after the distributable debug APK has been uploaded and exercised.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew -PweatherDisplayCheck=true :androidApp:assembleDebug
adb -e install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
adb -e shell wm user-rotation lock 0
trap 'adb -e shell wm user-rotation free' EXIT
adb -e logcat -c
adb -e shell am start -W -S -n weather.canada/weather.MainActivity
wait_for_rotation() {
    local target=$1 log
    for attempt in {1..35}; do
        log=$(adb -e logcat -d -v raw -s WeatherRotation:I)
        if [[ "$log" == *"FAILED"* ]]; then break; fi
        if [[ "$log" == *"$target"* ]]; then echo "$log"; return 0; fi
        sleep 1
    done
    echo "Expected rotation state $target"
    echo "$log"
    adb -e logcat -b crash -d
    return 1
}
tap_control() {
    python3 -c 'import runpy,sys; ui=runpy.run_path("androidApp/live-check.py"); ui["top"](); ui["tap"](sys.argv[1], scroll=True)' "$1"
}
wait_for_rotation OPEN_PENDING
adb -e shell wm user-rotation lock 1
wait_for_rotation OPEN_LANDSCAPE
adb -e shell wm user-rotation lock 0
wait_for_rotation OPEN_PASS
for round in BOTH WRITE CLEAR; do
    wait_for_rotation "READY_$round"
    label="Actualiser"
    if [[ "$round" == BOTH ]]; then label="Voir la météo"; fi
    tap_control "$label"
    wait_for_rotation "PENDING_$round"
    adb -e shell wm user-rotation lock 1
    wait_for_rotation "LANDSCAPE_$round"
    adb -e shell wm user-rotation lock 0
done
wait_for_rotation READY_ERASE
tap_control "Effacer toutes les données locales"
wait_for_rotation PENDING_ERASE
adb -e shell wm user-rotation lock 1
wait_for_rotation LANDSCAPE_ERASE
adb -e shell wm user-rotation lock 0
wait_for_rotation RETRY_ERASE
tap_control "Réessayer l’effacement des données locales"
wait_for_rotation ERASE_PASS
wait_for_rotation RECOVERY_READY
tap_control "Get weather"
wait_for_rotation RETRY_READ
tap_control "Show last request"
tap_control "Hide last request"
tap_control "Retry reading saved area"
wait_for_rotation INSPECT_PASS
wait_for_rotation ATTEMPT_SAVE
tap_control "Save this area"
wait_for_rotation RETRY_SAVE
tap_control "Retry saving"
wait_for_rotation RETRY_WEATHER
tap_control "Retry weather"
wait_for_rotation RECOVERY_PASS
for attempt in {1..120}; do
    result=$(adb -e logcat -d -v raw -s WeatherCheck:I)
    if [[ "$result" == *"DISPLAY PASS "* || "$result" == *"DISPLAY FAILED"* ]]; then break; fi
    sleep 1
done
echo "$result"
if ! python3 tools/acceptance/verify_display.py <<<"$result"; then
    adb -e logcat -b crash -d
    exit 1
fi
