"""Validate Weather's arm64 products. Signed delivery checks run locally on macOS."""
import argparse
from datetime import datetime, timezone
import hashlib
import os
from pathlib import Path
import plistlib
import re
import struct
import subprocess
import tempfile
import zipfile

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


def check_profile(profile, entitlements, certificate, bundle, device):
    """Match the installed app's own claims to its profile, never print identifiers."""
    now = datetime.now(timezone.utc).replace(tzinfo=None)  # plistlib decodes UTC without tzinfo
    require(profile.get("ExpirationDate", datetime.min) > now, "expired provisioning profile")
    require("iOS" in profile.get("Platform", []), "profile does not cover iOS")
    require(certificate in profile.get("DeveloperCertificates", []), "signer absent from profile")
    devices = profile.get("ProvisionedDevices", [])
    require(devices and (not device or device in devices), "no matching registered device")
    team = entitlements.get("com.apple.developer.team-identifier")
    require(team and team in profile.get("TeamIdentifier", []), "team mismatch")
    app_id = entitlements.get("application-identifier", "")
    require(app_id in {f"{prefix}.{bundle}" for prefix in profile.get("ApplicationIdentifierPrefix", [])},
            "signed application ID mismatch")
    allowed = profile.get("Entitlements", {})
    pattern = allowed.get("application-identifier", "")
    require(app_id == pattern or (pattern.endswith("*") and app_id.startswith(pattern[:-1])),
            "profile application ID mismatch")
    require(not entitlements.get("get-task-allow") or allowed.get("get-task-allow"),
            "debug entitlement denied by profile")
    require(set(entitlements) <= {
        "application-identifier", "com.apple.developer.team-identifier", "get-task-allow",
        "keychain-access-groups", "beta-reports-active",
    }, "unexpected app capability")
    require(all(group == app_id for group in entitlements.get("keychain-access-groups", [])),
            "unexpected keychain sharing")


def check_signatures(app, bundle):
    def run(*command, cwd=None):
        result = subprocess.run(command, cwd=cwd, capture_output=True)
        require(result.returncode == 0, f"{command[0]} {command[1]} failed")
        return result.stdout

    def signer(path):
        with tempfile.TemporaryDirectory() as folder:
            run("codesign", "--display", "--extract-certificates", path.resolve(), cwd=folder)
            return (Path(folder) / "codesign0").read_bytes()

    run("codesign", "--verify", "--strict", "--deep", app)
    leaf = signer(app)
    require(leaf == signer(app / FRAMEWORK), "embedded framework signer mismatch")
    profile = plistlib.loads(run("security", "cms", "-D", "-i", app / "embedded.mobileprovision"))
    entitlements = plistlib.loads(run("codesign", "--display", "--entitlements", "-", "--xml", app))
    device = os.environ.get("WEATHER_DEVICE_UDID")
    check_profile(profile, entitlements, leaf, bundle, device)
    if not device:
        print("No WEATHER_DEVICE_UDID supplied. Individual device eligibility remains unchecked.")


def extract_payload(path, folder):
    # Extract only the single app from a local Xcode export. Never write the
    # private payload into the checkout or restore arbitrary paths or symlinks.
    with zipfile.ZipFile(path) as archive:
        names = set()
        for member in archive.infolist():
            name = member.filename
            if not name.startswith("Payload/") or name == "Payload/":
                continue
            require(name.startswith("Payload/Weather.app/") and ".." not in Path(name).parts
                    and name not in names and (member.external_attr >> 16) & 0o170000 != 0o120000,
                    "ambiguous IPA payload")
            names.add(name)
            target = Path(archive.extract(member, folder))
            if member.external_attr >> 16 & 0o111:
                target.chmod(0o700)
    return Path(folder) / "Payload/Weather.app"


def verify_product(path, bundle, revision, signed):
    with tempfile.TemporaryDirectory() as folder:
        if path.suffix == ".ipa":
            require(signed, "IPA requires --signed")
            app = extract_payload(path, folder)
        elif path.suffix == ".xcarchive":
            app = path / "Products/Applications/Weather.app"
        else:
            app = path
        info = check_release(app, bundle, revision)
        if signed:
            check_signatures(app, bundle)
        else:
            require(not (app / "embedded.mobileprovision").exists(), "provisioned build requires --signed")
        artifact = path if path.suffix == ".ipa" else app / "Weather"
        print(f"{artifact.name} SHA-256 {hashlib.sha256(artifact.read_bytes()).hexdigest()}")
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
    release.add_argument("--signed", action="store_true", help="check local signing and provisioning")
    args = parser.parse_args()
    try:
        if args.command == "framework":
            check_macho((args.path / "WeatherShared").read_bytes(), args.platform, MH_DYLIB)
            print(f"WeatherShared verified for arm64 iOS {args.platform}")
        else:
            info = verify_product(args.path, args.bundle_id, args.revision, args.signed)
            mode = "Signed" if args.signed else "Unsigned"
            print(f"{mode} device checks passed · {info['CFBundleShortVersionString']} ({info['CFBundleVersion']})")
    except (OSError, ValueError, plistlib.InvalidFileException, zipfile.BadZipFile) as exc:
        parser.error(str(exc))


if __name__ == "__main__":
    main()
