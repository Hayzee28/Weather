# Weather
Sovereign Canadian Weather Forecasts

**Phase 1 · Canadian forecast catalogue and ECCC reader · 27 December 2026**

[Offline search and refresh](docs/eccc.md) · [Coverage by province and territory](docs/coverage.md) · [Forecasts and warnings](docs/reader.md)

The shared Kotlin catalogue searches all 847 indexed locations locally. In the 27 December snapshot, 819 have a verified GeoMet forecast and 28 return an unavailable reason. The mobile reader can request the chosen forecast and check warnings independently. Both launchers support [session-only use, optional saving and offline recovery](docs/local-data.md). The [Android debug APK and device checklist](docs/acceptance.md) are for testing. Physical Android acceptance remains open.

Can you check tonight's forecast without telling a weather app where your phone has been? Weather is a bilingual Canadian forecast client. Choose a municipality, fetch the official forecast directly and inspect the request. The design avoids GPS, accounts, advertising and app-generated tracking identifiers. The forecast host still sees network information and the requested region.

## Project record

| Start here if you want to know… | Record |
|---|---|
| How to improve search, warnings, forecast readability and offline use on mobile | [Weather UI audit and checkpoint plans](docs/audit-40/README.md) |
| How to reproduce each finding and work on the fixes in parallel | [Weather audit and checkpoint plan](docs/audit-15/README.md) |
| What Pelmorex discloses about location, cookies, advertising, mobile apps and vendors | [Tracking and commercial uses](docs/tracking.md) |
| What BlueDot and Ottawa received, what the privacy inquiry left open, and how WeatherCAN compares | [Data sovereignty and consent](docs/data-sovereignty.md) |
| How TV distribution, Alert Ready, procurement, adoption and public funding fit together | [Institutional timeline and source ledger](docs/institutions.md) |
| What similar extensions already do and what to prototype first | [Product brief and six checkpoints](docs/product.md) |
| How to check network requests, permissions, SHA-256, releases and public logs | [Engineering and verification](docs/engineering.md) |
| Whether the project is worth the time at zero revenue, with supporters or with paying customers | [Cost, adoption and revenue scenarios](docs/economics.md) |
| How to publish the findings with a working alternative and evidence for each claim | [Launch and governance plan](docs/launch.md) |

## First experiment

1. Fetch an attributed forecast for one manually selected Canadian municipality. Verify the source, issue time and warning state.
2. Show what actually crossed the network in a clean browser. Test offline behaviour, permission boundaries and deletion.
3. Record active human time, agent runtime, retries and cash separately. Compare the result with the proposed 30-minute attention budget before expanding.
4. If the demonstration proves useful, test both a desktop extension and a phone-friendly route. Keep privacy and public warnings free.

## Reading the evidence

A privacy disclosure describes possible use. A regulator's finding applies to the data and period examined. A market snapshot measures one audience on one date. Financial models are hypothetical. The notes distinguish those from proposed features and open questions. No live traffic capture of a third-party app was performed for this record.

For corrections, identify the specific claim, date, version and supporting public record. Keep private locations, raw network logs and personal identifiers out of public issues. This independent project has no government or vendor endorsement. The software licence is still open for decision.
