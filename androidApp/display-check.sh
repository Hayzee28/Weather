#!/usr/bin/env bash
# Run after the distributable debug APK has been uploaded and exercised.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew -PweatherDisplayCheck=true :androidApp:assembleDebug
adb -e install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
adb -e logcat -c
adb -e shell am start -W -S -n weather.canada/weather.MainActivity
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
