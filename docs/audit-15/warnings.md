# Warning accuracy

[Weather audit #15](https://github.com/Hayzee28/Weather/issues/15) · [Audited revision](https://github.com/Hayzee28/Weather/commit/8f595c015bc20ef67429dbdb76d346f321fd856ea5e07a8e50999a238776e550)

Keep active warnings visible and check the evidence for an all-clear. Use the linked issues to record progress. The checkpoints below describe the planned work.

## A1 · Keep a newer active warning when an older empty reply arrives

[#16](https://github.com/Hayzee28/Weather/issues/16) · **Fix first**

In the Ottawa replay an empty response stamped 20:41:42 UTC displaced an active check stamped 20:50:10.837679. Both were within the ten-minute window. A later request can carry older provider data.

**CP1** · Use a fixed clock and the Montréal samples. Refresh once with an active alert, then return an empty collection eight minutes older. Set both feature counts to zero. Capture the incorrect “No alerts reported” result.

**CP2** · Compare provider timestamps within the same source, site and language. Preserve a still-valid newer notice and its original check time. Indicate the failed or outdated check. Apply this to deferred empty results as well as direct updates.

**CP3** · Exercise both forecast and warning completion orders. Suppress an older empty result if a newer city reply references the event. Match the city URL fragment to the event portion of the feature ID. Allow a newer cancellation and prevent older data from reviving it.

**CP4** · Run the common warning and refresh tests. Cover expired notices, failed forecasts, switching areas, changing language and clearing data mid-request. Confirm no warning result is saved offline.

**Coordination** · Start here. Coordinate the shared warning model with A2 ([#17](https://github.com/Hayzee28/Weather/issues/17)) and D3 ([#30](https://github.com/Hayzee28/Weather/issues/30)). Keep the controller’s request and selection guards intact.

**Relevant files** · [WeatherController.kt](../../shared/src/commonMain/kotlin/weather/WeatherController.kt) · [EcccWarnings.kt](../../shared/src/commonMain/kotlin/weather/EcccWarnings.kt) · [EcccForecast.kt](../../shared/src/commonMain/kotlin/weather/EcccForecast.kt) · [RefreshTest.kt](../../shared/src/commonTest/kotlin/weather/RefreshTest.kt) · [montreal-alerts.json](../../data/eccc/samples/montreal-alerts.json)

## A2 · Expire all-clear results when the supporting bulletin expires

[#17](https://github.com/Hayzee28/Weather/issues/17) · **High**

The reader checks the expiry of an ended bulletin when parsing it. The displayed all-clear loses that expiry and can outlive the evidence behind it. Turning the device clock back can also restore an outdated result.

**CP1** · Mark the Montréal bulletin ended and set its expiry to one minute after the check. Compare the screen with a fresh parse just before expiry, at expiry and just after it.

**CP2** · Carry the earliest relevant expiry into the all-clear state. Apply it on display and resume alongside the existing check lifetime. Keep the original check time.

**CP3** · Move the clock back after an outdated result. It must remain outdated until a valid new check. Exercise ended and cancelled bulletins, an empty collection and active notices with different expiries.

**CP4** · Run common warning tests with a fake clock and verify resume on a mobile target. Record the three boundary outcomes and confirm an ordinary empty check still ages out at ten minutes.

**Coordination** · Can reproduce alongside A1 ([#16](https://github.com/Hayzee28/Weather/issues/16)). Reconcile the warning status fields with A1 ([#16](https://github.com/Hayzee28/Weather/issues/16)) before merging. No disk storage is needed.

**Relevant files** · [EcccWarnings.kt](../../shared/src/commonMain/kotlin/weather/EcccWarnings.kt) · [Weather.kt](../../shared/src/commonMain/kotlin/weather/Weather.kt) · [WeatherScreen.kt](../../shared/src/mobileMain/kotlin/weather/WeatherScreen.kt) · [EcccWarningsTest.kt](../../shared/src/commonTest/kotlin/weather/EcccWarningsTest.kt)

## A3 · Reject alert polygons whose holes cross the outer boundary

[#18](https://github.com/Hayzee28/Weather/issues/18) · **High for malformed replies**

A synthetic Montréal polygon with two closed rings yielded an all-clear even though its hole crossed the shell. The 207 real features in the audit snapshot passed geometry checks.

**CP1** · Replace the sample geometry with a closed rectangle spanning longitudes −74 to −73 and latitudes 45 to 46. Add a closed hole spanning −76 to −73.3 and 45.4 to 45.8. Confirm the reader reports no alerts.

**CP2** · Check the relationship between the shell and each hole before using point containment. Return unavailable for invalid geometry so it cannot establish an all-clear.

**CP3** · Test a crossing hole, a hole wholly outside, and an invalid component after a valid one in a MultiPolygon. Keep valid holes, neighbouring areas and the existing boundary-point behaviour working.

**CP4** · Run the geometry cases through the warning reader with stored examples. Record which cases give an active notice, a valid empty result or unavailable.

**Coordination** · Independent of the controller work. Keep this change in geometry validation and reader tests.

**Relevant files** · [AlertGeometry.kt](../../shared/src/commonMain/kotlin/weather/AlertGeometry.kt) · [EcccWarnings.kt](../../shared/src/commonMain/kotlin/weather/EcccWarnings.kt) · [EcccWarningsTest.kt](../../shared/src/commonTest/kotlin/weather/EcccWarningsTest.kt) · [montreal-alerts.json](../../data/eccc/samples/montreal-alerts.json)
