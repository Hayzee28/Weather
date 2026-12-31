#!/usr/bin/env bash
# Disposable GitHub-hosted Pixel 6 emulator, never a connected personal phone.
set -euo pipefail
cd "$(dirname "$0")/../.."
[[ "$1" == replay || "$1" == live ]] || exit 2
sudo chown "$(id -un)" /dev/kvm
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
export ANDROID_AVD_HOME="$RUNNER_TEMP/weather-avds"
mkdir -p "$ANDROID_AVD_HOME"
image="system-images;android-35;google_apis;x86_64"
sdkmanager "$image" "emulator"
echo no | avdmanager create avd -n weather -k "$image" --device pixel_6
emulator -list-avds | grep -Fx weather
df -h "$ANDROID_AVD_HOME"
adb start-server
emulator -avd weather -port 5554 -no-window -no-audio -no-boot-anim -no-snapshot \
  -gpu software -partition-size 2048 -memory 2048 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
export ANDROID_SERIAL=emulator-5554
until [[ "$(timeout 8 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; do
  kill -0 "$pid" || { echo "Emulator stopped before boot"; exit 1; }
  if (( SECONDS > 360 )); then adb devices -l; exit 1; fi
  sleep 2
done
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
androidApp/launch-check.sh
if [[ "$1" == replay ]]; then
    python3 androidApp/rotation-check.py
    bash androidApp/picker-checks.sh
    bash androidApp/display-check.sh
else
    python3 androidApp/live-check.py
    # The independent runner has its own ephemeral debug key for the traffic build.
    adb -e uninstall weather.canada
    ./gradlew -PweatherTrafficCheck=true :androidApp:assembleDebug
    adb -e install androidApp/build/outputs/apk/debug/androidApp-debug.apk
    python3 androidApp/privacy-check.py
fi
