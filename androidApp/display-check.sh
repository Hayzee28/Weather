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
wait_for_rotation READY
python3 -c 'import runpy; runpy.run_path("androidApp/live-check.py")["tap"]("Voir la météo", scroll=True)'
wait_for_rotation PENDING
adb -e shell wm user-rotation lock 1
wait_for_rotation WARNING_FIRST
adb -e shell wm user-rotation lock 0
wait_for_rotation PASS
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
