# Interaction checks

[Weather UI audit #40](https://github.com/Hayzee28/Weather/issues/40) · [Project index](../../README.md) · [Audited source](https://github.com/Hayzee28/Weather/tree/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e)

Prove a control worked by checking the resulting screen and state. Keep layout measurement and device evidence distinct.

These 2 plans record the audit findings. Use the linked issues to track implementation. Commit each checkpoint separately with its evidence. Keep unverified work open.

## F1 · Stop Android checks from matching the saved city or the wrong button

[#64](https://github.com/Hayzee28/Weather/issues/64) · **High priority** · Interaction checks

The live helper accepts the first substring match. The privacy helper also scans other packages and can reuse an old dump. A test may tap the wrong control or treat saved-area text as proof of the active selection. The first-refresh receipt check from [#32](https://github.com/Hayzee28/Weather/issues/32) still provides independent evidence.

**How to see it**

In an offline call to `live-check.py`’s `find`, supply a saved Montréal footer and an active Ottawa heading. Looking for Montréal, QC returns the footer. Supply two Try again buttons and it returns the first bounds. Both matches were reproduced with synthetic rows, without an emulator.

### Checkpointed blueprint

- [ ] **CP1** · Add negative tests for a footer-only match, duplicate actions, another package, an interrupted dump, stale bounds, a disabled target and an unchanged state after tapping. Keep genuine substring searches for prose separate.
- [ ] **CP2** · Read a fresh app-scoped tree for each interaction. Identify the intended heading or actionable control by role, context and exact accessible label or stable identifier. Reject ambiguity and non-interactive bounds, accounting for labelled children of clickable parents.
- [ ] **CP3** · Scroll within the actual viewport and re-find the target. Wait for an action-specific result, such as a changed selection, newer accepted receipt or verified deletion. Retain existing traffic counts, malformed-response checks and explicit retry evidence.
- [ ] **CP4** · Run the offline harness tests and replay on a disposable Android emulator. Demonstrate wrong-city and no-op controls fail. Keep UI dumps private and record live checks separately from deterministic replay.

**Source at audit**

[androidApp/live-check.py L20-83](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/androidApp/live-check.py#L20-L83) · [androidApp/privacy-check.py L17-41](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/androidApp/privacy-check.py#L17-L41) · [androidApp/rotation-check.py L35-46](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/androidApp/rotation-check.py#L35-L46) · [tools/acceptance/test_live.py](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/tools/acceptance/test_live.py)

---

## F2 · Prove the mobile controls work with real taps and keyboard input

[#65](https://github.com/Hayzee28/Weather/issues/65) · **High priority** · Interaction checks

The shared display suite measures text, including off-screen paragraphs. It forces request details open and calls the controller directly for save, retry and erase. Those checks are useful but cannot prove that each UI action is visible, operable or wired to the correct handler. The Android rotation and live scripts cover a subset separately.

**How to see it**

Leave a label in a disposable test build but disconnect its button action. The controller exercise bypasses the button. Compare measured text with an actual tap followed by a check of the saved file or screen change.

### Checkpointed blueprint

- [ ] **CP1** · Map existing layout, Android interaction and Apple PR [#39](https://github.com/Hayzee28/Weather/pull/39) tests to the user flows. Reuse existing coverage and identify missing user actions. Separate the tests that measure content from those that prove successful interaction.
- [ ] **CP2** · Drive a deterministic picker-to-forecast path through normal controls with isolated sample transport. Include keyboard navigation, Change area and Cancel, two warning disclosures, language switch and a failed weather check.
- [ ] **CP3** · Operate save, replace, read retry, request details and Clear from their default collapsed or visible states. Check the resulting screen and private test state. Verify a disconnected action, inaccessible control and missing localized warning fail the right case.
- [ ] **CP4** · Run phone and tablet scenarios in English and French with enlarged text, compact and wide layouts, both themes and keyboard open where relevant. Keep per-device case verification, reject missing or repeated cases, and report hardware, simulator and live evidence separately.

**Source at audit**

[CheckApp.kt L24-35](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/displayCheck/kotlin/weather/CheckApp.kt#L24-L35) · [CheckApp.kt L83-151](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/displayCheck/kotlin/weather/CheckApp.kt#L83-L151) · [CheckApp.kt L154-183](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/displayCheck/kotlin/weather/CheckApp.kt#L154-L183) · [tools/acceptance/verify_display.py](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/tools/acceptance/verify_display.py) · [tools/acceptance/test_display.py](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/tools/acceptance/test_display.py) · [docs/acceptance.md](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/docs/acceptance.md)
