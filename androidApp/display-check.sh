#!/usr/bin/env bash
# Run after the distributable debug APK has been uploaded and exercised.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew -PweatherDisplayCheck=true :androidApp:assembleDebug
adb -e install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
adb -e logcat -c
adb -e shell am start -W -S -n weather.canada/weather.MainActivity
for attempt in {1..75}; do
    result=$(adb -e logcat -d -s WeatherCheck:I)
    if [[ "$result" == *"DISPLAY PASS 10/10"* ]]; then
        echo "$result"
        exit 0
    fi
    if [[ "$result" == *"DISPLAY FAILED"* ]]; then break; fi
    sleep 1
done
echo "$result"
adb -e logcat -b crash -d
exit 1
