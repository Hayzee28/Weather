#!/bin/bash
# Run on a new disposable simulator. Never boot, erase or delete the user's own device.
set -euo pipefail
cd "$(dirname "$0")/.."
family=${1:?Supply iPhone or iPad}
mode=${2:-offline}
case "$family:$mode" in iPhone:offline|iPad:offline|iPhone:live) ;; *) exit 2 ;; esac
out="$PWD/apple/build/$family-$mode"
mkdir -p "$out" apple/build/evidence
rm -rf "$out/Tests.xcresult"
evidence="apple/build/evidence/$family-$mode.txt"
rm -f "$evidence"
# Pick a supported device type from an installed runtime, preferring small screens.
device=$(xcrun simctl list devices available --json | python3 -c '
import json, sys
devices = json.load(sys.stdin)["devices"]
family = sys.argv[1]
for runtime in sorted((r for r in devices if ".iOS-" in r),
                      key=lambda r: tuple(map(int, r.split(".iOS-")[1].split("-"))), reverse=True):
    candidates = [x for x in devices[runtime] if x["name"].startswith(family) and x.get("deviceTypeIdentifier")]
    if candidates:
        def order(x):
            name = x["name"]
            return (not any(s in name for s in ("mini"," SE","16e","17e")), "Pro" in name, "Max" in name, name)
        chosen = min(candidates, key=order)
        print(chosen["deviceTypeIdentifier"], runtime)
        break
else:
    sys.exit("Missing installed iOS simulator for " + family)
' "$family")
read -r kind runtime <<< "$device"
echo "$kind $runtime"
if [[ "${GITHUB_ACTIONS:-}" == true ]]; then
    defaults write com.apple.iphonesimulator ConnectHardwareKeyboard -bool false
fi
id=$(xcrun simctl create "Weather-$family-$$" "$kind" "$runtime")
trap 'xcrun simctl shutdown "$id" >/dev/null 2>&1 || true; xcrun simctl delete "$id"' EXIT
xcrun simctl bootstatus "$id" -b
args=(-project apple/Weather.xcodeproj -scheme Weather -destination "platform=iOS Simulator,id=$id"
      -derivedDataPath "$out/derived" WEATHER_REVISION="$(git rev-parse HEAD)")
if [[ "$mode" == offline ]]; then
    xcodebuild "${args[@]}" -configuration Debug build
    app="$out/derived/Build/Products/Debug-iphonesimulator/Weather.app"
    bundle=$(/usr/libexec/PlistBuddy -c 'Print CFBundleIdentifier' "$app/Info.plist")
    xcrun simctl install "$id" "$app"
    xcrun simctl launch "$id" "$bundle"
    sleep 5
    xcrun simctl spawn "$id" launchctl list | awk -v id="$bundle" '$1 ~ /^[0-9]+$/ && index($0,id) {seen=1} END{exit !seen}'
    xcrun simctl terminate "$id" "$bundle"
else
    args+=('SWIFT_ACTIVE_COMPILATION_CONDITIONS=$(inherited) WEATHER_AUDIT WEATHER_LIVE_TEST'
           -only-testing:WeatherUITests/LiveWeatherTests)
fi
# Xcode captures UI hierarchies and device data. Keep the raw result and transcript local.
if ! xcodebuild "${args[@]}" -configuration Audit -parallel-testing-enabled NO \
    -resultBundlePath "$out/Tests.xcresult" test >"$out/xcode.log" 2>&1; then
    grep -E 'error:|Test Case .* failed|TEST FAILED' "$out/xcode.log" | head -30 || true
    exit 1
fi
xcrun xcresulttool get test-results tests --path "$out/Tests.xcresult" > "$out/tests.json"
python3 apple/check_results.py "$out/tests.json" "$mode" | tee "$evidence"
echo "$kind $runtime" >> "$evidence"
