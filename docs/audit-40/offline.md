# Offline use and privacy

[Weather UI audit #40](https://github.com/Hayzee28/Weather/issues/40) · [Project index](../../README.md) · [Audited source](https://github.com/Hayzee28/Weather/tree/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e)

Make the difference between a temporary view, a saved area and a saved report explicit.

These 4 plans record the audit findings. Use the linked issues to track implementation. Commit each checkpoint separately with its evidence. Keep unverified work open.

## D1 · Distinguish a saved area from a report that is ready offline

[#55](https://github.com/Hayzee28/Weather/issues/55) · **High priority** · Offline use and privacy

“Saved on this device” refers to a site and language. The file can hold no report or a different receipt from the one on screen. When a delayed read recovers that same selection, the live report correctly wins on screen, but the save control can disappear while the disk still holds older weather.

**How to see it**

Save a location before getting weather. On the next launch simulate a read error, manually select the same area and get a report. Retry the local read. Compare what is shown with what a cold offline launch can recover.

### Checkpointed blueprint

- [ ] **CP1** · Reproduce area-only, matching-report, different-receipt and failed-write states. Include the read-retry test from [#23](https://github.com/Hayzee28/Weather/issues/23) and a saved city different from the one being viewed.
- [ ] **CP2** · Show the saved city and language close to the selection. State whether this report is available offline, only the area is saved, an earlier report remains, or storage is unknown. Derive that status from the confirmed stored record.
- [ ] **CP3** · Offer explicit saving of the current report when it differs. Before replacement identify what will be replaced, including a language-only change or loss of an older offline report. Keep one private slot and the existing read-error protection.
- [ ] **CP4** · Check delayed read, write and failure, then force-stop and reopen offline for every advertised state. Verify that saving a city sends no request, recovery alone does not write data and a different active selection stays intact.

**Source at audit**

[LocalControls.kt L20-42](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/LocalControls.kt#L20-L42) · [WeatherController.kt L48-70](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/WeatherController.kt#L48-L70) · [LocalWeather.kt L51-90](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/LocalWeather.kt#L51-L90) · [RecoveryTest.kt L109-130](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonTest/kotlin/weather/RecoveryTest.kt#L109-L130) · [docs/local-data.md](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/docs/local-data.md)

---

## D2 · Show when Clear is working, complete or needs another try

[#56](https://github.com/Hayzee28/Weather/issues/56) · **High priority** · Offline use and privacy

Clear resets the visible screen and language before file deletion finishes. The controller silently ignores selections while it is clearing. The picker can therefore look ready while a tap has no effect. A failed erase can also report the problem in a different language.

**How to see it**

Start from a French saved area. Delay file deletion and tap Clear once. Try choosing a new area while waiting, then simulate a failed erase with the saved file still present.

### Checkpointed blueprint

- [ ] **CP1** · Exercise slow, successful and failed deletes using the existing delayed-write fixture. Record the view, stored file, ability to select and language at each step.
- [ ] **CP2** · Keep one-step removal, clearly separated from ordinary actions. Explain its scope before activation. Invalidate old replies immediately and expose a brief working state so the user cannot hit a silently ignored control.
- [ ] **CP3** · Show completion after removal is confirmed. On failure explain what may remain in the initiating language and expose a clear retry. Keep the documented reset of private preferences and prevent overwriting an unknown saved record.
- [ ] **CP4** · Test repeated taps, rotation while clearing, a delayed save, a late network reply, failure then retry and a cold restart. Verify the final selection, search, saved and temporary files and request details are empty on success.

**Source at audit**

[WeatherScreen.kt L101-107](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L101-L107) · [WeatherController.kt L72-101](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/WeatherController.kt#L72-L101) · [LocalControls.kt L43-59](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/LocalControls.kt#L43-L59) · [LocalWeather.kt L66-77](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/LocalWeather.kt#L66-L77) · [EraseTest.kt L41-105](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonTest/kotlin/weather/EraseTest.kt#L41-L105)

---

## D3 · Explain what the last weather request sent in plain language

[#57](https://github.com/Hayzee28/Weather/issues/57) · **Medium priority** · Offline use and privacy

One manual refresh starts separate forecast and warning calls. The inspector intentionally retains only the most recent attempt. Its raw URL can show a public forecast point with no city name. After a switch, the request can belong to a different city from the one on screen.

**How to see it**

Request Montréal, switch to Ottawa without refreshing and open Show last request. Compare the displayed ID and coordinates with the city and language of the original attempt.

### Checkpointed blueprint

- [ ] **CP1** · Capture the existing single request record for each purpose, a failed attempt and a change of city. Confirm that the panel describes the actual latest attempt rather than assuming which call ran last.
- [ ] **CP2** · Explain beside the weather action that ECCC sees the network address and requested region. Describe the two checks. Identify any point as the selected public forecast location, and the language as the local display choice.
- [ ] **CP3** · Show the actual requested place, province, purpose, destination host and labelled time first. Keep exact URL, site code, language and UTC time selectable in details. Clearly identify an earlier area without collecting a history.
- [ ] **CP4** · Verify English and French, narrow screens, long URLs, switching areas, failed attempts, Clear and restart. Opening the panel must make no request. Confirm the saved file and public test logs contain no request details.

**Source at audit**

[LocalControls.kt L43-58](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/LocalControls.kt#L43-L58) · [WeatherController.kt L79-86](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/WeatherController.kt#L79-L86) · [EcccReader.kt L31-44](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/EcccReader.kt#L31-L44) · [EraseTest.kt L19-40](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonTest/kotlin/weather/EraseTest.kt#L19-L40) · [docs/local-data.md](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/docs/local-data.md)

---

## D4 · Show a useful starting screen while saved weather is opening

[#58](https://github.com/Hayzee28/Weather/issues/58) · **Medium priority** · Offline use and privacy

The production launcher renders the weather screen only after local restore finishes. A slow read leaves an interval with no app content. The display build replaces the normal launcher, so its prepared cases do not exercise that wait.

**How to see it**

Delay the private-file read on a cold launch. Try an empty file slot, a valid saved forecast, a damaged record and an unreadable file. Compare the first visible content with the final state.

### Checkpointed blueprint

- [ ] **CP1** · Drive the production startup path with a controllable local read. Confirm a slow restore has no visible app content and measure transitions without prescribing a fixed wait.
- [ ] **CP2** · Render a simple, accessible starting surface while local state is pending. Use the system theme. Keep quick launches quick and avoid showing an empty picker or a city before the read resolves.
- [ ] **CP3** · Hand off once to the correct picker, saved forecast or recovery controls. Preserve existing language recovery and retry protections. Never start a weather request or change a file to produce the loading view.
- [ ] **CP4** · Verify cold launch offline, rotation during a read, fast success, delayed error and successful retry on Android and Apple test hosts. Check that focus arrives at the usable screen and there is no duplicate restore or network request.

**Source at audit**

[WeatherApp.kt L5-21](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherApp.kt#L5-L21) · [LocalWeather.kt L36-49](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/LocalWeather.kt#L36-L49) · [PrivateWeatherFile.kt L12-19](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/PrivateWeatherFile.kt#L12-L19) · [shared/build.gradle.kts L70-92](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/build.gradle.kts#L70-L92) · [CheckApp.kt L154-180](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/displayCheck/kotlin/weather/CheckApp.kt#L154-L180)
