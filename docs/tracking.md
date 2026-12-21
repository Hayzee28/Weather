# What a weather check can disclose

[Project index](../README.md) · [Data flows](data-sovereignty.md) · [Product plan](product.md)

Research snapshot • 20 December 2026

The question for this project is **which information has to leave the device to deliver a forecast, and who can reuse it afterwards?** A manually chosen municipality can answer a forecast query. Repeat device identifiers, precise coordinates and behavioural history support additional uses. A network provider can still see the requesting IP address and the forecast region.

This record distinguishes company disclosures, documented research, third-party reporting and hypotheses. We did not instrument a production app or run a live cookie scan. Platform, region, app version, consent and feature selection can change what happens on any visit.

## What Pelmorex discloses

The [global privacy and cookie policies](https://www.theweathernetwork.com/en/info/privacy-policy-global) cover linked Pelmorex services including The Weather Network and MétéoMédia. The indexed policy copy reviewed here gives **14 April 2025** as its privacy review date. Direct retrieval encountered a JavaScript verification page. Recheck the live Canadian text before publishing updated comparisons.

| Context | Disclosed fields and purposes |
| --- | --- |
| Local weather | Mobile ad ID and permission-based location. Manual entry is available. Pelmorex also describes buying precise locations from distributors and combining movement, postal and demographic data for aggregate marketing insights. |
| Technical data | IP, browser and plug-in versions, platform, OS, time zone and available carrier information. |
| Interaction | Searches, viewed content, load times, errors, visit duration, scrolls, clicks, hover events and exits. |
| Optional participation | Account credentials, demographic details, photos, video, contest entries, widget registration and support submissions depend on the feature used. |
| Retention and control | Pelmorex describes Canadian cloud storage for data sent to it, retention for service or legal needs, account access/deletion requests, location controls and optional cookies. |

**Data residency has a narrow scope.** A statement about where Pelmorex stores incoming data leaves open which partners can process it, in which jurisdictions, how long they retain derived information and how a deletion request reaches them. The policy's own classification of identifiers does not settle whether a combination could identify someone. The [Privacy Commissioner's consent guidelines](https://www.priv.gc.ca/en/privacy-topics/privacy-for-businesses/appropriate-handling-of-personal-information/collecting-personal-information-and-consent/consent/gl_omc_201805/) focus on what is collected, who receives it, purposes and consequences.

## Website inventory

The [cookie table](https://www.theweathernetwork.com/en/info/privacy-policy-global) names the following identifiers. Its necessary classification is the publisher's assessment. Verify actual names, domains, lifetimes and behaviour in the browser. A website cookie inventory cannot identify the software libraries installed in an Android or iOS app.

| Operator or category | Names as listed | Function or question |
| --- | --- | --- |
| Google | `_ga`, `_gid`, `_gads`, `gtm_stc` | Returning browser, advertising. Purpose of the final entry unspecified. |
| Adobe Audience Manager | `aam_uuid`, `aam_dfp`, `aamuuid_ts` | Audience recognition. |
| Pelmorex | `pelm_brtr_timestamp`, `pelm_dfp` | Behavioural targeting time and per-session content for ads. |
| Pelmorex, classified necessary | `pelm_ip`, `pelm_geoipdetected`, `pelm_lastloc`, `pelm_lastlocunprofiled`, `pelm_country_selection` | IP-derived location, detection state and remembered geography. The names alone cannot establish GPS precision. |
| Pelmorex, classified necessary | `pelm_unit`, `pelm_wind_measurement`, `pelm_user_domain`, `pelm_user_domain_temp` | Units and site selection. |
| Other entries | `Webglsupported`, `_dm_sync`, `AKA_A2` | Map support is marked necessary. The latter two lack clear purpose entries. |
| Microsoft Clarity | `clck` (Microsoft documents `_clck`), `_clsk` | Site-specific preference/identifier and grouping pages into a session recording. |
| Microsoft | `CLID`, `MUID`, `SM`, `MR`, `ANONCHK` | First Clarity encounter, browser identification, synchronization, refresh and ad-transfer flag. |

See [Microsoft's Clarity cookie definitions](https://learn.microsoft.com/en-us/clarity/setup-and-installation/clarity-cookies). The policy also discusses **possible** fingerprinting, local storage, scripts and pixels for retargeting, conversion, analytics or affiliates. Blocking ordinary cookies alone cannot test all those mechanisms. Local storage can also hold harmless preferences. Determine what is stored, read and transmitted before classifying a use.

## Who appears in the disclosures?

- **Advertising and auctions.** Google DV360, Ad Manager, The Trade Desk, OMD Data Transfer and Pelmorex Audience appear in the advertising disclosure. Cookie examples include DoubleClick for Publishers, AdSense, AdExchange, Amazon, Criteo, District M, Index Exchange, OpenX and AppNexus. The text mentions Google and Twitter in its auction discussion. These are examples from the policy, some under legacy names. A named vendor is a lead for verification, not proof of a destination on every session.
- **Experience measurement.** The disclosure mentions Google Analytics, Firebase, Microsoft Advertising and Clarity, including behavioural metrics, heatmaps and session replay. Determine which events are captured and masked on each platform.
- **Cross-device matching.** The cookie policy names Tapad. [Experian's 19 November 2020 acquisition announcement](https://www.experianplc.com/newsroom/press-releases/2020/experian-acquires-tapad) describes Tapad's digital identity and device-linking business. Corporate ownership alone provides no evidence of weather data entering credit files.
- **Other functions.** Zendesk handles support, NewSpark and JW Player relate to uploaded media, and Level Access concerns accessibility. Keep these functions separate from advertising when auditing requests.

## Mobile disclosures and independent reporting

| Source | What the source supports |
| --- | --- |
| [Canadian Apple App Store](https://apps.apple.com/ca/app/the-weather-network/id473299958) | Pelmorex lists location, identifiers and usage as potential cross-company tracking categories. In its category for data it says is unlinked to identity, third-party advertising includes precise/coarse location, device ID, product interaction, ad data and an unspecified sensitive category. The listing allows for location use while closed. Apple says it has not verified these answers. |
| [Google Play Canada](https://play.google.com/store/apps/details?id=com.pelmorex.WeatherEyeAndroid&gl=ca) | The developer's summary lists possible device or other ID sharing, collection including location and personal information, transport encryption and deletion requests. The summary does not show every recipient or field on a particular launch. |
| [MobileSyrup, 13 November 2026](https://mobilesyrup.com/2026/11/13/canada-popular-apps-data-collection-investigation/) covering [CBC Marketplace](https://www.cbc.ca/news/canada/app-data-privacy-9.7417814) | The report describes precise coordinates, local conditions and an advertising ID, with possible ad targeting. It reports Pelmorex denied selling user data. A [republished account](https://www.europesays.com/canada/290922/) describes apparent outbound transmission to an advertising company with location enabled. CBC's original was inaccessible during this review. Require the original test details or independent reproduction before naming any recipient or asserting specific payload contents. |

## How physical visits become commercially useful

1. **2018.** A [University of Toronto applied research abstract](https://www.cs.toronto.edu/dcs/documents/ARIA_Program_2018.pdf#page=9) describes a location-following feature for weather and ads. The project sought to infer which nearby venue a person visited using factors including dwell time, overlapping venues and time of day. Potential outputs included visit trends and advertising segments.
2. **2019.** The [next program](https://www.cs.toronto.edu/dcs/documents/ARIA_Program_2019.pdf#page=13) discusses matching profiles across channels. A [second project](https://www.cs.toronto.edu/dcs/documents/ARIA_Program_2019.pdf#page=15) describes grouping visits using locations, duration and frequency. A [Mitacs project with Pelmorex](https://www.mitacs.ca/our-projects/automated-retail-area-cluster-detection/) describes a month of location observations and using altitude to distinguish floors in places such as malls. These are research descriptions. They document commercial interest before pandemic procurement and do not establish production deployment or any government's access to those details.
3. **Advertised products.** Pelmorex's [Audience & MarTech catalogue](https://www.pelmorex.com/en/products-and-solutions/marketing-and-advertising/audience-martech/) markets LandScape for visitation trends, audience segments using geography, online habits and demographics, EngageFront for multichannel campaigns, and Foot Traffic Attribution to relate ad exposure to physical visits. Pelmorex describes its inputs as consented to, anonymized and aggregated.

**Hypothesis to test.** Repeated coordinates with timestamps and stable identifiers could reveal recurring places and routines. Cross-device matches could extend those inferences. Evidence that individual components exist does not prove that a named party joined them into a single profile, identified a person by name, or gave that profile to a client.

## Follow the payment and the data separately

Pelmorex says it sells derived insights, denies selling raw records or sharing or selling individual user data, and describes providing information to advertising networks. The question is what each recipient gets and what it can do next.

| Hypothetical $10,000 transaction | Evidence that would distinguish it |
| --- | --- |
| Transfer of location records | Delivered fields, license and recipient's reuse rights |
| Paid query access | API scope, granularity, request history and export permissions |
| Targeted ad placement | Who selects the audience, who sees the identifiers and whether bidders can retain them |
| Aggregated report | Group thresholds, suppression, permitted combinations and onward distribution |

These examples illustrate four ways data can generate revenue. None is a quoted price or a claim about a specific contract. An observed transmission alone cannot establish payment. An ad-services invoice alone cannot establish what was transmitted.

**Outstanding evidence.** Obtain historical consent screens and policy versions, actual data dictionaries, supplier and downstream restrictions, opt-out propagation and deletion schedules. Compare the website before and after consent with separate mobile tests for manual location, foreground permission and background use. Keep real users' coordinates, identifiers, cookies and raw traffic out of public development logs.
