# Weather audit repair plan

[Audit #15](https://github.com/Hayzee28/Weather/issues/15) · [Audited build 8f595c015bc2](https://github.com/Hayzee28/Weather/commit/8f595c015bc20ef67429dbdb76d346f321fd856ea5e07a8e50999a238776e550) · [Project index](../../README.md)

**Keep this build in testing.** The 27 December 2026 audit found that an older empty response could hide an active warning and that unusable forecasts could replace saved weather. The checks also found a local-date disagreement between JVM and JS. Physical Android acceptance stays separate in [#7](https://github.com/Hayzee28/Weather/issues/7).

The 20 issues below contain 80 checkpoints. Use the issue checkboxes for live progress. This directory records the plan at the time of the audit. The A–E keys below apply only to this audit and CP1–CP4 restart for each issue.

## Start in parallel

| Area | First work | Coordinate before merging |
|---|---|---|
| Warnings | Start [#16](https://github.com/Hayzee28/Weather/issues/16). Test [#18](https://github.com/Hayzee28/Weather/issues/18) independently in geometry. | Settle the warning state in [#16](https://github.com/Hayzee28/Weather/issues/16) and [#17](https://github.com/Hayzee28/Weather/issues/17) before integrating [#30](https://github.com/Hayzee28/Weather/issues/30). |
| Forecasts | Reproduce [#19](https://github.com/Hayzee28/Weather/issues/19) and [#20](https://github.com/Hayzee28/Weather/issues/20) from the same saved samples. | Agree on one check for accepting a download. Reuse it in [#26](https://github.com/Hayzee28/Weather/issues/26) at the original receipt time. |
| Local time | Compare runtimes in [#21](https://github.com/Hayzee28/Weather/issues/21). Validate input names separately in [#22](https://github.com/Hayzee28/Weather/issues/22). | Rerun [#19](https://github.com/Hayzee28/Weather/issues/19) and [#20](https://github.com/Hayzee28/Weather/issues/20) at local midnight after [#21](https://github.com/Hayzee28/Weather/issues/21). |
| Test coverage | Start [#33](https://github.com/Hayzee28/Weather/issues/33) or [#35](https://github.com/Hayzee28/Weather/issues/35) without waiting for app changes. | Keep [#32](https://github.com/Hayzee28/Weather/issues/32) opt-in. Include the new controls from [#27](https://github.com/Hayzee28/Weather/issues/27), [#30](https://github.com/Hayzee28/Weather/issues/30) and [#31](https://github.com/Hayzee28/Weather/issues/31) in [#34](https://github.com/Hayzee28/Weather/issues/34). |

Keep the warning-order fix first in the shared refresh controller. Work on forecast fixtures and time rules can proceed alongside it. For storage, start with [#25](https://github.com/Hayzee28/Weather/issues/25) and [#27](https://github.com/Hayzee28/Weather/issues/27). Agree on how to compare the current selection and receipt for [#23](https://github.com/Hayzee28/Weather/issues/23) and [#24](https://github.com/Hayzee28/Weather/issues/24) before integrating the Android lifecycle changes in [#28](https://github.com/Hayzee28/Weather/issues/28). Apple directory setup in [#29](https://github.com/Hayzee28/Weather/issues/29) can proceed independently.

## Issue directory

| Plan | Issue | Outcome | Priority or scope |
|---|---|---|---|
| [Warning accuracy](warnings.md) | A1 · [#16](https://github.com/Hayzee28/Weather/issues/16) | Keep a newer active warning when an older empty reply arrives | Fix first |
|  | A2 · [#17](https://github.com/Hayzee28/Weather/issues/17) | Expire all-clear results when the supporting bulletin expires | High |
|  | A3 · [#18](https://github.com/Hayzee28/Weather/issues/18) | Reject alert polygons whose holes cross the outer boundary | High for malformed replies |
| [Forecasts and local time](forecasts.md) | B1 · [#19](https://github.com/Hayzee28/Weather/issues/19) | Reject partial forecasts that leave no usable local period | Fix first |
|  | B2 · [#20](https://github.com/Hayzee28/Weather/issues/20) | Prevent obsolete forecasts from receiving a fresh download time | Fix first |
|  | B3 · [#21](https://github.com/Hayzee28/Weather/issues/21) | Align local dates and forecast periods across JVM, JS and mobile | Fix first |
|  | B4 · [#22](https://github.com/Hayzee28/Weather/issues/22) | Catch invalid time zones before publishing the catalogue | Maintenance |
| [Saved areas and recovery](storage.md) | C1 · [#23](https://github.com/Hayzee28/Weather/issues/23) | Show the recovered report when a saved-area retry succeeds | Medium |
|  | C2 · [#24](https://github.com/Hayzee28/Weather/issues/24) | Reconcile a delayed save after leaving and reselecting a city | Medium |
|  | C3 · [#25](https://github.com/Hayzee28/Weather/issues/25) | Require a new choice when two valid saved site IDs conflict | Medium |
|  | C4 · [#26](https://github.com/Hayzee28/Weather/issues/26) | Reject incomplete saved forecasts while retaining a verified area | Medium |
|  | C5 · [#27](https://github.com/Hayzee28/Weather/issues/27) | Protect an unreadable saved area from accidental replacement | Data protection |
| [Mobile sessions and presentation](mobile.md) | D1 · [#28](https://github.com/Hayzee28/Weather/issues/28) | Keep a session-only city through Android activity recreation | Mobile verification |
|  | D2 · [#29](https://github.com/Hayzee28/Weather/issues/29) | Retry Apple private-directory setup after a transient failure | Mobile recovery |
|  | D3 · [#30](https://github.com/Hayzee28/Weather/issues/30) | Display the provider’s warning risk level in English and French | Warning presentation |
|  | D4 · [#31](https://github.com/Hayzee28/Weather/issues/31) | Make the ECCC source and licence accessible on live and saved forecasts | Before distribution |
| [Test coverage](verification.md) | E1 · [#32](https://github.com/Hayzee28/Weather/issues/32) | Prove the first live Refresh actually accepted a new report | Acceptance checks |
|  | E2 · [#33](https://github.com/Hayzee28/Weather/issues/33) | Verify the expected XML test suites for each build target | Acceptance checks |
|  | E3 · [#34](https://github.com/Hayzee28/Weather/issues/34) | Exercise save, request details and erase in the mobile display checks | Acceptance checks |
|  | E4 · [#35](https://github.com/Hayzee28/Weather/issues/35) | Fail the Android traffic check when warning revalidation is missing | Acceptance checks |

## Evidence for each issue

1. Start from current main on a branch for one issue. Reproduce the reported behaviour or demonstrate the gap in the existing check. Use [stored public examples](../../data/eccc/samples/) and a controlled clock where possible.
2. Keep the change and its regression tests together. Use separate commits for reusable test fixtures, the fix with tests, and follow-up coverage when each step is independently reviewable. Preserve those commits during review and merge.
3. Record the commands, environment and before-and-after results in the PR. Distinguish offline replay, opt-in live checks, simulator runs and physical-device evidence. Leave unrun checkpoints unchecked. Keep personal data and raw traffic out of logs.
4. Link the PR to its own issue. Keep the parent audit open while any finding remains unresolved. Update the issue after verification and leave the PR for review.

## Where to run checks

| Scope | Entry point |
|---|---|
| Common Kotlin | `./gradlew :shared:jvmTest :shared:jsNodeTest` |
| Android local tests | `./gradlew :shared:testDebugUnitTest` |
| iOS simulator shared tests on Apple silicon | `./gradlew :shared:iosSimulatorArm64Test` |
| Catalogue | `python3 -B -m unittest discover -s tools/catalogue -v` and `python3 -B tools/catalogue/catalogue.py --check` |
| Display, traffic, APK and device checks | [Acceptance checklist](../acceptance.md) and [workflow](../../.github/workflows/foundation.yml) |

See [build prerequisites](../foundation.md), [reader behaviour](../reader.md), [saved data](../local-data.md) and the [engineering workflow](../engineering.md). Counts from the original audit describe that snapshot. Compare results against the intended cases for the current build.
