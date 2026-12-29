"""Synthetic headers exercise the verifier without needing an Apple toolchain."""
from contextlib import redirect_stdout
from datetime import datetime
import io
from pathlib import Path
import plistlib
import struct
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import verify_package as verify


def binary(platform=2, kind=6, cpu=0x0100000C, records=1):
    uuid = struct.pack("<II16s", 0x1B, 24, b"0" * 16)
    build = struct.pack("<8I", 0x32, 32, platform, 16 << 16, 26 << 16, 1, 3, 1)
    commands = uuid + build * records
    return struct.pack("<8I", 0xFEEDFACF, cpu, 0, kind, 1 + records, len(commands), 0, 0) + commands


class PlatformTests(unittest.TestCase):
    def test_device_and_simulator(self):
        verify.check_macho(binary(), "device", verify.MH_DYLIB)
        verify.check_macho(binary(7), "simulator", verify.MH_DYLIB)
        verify.check_macho(binary(kind=2), "device", verify.MH_EXECUTE)

    def test_same_cpu_wrong_platform(self):
        with self.assertRaisesRegex(ValueError, "device platform"):
            verify.check_macho(binary(7), "device", verify.MH_DYLIB)

    def test_unsupported_binary_or_missing_evidence(self):
        for data in (binary(cpu=0x01000007), binary(kind=2), binary(6),
                     binary(records=0), binary(records=2), b"archive", binary()[:-1]):
            with self.subTest(header=data[:32]), self.assertRaises(ValueError):
                verify.check_macho(data, "device", verify.MH_DYLIB)

    def test_invalid_command_length(self):
        for offset, length in ((36, 0), (60, 64), (60, 8), (76, 3)):
            data = bytearray(binary())
            struct.pack_into("<I", data, offset, length)
            with self.subTest(offset=offset, length=length), self.assertRaises(ValueError):
                verify.check_macho(data, "device", verify.MH_DYLIB)


class ReleaseTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.app = Path(temp.name) / "Weather.app"
        self.framework = self.app / verify.FRAMEWORK / "WeatherShared"
        self.framework.parent.mkdir(parents=True)
        self.framework.write_bytes(binary())
        (self.app / "Weather").write_bytes(binary(kind=2) + b"@rpath/WeatherShared.framework/WeatherShared\0")
        (self.app / "Assets.car").write_bytes(b"icons")
        (self.app / "PrivacyInfo.xcprivacy").write_bytes(plistlib.dumps({"NSPrivacyTracking": False}))
        self.bundle = "ca.hayzee.weather"
        self.revision = "f" * 64
        self.info = {
            "CFBundleIdentifier": self.bundle, "CFBundlePackageType": "APPL",
            "CFBundleSupportedPlatforms": ["iPhoneOS"], "CFBundleExecutable": "Weather",
            "CFBundleShortVersionString": "1.0", "CFBundleVersion": "4",
            "WeatherRevision": self.revision, "WeatherConfiguration": "Release",
            "UIDeviceFamily": [1, 2],
        }

    def check(self, **updates):
        (self.app / "Info.plist").write_bytes(plistlib.dumps({**self.info, **updates}, fmt=plistlib.FMT_BINARY))
        return verify.check_release(self.app, self.bundle, self.revision)

    def test_clean_release(self):
        self.assertEqual(self.check(), self.info)

    def test_demo_identifier_rejected_even_if_requested(self):
        self.bundle = "weather.canada.demo"
        with self.assertRaisesRegex(ValueError, "device bundle ID"):
            self.check(CFBundleIdentifier=self.bundle)

    def test_wrong_build(self):
        for key, value in (
            ("WeatherRevision", "e" * 64), ("WeatherConfiguration", "Debug"),
            ("CFBundleIdentifier", "another.app"), ("CFBundleSupportedPlatforms", ["iPhoneSimulator"]),
            ("CFBundleVersion", ""), ("UIDeviceFamily", [1]), ("WEATHER_STORAGE_CHECK", True),
            ("NSLocationWhenInUseUsageDescription", "why"), ("UIBackgroundModes", ["fetch"]),
        ):
            with self.subTest(key=key), self.assertRaises(ValueError):
                self.check(**{key: value})

    def test_mismatched_embedded_framework(self):
        self.framework.write_bytes(binary(7))
        with self.assertRaisesRegex(ValueError, "device platform"):
            self.check()

    def test_no_framework_load(self):
        (self.app / "Weather").write_bytes(binary(kind=2))
        with self.assertRaisesRegex(ValueError, "framework reference"):
            self.check()

    def test_audit_or_fixture_payload(self):
        for marker in (b"WeatherAuditProtocol", b"WEATHER_STORAGE_CHECK",
                       "Documents/display.txt".encode("utf-16-le"), b"montreal-alerts.json"):
            self.framework.write_bytes(binary() + marker)
            with self.subTest(marker=marker), self.assertRaisesRegex(ValueError, "instrumentation"):
                self.check()

    def test_fixture_file(self):
        (self.app / "qc-147.json").touch()
        with self.assertRaisesRegex(ValueError, "resources"):
            self.check()

    def test_tracking_manifest(self):
        (self.app / "PrivacyInfo.xcprivacy").write_bytes(plistlib.dumps({"NSPrivacyTracking": True}))
        with self.assertRaisesRegex(ValueError, "tracking"):
            self.check()

    def test_signed_export_routes_to_profile_check(self):
        self.check()
        ipa = self.app.parent / "Weather.ipa"
        with zipfile.ZipFile(ipa, "w") as archive:
            for path in self.app.rglob("*"):
                archive.write(path, Path("Payload") / path.relative_to(self.app.parent))
        with patch.object(verify, "check_signatures") as signatures, redirect_stdout(io.StringIO()) as out:
            verify.verify_product(ipa, self.bundle, self.revision, True)
            signatures.assert_called_once()
            self.assertFalse(signatures.call_args.args[0].exists())
            self.assertIn("Weather.ipa SHA-256", out.getvalue())
        with self.assertRaisesRegex(ValueError, "requires --signed"):
            verify.verify_product(ipa, self.bundle, self.revision, False)

    def test_unsigned_archive_cannot_pass_signed_gate(self):
        self.check()
        archive = self.app.parent / "Weather.xcarchive"
        products = archive / "Products/Applications"
        products.mkdir(parents=True)
        self.app.rename(products / self.app.name)
        with patch.object(verify.subprocess, "run") as command:
            command.return_value.returncode = 1
            with self.assertRaisesRegex(ValueError, "codesign --verify failed"):
                verify.verify_product(archive, self.bundle, self.revision, True)

    def test_reject_ambiguous_ipa(self):
        for name in ("Payload/Other.app/Weather", "Payload/Weather.app/../../other"):
            ipa = self.app.parent / "Weather.ipa"
            with zipfile.ZipFile(ipa, "w") as archive:
                archive.writestr(name, "extra")
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "ambiguous"):
                verify.verify_product(ipa, self.bundle, self.revision, True)


class ProfileTests(unittest.TestCase):
    def setUp(self):
        self.claims = {
            "application-identifier": "PREFIX.ca.hayzee.weather",
            "com.apple.developer.team-identifier": "TEAM",
        }
        self.profile = {
            "ExpirationDate": datetime.max, "Platform": ["iOS"],
            "DeveloperCertificates": [b"test"], "ProvisionedDevices": ["test-device"],
            "TeamIdentifier": ["TEAM"], "ApplicationIdentifierPrefix": ["PREFIX"],
            "Entitlements": {"application-identifier": "PREFIX.*"},
        }

    def check(self):
        verify.check_profile(self.profile, self.claims, b"test", "ca.hayzee.weather", "test-device")

    def test_matching_wildcard_and_explicit_profile(self):
        self.check()
        self.profile["Entitlements"] = dict(self.claims)
        self.check()

    def test_mismatched_or_expired_profile(self):
        for key, value in (("ProvisionedDevices", ["other"]), ("DeveloperCertificates", [b"other"]),
                           ("TeamIdentifier", ["wrong"]), ("ExpirationDate", datetime.min),
                           ("Entitlements", {"application-identifier": "PREFIX.other.*"})):
            with self.subTest(key=key), patch.dict(self.profile, {key: value}), self.assertRaises(ValueError):
                self.check()

    def test_mismatched_app_or_privileges(self):
        for key, value in (("application-identifier", "PREFIX.wrong"), ("get-task-allow", True),
                           ("aps-environment", "development"), ("keychain-access-groups", ["shared"])):
            with self.subTest(key=key), patch.dict(self.claims, {key: value}), self.assertRaises(ValueError):
                self.check()


if __name__ == "__main__":
    unittest.main()
