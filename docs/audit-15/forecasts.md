# Forecasts and local time

[Weather audit #15](https://github.com/Hayzee28/Weather/issues/15) · [Audited revision](https://github.com/Hayzee28/Weather/commit/8f595c015bc20ef67429dbdb76d346f321fd856ea5e07a8e50999a238776e550)

Protect useful forecasts and align local dates across platforms. Use the linked issues to record progress. The checkpoints below describe the planned work.

## B1 · Reject partial forecasts that leave no usable local period

[#19](https://github.com/Hayzee28/Weather/issues/19) · **Fix first**

Dropping two periods from the St. John’s replay left ten future periods. The new report displaced useful weather and showed no periods for the local day, even after reopening. The Montréal fixture reproduces the failure.

**CP1** · Seed a saved, usable report. Drop the first two entries from `forecastGroup.forecasts` in the Montréal sample. Refresh one minute later and check the screen and the file after reopening.

**CP2** · Validate coverage for the selected site, language and local date before accepting, timestamping or saving a replacement. On failure show a retryable error and preserve the last good download and its receipt time.

**CP3** · Cover a valid tonight-first report, early releases, midnight in Newfoundland, English and French labels and a device in a different zone. Avoid a fixed minimum period count as a substitute for local coverage.

**CP4** · Run the forecast, local-period and cache tests with and without a prior report. Verify that an invalid reply never calls the acceptance callback, never writes the file and cannot produce a misleading all-clear with cached data.

**Coordination** · Define the acceptance check with B2 ([#20](https://github.com/Hayzee28/Weather/issues/20)). C4 ([#26](https://github.com/Hayzee28/Weather/issues/26)) will reuse it on restore. Coordinate the refresh path with [#16](https://github.com/Hayzee28/Weather/issues/16) and rerun local-date cases after B3 ([#21](https://github.com/Hayzee28/Weather/issues/21)).

**Relevant files** · [EcccForecast.kt](../../shared/src/commonMain/kotlin/weather/EcccForecast.kt) · [LocalForecast.kt](../../shared/src/commonMain/kotlin/weather/LocalForecast.kt) · [WeatherController.kt](../../shared/src/commonMain/kotlin/weather/WeatherController.kt) · [CacheTest.kt](../../shared/src/commonTest/kotlin/weather/CacheTest.kt) · [qc-147.json](../../data/eccc/samples/qc-147.json) · [nl-24.json](../../data/eccc/samples/nl-24.json)

## B2 · Prevent obsolete forecasts from receiving a fresh download time

[#20](https://github.com/Hayzee28/Weather/issues/20) · **Fix first**

The reader accepted an eight-day-old Montréal response as a successful new download. A new receipt can hide an obsolete forecast even when the JSON is complete.

**CP1** · Freeze the clock eight days beyond the sample capture. Return the unchanged city response, first to an empty session and then over a usable saved report. Inspect the accepted time and reopen offline.

**CP2** · Define the valid issue and coverage window for a new download using source times and site-local dates. Reject obsolete replies before creating a receipt. Keep observation, issue, attempt and download times distinct.

**CP3** · Use the early-release examples and the original CP8 cases in [#5](https://github.com/Hayzee28/Weather/issues/5). Allow ordinary earlier issue times and legitimate scheduled releases. Exercise the exact validity boundary and a repeated weekday one week later.

**CP4** · Run common reader, refresh and cache tests. Record the rule and boundary results. Confirm that failed attempts show an error, do not change the prior receipt and leave previously valid offline weather available with its age.

**Coordination** · Agree on one acceptance function with B1 ([#19](https://github.com/Hayzee28/Weather/issues/19)). Separate the time rule from period matching. C4 ([#26](https://github.com/Hayzee28/Weather/issues/26)) evaluates the same rule at the original receipt time.

**Relevant files** · [EcccForecast.kt](../../shared/src/commonMain/kotlin/weather/EcccForecast.kt) · [LocalForecast.kt](../../shared/src/commonMain/kotlin/weather/LocalForecast.kt) · [WeatherController.kt](../../shared/src/commonMain/kotlin/weather/WeatherController.kt) · [RefreshTest.kt](../../shared/src/commonTest/kotlin/weather/RefreshTest.kt) · [early-issues.tsv](../../data/eccc/samples/early-issues.tsv)

## B3 · Align local dates and forecast periods across JVM, JS and mobile

[#21](https://github.com/Hayzee28/Weather/issues/21) · **Fix first**

JVM and JS disagreed for 184 of 819 sites in the audit. The differences covered Winnipeg (79), Edmonton (70) and Yellowknife (35) time zones. Neither mobile OS was measured in that comparison.

**CP1** · Capture each runtime’s zone data version and compare offset, local date, displayed clock and selected period. Use 2026-12-28 at 05:30 UTC in Winnipeg and 06:30 UTC in Edmonton and Yellowknife. Record the Sunday night versus Monday split.

**CP2** · Check expected offsets against dated source evidence for all 14 catalogue zones. Reconcile the runtime rules so formatting and period selection use the same local date. Document the rule source and update path.

**CP3** · Add checks around midnight and seasonal transitions. Keep Vancouver’s existing correction, Newfoundland’s half hour, non-changing zones and both languages covered. Avoid choosing a reference runtime purely because it is installed locally.

**CP4** · Run the shared cases on JVM, Node, Android and the Apple simulator. Compare every supported site with the dated expectations, list any remaining differences and distinguish host tests, simulated devices and physical devices.

**Coordination** · Start in parallel with A1 ([#16](https://github.com/Hayzee28/Weather/issues/16)) and the forecast fixtures. Coordinate changes to local period selection with B1 ([#19](https://github.com/Hayzee28/Weather/issues/19)) and B2 ([#20](https://github.com/Hayzee28/Weather/issues/20)). B4 ([#22](https://github.com/Hayzee28/Weather/issues/22)) validates identifiers separately.

**Relevant files** · [shared/build.gradle.kts](../../shared/build.gradle.kts) · [TimeZones.kt](../../shared/src/jsMain/kotlin/weather/TimeZones.kt) · [LocalForecast.kt](../../shared/src/commonMain/kotlin/weather/LocalForecast.kt) · [WeatherController.kt](../../shared/src/commonMain/kotlin/weather/WeatherController.kt) · [LocalForecastTest.kt](../../shared/src/commonTest/kotlin/weather/LocalForecastTest.kt) · [zone-checks.tsv](../../data/eccc/zone-checks.tsv)

## B4 · Catch invalid time zones before publishing the catalogue

[#22](https://github.com/Hayzee28/Weather/issues/22) · **Maintenance**

A synthetic `America/Invalid_Zone` passed the generator’s prefix check and prevented the entire Kotlin catalogue from initializing. The current ledger loaded successfully.

**CP1** · In a temporary copy of the ledger, replace one real zone with `America/Invalid_Zone`. Record the generator result and reproduce the consumer failure without committing a broken catalogue.

**CP2** · Resolve each zone against a documented IANA data source before writing generated output. Report the site and invalid value. Distinguish missing time-zone data on the build host from an invalid ledger entry.

**CP3** · Exercise an unknown name with a valid prefix, a malformed value, a missing entry and the complete valid ledger. A failed generation must leave the last valid output untouched.

**CP4** · Run the catalogue unit tests and generator check. Load the generated index on each supported runtime. Compare route and gap counts with the input snapshot and report any unexpected change.

**Coordination** · Can proceed independently of B3 ([#21](https://github.com/Hayzee28/Weather/issues/21)). This issue checks that a zone resolves. B3 ([#21](https://github.com/Hayzee28/Weather/issues/21)) checks its offset at a given instant.

**Relevant files** · [catalogue.py](../../tools/catalogue/catalogue.py) · [test_catalogue.py](../../tools/catalogue/test_catalogue.py) · [zones.tsv](../../data/eccc/zones.tsv) · [PlaceCatalogue.kt](../../shared/src/commonMain/kotlin/weather/PlaceCatalogue.kt) · [PlaceCatalogueTest.kt](../../shared/src/commonTest/kotlin/weather/PlaceCatalogueTest.kt)
