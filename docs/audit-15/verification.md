# Test coverage

[Weather audit #15](https://github.com/Hayzee28/Weather/issues/15) · [Audited revision](https://github.com/Hayzee28/Weather/commit/8f595c015bc20ef67429dbdb76d346f321fd856ea5e07a8e50999a238776e550)

Make acceptance checks detect failed refreshes and missing coverage. Use the linked issues to record progress. The checkpoints below describe the planned work.

## E1 · Prove the first live Refresh actually accepted a new report

[#32](https://github.com/Hayzee28/Weather/issues/32) · **Acceptance checks**

Simulating a no-op tap left Refresh and Current conditions on screen. The live script accepted the old report as a successful refresh. Its later reconnect check already compares receipt times.

**CP1** · Replay the pre-save Montréal screen with the Refresh tap disabled. Show that unchanged controls currently satisfy the check. Capture the prior successful receipt and selection without saving the area first.

**CP2** · Require proof of a new accepted download for the same selection after the tap and before reporting success. Account for the displayed clock’s precision. Unchanged source content is valid when there is a genuinely new receipt.

**CP3** · Test an idle tap, an unchanged receipt, a failed refresh with cached data, an explicit retry, the wrong city and a successful refresh with identical observations. Bound the wait and report a clear failure without dumping the screen.

**CP4** · Run the scripted negative cases offline. For the opt-in live run, identify the APK by digest and report first refresh, saved report, offline reopen and reconnect separately. Keep the existing independent provider comparison.

**Coordination** · Independent of the other test fixes. Keep the standard APK and its user-controlled save flow intact.

**Relevant files** · [live-check.py](../../androidApp/live-check.py) · [LocalControls.kt](../../shared/src/mobileMain/kotlin/weather/LocalControls.kt) · [emulator.sh](../../tools/acceptance/emulator.sh) · [docs/acceptance.md](../../docs/acceptance.md)

## E2 · Verify the expected XML test suites for each build target

[#33](https://github.com/Hayzee28/Weather/issues/33) · **Acceptance checks**

A synthetic report containing just four one-test suites passed the XML check. Matching four class names cannot establish that each target ran its intended tests.

**CP1** · Build a temporary XML folder with one passing case each for PlaceCatalogueTest, EcccForecastTest, EcccWarningsTest and RefreshTest. Demonstrate that it currently passes despite missing the other suites.

**CP2** · Define the expected suite inventory independently of the output being checked. Map common tests to all four targets and mobile-only tests such as PrivateWeatherFileTest to Android and the iOS simulator. Explain how to update the inventory.

**CP3** · Exercise a missing suite, duplicate or empty results, wrong-target files, inconsistent counts, malformed XML, failures, errors and skips. Keep legitimate new tests countable without hard-coding the old aggregate of 313.

**CP4** · Run the checker against real clean Android, JVM, Node and Apple simulator results plus the negative fixtures. Confirm packaging and CI fail on an incomplete target and print accurate totals for complete runs.

**Coordination** · Can start independently. Coordinate changes to workflow output and reported totals with E3 ([#34](https://github.com/Hayzee28/Weather/issues/34)).

**Relevant files** · [test_totals.py](../../tools/acceptance/test_totals.py) · [package.sh](../../tools/acceptance/package.sh) · [foundation.yml](../../.github/workflows/foundation.yml) · [PrivateWeatherFileTest.kt](../../shared/src/mobileTest/kotlin/weather/PrivateWeatherFileTest.kt)

## E3 · Exercise save, request details and erase in the mobile display checks

[#34](https://github.com/Hayzee28/Weather/issues/34) · **Acceptance checks**

The display harness omits storage and request tracking. Plain control text also bypasses the layout measurement hook. The existing 45 simulated layouts and separate desktop measurements do not prove the controls work on mobile.

**CP1** · Show which controls are missing from the current measurements. Add isolated test storage and a deterministic request callback to the display scenarios. Keep the real controls and avoid live requests or user files.

**CP2** · Measure control labels and expanded details through the same overflow check. Cover English and French session use, save, replace, cached age, read failure and retry, request details and clear.

**CP3** · Exercise the actions and assert their state changes separately from text measurement. Cover 360 and 800 dp at 150% text plus native sizing. Include a deliberately missing control or clipped label to prove the harness fails.

**CP4** · Run the Android phone, iPhone and iPad scenarios. Retain the original cases and update both launcher scripts to check the full expected scenario list and totals. Report layout measurements and actual taps separately.

**Coordination** · Start the harness in parallel. Coordinate the retry controls with [#27](https://github.com/Hayzee28/Weather/issues/27) and presentation changes with [#30](https://github.com/Hayzee28/Weather/issues/30) and [#31](https://github.com/Hayzee28/Weather/issues/31). Keep physical acceptance under [#7](https://github.com/Hayzee28/Weather/issues/7).

**Relevant files** · [CheckApp.kt](../../shared/src/displayCheck/kotlin/weather/CheckApp.kt) · [LocalControls.kt](../../shared/src/mobileMain/kotlin/weather/LocalControls.kt) · [WeatherScreen.kt](../../shared/src/mobileMain/kotlin/weather/WeatherScreen.kt) · [display-check.sh](../../androidApp/display-check.sh) · [simulator.sh](../../apple/simulator.sh)

## E4 · Fail the Android traffic check when warning revalidation is missing

[#35](https://github.com/Hayzee28/Weather/issues/35) · **Acceptance checks**

The production transport sets `Cache-Control: no-cache` for warnings. The Android audit validates supplied headers only, so deleting that header would still pass the check.

**CP1** · Build a valid test warning request, remove the revalidation header and show the current interceptor accepts it. Use a fake chain to count calls without contacting the provider.

**CP2** · Require the expected revalidation directive on warning requests before forwarding them. Retain the method, destination, body and header allowlist checks. Forecast requests may omit the warning-only directive.

**CP3** · Reject missing, wrong and conflicting values and unexpected headers. Test case-insensitive header names and valid forecast and warning requests. A rejected request must never reach the next handler.

**CP4** · Run the negative cases and Android instrumented traffic check. Verify the expected forecast and warning GETs, no requests on selection, offline reopen or erase, and aggregate logs without URLs, headers or identifiers.

**Coordination** · Independent of A1 ([#16](https://github.com/Hayzee28/Weather/issues/16)) and the live refresh script. Keep this audit change in the instrumented client. Report Android client coverage separately from Apple and system traffic.

**Relevant files** · [AuditedClient.kt](../../shared/src/trafficCheck/android/AuditedClient.kt) · [MobileWeather.kt](../../shared/src/mobileMain/kotlin/weather/MobileWeather.kt) · [AndroidClient.kt](../../shared/src/androidMain/kotlin/weather/AndroidClient.kt) · [privacy-check.py](../../androidApp/privacy-check.py)
