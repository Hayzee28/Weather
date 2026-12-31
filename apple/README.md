# Weather for iPhone and iPad

The shared Weather screen uses the Canadian catalogue, direct ECCC reader, local time and warning rules from the other mobile client. Apple has a separate bundle, version, private storage and release path. The deployment target is iOS/iPadOS 16. Record only tested devices and OS versions in the [acceptance record](Verification.md).

## From a clean checkout

Use an Apple silicon Mac with full Xcode, an iOS simulator runtime, JDK 17 and the [repository prerequisites](../docs/foundation.md) for the Gradle build. Run commands from the repository root. Check `xcode-select -p` and `xcodebuild -version`. Set `DEVELOPER_DIR` to the chosen Xcode Contents/Developer directory if needed. Xcode builds the arm64 Kotlin framework, imports its headers and embeds its runtime. The icon build phase renders the existing Weather maple leaf.

| Goal | Command or action |
| --- | --- |
| Run the normal app | Open `apple/Weather.xcodeproj`, choose Weather and an iPhone or iPad simulator, then Run. |
| Check the unsigned device build | `apple/device.sh unsigned` verifies a fresh Release for generic iOS. This output cannot be installed on a phone. |
| Repeat the interface checks | `apple/check-ui.sh iPhone` and `apple/check-ui.sh iPad` each create and remove one disposable simulator. Enable the software keyboard. |
| Compare with live ECCC | `apple/check-ui.sh iPhone live` opts into public Montréal requests. The provider receives the IP address and forecast region. |
| Run portable packaging tests | `python3 -B -m unittest discover -s apple/tests -v` |
| Run the original demonstration | `apple/simulator.sh --both` then `WEATHER_DISPLAY_CHECK=true apple/simulator.sh --both`. Its app ID and products stay separate. |

## Install on your own devices

1. Sign into Xcode Settings → Accounts on the Mac. Select the available [Personal Team or development team](https://developer.apple.com/help/account/basics/about-your-developer-account/). Pair the unlocked test device, trust the Mac and enable Developer Mode on the device if prompted.
2. Use a stable unique app identifier you control. In the ignored `apple/Local.xcconfig`, set `DEVELOPMENT_TEAM = YOURTEAMID` and `WEATHER_BUNDLE_ID = your.unique.identifier` on separate lines. Keep automatic signing enabled. Run the Weather scheme on the selected device once to let Xcode provision it. Never commit account data, profiles or private keys.
3. For a checked Release install, set `WEATHER_TEAM`, `WEATHER_BUNDLE_ID` and `WEATHER_DEVICE_UDID` in the local terminal environment to match that configuration. With a device supported by Xcode’s devicectl, run `apple/device.sh install`. It verifies the build and provisioning before installation and launch. For older devices use Xcode’s Run action with Release selected and verify the built app using the command below.
4. Keep the team and identifier when upgrading. Set `WEATHER_BUILD_NUMBER` to a higher integer for the upgrade run. When personal provisioning expires, refresh the profile from the same account and install again over the existing app. Removing the app erases its private save.

For an Xcode-managed installation set the user-defined build setting `WEATHER_REVISION` to the full current Git commit before building Release. From the repository root, verify the resulting product locally.

```sh
python3 apple/verify_package.py release "/path/to/Weather.app" --signed \
  --revision "$(git rev-parse HEAD)" --bundle-id "$WEATHER_BUNDLE_ID"
```

Keep Xcode transcripts, device identifiers, raw UI captures, profile contents and signed products private. The verification script reports whether a specific device was checked. A missing team, unavailable hardware or an expired profile leaves that installation unverified.

## Local distribution options

- **Direct install** uses your provisioned device. This is the personal testing route. It does not issue a general-purpose installer.
- **Signed archive** uses `apple/device.sh archive` on the configured Mac. A team with [registered-device distribution](https://developer.apple.com/documentation/xcode/distributing-apps-to-your-development-devices) can set `WEATHER_EXPORT_OPTIONS` to an absolute path to its private local Xcode export plist and use `apple/device.sh export`. The command builds a new archive, verifies it, permits only local development or release-testing exports and checks the resulting IPA. Supply the test device's UDID to verify eligibility. Compare the reported SHA-256 against `shasum -a 256` on that exact IPA before installation.
- **TestFlight or App Store** would require a separately authorized App Store Connect delivery and review of distribution signing, privacy disclosures and current submission requirements. These scripts perform no store uploads, invitations or enrollment.

## Storage and disclosures

Search and selection stay local. Get weather, Refresh and Try again request the public forecast and warnings. ECCC receives the IP address and selected area. Only an explicit save keeps one area, language and accepted forecast in backup-excluded Application Support. Cached reports retain their download time. Warning evidence and request details expire with the session. Clear removes app-owned data. It cannot erase provider logs. A tap on the localized licence link opens the browser.

The manifest describes local file metadata for save recovery and elapsed-time use for runtime scheduling. Check the final Xcode privacy report against all linked dependencies and current provider practices before external distribution. This app requests no GPS access and performs no background warning delivery.
