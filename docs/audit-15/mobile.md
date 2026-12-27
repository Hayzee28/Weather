# Mobile sessions and presentation

[Weather audit #15](https://github.com/Hayzee28/Weather/issues/15) · [Audited revision](https://github.com/Hayzee28/Weather/commit/8f595c015bc20ef67429dbdb76d346f321fd856ea5e07a8e50999a238776e550)

Handle mobile lifecycle failures and show source information. Use the linked issues to record progress. The checkpoints below describe the planned work.

## D1 · Keep a session-only city through Android activity recreation

[#28](https://github.com/Hayzee28/Weather/issues/28) · **Mobile verification**

Rebuilding the controller switched the session from unsaved Montréal to saved Ottawa. The audit simulated controller recreation. A real rotation has yet to be verified.

**CP1** · Save Ottawa, then choose Montréal in another language without saving. Recreate the Android activity and rotate an emulator. Record the visible city, language, process identity, file and request count for each case.

**CP2** · Preserve the active choice and language across configuration changes within the process. Ensure an asynchronous disk restore cannot replace that choice. Keep session-only selections out of durable storage.

**CP3** · Rotate during a refresh and after Clear. Exercise a stale callback, then terminate and relaunch the process. A cold launch should recover only the saved choice, or the picker after a successful clear.

**CP4** · Add an Android recreation regression test. Report rotation, true cold start, file writes and automatic requests separately. Keep physical-device acceptance in [#7](https://github.com/Hayzee28/Weather/issues/7) open until it is performed.

**Coordination** · Can start with emulator evidence. Coordinate controller lifetime and restore behaviour with [#23](https://github.com/Hayzee28/Weather/issues/23). Avoid duplicating persistence logic in the launcher.

**Relevant files** · [MainActivity.kt](../../androidApp/src/main/kotlin/weather/MainActivity.kt) · [WeatherApp.kt](../../shared/src/mobileMain/kotlin/weather/WeatherApp.kt) · [WeatherScreen.kt](../../shared/src/mobileMain/kotlin/weather/WeatherScreen.kt) · [WeatherController.kt](../../shared/src/commonMain/kotlin/weather/WeatherController.kt)

## D2 · Retry Apple private-directory setup after a transient failure

[#29](https://github.com/Hayzee28/Weather/issues/29) · **Mobile recovery**

The Apple launcher computes a nullable storage directory once. If directory creation or backup exclusion fails, the current Retry action keeps using the same unavailable path for the rest of the launch.

**CP1** · Inject a first-call failure during directory creation and separately during backup exclusion. Keep the process alive, let the next attempt succeed and count setup calls when the user taps Retry.

**CP2** · Allow explicit retry to resolve the private Application Support directory again. Require successful backup exclusion before any read or write. Keep the user’s current session while storage is unavailable.

**CP3** · Test persistent failure, recovery of an existing record, repeated retries and a failed clear. Never fall back to a public, temporary or backed-up location or overwrite an unknown record.

**CP4** · Run mobile file tests and exercise the Apple launcher on a simulator. Verify the backup exclusion flag, recovered report, offline reopen and erase. State which errors were injected and which device paths were exercised.

**Coordination** · Can start in the Apple launcher. Reuse [#27](https://github.com/Hayzee28/Weather/issues/27) for write protection and [#23](https://github.com/Hayzee28/Weather/issues/23) for retry reconciliation. Keep the Android directory path working.

**Relevant files** · [Main.swift](../../apple/Main.swift) · [Main.kt](../../shared/src/iosMain/kotlin/weather/Main.kt) · [LocalControls.kt](../../shared/src/mobileMain/kotlin/weather/LocalControls.kt) · [PrivateWeatherFile.kt](../../shared/src/mobileMain/kotlin/weather/PrivateWeatherFile.kt) · [PrivateWeatherFileTest.kt](../../shared/src/mobileTest/kotlin/weather/PrivateWeatherFileTest.kt)

## D3 · Display the provider’s warning risk level in English and French

[#30](https://github.com/Hayzee28/Weather/issues/30) · **Warning presentation**

The audit snapshot included 64 non-ended bulletins with a yellow risk field. The current model drops the supplied level, so users cannot read it on the warning card.

**CP1** · Create English and French alert fixtures with the supplied `risk_colour_en` and `risk_colour_fr` fields, plus absent and unknown values. Demonstrate where the value is currently lost.

**CP2** · Carry the supplied level through parsing and display it as localized, accessible text. Preserve authority, affected area, original headline and bulletin, publication time and expiry.

**CP3** · Check multiple simultaneous warnings, different risk levels, ended or cancelled events and unknown fields. Avoid inferring a level or relying on colour alone. A missing level must never hide an otherwise valid warning.

**CP4** · Run common parser tests and check both languages at large text sizes on Android and Apple. Record the visible text and accessibility reading order and confirm warning data stays out of saved files.

**Coordination** · Prepare fixtures alongside [#16](https://github.com/Hayzee28/Weather/issues/16) and [#17](https://github.com/Hayzee28/Weather/issues/17). Reconcile warning model changes with those issues before merging. Coordinate card layout tests with E3 ([#34](https://github.com/Hayzee28/Weather/issues/34)).

**Relevant files** · [Weather.kt](../../shared/src/commonMain/kotlin/weather/Weather.kt) · [EcccWarnings.kt](../../shared/src/commonMain/kotlin/weather/EcccWarnings.kt) · [Labels.kt](../../shared/src/mobileMain/kotlin/weather/Labels.kt) · [WeatherScreen.kt](../../shared/src/mobileMain/kotlin/weather/WeatherScreen.kt) · [EcccWarningsTest.kt](../../shared/src/commonTest/kotlin/weather/EcccWarningsTest.kt)

## D4 · Make the ECCC source and licence accessible on live and saved forecasts

[#31](https://github.com/Hayzee28/Weather/issues/31) · **Before distribution**

The app stores `Credit.licenceUrl` and shows the originator, but the reader does not expose the licence address. Review the [provider’s attribution guidance](https://eccc-msc.github.io/open-data/en/licence/#1-using-information-under-this-licence) before distribution.

**CP1** · Trace the source and licence from a saved ECCC sample to the live and offline conditions panels. Record what is missing and compare the proposed attribution with the provider guidance.

**CP2** · Present the originator and a usable licence reference in English and French. Keep the address readable offline. Opening an external page must require an explicit user action.

**CP3** · Cover missing observations, long text, invalid or unexpected stored URLs and unsupported link handling. Retain visible attribution without opening an untrusted destination or sending forecast details.

**CP4** · Check both languages on Android and Apple with fresh and cached forecasts. Confirm rendering triggers no network request. Document the attribution decision, source reviewed and any remaining distribution questions.

**Coordination** · Independent of the warning model. Coordinate shared screen edits with D3 ([#30](https://github.com/Hayzee28/Weather/issues/30)) and the display scenarios in E3 ([#34](https://github.com/Hayzee28/Weather/issues/34)).

**Relevant files** · [Weather.kt](../../shared/src/commonMain/kotlin/weather/Weather.kt) · [EcccForecast.kt](../../shared/src/commonMain/kotlin/weather/EcccForecast.kt) · [WeatherScreen.kt](../../shared/src/mobileMain/kotlin/weather/WeatherScreen.kt) · [Labels.kt](../../shared/src/mobileMain/kotlin/weather/Labels.kt) · [docs/reader.md](../../docs/reader.md)
