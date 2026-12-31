# Selected-area reader

[Batch C](https://github.com/Hayzee28/Weather/issues/4) · [Source evidence](eccc.md) · [Build and test commands](foundation.md#run-the-checks)

The mobile reader and shared tests are ready for the [screen](https://github.com/Hayzee28/Weather/issues/5) and [local data](https://github.com/Hayzee28/Weather/issues/6) work. The screen can [restore a saved area](local-data.md) without contacting ECCC. The reader runs only when called.

## Connect the two operations

```kotlin
val reader = mobileWeatherReader(onRequest = { details -> /* keep the latest attempt in memory */ })
val forecast: FetchForecast = reader.fetchForecast
val warnings: FetchWarnings = reader.fetchWarnings
```

1. Build a `Selection` from a selectable catalogue ID and language. Search stays local. After a user requests weather, call each operation independently with that selection. A failed warning request leaves the forecast usable. Cancellation propagates to the caller.
2. Before accepting either result, check that the selection and request are still current. Reset, language changes, a new request or switching places can invalidate an earlier response. This also applies to failures.
3. On success, stamp a `Download` with the time of receipt. The forecast keeps the original observation time, issue time and ordered period labels and text. It may start with tonight. Missing conditions stay absent. A failed forecast returns a `WeatherRequestException` with an offline, timeout, provider or invalid-response error. Keep any previous valid download for the same selection and its original time.
4. Use `WarningStatus.currentAt(now())` when displaying, resuming and reaching a bulletin expiry or check deadline. Show every active notice with authority, area, headline, original text, publication and expiry in the selected place's time zone. Distinguish unavailable, outdated and none reported at a specific check time. Never persist a warning result or pair a cached forecast with a none-reported claim.
5. Each actual attempt reports its URL, selection, time and purpose through `onRequest`. Keep only the latest details locally and clear them on reset. Both languages come in one response. The service sees network information and the forecast item or public forecast point. Search terms, device coordinates and saved preferences stay on the device.

## Verification rules

Android uses Ktor with OkHttp and Apple uses Ktor with Darwin. Both use HTTPS to `api.weather.gc.ca` with a 15-second request timeout, no redirects and no local HTTP cache. The Android app requires internet permission. Neither adapter requests device location. The warning request asks for revalidation and rejects an HTTP Age value other than zero.

A forecast must match its catalogue item ID in both locations, selected name and exact public point. The [13-region comparisons](../data/eccc/samples/cases.tsv) exercise the same original responses on every target. Sample files enter test builds only.

A warning check requires a complete GeoMet response for the chosen point. The self link must match, both counts must equal the number of features and the result must fit in one page. A bounding box only selects candidates. The reader checks actual polygons, holes, boundaries and jurisdiction. It uses the event and affected-area IDs together so that a cancellation in one area cannot suppress another area's warning. A coastal alert can have a different area code from the public forecast.

The app treats a check as outdated after **10 minutes** from the service timestamp. A timestamp more than **one minute** ahead of the device clock is unusable. These are local limits for manual checks. The issuing authority's publication and expiration timestamps govern each bulletin. An expired result alone cannot establish absence. Incomplete, ambiguous or unrecognized responses are unavailable. There is no background delivery.

## Repeat the display check with Batch D

Use the original [ECCC](https://eccc-msc.github.io/open-data/en/licence/) responses from 27 December 2026 with a controlled clock. The saved replies include their exact GeoMet queries. The shared tests compare both positive examples with the event linked by the respective city forecast.

| Site | Clock in UTC | Expected result |
| --- | --- | --- |
| [Montréal](../data/eccc/samples/montreal-alerts.json) · s0000635 · FR | 15:37:50 | French special statement for Montréal Island, issued 07:50:25.764, expires 23:50:25.764 |
| [Vancouver](../data/eccc/samples/vancouver-alerts.json) · s0000141 · EN | 16:12:12 | Coastal flooding warning for the named coastline, even though the public forecast zone differs |
| [Ottawa](../data/eccc/samples/ottawa-alerts.json) · s0000430 · EN | 16:12:12 | Verified zero of zero, then outdated ten minutes later |

Also force a warning timeout while the Montréal forecast succeeds. Confirm the forecast stays visible alongside an unavailable warning status. Verify these states in both mobile views before checking off CP12.

## Forecast acceptance

A new receipt needs at least one period for the selected site's current date in the chosen language. A report starting with tonight can qualify. As a local freshness policy, accept issue times less than 24 hours old and at most one hour ahead of receipt. This allows the [early scheduled releases](../data/eccc/samples/early-issues.tsv) and ordinary changes to earlier issue times. A failed attempt preserves the last valid receipt. An offline report can age past this window because the check uses the original download time.

## Later days

Use **Show later days** below the local forecast to read the remaining periods from the same issue, including offline. The expanded section shows the original local issue time. **Hide later days** collapses the list. Changing places starts with the list closed. Expanding the outlook makes no request and changes no saved data.

The issue date and current date use the selected place’s clock. Relative names such as Tonight belong to the issue date. Later weekday and night labels keep their original wording and order. At local midnight, matching entries move into the current section and past days disappear. The reader skips unknown, duplicate or out-of-order entries and leaves a repeated issue weekday unassigned. Once the issue week has elapsed, the same names cannot return. A future period alone cannot qualify a new download.

## Local clocks

The December 2026 reference is Java tzdb 2026f cross-checked with the dated ECCC zone evidence in the [catalogue record](eccc.md). The shared conversion checks for obsolete winter offsets in Vancouver, Edmonton, Yellowknife and Winnipeg. It applies the spring 2026 change only to affected runtimes. When updating the zone data, run the three-season test across all targets and recheck the midnight periods before retiring a fallback.

## Source and licence

Reviewed the ECCC attribution guidance in [English](https://eccc-msc.github.io/open-data/en/licence/) and [French](https://eccc-msc.github.io/open-data/fr/licence/) on 27 December 2026. The [forecast screen](forecast-layout.md) names the originator under the local periods. Open **Forecast details and licence** to read and copy the approved address offline. Only the separate licence button opens the localized page, without area or request parameters. Review any new third-party source credit before distribution.
