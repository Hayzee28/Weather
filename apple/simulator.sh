#!/usr/bin/env bash
# Use an existing iOS simulator on Apple silicon. No developer account required.
set -euo pipefail
cd "$(dirname "$0")/.."
device=${1:-$(xcrun simctl list devices available -j | python3 -c '
import json, sys
devices = json.load(sys.stdin)["devices"]
print(next(d["udid"] for runtime in reversed(devices) if ".iOS-" in runtime
           for d in devices[runtime] if d["name"].startswith("iPhone")))
')}
xcrun simctl bootstatus "$device" -b
xcrun simctl list devices | grep -F "$device"
xcrun simctl list devices | awk -v id="$device" '/^-- /{runtime=$0} index($0,id){print runtime}'
./gradlew -PweatherDisplayCheck="${WEATHER_DISPLAY_CHECK:-false}" :shared:linkDebugFrameworkIosSimulatorArm64

framework=shared/build/bin/iosSimulatorArm64/debugFramework
app=apple/build/Weather.app
mkdir -p "$app/Frameworks"
cp apple/Info.plist "$app/"
ditto "$framework/WeatherShared.framework" "$app/Frameworks/WeatherShared.framework"
xcrun --sdk iphonesimulator swiftc -parse-as-library -target arm64-apple-ios16.0-simulator \
  -sdk "$(xcrun --sdk iphonesimulator --show-sdk-path)" -F "$framework" -framework WeatherShared \
  -Xlinker -rpath -Xlinker @executable_path/Frameworks apple/Main.swift -o "$app/Weather"
codesign --force --sign - "$app/Frameworks/WeatherShared.framework"
codesign --force --sign - "$app"
xcrun simctl install "$device" "$app"
if [[ "${WEATHER_DISPLAY_CHECK:-false}" == true ]]; then
    data=$(xcrun simctl get_app_container "$device" weather.canada.demo data)
    rm -f "$data/Documents/display.txt"
fi
xcrun simctl launch --terminate-running-process "$device" weather.canada.demo
sleep 5
xcrun simctl spawn "$device" launchctl list | grep 'weather.canada.demo' | grep -E '^[0-9]+'
if [[ "${WEATHER_DISPLAY_CHECK:-false}" == true ]]; then
    file="$data/Documents/display.txt"
    for attempt in {1..90}; do
        if [[ -f "$file" ]] && grep -q 'DISPLAY ' "$file"; then break; fi
        sleep 1
    done
    cat "$file"
    grep -Fq 'DISPLAY PASS 10/10' "$file"
fi
