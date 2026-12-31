# Search and switching areas

[Weather UI audit #40](https://github.com/Hayzee28/Weather/issues/40) · [Project index](../../README.md) · [Audited source](https://github.com/Hayzee28/Weather/tree/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e)

Search stays local. A person can explore the list, back out and return to the same report.

These 6 plans record the audit findings. Use the linked issues to track implementation. Commit each checkpoint separately with its evidence. Keep unverified work open.

## B1 · Let people cancel Change area and return to their forecast

[#45](https://github.com/Hayzee28/Weather/issues/45) · **High priority** · Search and switching areas

Change area immediately calls `select(null)`. That removes the in-memory report and warnings before the user chooses another area. A saved place appears as plain text. An offline user can lose their only view of the weather while browsing.

**How to see it**

Get a session-only Montréal report, go offline, tap Change area and type Ottawa. Try to go back without choosing Ottawa. Repeat with a different saved city.

### Checkpointed blueprint

- [ ] **CP1** · Exercise Change area from a temporary report and a saved one. Record the selected site, language, receipt, warning state and request count before opening the picker.
- [ ] **CP2** · Keep the picker draft separate from the committed selection. Offer an obvious return action and support platform Back where available. Dismiss the keyboard before leaving search when appropriate.
- [ ] **CP3** · Make the existing saved area directly selectable with its language and cache status. Commit a switch only on an explicit choice. Preserve the current report for a same-area return, and invalidate old replies on a real change.
- [ ] **CP4** · Cancel while offline, while loading and after a warning expires. Check that time keeps advancing, no requests are added, saved data stays intact and Clear cannot restore an abandoned selection.

**Source at audit**

[WeatherScreen.kt L53-94](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L53-L94) · [WeatherController.kt L72-82](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/WeatherController.kt#L72-L82) · [LocalControls.kt L27-32](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/LocalControls.kt#L27-L32) · [RefreshTest.kt L16-67](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonTest/kotlin/weather/RefreshTest.kt#L16-L67)

---

## B2 · Find Mississauga, ON and other short names with a province

[#46](https://github.com/Hayzee28/Weather/issues/46) · **High priority** · Search and switching areas

Adding a province can make a valid city disappear. The ranker compares the query before the province with the complete official name, including any parenthesized district. A replay over the bundled index found 50 affected entries in each language, 47 selectable and three unavailable. The same rows appear in both languages.

**How to see it**

Compare “Mississauga”, “Mississauga, ON” and “Mississauga (Peel), ON”. Only the middle query misses site `s0000786`. Repeat with Kitchener, ON, Barrie, ON and Laval, QC.

### Checkpointed blueprint

- [ ] **CP1** · Add table-driven tests for shorter names with and without the region. Derive the affected rows from the catalogue and verify the full display labels still round-trip.
- [ ] **CP2** · Index the base name as an additional local match when a genuine qualifier exists. Keep the full label, region, site code and original ranking for exact names. Respect the requested region.
- [ ] **CP3** · Exercise both languages, accents, punctuation, duplicate Windsor entries, a wrong region, a qualified unavailable row and the same base in multiple regions. Never silently pick the first match.
- [ ] **CP4** · Run the catalogue and shared search suites. Type the Ontario examples on mobile and verify the intended row and selection. Confirm search and selection send zero requests.

**Source at audit**

[PlaceCatalogue.kt L70-110](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/PlaceCatalogue.kt#L70-L110) · [PlaceCatalogueTest.kt L39-97](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonTest/kotlin/weather/PlaceCatalogueTest.kt#L39-L97) · [CanadianSites.kt](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/CanadianSites.kt)

---

## B3 · Make long search results easier to narrow, clear and navigate

[#47](https://github.com/Hayzee28/Weather/issues/47) · **Medium priority** · Search and switching areas

The search field has no clear action or result count. A short query can build a long column through repeated Show more taps. A partial site code looks like a failed search even though the field explicitly offers site codes.

**How to see it**

Try “saint” with the keyboard open. The snapshot has 32 matching rows, with 12 initially shown. Compare “s000” with “s0000635”. Only the complete code matches today.

### Checkpointed blueprint

- [ ] **CP1** · Record the visible results, focus and steps to edit the query after showing more rows. Include a broad name, site-code prefix, empty input, whitespace, punctuation and no results.
- [ ] **CP2** · Add a labelled clear-search action that leaves the chosen and saved areas alone. Show useful bilingual match feedback and let the keyboard search action reveal results without selecting a city.
- [ ] **CP3** · Support progressive site-code matches with exact codes first. Keep the query easy to reach as results grow, preserve the reading position when more appear and return to the first results on an edit.
- [ ] **CP4** · Use touch and a hardware keyboard to reach later matches, narrow and clear. Verify focus with large text and a visible keyboard, no implicit requests or saves, and correct disabled states.

**Source at audit**

[WeatherScreen.kt L159-204](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L159-L204) · [PlaceCatalogue.kt L71-90](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/PlaceCatalogue.kt#L71-L90) · [Labels.kt L6-14](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/Labels.kt#L6-L14)

---

## B4 · Explain why a listed area cannot be selected

[#48](https://github.com/Hayzee28/Weather/issues/48) · **Medium priority** · Search and switching areas

The catalogue supplies a reason for each gap but every disabled row has the same message. In this snapshot, 11 entries lack an index point, 13 lack a verified item and four lack a usable forecast. Some have a forecast through a different source format.

**How to see it**

Compare Coquihalla Highway, Sidney in BC and Eureka in NU with a search for Atlantis. A listed area with an unsupported route should be distinguishable from a spelling that has no match.

### Checkpointed blueprint

- [ ] **CP1** · Cover every current CatalogueGap value with a bilingual label test. Use fixtures for categories absent from this snapshot and retain the separate no-match case.
- [ ] **CP2** · Explain the actual limitation in ordinary language next to the area. Distinguish a missing verified location, unavailable route, ambiguous match, stale item, missing forecast and unverified time zone.
- [ ] **CP3** · Keep unavailable rows readable, disabled and associated with their reason for assistive technology. Offer an easy way to refine the search. Avoid automatic substitution, new providers or external lookups.
- [ ] **CP4** · Verify the three examples in both languages, plus a mixed list with a selectable neighbour. Check that disabled taps leave selection and request counts unchanged.

**Source at audit**

[PlaceCatalogue.kt L5-16](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/PlaceCatalogue.kt#L5-L16) · [WeatherScreen.kt L179-201](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L179-L201) · [Labels.kt L8-13](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/Labels.kt#L8-L13) · [docs/eccc.md](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/docs/eccc.md)

---

## B5 · Keep an unfinished search and language through phone rotation

[#49](https://github.com/Hayzee28/Weather/issues/49) · **Medium priority** · Search and switching areas

The current session retains an accepted selection. When no place is selected, the picker language, text and expansion limit are local Compose values. Recreating the Android activity can lose all three. The existing rotation test starts with a selected city.

**How to see it**

Open the empty picker in French, type “saint”, show more results, scroll to a later row and rotate twice without choosing anything. Repeat after opening Change area.

### Checkpointed blueprint

- [ ] **CP1** · Extend the real picker exercise to capture query, language, expanded results, nearby row and focus across recreation in the same process.
- [ ] **CP2** · Keep only the unfinished picker state within its existing window session. Preserve the active editing language independently of an older selection. Avoid durable search history or saved-instance storage of private text.
- [ ] **CP3** · Restore a useful reading position and keyboard focus without forcing a network lookup. Drop the draft on completion, explicit dismissal or Clear. Handle configuration changes during these actions.
- [ ] **CP4** · Verify Android rotation and window resize, then force-stop and reopen. The draft must disappear on cold start. Confirm the saved file stays unchanged and Apple resizing keeps the picker usable.

**Source at audit**

[WeatherScreen.kt L39-71](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L39-L71) · [WeatherScreen.kt L159-163](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L159-L163) · [WeatherSession.kt](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherSession.kt) · [MainActivity.kt L13-25](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/androidApp/src/main/kotlin/weather/MainActivity.kt#L13-L25) · [androidApp/rotation-check.py L48-80](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/androidApp/rotation-check.py#L48-L80)

---

## B6 · Switch English and French without losing the only usable report

[#50](https://github.com/Hayzee28/Weather/issues/50) · **High priority** · Search and switching areas

ECCC supplies both languages, but the reader keeps the requested wording only. A language tap rebuilds the selection and can discard the temporary forecast and active warnings. The current screen test explicitly expects an empty new selection. This is a change to that interaction.

**How to see it**

Load Montréal and its bulletin without saving. Disconnect, switch languages and switch back. Repeat after reopening a saved report that has only one language.

### Checkpointed blueprint

- [ ] **CP1** · Capture the existing round trip for a live report, an active bulletin, a pending refresh and a one-language saved report. Count network calls and disk writes.
- [ ] **CP2** · When possible, retain independently validated wording from the same response for this site in memory. Keep original observation, issue, receipt, check and expiry times. Failure in one translation must leave the valid original usable.
- [ ] **CP3** · When alternate wording is unavailable, identify the original language and offer a clear return or explicit request. Never invent a translation, conceal a still-valid warning, renew an expired result or change the saved slot implicitly.
- [ ] **CP4** · Exercise EN → FR → EN with missing translations, out-of-order replies, an expiring notice, Clear and restart. Update the old screen expectation deliberately. Verify no extra traffic, cross-city data or persistent alert history.

**Source at audit**

[WeatherScreen.kt L64-70](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L64-L70) · [WeatherController.kt L72-82](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/WeatherController.kt#L72-L82) · [EcccForecast.kt L51-83](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/EcccForecast.kt#L51-L83) · [EcccWarnings.kt L61-68](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/EcccWarnings.kt#L61-L68) · [ScreenTest.kt L8-24](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonTest/kotlin/weather/ScreenTest.kt#L8-L24)
