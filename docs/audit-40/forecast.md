# Forecast and refresh

[Weather UI audit #40](https://github.com/Hayzee28/Weather/issues/40) · [Project index](../../README.md) · [Audited source](https://github.com/Hayzee28/Weather/tree/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e)

Keep the essentials together. Detailed timestamps, source information and the rest of the outlook stay within reach.

These 4 plans record the audit findings. Use the linked issues to track implementation. Commit each checkpoint separately with its evidence. Keep unverified work open.

## C1 · Show how old the temperature actually is

[#51](https://github.com/Hayzee28/Weather/issues/51) · **High priority** · Forecast and refresh

The temperature card always says “Current conditions” when a report exists. Receipt age is separate and the observation can be much older, missing a time or dated in the future. A cached report can outlive all of its local forecast periods.

**How to see it**

Use the Montréal sample observed on 27 December at 10:00 local time. Save it and advance the clock eight days. The card can still call 2 °C current even though the local forecast has no periods for that date.

### Checkpointed blueprint

- [ ] **CP1** · Replay a same-day observation, an old cache, a new download of old observations, an unknown observation time, a future time and a device clock correction. Keep the four time sources distinct.
- [ ] **CP2** · Place the observation’s local date and age beside the value with honest labels such as “Last observed”. Mark unknown age or missing readings explicitly. Keep negative values and 0 °C distinct from missing data.
- [ ] **CP3** · Show cached or retained status beside the reading after a failed refresh. Recompute age as time advances and on return to the app. Retain useful saved data and the existing forecast acceptance rules.
- [ ] **CP4** · Run the English and French examples across midnight, half-hour offsets and a cold offline restart. Check the observation, issue, successful download and attempt independently. Update the Android scripts that currently require “Current conditions”.

**Source at audit**

[WeatherScreen.kt L73-99](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L73-L99) · [WeatherScreen.kt L254-272](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L254-L272) · [LocalWeather.kt L98-107](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/LocalWeather.kt#L98-L107) · [LocalForecast.kt L33-60](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/LocalForecast.kt#L33-L60) · [RecoveryTest.kt L147-165](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonTest/kotlin/weather/RecoveryTest.kt#L147-L165) · [androidApp/live-check.py L155-189](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/androidApp/live-check.py#L155-L189)

---

## C2 · Put today, tonight and Refresh within easy reach

[#52](https://github.com/Hayzee28/Weather/issues/52) · **High priority** · Forecast and refresh

The main forecast is below a large conditions card, full licence address, buttons, multiple timestamps and sometimes long official text. A person checking whether it will freeze tonight has to pass all of that first.

**How to see it**

Use the Ottawa sample at phone width, then the French Montréal sample with a bulletin and enlarged text. Count scrolls to Refresh and to the first usable period. Repeat with no temperature.

### Checkpointed blueprint

- [ ] **CP1** · Record the order of the city, warning status, reading, action, local periods, attribution and technical details. Include a report beginning with tonight and a pre-request selection.
- [ ] **CP2** · Group city, change-area action, warning summary, observation, freshness and the primary weather action near the top. Put the first usable local periods immediately after the summary. Keep their full wording and provider order.
- [ ] **CP3** · Keep a visible ECCC credit and an obvious licence control. Group exact issue, download and attempt times and the selectable approved URL in accessible details. Make them available offline without opening a browser. Preserve [#31](https://github.com/Hayzee28/Weather/issues/31) and its link failure fallback.
- [ ] **CP4** · Compare the same screens before and after in both languages. Show that Refresh and tonight take no more effort to reach, that the long alert and full details remain reachable, and that opening local details produces no weather request. Adapt receipt and attribution checks to their new positions.

**Source at audit**

[WeatherScreen.kt L64-131](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L64-L131) · [WeatherScreen.kt L253-291](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L253-L291) · [LocalControls.kt L62-72](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/LocalControls.kt#L62-L72) · [EcccForecast.kt L11-15](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/EcccForecast.kt#L11-L15) · [androidApp/live-check.py L128-152](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/androidApp/live-check.py#L128-L152)

---

## C3 · Make refresh progress and retry actions unambiguous

[#53](https://github.com/Hayzee28/Weather/issues/53) · **High priority** · Forecast and refresh

Forecast and warning requests finish independently, but one loading flag drives both messages. A failed warning lookup can still read “Checking alerts…” while the forecast is pending. A failed weather request and a failed local read or save can each offer an identical “Try again” button.

**How to see it**

Delay the forecast, fail the warning request first and watch the status until the forecast completes. Then combine a forecast timeout with a failed saved-area read. Compare the two retry buttons and what each sends.

### Checkpointed blueprint

- [ ] **CP1** · Use controlled replies in both completion orders. Capture pending, failed and successful states for each operation. Include an earlier active warning and both local and network errors.
- [ ] **CP2** · Expose the progress of each request so a completed failure stops saying “checking”. Keep a usable forecast or still-current prior warning visible. Withhold a negative warning statement until the existing verification rules allow it.
- [ ] **CP3** · Give each retry an explicit bilingual name and nearby explanation, such as “Retry weather”, “Retry reading saved area” or “Retry saving”. Preserve a single manual weather action and block duplicate launches while it runs.
- [ ] **CP4** · Tap each recovery action with concurrent failures. Verify local retries send no network traffic, one weather retry starts one forecast and one warning attempt, and an older completion cannot change the new area. Update selectors and spoken names.

**Source at audit**

[WeatherScreen.kt L75-99](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L75-L99) · [WeatherScreen.kt L320-325](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L320-L325) · [LocalControls.kt L23-41](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/LocalControls.kt#L23-L41) · [WeatherController.kt L137-199](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/WeatherController.kt#L137-L199) · [RefreshTest.kt L64-83](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonTest/kotlin/weather/RefreshTest.kt#L64-L83)

---

## C4 · Let people expand the remaining forecast already on the device

[#54](https://github.com/Hayzee28/Weather/issues/54) · **Low priority** · Forecast and refresh

The reader retains the full ordered list, while the screen shows only the current local date. All 14 saved city JSON examples in this snapshot include 13 periods. A short expandable outlook can reuse that data. This is an optional extension beyond [#1](https://github.com/Hayzee28/Weather/issues/1).

**How to see it**

Open the Ottawa sample on its issue date. Compare the displayed Today and Tonight with Monday and the later periods in the same response. Repeat with Montréal in French.

### Checkpointed blueprint

- [ ] **CP1** · Inventory the available labels in both languages. Test a tonight-first report, a short outlook, an old cache and a repeated weekday. Use the available periods without assuming a fixed count.
- [ ] **CP2** · Keep today and tonight in their present role. Expose later unexpired periods in source order using the selected place’s local date. Leave ambiguous dates unpromised and avoid guessing temperatures from prose.
- [ ] **CP3** · Add one expandable later-outlook section with the original text and issue time. Hide the action when no later period can be assigned reliably. Support offline reading with no additional fetch or storage slot.
- [ ] **CP4** · Verify rollover, expiry, screen-reader expansion, large text and switching areas. Ensure a future period cannot satisfy the current-day acceptance check or appear twice. Keep request counts unchanged.

**Source at audit**

[EcccForecast.kt L64-71](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/EcccForecast.kt#L64-L71) · [LocalForecast.kt L33-60](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/LocalForecast.kt#L33-L60) · [WeatherScreen.kt L113-132](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L113-L132) · [LocalForecastTest.kt L15-50](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonTest/kotlin/weather/LocalForecastTest.kt#L15-L50) · [on-118.json](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/data/eccc/samples/on-118.json) · [qc-147.json](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/data/eccc/samples/qc-147.json)
