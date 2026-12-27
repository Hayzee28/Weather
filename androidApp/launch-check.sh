#!/usr/bin/env bash
# Runs against a disposable, booted Android emulator.
set -euo pipefail
cd "$(dirname "$0")/.."
apk=androidApp/build/outputs/apk/debug/androidApp-debug.apk
permissions=$("$ANDROID_HOME/build-tools/35.0.0/aapt" dump permissions "$apk")
echo "$permissions"
grep -Fq 'android.permission.INTERNET' <<<"$permissions"
if grep -Eq 'android[.]permission[.]ACCESS_.*LOCATION' <<<"$permissions"; then
    echo 'Manual place selection must not require location access.' >&2
    exit 1
fi
adb -e shell getprop ro.build.fingerprint
adb -e install -r "$apk"
adb -e shell am start -W -S -n weather.canada/weather.MainActivity
for attempt in {1..8}; do
    adb -e shell uiautomator dump /sdcard/launch.xml >/dev/null
    screen=$(adb -e exec-out cat /sdcard/launch.xml)
    if [[ "$screen" == *"Find your forecast"* && "$screen" == *"Français"* ]]; then
        echo 'The local area picker and language switch are visible.'
        exit 0
    fi
    sleep 1
done
adb -e logcat -b crash -d
exit 1
