"""Validate the exact arm64 binaries built for Weather, independent of Xcode."""
import argparse
from pathlib import Path
import plistlib
import re
import struct

# mach-o/loader.h. These targets build one thin arm64 slice, never a fat binary.
MH_MAGIC_64 = 0xFEEDFACF
CPU_TYPE_ARM64 = 0x0100000C
MH_EXECUTE, MH_DYLIB = 2, 6
LC_BUILD_VERSION = 0x32
PLATFORMS = {"device": 2, "simulator": 7}
FRAMEWORK = Path("Frameworks/WeatherShared.framework")
# Check literal strings retained by the Swift and Kotlin test harnesses, including
# wide Kotlin strings. Build flags alone are not necessarily present after linking.
TEST_MARKERS = tuple(
    marker.encode(encoding)
    for marker in (
        "WEATHER_STORAGE_CHECK", "WEATHER_AUDIT", "weatherAppleAudit",
        "weatherTrafficCheck", "weatherDisplayCheck", "WeatherAuditProtocol",
        "WEATHER_FIXTURE", "WEATHER_STORAGE_FAULTS", "WEATHER_TEST_SESSION",
        "weather-audit", "fixtureViewController", "WeatherSamples",
        "Documents/display.txt", "montreal-alerts.json",
        '{"type":"Feature","properties":{"lastUpdated":',
        '{"type":"FeatureCollection","features":',
    )
    for encoding in ("ascii", "utf-16-le")
)


def require(condition, message):
    if not condition:
        raise ValueError(message)


def check_macho(data, platform, kind):
    """Check the linked platform. Simulator and device both use the arm64 CPU."""
    require(len(data) >= 32, "truncated Mach-O header")
    magic, cpu, _, filetype, count, size, _, _ = struct.unpack_from("<8I", data)
    require((magic, cpu, filetype) == (MH_MAGIC_64, CPU_TYPE_ARM64, kind),
            "expected a thin arm64 Mach-O of the correct file type")
    offset, end = 32, 32 + size
    require(end <= len(data), "truncated load commands")
    platforms = []
    for _ in range(count):
        require(offset + 8 <= end, "truncated load command")
        command, length = struct.unpack_from("<II", data, offset)
        require(length >= 8 and length % 8 == 0 and offset + length <= end,
                "invalid load command size")
        if command == LC_BUILD_VERSION:
            require(length >= 24, "truncated LC_BUILD_VERSION")
            linked, _, _, tools = struct.unpack_from("<4I", data, offset + 8)
            require(length == 24 + 8 * tools, "inconsistent build tool count")
            platforms.append(linked)
        offset += length
    require(offset == end and platforms == [PLATFORMS[platform]],
            f"expected one iOS {platform} platform record")


def check_release(app, bundle, revision):
    require(app.name == "Weather.app", "expected Weather.app")
    info = plistlib.loads((app / "Info.plist").read_bytes())
    require(bundle != "weather.canada.demo" and re.fullmatch(r"[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+", bundle),
            "invalid device bundle ID")
    require(re.fullmatch(r"[0-9a-f]{40}(?:[0-9a-f]{24})?", revision), "expected full source revision")
    expected = {
        "WeatherConfiguration": "Release", "WeatherRevision": revision,
        "CFBundlePackageType": "APPL", "CFBundleIdentifier": bundle,
        "CFBundleSupportedPlatforms": ["iPhoneOS"], "CFBundleExecutable": "Weather",
    }
    for key, value in expected.items():
        require(info.get(key) == value, f"unexpected {key}")
    settings = plistlib.dumps(info)
    require(not any(marker in settings for marker in TEST_MARKERS), "test settings in Release")
    require(sorted(info.get("UIDeviceFamily", [])) == [1, 2], "expected iPhone and iPad")
    for key in ("CFBundleShortVersionString", "CFBundleVersion"):
        require(re.fullmatch(r"[0-9]+(?:\.[0-9]+){0,2}", info.get(key, "")), f"invalid {key}")
    require(not any(k.startswith("NSLocation") or k == "NSUserTrackingUsageDescription" for k in info)
            and not info.get("UIBackgroundModes"), "unexpected permission or background mode")
    require((app / "Assets.car").stat().st_size > 0, "empty asset catalogue")
    privacy = plistlib.loads((app / "PrivacyInfo.xcprivacy").read_bytes())
    require(privacy.get("NSPrivacyTracking") is False and not privacy.get("NSPrivacyTrackingDomains"),
            "invalid tracking declaration")
    for item in app.rglob("*"):
        require(not item.is_symlink(), "unexpected symlink")
        require(item.suffix.lower() not in {".xctest", ".json", ".tsv", ".csv"}
                and not any(s in item.name.lower() for s in ("fixture", "sample", "xctest", "audit", "display.txt")),
                "test resources in Release")
        if item.suffix == ".framework":
            require(item == app / FRAMEWORK, "unexpected framework")
    for path, kind in ((app / "Weather", MH_EXECUTE), (app / FRAMEWORK / "WeatherShared", MH_DYLIB)):
        data = path.read_bytes()
        check_macho(data, "device", kind)
        require(not any(mark in data for mark in TEST_MARKERS), "test instrumentation in Release")
        if kind == MH_EXECUTE:
            require(b"@rpath/WeatherShared.framework/WeatherShared\x00" in data, "missing framework reference")
    return info


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    framework = commands.add_parser("framework")
    framework.add_argument("path", type=Path, help="WeatherShared.framework directory")
    framework.add_argument("--platform", required=True, choices=PLATFORMS)
    release = commands.add_parser("release")
    release.add_argument("path", type=Path)
    release.add_argument("--bundle-id", default="ca.hayzee.weather")
    release.add_argument("--revision", required=True)
    args = parser.parse_args()
    try:
        if args.command == "framework":
            check_macho((args.path / "WeatherShared").read_bytes(), args.platform, MH_DYLIB)
            print(f"WeatherShared verified for arm64 iOS {args.platform}")
        else:
            info = check_release(args.path, args.bundle_id, args.revision)
            print(f"Unsigned device checks passed · {info['CFBundleShortVersionString']} ({info['CFBundleVersion']})")
    except (OSError, ValueError, plistlib.InvalidFileException) as exc:
        parser.error(str(exc))


if __name__ == "__main__":
    main()
