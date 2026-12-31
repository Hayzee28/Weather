# Official warnings

[Weather UI audit #40](https://github.com/Hayzee28/Weather/issues/40) · [Project index](../../README.md) · [Audited source](https://github.com/Hayzee28/Weather/tree/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e)

Protect the evidence behind each warning, then put the state and each affected area where someone can see them.

These 4 plans record the audit findings. Use the linked issues to track implementation. Commit each checkpoint separately with its evidence. Keep unverified work open.

## A1 · Handle conflicting alert replies with the same check time

[#41](https://github.com/Hayzee28/Weather/issues/41) · **High priority** · Official warnings

The controller detects a change between active and empty at the same service time, but two active replies can disagree about which notices exist. Two negative replies can also carry different expiry limits. This is a synthetic ordering case beyond [#16](https://github.com/Hayzee28/Weather/issues/16) and [#17](https://github.com/Hayzee28/Weather/issues/17).

**How to see it**

Start with two active notices A and B. Return only A at the same check time before either expires. The controller accepts the smaller set. Separately, follow a time-limited cancellation with an empty result at the identical time. The second result can drop the expiry limit.

### Checkpointed blueprint

- [ ] **CP1** · Reuse the overlapping-event fixture. Replay both orders, a simple reordering, an identical repeat and the cancellation followed by an empty collection. Capture notice IDs and validity at the boundary.
- [ ] **CP2** · Compare equal-time evidence per event and area, independent of list order. Keep still-valid notices visible with a failed-check indication on unresolved conflict. Never extend an all-clear from disagreeing evidence.
- [ ] **CP3** · Exercise individual expiry, later verified cancellation, a failed forecast, an intervening refresh and clock rollback. Allow genuinely newer evidence to replace an older state.
- [ ] **CP4** · Run the shared warning and refresh suites. On the mobile sample screen verify the preserved headline, failed-check message and eventual expiry. Confirm no alert or comparison record survives Clear or a cold launch.

**Source at audit**

[WeatherController.kt L103-134](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/WeatherController.kt#L103-L134) · [EcccWarnings.kt L12-29](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/EcccWarnings.kt#L12-L29) · [EcccWarningsTest.kt L80-107](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonTest/kotlin/weather/EcccWarningsTest.kt#L80-L107) · [Weather.kt L78-91](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/Weather.kt#L78-L91)

---

## A2 · Keep self-crossing warning boundaries from producing an all-clear

[#42](https://github.com/Hayzee28/Weather/issues/42) · **High priority** · Official warnings

The geometry check compares different rings. A ring that crosses itself can still have nonzero signed area. The reader may discard that feature as outside the selected point and then report no alerts. This synthetic input differs from the crossing between a hole and its shell covered in [#18](https://github.com/Hayzee28/Weather/issues/18).

**How to see it**

In a copy of the Montréal alert sample, replace the outer ring with `[[-74,45],[-73,46],[-74,46],[-72.5,45],[-74,45]]`. At the sample point (−73.55, 45.51), replaying the current ray calculation gives doubled signed area −0.5 and an outside result. The first and third edges cross. The original sample is unchanged.

### Checkpointed blueprint

- [ ] **CP1** · Add the synthetic shell to the reader tests with the sample query, counts and clock intact. Demonstrate how an invalid shape can reach the negative-result path.
- [ ] **CP2** · Validate each shell and hole before using its containment result. Treat ambiguous self-intersections as unusable evidence. Preserve normal closure and shared endpoints of adjacent edges.
- [ ] **CP3** · Cover a crossing hole, a later invalid member of a multipolygon, valid concave boundaries, valid holes, a point on the edge and a genuine neighbour. Check work on the existing detailed coastal sample.
- [ ] **CP4** · Run the geometry and warning cases across shared targets. Verify unavailable status without prior evidence, retention of a valid previous warning after a failed check, and an independently usable forecast.

**Source at audit**

[AlertGeometry.kt L20-52](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/AlertGeometry.kt#L20-L52) · [AlertGeometry.kt L70-93](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/AlertGeometry.kt#L70-L93) · [EcccWarnings.kt L47-94](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/EcccWarnings.kt#L47-L94) · [EcccWarningsTest.kt L105-138](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonTest/kotlin/weather/EcccWarningsTest.kt#L105-L138) · [montreal-alerts.json](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/data/eccc/samples/montreal-alerts.json)

---

## A3 · Show active warnings before long metadata and bulletin text

[#43](https://github.com/Hayzee28/Weather/issues/43) · **High priority** · Official warnings

The conditions panel, licence address, actions and several times precede the warning card. Every bulletin opens expanded. The first long text can push later headlines and tonight’s forecast far down the page. The saved Vancouver bulletin alone contains 1,381 English characters.

**How to see it**

Load Vancouver, then replay two simultaneous notices with different areas, levels and expiry times. Compare the order of the first headline, second headline, licence address and forecast at phone width with enlarged French text.

### Checkpointed blueprint

- [ ] **CP1** · Record reading order, scrolling and access to each bulletin in English and French. Include active, recheck failed, checking, unavailable, outdated and verified none.
- [ ] **CP2** · Place a concise status beside the selected area near the top. Put every active headline, supplied risk, affected area and expiry ahead of long bodies. Keep a failed check prominent and distinguish all states with text.
- [ ] **CP3** · Give each notice its own labelled disclosure with complete original text, authority and times. Bind expansion to the notice and issuance. Keep newly arrived notices discoverable even when another is open.
- [ ] **CP4** · Open two notices independently, reorder them, cancel one and let the other expire. Check focus, full wording and forecast access on a compact phone and tablet. Extend the display tests to open details before checking the full text.

**Source at audit**

[WeatherScreen.kt L73-101](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L73-L101) · [WeatherScreen.kt L312-361](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L312-L361) · [CheckApp.kt L140-150](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/displayCheck/kotlin/weather/CheckApp.kt#L140-L150) · [vancouver-alerts.json](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/data/eccc/samples/vancouver-alerts.json)

---

## A4 · Use the French ECCC name consistently on French warning cards

[#44](https://github.com/Hayzee28/Weather/issues/44) · **Medium priority** · Official warnings

The conditions card translates the known ECCC originator. A warning uses the raw English authority even when the rest of the bulletin is in French. The display check currently requires the raw authority string.

**How to see it**

Open the French Montréal sample. Compare the conditions credit with the authority under the special weather statement. The expected French display name is “Environnement et Changement climatique Canada”.

### Checkpointed blueprint

- [ ] **CP1** · Use the Montréal and Vancouver samples to show the current credit and bulletin issuer side by side in both languages.
- [ ] **CP2** · Share a display formatter for the known ECCC name. Preserve the canonical authority in the reader and return any unfamiliar authority verbatim.
- [ ] **CP3** · Check the authority inside the specific alert section in both languages. Keep the reader assertion for the original authority and compare the headline, area, risk and body with the fixture.
- [ ] **CP4** · Run the bilingual mobile layouts including large text. Confirm a French bulletin cannot pass by matching the conditions credit elsewhere on the screen.

**Source at audit**

[WeatherScreen.kt L271-276](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L271-L276) · [WeatherScreen.kt L339-349](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L339-L349) · [EcccWarnings.kt L61-68](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/EcccWarnings.kt#L61-L68) · [CheckApp.kt L140-149](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/displayCheck/kotlin/weather/CheckApp.kt#L140-L149) · [EcccWarningsTest.kt L29-42](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonTest/kotlin/weather/EcccWarningsTest.kt#L29-L42)
