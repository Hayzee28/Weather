#!/usr/bin/env bash
# Use an existing iOS simulator on Apple silicon. No developer account required.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew -PweatherDisplayCheck="${WEATHER_DISPLAY_CHECK:-false}" :shared:linkDebugFrameworkIosSimulatorArm64

framework=shared/build/bin/iosSimulatorArm64/debugFramework
variant=standard
if [[ "${WEATHER_DISPLAY_CHECK:-false}" == true ]]; then variant=display; fi
app="apple/build/legacy/$variant/Weather.app"
rm -rf "$app"
mkdir -p "$app/Frameworks"
cp apple/Info.plist "$app/"
ditto "$framework/WeatherShared.framework" "$app/Frameworks/WeatherShared.framework"
storage_flag=WEATHER_STANDARD
if [[ "${WEATHER_DISPLAY_CHECK:-false}" == true ]]; then storage_flag=WEATHER_STORAGE_CHECK; fi
xcrun --sdk iphonesimulator swiftc -D "$storage_flag" -parse-as-library -target arm64-apple-ios16.0-simulator \
  -sdk "$(xcrun --sdk iphonesimulator --show-sdk-path)" -F "$framework" -framework WeatherShared \
  -Xlinker -rpath -Xlinker @executable_path/Frameworks apple/Main.swift -o "$app/Weather"
codesign --force --sign - "$app/Frameworks/WeatherShared.framework"
codesign --force --sign - "$app"

select_simulator() {
    xcrun simctl list devices available -j | python3 -c '
import json, sys
devices = json.load(sys.stdin)["devices"]
family = sys.argv[1]
for runtime in reversed(devices):
    if ".iOS-" not in runtime:
        continue
    for device in devices[runtime]:
        if device["name"].startswith(family):
            print(device["udid"])
            sys.exit(0)
sys.exit("No available " + family + " simulator")' "$1"
}

exercise_simulator() {
    local device=$1
    xcrun simctl bootstatus "$device" -b
    xcrun simctl list devices | awk -v id="$device" '/^-- /{runtime=$0} index($0,id){print runtime; print $0}'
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
        for attempt in {1..120}; do
            if [[ -f "$file" ]] && grep -q 'DISPLAY ' "$file"; then break; fi
            sleep 1
        done
        if [[ ! -f "$file" ]]; then
            echo "Timed out waiting for simulator display results" >&2
            exit 1
        fi
        cat "$file"
        python3 tools/acceptance/verify_display.py < "$file"
    fi
}

if [[ "${1:-}" == --both ]]; then
    for family in iPhone iPad; do
        id=$(select_simulator "$family")
        exercise_simulator "$id"
        if [[ "${GITHUB_ACTIONS:-}" == true ]]; then xcrun simctl shutdown "$id"; fi
    done
else
    exercise_simulator "${1:-$(select_simulator iPhone)}"
fi
