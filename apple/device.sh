#!/bin/bash
# Build and verify before installing. Signed products never go to a CI artifact.
set -euo pipefail
cd "$(dirname "$0")/.."
mode=${1:-unsigned}
case "$mode" in
    unsigned) ;;
    install|archive|export)
        [[ -z "${CI:-}" ]] || { echo "Sign locally with the intended team." >&2; exit 2; }
        : "${WEATHER_TEAM:?Set WEATHER_TEAM for local signing}"
        : "${WEATHER_BUNDLE_ID:?Set the stable device WEATHER_BUNDLE_ID}"
        if [[ "$mode" == install ]]; then : "${WEATHER_DEVICE_UDID:?Select a paired device}"; fi
        if [[ "$mode" == export ]]; then
            : "${WEATHER_EXPORT_OPTIONS:?Specify the local Xcode export settings plist}"
            python3 - "$WEATHER_EXPORT_OPTIONS" <<'PY'
import plistlib,sys
with open(sys.argv[1], 'rb') as f:
    settings = plistlib.load(f)
if settings.get('destination', 'export') != 'export' or settings.get('method') not in (
        'debugging', 'release-testing', 'development', 'ad-hoc'):
    sys.exit('Only local registered-device export is supported')
PY
        fi ;;
    *) echo "Usage: apple/device.sh unsigned|install|archive|export" >&2; exit 2 ;;
esac
bundle=${WEATHER_BUNDLE_ID:-ca.hayzee.weather}
[[ "$bundle" != weather.canada.demo && "$bundle" != *.audit ]] || exit 2
revision=$(git rev-parse HEAD)
if [[ -n "$(git status --porcelain --untracked-files=normal)" ]]; then
    echo "Commit or set aside local changes before stamping this release." >&2
    exit 1
fi
umask 077
# A unique path prevents an old signed product from being checked or overwritten.
mkdir -p "apple/build/$mode"
out=$(mktemp -d "$PWD/apple/build/$mode/run.XXXXXXXX")
args=(-project apple/Weather.xcodeproj -scheme Weather -configuration Release
      -derivedDataPath "$out/derived" WEATHER_REVISION="$revision" WEATHER_BUNDLE_ID="$bundle")
if [[ -n "${WEATHER_BUILD_NUMBER:-}" ]]; then args+=(CURRENT_PROJECT_VERSION="$WEATHER_BUILD_NUMBER"); fi
check=(--revision "$revision" --bundle-id "$bundle")
if [[ "$mode" == unsigned ]]; then
    xcodebuild "${args[@]}" -destination 'generic/platform=iOS' CODE_SIGNING_ALLOWED=NO build
    product="$out/derived/Build/Products/Release-iphoneos/Weather.app"
    mkdir -p apple/build/evidence
    python3 apple/verify_package.py release "$product" "${check[@]}" | tee apple/build/evidence/unsigned.txt
    echo "Unsigned device build only. Installation requires a local signing team."
    exit 0
fi
args+=(DEVELOPMENT_TEAM="$WEATHER_TEAM")
check+=(--signed)
if [[ "$mode" == install ]]; then
    xcodebuild "${args[@]}" -destination "platform=iOS,id=$WEATHER_DEVICE_UDID" build
    product="$out/derived/Build/Products/Release-iphoneos/Weather.app"
    python3 apple/verify_package.py release "$product" "${check[@]}"
    xcrun devicectl device install app --device "$WEATHER_DEVICE_UDID" "$product"
    xcrun devicectl device process launch --device "$WEATHER_DEVICE_UDID" "$bundle"
else
    product="$out/Weather.xcarchive"
    xcodebuild "${args[@]}" -destination 'generic/platform=iOS' -archivePath "$product" archive
    python3 apple/verify_package.py release "$product" "${check[@]}"
    if [[ "$mode" == export ]]; then
        xcodebuild -exportArchive -archivePath "$product" -exportPath "$out/export" \
            -exportOptionsPlist "$WEATHER_EXPORT_OPTIONS"
        packages=("$out/export/"*.ipa)
        [[ ${#packages[@]} == 1 && -f "${packages[0]}" ]] || { echo "Expected one local IPA" >&2; exit 1; }
        python3 apple/verify_package.py release "${packages[0]}" "${check[@]}"
    fi
fi
echo "Private output in $out"
