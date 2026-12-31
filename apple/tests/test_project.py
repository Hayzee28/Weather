"""Run on every host, including machines that cannot invoke Xcode."""
import json
from pathlib import Path
import plistlib
import subprocess
import unittest
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]


class ProjectTests(unittest.TestCase):
    def test_demo_and_device_are_separate(self):
        demo = plistlib.loads((ROOT / "Info.plist").read_bytes())
        device = plistlib.loads((ROOT / "Device.plist").read_bytes())
        self.assertEqual(demo["CFBundleSupportedPlatforms"], ["iPhoneSimulator"])
        self.assertEqual(demo["CFBundleIdentifier"], "weather.canada.demo")
        self.assertNotIn("CFBundleSupportedPlatforms", device)
        self.assertEqual(device["CFBundleIdentifier"], "$(PRODUCT_BUNDLE_IDENTIFIER)")
        self.assertEqual(device["WeatherRevision"], "$(WEATHER_REVISION)")
        for app in (demo, device):
            self.assertFalse(app["UIApplicationSceneManifest"]["UIApplicationSupportsMultipleScenes"])
            self.assertFalse(any(k.startswith("NSLocation") for k in app))

    def test_scheme_and_resources(self):
        project = ROOT / "Weather.xcodeproj"
        source = (project / "project.pbxproj").read_text()
        scheme = ElementTree.parse(project / "xcshareddata/xcschemes/Weather.xcscheme")
        for action, config in (("TestAction", "Audit"), ("LaunchAction", "Debug"),
                               ("ArchiveAction", "Release")):
            self.assertEqual(scheme.find(action).get("buildConfiguration"), config)
        for target in scheme.iter("BuildableReference"):
            self.assertIn(target.get("BlueprintIdentifier") + " = {", source)
        for path in [*ROOT.glob("UITests/*.swift"), *ROOT.glob("Audit/*.swift")]:
            self.assertIn(path.relative_to(ROOT).as_posix(), source)
        self.assertIn("PrivacyInfo.xcprivacy", source)
        self.assertIn('TARGETED_DEVICE_FAMILY = "1,2"', source)
        self.assertEqual(json.loads((ROOT / "Assets.xcassets/AppIcon.appiconset/Contents.json")
                                   .read_text())["images"][0]["size"], "1024x1024")
        self.assertFalse(plistlib.loads((ROOT / "PrivacyInfo.xcprivacy").read_bytes())["NSPrivacyTracking"])

    def test_signing_cannot_start_in_ci(self):
        for command in ("archive", "export", "install"):
            attempt = subprocess.run(["bash", str(ROOT / "device.sh"), command], cwd=ROOT,
                                     env={"CI": "true", "PATH": "/bin:/usr/bin"}, capture_output=True)
            self.assertEqual(attempt.returncode, 2)
            self.assertIn(b"Sign locally", attempt.stderr)

    def test_audit_device_and_release_instrumentation_rejected_before_gradle(self):
        for config, flags, reason in (("Audit", "", "simulator-only"),
                                      ("Release", "WEATHER_STORAGE_CHECK", "Refusing")):
            env = {"PATH": "/bin:/usr/bin", "SRCROOT": str(ROOT), "CONFIGURATION": config,
                   "PLATFORM_NAME": "iphoneos", "SWIFT_ACTIVE_COMPILATION_CONDITIONS": flags}
            result = subprocess.run(["bash", str(ROOT / "embed.sh")], env=env, capture_output=True)
            self.assertNotEqual(result.returncode, 0)
            self.assertIn(reason.encode(), result.stderr)
