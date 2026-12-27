#!/usr/bin/env bash
# Archive the standard APK before installing or building any test-only variant.
set -euo pipefail
cd "$(dirname "$0")/../.."
tools="$ANDROID_HOME/build-tools/35.0.0"
apk=androidApp/build/outputs/apk/debug/androidApp-debug.apk
out=androidApp/build/delivery
mkdir -p "$out"
"$tools/apksigner" verify --verbose "$apk"
"$tools/aapt" dump badging "$apk" | grep '^package:'
"$tools/aapt" dump permissions "$apk"
install -m 644 "$apk" "$out/Weather-debug.apk"
{
    echo "Source commit ${PR_HEAD:-$(git rev-parse HEAD)}"
    echo "Tested checkout $(git rev-parse HEAD)"
    echo "Tested tree $(git rev-parse 'HEAD^{tree}')"
    echo "Build $GITHUB_SERVER_URL/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID"
    echo "Android SDK 35, Build Tools 35.0.0, Kotlin 2.2.21, Compose 1.9.3, AGP 8.11.1"
    ./gradlew --version
    java -version 2>&1
    python3 --version
    find "${GRADLE_USER_HOME:-$HOME/.gradle}" -type f -path '*/bin/node' -exec {} --version \;
    python3 tools/acceptance/test_totals.py testDebugUnitTest jvmTest jsNodeTest
    head -n 5 docs/coverage.md
} | tee "$out/BUILD.txt"
cd "$out"
sha256sum Weather-debug.apk | tee Weather-debug.apk.sha256
sha256sum -c Weather-debug.apk.sha256
