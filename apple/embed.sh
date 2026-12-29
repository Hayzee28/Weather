#!/bin/bash
# Xcode build phase. Only this target needs Gradle, a Mac SDK and an optional signing key.
set -euo pipefail
cd "${SRCROOT:?}/.."
if [[ -z "${JAVA_HOME:-}" ]]; then JAVA_HOME=$(/usr/libexec/java_home -v 17); export JAVA_HOME; fi
case "${PLATFORM_NAME:?}" in
    iphoneos) target=IosArm64; variant=iosArm64; platform=device ;;
    iphonesimulator) target=IosSimulatorArm64; variant=iosSimulatorArm64; platform=simulator ;;
    *) echo "Unsupported Weather platform" >&2; exit 1 ;;
esac
audit=false
output=shared/build
case "$CONFIGURATION" in
    Debug) mode=Debug; folder=debugFramework ;;
    Release)
        if [[ "${OTHER_SWIFT_FLAGS:-} ${SWIFT_ACTIVE_COMPILATION_CONDITIONS:-}" == *WEATHER_* ]]; then
            echo "Refusing Weather test flags in Release" >&2; exit 1
        fi
        mode=Release; folder=releaseFramework ;;
    Audit)
        [[ "$platform" == simulator ]] || { echo "Audit is simulator-only" >&2; exit 1; }
        mode=Debug; folder=debugFramework; audit=true; output=apple/build/kotlin-audit ;;
    *) echo "Unsupported configuration" >&2; exit 1 ;;
esac
./gradlew -PweatherDisplayCheck=false -PweatherTrafficCheck=false -PweatherAppleAudit="$audit" \
    ":shared:link${mode}Framework${target}"
source="$output/bin/$variant/$folder/WeatherShared.framework"
python3 apple/verify_package.py framework "$source" --platform "$platform"
# Swift imports the complete module. Only the runtime and its resources belong in the app.
mkdir -p "$BUILT_PRODUCTS_DIR/WeatherModules" "$TARGET_BUILD_DIR/$FRAMEWORKS_FOLDER_PATH"
module="$BUILT_PRODUCTS_DIR/WeatherModules/WeatherShared.framework"
dest="$TARGET_BUILD_DIR/$FRAMEWORKS_FOLDER_PATH/WeatherShared.framework"
rm -rf "$module" "$dest"
ditto "$source" "$module"
ditto "$source" "$dest"
rm -rf "$dest/Headers" "$dest/Modules"
if [[ "${CODE_SIGNING_ALLOWED:-YES}" == YES ]]; then
    identity="${EXPANDED_CODE_SIGN_IDENTITY:-}"
    if [[ -z "$identity" && "$platform" == simulator ]]; then identity=-; fi
    codesign --force --sign "${identity:?Missing device signing identity}" --timestamp=none "$dest"
fi

samples="$TARGET_BUILD_DIR/$UNLOCALIZED_RESOURCES_FOLDER_PATH/WeatherSamples"
rm -rf "$samples"
if [[ "$audit" == true ]]; then
    mkdir -p "$samples"
    cp data/eccc/samples/*.json "$samples/"
fi
