#!/usr/bin/env bash
# Use the audited client on the disposable emulator, before the display-only build.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew -PweatherTrafficCheck=true :androidApp:assembleDebug
adb -e install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
adb -e shell wm user-rotation lock 0
trap 'adb -e shell wm user-rotation free; adb -e shell cmd connectivity airplane-mode disable; adb -e shell rm -f /sdcard/weather.xml' EXIT
adb -e shell cmd connectivity airplane-mode enable
for script in androidApp/picker-*-check.py; do
    adb -e logcat -c
    python3 "$script"
    events=$(adb -e logcat -d -v raw -s WeatherPrivacy:I)
    if grep -Eq 'Attempted|Verified|Unexpected' <<<"$events"; then
        echo "Unexpected weather request during $script" >&2
        exit 1
    fi
    echo "$script passed without weather requests"
done
