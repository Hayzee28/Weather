# Saved areas and recovery

[Weather audit #15](https://github.com/Hayzee28/Weather/issues/15) · [Audited revision](https://github.com/Hayzee28/Weather/commit/8f595c015bc20ef67429dbdb76d346f321fd856ea5e07a8e50999a238776e550)

Recover saved weather without losing the chosen area or a newer report. Use the linked issues to record progress. The checkpoints below describe the planned work.

## C1 · Show the recovered report when a saved-area retry succeeds

[#23](https://github.com/Hayzee28/Weather/issues/23) · **Medium**

After a transient read failure, selecting the same area before Retry clears the error but leaves the screen empty. The saved report is available in storage.

**CP1** · Seed a Montréal report, fail the first read, select the same site and language, then allow the next read. Assert that storage has the report while the current screen lacks it.

**CP2** · On successful retry, reconcile the recovered report with the current selection. Show it as cached with its original download time when the selection matches and no newer accepted report supersedes it.

**CP3** · Delay the retry while changing city or language, refreshing successfully or clearing data. Never override an intervening choice, overwrite a newer receipt or restore an erased report. Keep a repeated read failure retryable.

**CP4** · Run recovery and cache tests. Compare screen and storage after retry and offline reopen. Assert zero automatic network calls, no file rewrite and no cached warning result.

**Coordination** · Coordinate the selection and receipt checks with C2 ([#24](https://github.com/Hayzee28/Weather/issues/24)). C5 ([#27](https://github.com/Hayzee28/Weather/issues/27)) protects the record while a read is unresolved.

**Relevant files** · [WeatherController.kt](../../shared/src/commonMain/kotlin/weather/WeatherController.kt) · [LocalWeather.kt](../../shared/src/commonMain/kotlin/weather/LocalWeather.kt) · [RecoveryTest.kt](../../shared/src/commonTest/kotlin/weather/RecoveryTest.kt) · [CacheTest.kt](../../shared/src/commonTest/kotlin/weather/CacheTest.kt)

## C2 · Reconcile a delayed save after leaving and reselecting a city

[#24](https://github.com/Hayzee28/Weather/issues/24) · **Medium**

When a write finishes after the user leaves and reselects the same city, the screen can keep an older report while a fresh launch sees the new one.

**CP1** · Use a controllable file adapter to pause `replace` after a successful refresh. Leave the city, select it again, finish the write and compare the displayed receipt with an independent restore.

**CP2** · Reconcile a successful replacement with the matching on-screen site and language. Preserve newer accepted data and request state. Keep the original download time and existing atomic write behaviour.

**CP3** · Repeat with a different city, another language, an intervening newer refresh, a failed write and an erase queued behind the save. Use explicit synchronization so tests do not depend on sleeps.

**CP4** · Run cache and erase tests. Check the screen, storage state and reopened file for each order. Confirm a completed erase wins and late callbacks cannot restore old selections or warnings.

**Coordination** · Use the same selection and receipt comparison as C1 ([#23](https://github.com/Hayzee28/Weather/issues/23)). Keep file serialization separate from controller request ordering.

**Relevant files** · [WeatherController.kt](../../shared/src/commonMain/kotlin/weather/WeatherController.kt) · [LocalWeather.kt](../../shared/src/commonMain/kotlin/weather/LocalWeather.kt) · [CacheTest.kt](../../shared/src/commonTest/kotlin/weather/CacheTest.kt) · [EraseTest.kt](../../shared/src/commonTest/kotlin/weather/EraseTest.kt)

## C3 · Require a new choice when two valid saved site IDs conflict

[#25](https://github.com/Hayzee28/Weather/issues/25) · **Medium**

A stored Montréal forecast with only the outer site ID changed to Ottawa is flagged as corrupt, yet Ottawa is selected. Both site IDs resolve, so the intended city is ambiguous.

**CP1** · Save a Montréal report. Change only the outer site code from `s0000635` to `s0000430` and retain the original nested forecast. Reopen and record the selected site and error.

**CP2** · Detect conflicting valid identities before falling back to the outer choice. Surface corruption, discard the ambiguous selection and report, and wait for the user to choose an area.

**CP3** · Test matching IDs, unknown sites, invalid source, unsupported record version, language mismatch and damaged report fields. Keep a separately verified choice when only the report is corrupt and there is no conflicting valid city.

**CP4** · Run storage and recovery tests. Check the picker in both languages, zero automatic requests, and successful explicit selection and saving after recovery.

**Coordination** · Can start on the record decoder immediately. Coordinate its recovery cases with C4 ([#26](https://github.com/Hayzee28/Weather/issues/26)) so a damaged report and an ambiguous choice remain distinct.

**Relevant files** · [LocalWeather.kt](../../shared/src/commonMain/kotlin/weather/LocalWeather.kt) · [WeatherState.kt](../../shared/src/commonMain/kotlin/weather/WeatherState.kt) · [LocalWeatherTest.kt](../../shared/src/commonTest/kotlin/weather/LocalWeatherTest.kt) · [RecoveryTest.kt](../../shared/src/commonTest/kotlin/weather/RecoveryTest.kt)

## C4 · Reject incomplete saved forecasts while retaining a verified area

[#26](https://github.com/Hayzee28/Weather/issues/26) · **Medium**

Changing only `issuedAt` to null lets a damaged forecast load silently and show zero relevant periods. A report that was valid when received may also age naturally while the device is offline.

**CP1** · Set the saved Montréal forecast’s `issuedAt` to null without changing its site, language or download time. Confirm the current restore accepts the report without a warning.

**CP2** · Reuse the download checks from [#19](https://github.com/Hayzee28/Weather/issues/19) and [#20](https://github.com/Hayzee28/Weather/issues/20) at the recorded receipt time. Reject an invalid report, signal damaged data and retain only the independently valid area. Leave selection-only records valid.

**CP3** · Test missing issue time, future-only periods at receipt, an obsolete source at receipt, a legitimate early release and an originally valid report reopened much later. Preserve the last one as aged offline data with an accurate label.

**CP4** · Run cache and restore tests against the same fixtures used for download. Compare decisions at the same instant and confirm restore creates no new timestamp, network request or warning status from disk.

**Coordination** · Write fixtures now. Integrate after [#19](https://github.com/Hayzee28/Weather/issues/19) and [#20](https://github.com/Hayzee28/Weather/issues/20) agree on the acceptance rule. Follow C3 ([#25](https://github.com/Hayzee28/Weather/issues/25)) when two valid identities conflict.

**Relevant files** · [LocalWeather.kt](../../shared/src/commonMain/kotlin/weather/LocalWeather.kt) · [LocalForecast.kt](../../shared/src/commonMain/kotlin/weather/LocalForecast.kt) · [WeatherController.kt](../../shared/src/commonMain/kotlin/weather/WeatherController.kt) · [LocalWeatherTest.kt](../../shared/src/commonTest/kotlin/weather/LocalWeatherTest.kt) · [CacheTest.kt](../../shared/src/commonTest/kotlin/weather/CacheTest.kt)

## C5 · Protect an unreadable saved area from accidental replacement

[#27](https://github.com/Hayzee28/Weather/issues/27) · **Data protection**

When the first read fails, the saved identity is unknown. Choosing another city can expose Save this area and overwrite a record the user has not seen.

**CP1** · Seed a saved Ottawa record, fail the initial read, choose Montréal and attempt Save through the controls and the storage API. Count replacements and retain the original bytes for comparison.

**CP2** · Guard writes in the storage layer and reflect the state in the controls. Keep session-only selection and manual weather checks usable. Explain the failed read in English and French and offer retry and explicit clear.

**CP3** · After a successful retry, show the actual saved area and require explicit replacement. After successful clear allow a new save. Repeated read failures and a failed clear must keep the unknown record protected.

**CP4** · Run recovery and erase tests, including a write racing the retry. Verify zero unauthorized replacements, byte-for-byte preservation while blocked and a successful intentional replacement on reopen.

**Coordination** · Coordinate the retry state with C1 ([#23](https://github.com/Hayzee28/Weather/issues/23)) and the mobile control cases with E3 ([#34](https://github.com/Hayzee28/Weather/issues/34)). Keep this protection effective even if the UI is bypassed.

**Relevant files** · [LocalControls.kt](../../shared/src/mobileMain/kotlin/weather/LocalControls.kt) · [LocalWeather.kt](../../shared/src/commonMain/kotlin/weather/LocalWeather.kt) · [RecoveryTest.kt](../../shared/src/commonTest/kotlin/weather/RecoveryTest.kt) · [EraseTest.kt](../../shared/src/commonTest/kotlin/weather/EraseTest.kt)
