# ECCC source checks · 27 December 2026

Data Source: Environment and Climate Change Canada. Contains information licenced under the [Data Server End-use Licence of Environment and Climate Change Canada](https://eccc-msc.github.io/open-data/en/licence/). Credit other originators where indicated, link the licence, preserve the content and intent of alerts and avoid claims of endorsement. The samples below are historical test data. No icons are bundled.

## What a place identifies

Use the site code as the stable key. The [English](https://dd.weather.gc.ca/today/citypage_weather/docs/site_list_en.csv) and [French](https://dd.weather.gc.ca/today/citypage_weather/docs/site_list_fr.csv) CSVs (last modified 2 Dec) and [XML](https://dd.weather.gc.ca/today/citypage_weather/xml/siteList.xml) (9 Dec) agreed on 847 codes, both names and source jurisdiction. The CSVs also agreed on coordinates after converting French west O to W. A site is a forecast location. Its point can differ from its observation station and carries no boundary.

The [documented GeoJSON](https://collaboration.cmc.ec.gc.ca/cmc/cmos/public_doc/msc-data/citypage-weather/site_list_en.geojson) (26 Jun 2019) had 844 entries. Only 823 codes overlapped. Its 21 extra names correspond to [GeoMet](https://api.weather.gc.ca/collections/citypageweather-realtime/items?limit=1000&f=json) reports last updated 9 Dec. Do not resurrect them. The collection returned 844 of 844 at 15:37:50 UTC. Of the 823 updated 27 Dec, four contained no daily periods or issue time (Alert, Ennadai, Eureka and Ekati). Among the other 819, 29 had empty conditions and one more lacked a temperature. 434 supplied a temperature without condition text.

For each match require the right jurisdiction, both names, point, a unique item ID, recent report and dated bilingual periods. The one coordinate exception has direct evidence. The index gives s0000220 at 48.95 N. [Its dated XML](../data/eccc/samples/20261227T150145.939Z_MSC_CitypageWeather_s0000220_en.xml) explicitly identifies Marble Mountain Ski Area, NL at 48.94 N, 57.83 W. The public page and nl-26 agree with that XML. Never relax coordinate precision across the catalogue.

The 15 UTC [Datamart](https://dd.weather.gc.ca/today/citypage_weather/) filenames covered every index code in both languages across 13 jurisdictions and HEF. [Direct XML checks](../data/eccc/samples/datamart.tsv) include all 24 additions, the coordinate exception and Montréal. The 13 new community products had 13 periods each. The 11 seasonal BC highway products had three each. HEF is a product folder, with BC and points in the individual reports. Both groups lacked verified current GeoMet items. They remain searchable with the direct reader unavailable. An XML forecast exists even where this reader has no route.

## Reader handoff

- Request only the chosen item, e.g. [qc-147](https://api.weather.gc.ca/collections/citypageweather-realtime/items/qc-147?f=json). The [experimental City Page Weather collection](https://eccc-msc.github.io/open-data/en/msc-data/citypage-weather/readme_citypageweather/) uses identifiers such as qc-147 and qc-b7. Check both id and properties.identifier. Keep site code s0000635 separately. Both languages arrive together. Read en or fr from the returned fields, including period labels and original wording.
- Temperatures use C, wind speeds km/h, pressure kPa and humidity %. Use each field's units. Preserve zero and missing values separately. UTC fields are currentConditions.timestamp (observation), forecastGroup.timestamp (issue) and lastUpdated (item). The collection timeStamp describes the query. Device attempt and successful receipt times are separate again. The API lacks a named local time zone. The corresponding official page supplies timezone and wxoPubZoneCode. Keep the zone with the place, including across provincial borders.
- The [MSC usage policy](https://eccc-msc.github.io/open-data/en/usage-policy/) calls for purposeful requests, normal caching and an informative User-Agent where supported. Contact MSC at the stated 86,400 daily request threshold. Follow the [forecast guide](https://www.canada.ca/en/environment-climate-change/services/types-weather-forecasts-use/public/guide.html) for issuance. [Dated XML](https://eccc-msc.github.io/open-data/en/msc-data/citypage-weather/readme_citypageweather-datamart/) updates at least hourly and may change sooner with amendments and alerts. Use AMQPS for systematic Datamart delivery. Do not poll directories. This project uses manual refresh and an offline index.
- Runtime HTTPS requests go to api.weather.gc.ca only. Build inputs also use dd.weather.gc.ca and collaboration.cmc.ec.gc.ca. The browser comparisons use weather.gc.ca and meteo.gc.ca. Provider URLs embedded in returned data need no automatic follow-up requests. Selection search needs no network.

## Checks against official pages

[One table](../data/eccc/samples/cases.tsv) carries site and item IDs, named zones, public forecast area codes, units in °C, independent page values and check times for every jurisdiction. The temperature is the page's unrounded metric value. Observation and issue times were extracted from the page timestamp and daily issue epoch. Today and tonight are the first two page texts for these morning samples. Read the original responses beside the table using the item ID as filename. Keep this table independent of catalogue generation.

The initial 15:28 UTC comparisons in #2 were reproduced against the pages at 15:40 UTC. [Vancouver](https://weather.gc.ca/en/location/index.html?coords=49.24,-123.12) 6.5 °C, [St. John's](https://weather.gc.ca/en/location/index.html?coords=47.56,-52.72) 4.5 °C, [Iqaluit](https://weather.gc.ca/en/location/index.html?coords=63.75,-68.52) −11.6 °C and [Montréal in French](https://meteo.gc.ca/fr/location/index.html?coords=45.51,-73.55) 2.0 °C all agreed. Both forecast texts and timestamps matched for all 13.

Winnipeg s0000193 (mb-38, −12.7 °C) and The Forks s0000472 (mb-36, −11.2 °C) share a point. The coordinate link opened The Forks. Use its record in the table and select Winnipeg by its own ID. Both replies are saved.

## Alert evidence and browser access

[Weather alerts](https://eccc-msc.github.io/open-data/en/msc-data/alerts/readme_alerts/) include statements, advisories, watches and warnings. The [point query](https://api.weather.gc.ca/collections/weather-alerts/items?bbox=-73.55,45.51,-73.55,45.51&limit=50&f=json) uses longitude, latitude twice. At 15:37:49 UTC the [reply](../data/eccc/samples/montreal-alerts.json) returned one of one. The Montréal item linked event 902261511394210102202612260504 under qcrm2. Its matching special weather statement had feature fea1-953, QC, both matching region names and a polygon containing the site. Publication was 07:50:25.764Z and expiry 23:50:25.764Z on 27 Dec. The city times matched to whole seconds. Validity and event end describe different times. The response supplies bulletin text in both languages. The feed identifies ECCC as source.

A bounding box only selects candidates. Check the event, actual affected area, status, publication, expiry and completeness before display. A public forecast region alone cannot identify every warning type. A failed, stale or partial query cannot prove absence. The offline geometry check covers this saved polygon only. Batch C owns runtime matching and expiry.

At 15:42 UTC a separate Chromium 140.0.7339.0 test used credential-free fetch from a loopback HTTP origin. Both HTTPS GeoMet URLs above returned readable CORS 200 responses (37,341 and 10,777 bytes). Chromium blocked the English CSV for a missing Access-Control-Allow-Origin header. Direct HTTPS retrieval worked. The test context ignored the workspace proxy's untrusted certificate for this CORS check only. Normal certificate verification was used for the saved responses. No intermediary is needed.

Run `python3 -B tools/catalogue/test_sources.py -v` with Python 3.11+ to check the saved results offline.

## Offline catalogue and Batch D

The [coverage report](coverage.md) lists every gap, duplicate name and excluded item. The app bundles only [generated place rows](../shared/src/commonMain/kotlin/weather/CanadianSites.kt). It has no need for the build inputs or sample reports.

- Call `canadianCatalogue.results(query)` and handle `EmptyQuery`, `NotListed` and `Matches`. Use each row's `label(language)` for the name and province or territory. A missing place carries a `CatalogueGap` to translate on the screen. Disable selection for those rows. Never choose the first match automatically.
- `canadianCatalogue.search` implements Batch B's `SearchPlaces` for selectable results. `select(siteId)` resolves a saved ID, including its source, or returns null. The shared module's reader gets the verified item ID, public point and optional public zone via `route(siteId)`. Keep site identity across language changes.
- Search accepts either official name, the site code, or a full or short name followed by its province or territory abbreviation. For example, “Mississauga, ON” finds “Mississauga (Peel), ON”. Exact matches precede prefixes and other substrings. Punctuation, case and accents are ignored only during lookup. Examples include Montréal, Montreal, Contrecoeur, Délįnę and La Fourche.

The [zone ledger](../data/eccc/zones.tsv) binds the site, item, English name and GeoMet point to the verified time zone. For 801 records, the linked English location page matched the name (ignoring accents and punctuation), jurisdiction and position within half a hundredth of a degree, the precision of the feed. We recorded its named zone and public zone code. These page checks do not loosen the exact site-to-item match.

For the [18 mismatched pages](../data/eccc/zone-checks.tsv) we discarded the page, verified the exact site, name, point and local UTC offset in its dated XML, and checked the zone at that point with [timezonefinder 8.2.0](https://timezonefinder.readthedocs.io/) and Java tzdb 2026f. Public zone codes remain blank for these sites. No neighbouring warning zone was assigned. Boundary data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) via [Timezone Boundary Builder](https://github.com/evansiroky/timezone-boundary-builder), [ODbL](https://opendatacommons.org/licenses/odbl/1-0/). Local clock conversion uses the device's installed time zone rules.

## Repeat the build

Run from the repository root with Python 3.11+ and no Python packages. These commands use saved inputs only.

```sh
python3 -B tools/catalogue/catalogue.py --check
python3 -B -m unittest discover -s tools/catalogue -v
```

With the [Batch B foundation](https://github.com/Hayzee28/Weather/pull/8) present, run `./gradlew :shared:jvmTest :shared:jsNodeTest`. The [common tests](../shared/src/commonTest/kotlin/weather/PlaceCatalogueTest.kt) exercise both names and every code. The generator projects the independent case table and the original GeoMet observations into common test code. No sample value comes from live service calls at test time.

### Refresh the official index

1. Make a manual capture to a **new** scratch directory, e.g. `python3 -B tools/catalogue/snapshot.py ../eccc-refresh`. This retrieves five HTTPS inputs with limited retries for transient server errors. Raw files stay there. The `index` subdirectory holds the two CSVs with trailing blanks removed, XML and older GeoJSON columns, and a compact projection of GeoMet. [Source hashes](../data/eccc/index/sources.json) refer to original bytes. The capture fails on partial collections. If the provider exceeds the page limit, combine all pages and verify counts before import.
2. Run `python3 -B tools/catalogue/catalogue.py --index ../eccc-refresh/index`. Inspect the resulting coverage and Kotlin diff. Missing identity, point, bilingual periods or local zone prevents selection. The importer checks report age against the captured collection time. It allows three hours for an item update and 24 hours for forecast issue. [Seven Nunavut products](../data/eccc/samples/early-issues.tsv) had the same 16:00 UTC issue and first text in both the 15:31–15:34 XML releases and GeoMet, so a scheduled issue can lead capture by up to 30 minutes. These are import checks. The reader still needs runtime freshness checks.
3. For new or changed items, verify the linked official page's displayed name, province and point, then copy its IANA timezone and wxoPubZoneCode into the zone ledger alongside the exact item ID, site, English name and GeoMet point. Use the zone evidence procedure above for mismatches. A point discrepancy with the index requires an explicit matching site-coded XML file in `data/eccc/samples`. Keep unresolved rows unavailable. Record newly checked exceptions and rerun step 2.
4. On acceptance copy the six files from `../eccc-refresh/index/` into `data/eccc/index/`, run `python3 -B tools/catalogue/catalogue.py` and repeat the offline checks. The national count may change. Update the independent cases only after rechecking their official pages and preserving the corresponding responses. Keep historical samples out of app builds.
