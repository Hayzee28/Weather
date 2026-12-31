# Check a Weather build

[Phase 1](https://github.com/Hayzee28/Weather/issues/1) · [Build and device evidence](https://github.com/Hayzee28/Weather/issues/7) · [Workflow runs](https://github.com/Hayzee28/Weather/actions/workflows/foundation.yml)

## Get the Android test build

Choose the run linked in the review for the commit you want. Download **weather-debug** from its artifacts while signed in to GitHub. Extract the ZIP. The test build uses the runner’s debug signing key, so a previous test build signed with a different key may prevent installation. Removing that older app erases its saved area. There is no store release.

- Check the SHA-256 of **Weather-debug.apk** against the value in the review and `Weather-debug.apk.sha256`. The ZIP has its own digest. On Linux run `sha256sum -c Weather-debug.apk.sha256` from the extracted folder. On macOS use `shasum -a 256 -c Weather-debug.apk.sha256`.
- **BUILD.txt** identifies the branch commit, checkout, Git tree, workflow run, tool versions, test counts and coverage snapshot. Check the run for the Apple and emulator results. Packaging finishes before the device checks.
- GitHub expires artifacts. A new run produces a new package and checksum. Keep that pair together. The digest identifies one build and makes no reproducibility guarantee.

## Physical Android check

Use a test installation with no personal saved data. Record the model, Android and vendor OS versions, build checksum and outcome of each step. Leave out serial numbers, account details, raw logs, request history and personal locations.

1. Open the verified APK on the phone and install it. Start Weather. Check for an empty picker, a language switch and no location prompt.
2. Search **Ottawa**, choose **Ottawa, ON** and tap **Get weather**. Use **Change area**, search **Montreal** without the accent and choose **Montréal, QC**.
3. Tap **Get weather**, then **Refresh**. Check conditions, observation and issue times, and the first two periods against the [official Montréal forecast](https://weather.gc.ca/en/location/index.html?coords=45.51,-73.55) at the same issuance. Check the warning status separately. An unavailable warning check cannot establish that there are no warnings.
4. Tap **Save this area**. Force-stop Weather. Turn on airplane mode and make sure Wi-Fi is off. Reopen and check the saved city, cached label, report and download age.
5. Reconnect, tap **Refresh** and check for a fresh download. Choose **Clear all local data** and reopen. Confirm that the picker is empty and no saved area or request remains.

Report any mismatch or blocked step in the review. CP15 requires an actual phone result in addition to the automated evidence.

## What the workflow covers

| Check | Evidence and limits |
|---|---|
| Offline coverage | Regenerate and compare the dated [national table](coverage.md). Run the Python catalogue tests. No live weather data is needed. |
| Shared behavior | Gradle XML counts for Android local unit tests, JVM, Node.js and iOS Simulator arm64. These tests include the same saved ECCC examples. Desktop and JavaScript have no app launcher. |
| Android launch | Check the signature and requested permissions. Install the standard APK on a clean Pixel 6 Android 15 emulator and check a focused French search and later expanded results through rotation and resize. Repeat after Change area, compare the saved file, then test dismissal, cold restart and erase. |
| Apple launch | Build the simulator framework and Swift host. Start the standard app on one iPhone and one iPad simulator. The job records the actual models, runtimes and Xcode build. |
| Screen comparison | Separate test builds run the same eleven scenarios per device at native size, 360 dp and 800 dp. The latter two use 150% text. Check measured text and overflow, conditions, local timestamps, forecast wording, Montréal and Vancouver warnings, Ottawa with no alerts, stale data and a failed warning lookup. Isolated storage exercises bilingual save, replace, retry, cached age, expanded request details and erase. Each device must report all 33 forecast layouts and a separate picker resize check for 34 checks in total. The resize check narrows the same mounted picker and measures the French field and later results at both widths without requesting weather. The harness invokes controller actions. Android rotation and the live job separately drive actual controls. |
| Live Android | A separate job verifies the downloaded APK checksum and installs it on a fresh emulator. It switches regions, saves, refreshes and independently compares the displayed Montréal reading and local time plus the accepted report with GeoMet. It checks offline restart, reconnect and erase. A separate [network test build](local-data.md) checks the Android weather client. |

Run the live job by including `[live-weather]` in the PR description before opening or pushing, or by enabling the live input on manual dispatch. A changed observation, a changed bulletin or a provider outage can affect this check. Inspect the failure and rerun against a common observation if necessary. Keep live outcomes separate from the saved examples. The emulator scripts change connectivity and remove the test app, so use only a disposable emulator. See [build commands](foundation.md).

## Test inventory

The XML verifier derives expected suite names and case counts from one class per `*Test.kt` file, with each `@Test` starting a line. Common tests run on all four targets. Mobile tests run on Android and the iOS simulator. Add a new target or source set to `TARGETS` in [the checker](../tools/acceptance/test_totals.py) and exercise the target mapping in its unit tests. Run `python3 -B -m unittest discover -s tools/acceptance -v` for the offline negative checks.
