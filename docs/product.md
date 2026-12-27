# Product brief and build sequence

[Project index](../README.md) · [Privacy evidence](data-sovereignty.md) · [Release engineering](engineering.md) · [Business case](economics.md)

**Proposed first use.** Someone in Canada wants to know whether it will freeze tonight. They choose a municipality without giving the browser their position. A forecast, source, issue time and any official warnings appear. They can see what their browser requested and erase the saved choice. No account, advertising or payment step.

The user controls which forecast region to request. This project calls that goal *data sovereignty*. A Canadian data source alone cannot deliver it. The request itself still exposes a network address and a forecast region to the host. The design avoids building a movement history from GPS fixes.

## Why build another client?

The December 2026 investigation began with a weather service's privacy and cookie disclosures. A Chrome tutorial, [Build extensions with coding agents](https://developer.chrome.com/docs/extensions/ai/build-with-ai), used weather as an example. That suggested a practical demonstration. Publish a weather tool alongside the investigation so a reader can try the same task, see what leaves the device and inspect the code.

| Alternative | Useful baseline | What to test in Weather |
|---|---|---|
| The Weather Network / MétéoMédia | Established bilingual services, local forecasts and commercial products | Accomplish the core weather task without ad IDs, GPS prompts, advertising scripts or an account |
| WeatherCAN | Free official mobile app with alerts, radar, lightning and manual selection. See [ECCC](https://www.canada.ca/en/environment-climate-change/services/weather-general-tools-resources/weathercan.html). | Make manual use the default and only location mode. Explain every destination and avoid creating a client identifier. |
| Canadian Weather browser extension | Already offers local weather, alerts, bilingual UI and themes | Compete on inspectable requests, freshness, accessibility, user-defined weather thresholds and a mobile route |
| Weather website or preinstalled widget | Very low friction | Test time to first usable forecast, time to revisit a saved place and readability on a phone |

### Independent extension benchmark

- [Chrome Web Store](https://chromewebstore.google.com/detail/canadian-weather/kmofojnmgmpibegoaghdcfkklhkpfaec) lists Canadian Weather by `jessica_morin`, version 1.7, 258 KiB, updated 2 July 2025. It offers Environment Canada forecasts and warnings, English/French and light/dark themes. The publisher declares no collection or use of user data. A declaration is only one form of evidence.
- Snapshot on 20 December 2026: **119 Chrome users, 5/5 from two ratings**. Earlier indexed snapshots ranged from 100 to 128. [PluginStats](https://www.pluginstats.com/plugins/chrome/canadian-weather) recorded 116 on 3 November. These figures are small samples with different dates. Do not infer retention, revenue, active GPS users or a growth curve.
- [ExtOps](https://extops.dev/extensions/kmofojnmgmpibegoaghdcfkklhkpfaec) records publication on 29 August 2024, storage permission and two hosts, `hpfx.collab.science.gc.ca` and `dd.meteo.gc.ca`. The same Chrome publisher had already shipped another extension in July 2024. No evidence here determines the author's development time or AI usage. The earlier guesses about authorship have no evidentiary value.
- The [matching Firefox listing](https://addons.mozilla.org/en-CA/firefox/addon/canadian-weather/) by `jessak` showed 29 users, the same two hosts, version 1.7 and Mozilla Public License 2.0. Similar metadata and matching release dates do not establish identical code or Chrome licensing. No canonical public source repository for the Chrome listing was confirmed. Build independently from public requirements, with original code, name and interface.
- **Prior art matters.** Shipping another clean weather popup does not justify a uniqueness claim. Demonstrate a concrete improvement side by side. Recheck store versions, features, permissions and language support first.

## Phase 1 implementation

[Canadian search](eccc.md#offline-catalogue-and-batch-d) handles English and French names, accents and duplicate place names on-device. Results identify the province or territory. Unavailable entries carry a reason and cannot silently select a nearby forecast. [Coverage](coverage.md) is dated. The [mobile reader](reader.md) checks the selected forecast and warnings independently. A failed warning check leaves the forecast usable. The screen defaults to session-only use. **Save this area** remembers one site and language. **Clear all local data** removes the selection, report and request details. See [offline use and limitations](local-data.md).

Try the [Android debug build and acceptance checklist](acceptance.md). The iPhone and iPad demonstrations use the iOS simulator. The same saved forecasts and warning cases exercise each mobile screen. A physical Android run remains a separate requirement before Phase 1 sign-off.

## Smallest useful implementation

1. Bundle a searchable, bilingual list of supported forecast areas, with province or territory and stable provider code. Search locally. Never send keystrokes, a street address, a postal code or device coordinates. Offer a session-only choice and an explicit save option.
2. Query the chosen forecast area directly using a small adapter. Keep input validation, parsing, time-zone conversion, caching, attribution and error handling shared between the extension and any later web client.
3. Show current conditions, observations and forecast issue times, daily highs/lows, precipitation, wind, units and a seven-day outlook where available. Clearly distinguish missing readings from zero. Provide keyboard navigation, readable contrast, light/dark themes and English/French text.
4. Render official warnings prominently with the issuing authority, applicable area, issue and expiry times when available, original content and a source link. Display an explicit unavailable state if a warning feed fails. An unavailable feed cannot support an all-clear message. No promise of emergency delivery. Continue using official public warning channels.
5. Display local request history for the current session only if needed to explain the last refresh. Prefer a single last-request view over any log. Show the approved host, city code, fields sent, time of last success and source. Keep the panel on-device, with no analytics callback.
6. Allow refresh on demand. Cache only the latest successful forecast for each saved area. Distinguish a stale forecast from a fresh response after a timeout. Remove expired alerts from the active view. Provide locally generated settings export and one-step deletion of settings and caches. Explain that server-side logs are outside the client's control.

### Data sources and rights

Start with Ottawa and a French-language case. Evaluate [MSC GeoMet City Page Weather](https://api.weather.gc.ca/collections/citypageweather-realtime), which lists conditions, forecasts, warnings and normals for selected cities and is marked **experimental**. Follow its catalogue links to the file-based feeds. Verify available cities, field names, alert coverage, translations, redirects, caching guidance, update cadence and web cross-origin behaviour. Treat changes to the feed as a maintenance cost. Stop and revisit the architecture before adding a proxy that would see every user's requests.

The [ECCC data licence](https://eccc-msc.github.io/open-data/en/licence/) allows commercial reuse subject to its terms. Attribute each originator as specified, link the licence where possible, preserve the content and intent of alerts, and avoid government logos or suggestions of endorsement. If no specific credit applies, use the licence's fallback wording:

> Contains information licenced under the Data Server End-use Licence of Environment and Climate Change Canada.

Keep project code licensing separate from data rights, artwork, third-party packages and store policies. Check the chosen feed's actual notices at release.

## Build in measurable steps

All milestones below are open. The 30-minute idea is a test of the creator's attention budget. It does not promise a publishable extension in half an hour.

| Step | Deliverable | Evidence to proceed |
|---|---|---|
| 0 · Feasibility | One real municipality from the official feed, inspected against the official page | Record schema, timestamps, destination, attribution, browser compatibility and representative fixtures |
| 1 · Local demonstration | Unpacked Chrome extension with manual city, refresh, clear controls and last request | Load from a clean profile. Verify no GPS or account interaction, no unapproved host and no request before selection |
| 2 · Functional parity | Bilingual UI, light/dark themes, alerts, cache, missing data and saved-city handling | Side-by-side checklist, offline, invalid-response, expiry, daylight saving and localization tests |
| 3 · Public proof | Source, permission list, privacy notice, reproducible instructions, test results, package digest and limitations | Independently repeat one weather check and reconcile every observed request with documentation |
| 4 · Distribution | Store materials and mobile-friendly demo using shared code, if practical | Review disclosures, installation steps, mobile requests and evidence links before announcing availability |
| 5 · Demand test | A garden or contractor planning experiment | Seek voluntary reports of repeat use or a specific paid need before building subscriptions |

Keep Firefox packaging and a progressive web app as separate compatibility checks. A website adds a host that sees page requests. Disclose it, avoid third-party fonts and scripts, and verify that browser storage and caching uphold the same commitments. Native apps, radar, continuous background polling, payments and guaranteed notification delivery are outside the first demonstration.

## Where a small team could win

- **Gardeners.** A local frost threshold for tonight, planting windows, growing degree days, freeze/thaw and historical comparisons. Label estimates clearly. A regional forecast cannot resolve conditions in a particular yard.
- **Outdoor work.** Compare snow accumulation, rain and wind against user-defined thresholds. Test a simple printable work-window report with snow removal, roofing or landscaping operators before investing in business dashboards.
- **Many sites.** Save several forecast regions locally. Explain that requesting them together can reveal a pattern to the provider. Never attach customer names, addresses or account identifiers to forecast queries.
- **Public verification.** Let users compare an expected request with a real one and see permission changes between releases. That evidence is the differentiator even if the project earns nothing.

[Launch plan and public claims](launch.md) · [Scenarios and stopping rules](economics.md)
