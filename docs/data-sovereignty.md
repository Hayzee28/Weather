# Who gets the location when someone asks for a forecast?

**Research record • 20 December 2026** · [Project index](../README.md) · [Tracking inventory](tracking.md) · [Institutional timeline](institutions.md)

The point of comparison is control. Can someone ask about a city without sending a GPS fix, accepting an app-level identifier or creating a trail of their movements? Who can reuse what leaves the device, under what authority, and who can verify the answer?

## Follow a single request

| Route | First collection | Downstream use documented here | What remains unknown |
|---|---|---|---|
| The Weather Network with location enabled | Pelmorex collected coordinates, a timestamp and a pseudonymous user ID in the period examined by Canada's Privacy Commissioner. | BlueDot reported receiving aggregates from Pelmorex. The Public Health Agency of Canada (PHAC) received aggregate mobility measures from BlueDot. | What an individual saw at consent, which records contributed to a particular output, present-day arrangements and retention |
| WeatherCAN on Android with Current location enabled | Environment and Climate Change Canada (ECCC) says GPS information is transmitted to it. Android terms also list device type, unique identifier and language. | The stated purpose is location-based weather delivery. Users can deny GPS and choose a location manually. | Identifier type, retention, how records are linked and which fields are sent in manual mode |
| Proposed Weather client, manual city only | Select locally. Send a forecast-area request directly to a disclosed weather host. | Host sees request timing, network address and requested area. A local cache can reduce repeat requests. | Verify exact URLs, metadata, redirects, provider logs and retention. No client has been released. |

The two incumbent routes have different recipients and purposes. The records examined do not document a WeatherCAN user-data feed to Pelmorex, BlueDot or PHAC. A phone's emergency broadcast receiver is a separate system.

## What Ottawa actually commissioned

Primary record: [Privacy Commissioner of Canada, 29 May 2023, paragraphs 4–11, 52–60 and 81–90](https://www.priv.gc.ca/en/opc-actions-and-decisions/investigations/investigations-into-federal-institutions/2022-23/pa_20230529_phac/). [Parliamentary study, May 2022](https://www.ourcommons.ca/Content/Committee/441/ETHI/Reports/RP11736929/ethirp04/ethirp04-e.pdf).

1. The underlying app service could associate a location with a time and pseudonymous ID. Repeated observations can describe a pattern without a legal name. That possibility alone cannot establish what a downstream recipient received.
2. Health Canada initially set up the BlueDot contract for PHAC. The procurement period in paragraph 52 runs from **26 March 2020 to 20 March 2022**. PHAC asked for analysis of physical distancing, staying home and movement around health facilities as part of its pandemic response. The procurement documents agency direction of the analysis. They do not show Ottawa ordering Pelmorex to begin collecting GPS fixes.
3. **Two suppliers, different detail.** According to BlueDot, Pelmorex supplied aggregated data. Veraset supplied device-level data with direct identifiers removed. BlueDot passed some aggregates through and aggregated other material by geography or time. Attributing Veraset's device-level transfer to Pelmorex would change the finding.
4. PHAC received aggregate indicators, including device counts at points of interest such as parks, hospitals and stores, distance from primary locations, movement between regions and incoming travel. Delivery included cloud uploads, reports and a dashboard. PHAC did not get raw device records from BlueDot. The separate TELUS stream had different access arrangements.
5. The agreement required aggregation but specified no minimum group size, according to BlueDot. Paragraph 58 describes a threshold of five measurements introduced in April 2020 and PHAC's 17 January 2022 request to exclude indicators based on fewer than 20 devices. A request date does not establish compliance for every dataset.

### Where the audit stopped

- **Federal handling.** Under the controls examined, the Commissioner found no serious possibility that PHAC could identify individuals. The complaints under the federal Privacy Act were not well founded.
- **Public notice.** Paragraph 83 found that the measures taken were inadequate to inform Canadians. The original BlueDot funding announcement did not explain the use of Canadians' mobility data.
- **Original consent.** Paragraph 88 explicitly leaves the upstream compliance issue unexamined. BlueDot's account of Pelmorex consent in paragraph 53 is a representation. The investigation did not independently validate every prompt or secondary use.

This is the strongest example of fragmented accountability in the project. A review can resolve the risk at the receiving agency while the person who granted location permission still lacks an answer about the original transaction. The existence of multiple intermediaries does not by itself establish deliberate concealment.

## Check the public alternative with the same questions

[ECCC Android privacy terms](https://www.canada.ca/en/environment-climate-change/services/weather-general-tools-resources/weathercan/terms-of-use-android.html) · [Current terms for both platforms and manual locations](https://www.canada.ca/en/environment-climate-change/services/weather-general-tools-resources/weathercan.html) · [2022 parliamentary answer Q-566, ECCC annex, PDF pp. 34–35, archived copy](https://christopher-parsons.com/wp-content/uploads/2022/07/q-8555-441-566-mobility-surveillance.pdf#page=34)

- The 2022 answer dates development to 2018 and launch to 14 February 2019. That precedes the BlueDot contract and subsequent controversy. Investigate secondary use independently of speculation about launch motives.
- ECCC reported 628,615 monthly active devices and 87,176 inactive as of 1 June 2022, totalling 715,791. The count does not say how many people granted location permission or whether anyone retained movement histories.
- The current Android notice explicitly lists a unique device identifier. The equivalent iOS passage on the combined page is worded differently. Neither observation identifies an advertising ID. Feedback submissions are a separate channel that may include an email address and app/device details.
- Pelmorex appears in the [Meteorological Service's 2023 partner list](https://www.canada.ca/en/environment-climate-change/corporate/transparency/transition-binders/deputy-minister-2023/meteorological-service.html). Collaboration on weather products does not document exchange of WeatherCAN users' coordinates.

## Evidence to collect next

| Question | Record to seek | Decision it could change |
|---|---|---|
| What did users actually authorize? | Versioned consent screens and policies for 2020–22, language, purpose options, supplier notices, withdrawal steps | Whether the stated purpose included mobility analytics |
| What was transferred and for how long? | BlueDot statement of work, amendments, data dictionaries, aggregate thresholds, retention/deletion schedules, audit records and downstream restrictions | Whether protections were enforceable at each transfer |
| Did commercial and public systems intersect? | System boundaries, access controls, subcontractor lists, independent assessments and data-sharing clauses for alerting, weather and mobility separately | Whether any additional flow belongs on the map |
| What happens today? | Separate website, Android and iOS tests with permissions granted, refused and revoked. Record date, build and region. | Which public claims survive observed behaviour |
| Who can answer a deletion request? | Privacy contact, accessible request process, deletion scope including derived data, onward notices and response dates | Whether users can exercise practical control |

### Repeatable privacy comparison

Use only controlled test devices, test cities and authorized accounts. Start each comparison from a clean profile. Separate essential requests, advertising, analytics and unresolved destinations. Test the site before consent, after rejecting optional tracking, after accepting and after revoking. For mobile, compare manual city, denied location, foreground permission, background behaviour where supported and revocation. Keep app updates and OS traffic separate.

Record the scenario, app version, platform, locale, approximate time, permission state, destination, data category, observation method and limits. A permission establishes capability. A contact establishes a destination. Only observed content or reliable documentation supports a claim about payload. A short clean test cannot establish absence across all versions. Do not publish raw traffic, identifiers, addresses, request tokens, coordinates or personal screenshots. Publish synthetic examples and redacted summaries with reproduction steps. No live app traffic audit was performed for these notes.

[Return to the proposed design](product.md) · [How claims will be verified](engineering.md)
