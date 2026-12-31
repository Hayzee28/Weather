# Weather mobile UI audit

[Tracker #40](https://github.com/Hayzee28/Weather/issues/40) · [Audited main](https://github.com/Hayzee28/Weather/commit/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e) · [Project index](../../README.md) · 31 December 2026

**25 work items · 100 checkpoints · 10 bugs and 15 improvements.** This is a plan. The checkboxes in each issue track actual progress. Priorities reflect the impact of lost reports, misleading information and difficulty completing common tasks.

## What the person using Weather should see

| Moment | First thing to see | What stays within reach |
|---|---|---|
| Open Weather | A local search field, or the saved area and the age of its report | English or French, clear search and a way back to the selected area |
| Choose an area | City, province or territory, and **Get weather** | Session-only status, saving and a short explanation of what a request reveals |
| Read the forecast | Warning status, observed temperature and its age, then today and tonight | Refresh, change area, each complete official bulletin and the ECCC credit and licence |
| Lose connection | The last usable observation with its time, what failed and which action retries it | Offline availability, original issue and receipt times, and any still-valid warning |
| Manage local data | Exactly which city, language and report will reopen | Inspect the last request, replace the saved area or clear local data in one action |

A city choice, search, language change or inspection stays local. Keep network requests manual, one optional private save, and the original wording and times from Environment and Climate Change Canada (ECCC). A missing or expired check cannot establish an all-clear. Show unknowns explicitly.

## Where to start

1. **Protect warning decisions.** Start [#41](https://github.com/Hayzee28/Weather/issues/41) in the controller and [#42](https://github.com/Hayzee28/Weather/issues/42) in geometry. Reproduce the two synthetic cases independently. In parallel, [#46](https://github.com/Hayzee28/Weather/issues/46) can repair local search and [#64](https://github.com/Hayzee28/Weather/issues/64) can make Android action checks reliable.
2. **Preserve the active session.** Coordinate [#59](https://github.com/Hayzee28/Weather/issues/59) · [#45](https://github.com/Hayzee28/Weather/issues/45) · [#49](https://github.com/Hayzee28/Weather/issues/49) · [#50](https://github.com/Hayzee28/Weather/issues/50) around the same window, selection and in-flight request. A draft search is temporary. A committed change retires obsolete replies. Confirm the single saved record stays separate with [#55](https://github.com/Hayzee28/Weather/issues/55) · [#56](https://github.com/Hayzee28/Weather/issues/56).
3. **Make the first screen readable.** Use one shared screen order for [#43](https://github.com/Hayzee28/Weather/issues/43) · [#51](https://github.com/Hayzee28/Weather/issues/51) · [#52](https://github.com/Hayzee28/Weather/issues/52) · [#53](https://github.com/Hayzee28/Weather/issues/53). Place the warning summary before detailed text, keep Refresh near the reading and distinguish observation age from download age. Preserve the licence access delivered by [#31](https://github.com/Hayzee28/Weather/issues/31). Update action and text checks in the same change as the affected control.
4. **Check the whole journey.** Build [#65](https://github.com/Hayzee28/Weather/issues/65) alongside the changes, using [#64](https://github.com/Hayzee28/Weather/issues/64) for Android selection and [#61](https://github.com/Hayzee28/Weather/issues/61) for accessible names. Include [#60](https://github.com/Hayzee28/Weather/issues/60) · [#62](https://github.com/Hayzee28/Weather/issues/62) in the layout review. Treat [#54](https://github.com/Hayzee28/Weather/issues/54) · [#63](https://github.com/Hayzee28/Weather/issues/63) as lower-priority additions. Neither is required to correct the current report or warning behaviour.

## Issue directory

| Plan | Issue | Priority | Outcome |
|---|---|---|---|
| [Official warnings](warnings.md) | A1 · [#41](https://github.com/Hayzee28/Weather/issues/41) | High | Handle conflicting alert replies with the same check time |
|  | A2 · [#42](https://github.com/Hayzee28/Weather/issues/42) | High | Keep self-crossing warning boundaries from producing an all-clear |
|  | A3 · [#43](https://github.com/Hayzee28/Weather/issues/43) | High | Show active warnings before long metadata and bulletin text |
|  | A4 · [#44](https://github.com/Hayzee28/Weather/issues/44) | Medium | Use the French ECCC name consistently on French warning cards |
| [Search and switching areas](search.md) | B1 · [#45](https://github.com/Hayzee28/Weather/issues/45) | High | Let people cancel Change area and return to their forecast |
|  | B2 · [#46](https://github.com/Hayzee28/Weather/issues/46) | High | Find Mississauga, ON and other short names with a province |
|  | B3 · [#47](https://github.com/Hayzee28/Weather/issues/47) | Medium | Make long search results easier to narrow, clear and navigate |
|  | B4 · [#48](https://github.com/Hayzee28/Weather/issues/48) | Medium | Explain why a listed area cannot be selected |
|  | B5 · [#49](https://github.com/Hayzee28/Weather/issues/49) | Medium | Keep an unfinished search and language through phone rotation |
|  | B6 · [#50](https://github.com/Hayzee28/Weather/issues/50) | High | Switch English and French without losing the only usable report |
| [Forecast and refresh](forecast.md) | C1 · [#51](https://github.com/Hayzee28/Weather/issues/51) | High | Show how old the temperature actually is |
|  | C2 · [#52](https://github.com/Hayzee28/Weather/issues/52) | High | Put today, tonight and Refresh within easy reach |
|  | C3 · [#53](https://github.com/Hayzee28/Weather/issues/53) | High | Make refresh progress and retry actions unambiguous |
|  | C4 · [#54](https://github.com/Hayzee28/Weather/issues/54) | Low | Let people expand the remaining forecast already on the device |
| [Offline use and privacy](offline.md) | D1 · [#55](https://github.com/Hayzee28/Weather/issues/55) | High | Distinguish a saved area from a report that is ready offline |
|  | D2 · [#56](https://github.com/Hayzee28/Weather/issues/56) | High | Show when Clear is working, complete or needs another try |
|  | D3 · [#57](https://github.com/Hayzee28/Weather/issues/57) | Medium | Explain what the last weather request sent in plain language |
|  | D4 · [#58](https://github.com/Hayzee28/Weather/issues/58) | Medium | Show a useful starting screen while saved weather is opening |
| [Mobile layout and accessibility](mobile.md) | E1 · [#59](https://github.com/Hayzee28/Weather/issues/59) | High | Keep a manual refresh alive through Android rotation |
|  | E2 · [#60](https://github.com/Hayzee28/Weather/issues/60) | Medium | Follow the device theme and keep warnings legible in dark mode |
|  | E3 · [#61](https://github.com/Hayzee28/Weather/issues/61) | High | Make the screen navigable by headings, keyboard and spoken controls |
|  | E4 · [#62](https://github.com/Hayzee28/Weather/issues/62) | Medium | Adapt the layout to compact phones, large text and tablet windows |
|  | E5 · [#63](https://github.com/Hayzee28/Weather/issues/63) | Low | Make Weather recognizable in the Android launcher and recent apps |
| [Interaction checks](verification.md) | F1 · [#64](https://github.com/Hayzee28/Weather/issues/64) | High | Stop Android checks from matching the saved city or the wrong button |
|  | F2 · [#65](https://github.com/Hayzee28/Weather/issues/65) | High | Prove the mobile controls work with real taps and keyboard input |

## Evidence and limits

The local copy of all 132 tracked files matched the Git tree of the audited revision. The review followed the Android and Apple launchers, shared screen and reader, catalogue generation, warning checks, device storage, sample data, tests and workflows. The [earlier audit](../audit-15/README.md) and its [merged repairs](https://github.com/Hayzee28/Weather/pull/37) are the baseline. Desktop JVM and JavaScript exercise shared code only. [Apple PR #39](https://github.com/Hayzee28/Weather/pull/39) was reviewed separately at [4209e2601f15](https://github.com/Hayzee28/Weather/commit/4209e2601f153aa29985ec3cdaef5c7145d832fbb47491562ae4883840f89ca1). Its device packaging and tests are outside the main snapshot.

| Evidence | Result from this audit |
|---|---|
| Offline catalogue regeneration | [Coverage](../coverage.md) matched. 847 areas, 819 selectable. Of the 28 gaps, 11 lack an index point, 13 lack an item and four lack a forecast. |
| Python tests | 13 of 13 catalogue tests and 11 of 11 acceptance-tool tests passed. These exercise the data and test helpers. |
| Search replay | Apply the current folding and ranking rules to both names of each qualified row, first with the official name and region, then removing the parentheses and their contents. The shortened region-qualified query missed the same 50 rows in both languages. Of those, 47 have forecast routes. See [#46](https://github.com/Hayzee28/Weather/issues/46). |
| Saved examples | Each of the 14 city JSON examples contains 13 periods. The [Vancouver bulletin](../../data/eccc/samples/vancouver-alerts.json) has 1,381 characters in English and 1,719 in French. Counts describe the saved examples and may change with the next capture. |
| Synthetic checks | A separate replay of the point-in-ring calculation confirmed the crossing and outside result in [#42](https://github.com/Hayzee28/Weather/issues/42). The actual Android Python search helper matched a saved-city footer and the first duplicate retry button in [#64](https://github.com/Hayzee28/Weather/issues/64). The equal-time alert conflict in [#41](https://github.com/Hayzee28/Weather/issues/41) comes from tracing the controller. No incident involving a live warning is asserted. |
| Remaining evidence | The findings about layout, spoken output, focus, rotation and slow operations come from code and existing tests. No new Kotlin build, emulator, simulator, physical-device test or live forecast call was run for this audit. Verify each proposed change in its own review. |

### Repeat the offline checks

```sh
python3 -B tools/catalogue/catalogue.py --check
python3 -B -m unittest discover -s tools/catalogue -v
python3 -B -m unittest discover -s tools/acceptance -v
```

Use the [shared build commands](../foundation.md), [mobile acceptance steps](../acceptance.md), [local storage behaviour](../local-data.md) and [reader checks](../reader.md) for the affected work. Use public samples and controlled time for repeatability. Keep live requests and physical hardware results separate. Maintain the existing hardware records in [#7](https://github.com/Hayzee28/Weather/issues/7) · [#38](https://github.com/Hayzee28/Weather/issues/38).

### Review each change

Start from current main. Use one implementation issue per branch and PR, with a commit for each verified checkpoint. Preserve the individual commits. Record before-and-after steps, actual results and any unrun checks in that issue. Keep sensitive requests, screen dumps and personal locations out of public evidence. Merging the plan does not complete any implementation checkpoint.
