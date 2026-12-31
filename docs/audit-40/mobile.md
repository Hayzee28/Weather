# Mobile layout and accessibility

[Weather UI audit #40](https://github.com/Hayzee28/Weather/issues/40) · [Project index](../../README.md) · [Audited source](https://github.com/Hayzee28/Weather/tree/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e)

Keep the same tasks usable across screen sizes, interruptions, input methods and themes.

These 5 plans record the audit findings. Use the linked issues to track implementation. Commit each checkpoint separately with its evidence. Keep unverified work open.

## E1 · Keep a manual refresh alive through Android rotation

[#59](https://github.com/Hayzee28/Weather/issues/59) · **High priority** · Mobile layout and accessibility

The production weather button launches work in the screen’s coroutine scope. Activity recreation can cancel that work, and the controller clears loading without a user-facing failure. The [#28](https://github.com/Hayzee28/Weather/issues/28) rotation fixture launches from its own independent scope, so it bypasses this specific risk.

**How to see it**

Tap Get weather with the forecast and warnings held by test replies. Rotate before either returns, then release both. Repeat after only one has returned. Compare this with the independent launch in Rotation.kt.

### Checkpointed blueprint

- [ ] **CP1** · Drive the same button and lifetime as the normal app with delayed sample transport. Recreate the activity in the same process. Record request counts, terminal state and which reply was retained.
- [ ] **CP2** · Give the explicit operation the lifetime of the retained window session. Keep UI references out of the task, dispose of it when the session ends and prevent a recreated screen from starting a second request.
- [ ] **CP3** · Preserve invalidation when Clear, a committed area switch or a superseding choice occurs. Test both reply orders, a timeout, double tap and rotation during a cache write. Verify stale work cannot revive state.
- [ ] **CP4** · Run the actual button path through portrait, landscape and back. Show one attempt per endpoint and a settled success or visible failure. Cold launch must restore only opted-in data. Keep the Apple launchers building.

**Source at audit**

[WeatherScreen.kt L39-42](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L39-L42) · [WeatherScreen.kt L76-90](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L76-L90) · [WeatherController.kt L137-199](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/commonMain/kotlin/weather/WeatherController.kt#L137-L199) · [MainActivity.kt L13-25](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/androidApp/src/main/kotlin/weather/MainActivity.kt#L13-L25) · [Rotation.kt L20-52](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/displayCheck/android/Rotation.kt#L20-L52)

---

## E2 · Follow the device theme and keep warnings legible in dark mode

[#60](https://github.com/Hayzee28/Weather/issues/60) · **Medium priority** · Mobile layout and accessibility

The shared screen uses a single light colour scheme with fixed white fields and alert surfaces. Android also requests a light launch theme. Changing the device theme does not select a dark Weather palette.

**How to see it**

Switch the device between light and dark while viewing the picker, an unavailable result, the Vancouver alert, a saved report and a failed refresh. Compare the launch frame, system bars, field, card text and buttons.

### Checkpointed blueprint

- [ ] **CP1** · Inventory actual foreground and background pairs for both themes, including gradients, input hints, disabled areas, focus, links, warning levels and errors. Record measured contrast at the least readable part of each surface.
- [ ] **CP2** · Use shared theme colours for ordinary surfaces, controls and statuses. Follow the device setting without saving another preference. Preserve a clear identity and text cues for warnings in both themes.
- [ ] **CP3** · Align the Android starting window and system bars with the active theme. Check the shared Apple view in both appearances. Keep landmarks, names and behaviour consistent when the theme changes.
- [ ] **CP4** · Verify light and dark samples with normal and enlarged text. Record contrast and visible focus for important text and controls. Switch theme mid-search and mid-refresh and check that state, files and request counts remain correct.

**Source at audit**

[WeatherScreen.kt L30-36](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L30-L36) · [WeatherScreen.kt L58-62](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L58-L62) · [WeatherScreen.kt L175-179](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L175-L179) · [WeatherScreen.kt L326-343](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L326-L343) · [AndroidManifest.xml L3-5](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/androidApp/src/main/AndroidManifest.xml#L3-L5) · [docs/product.md](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/docs/product.md)

---

## E3 · Make the screen navigable by headings, keyboard and spoken controls

[#61](https://github.com/Hayzee28/Weather/issues/61) · **High priority** · Mobile layout and accessibility

Headings use visual styling with no explicit section semantics. Repeated bulletin controls share the same wording and the screen supplies no contextual expansion state. Important results change asynchronously while the clock also updates. The actual spoken behaviour needs verification.

**How to see it**

Navigate by headings and controls with two notices, then expand request details, retry a failed save and change area. Check whether a person can identify the target without reading the entire page again.

### Checkpointed blueprint

- [ ] **CP1** · Inspect the accessibility tree and keyboard order for search, results, conditions, alerts, periods, saved area and local controls. Record which native roles already work and where an action lacks context.
- [ ] **CP2** · Mark meaningful headings and group related values. Give repeated actions concise localized names, expanded state and notice identity. Keep decorative drawings quiet and avoid duplicating the built-in control announcements.
- [ ] **CP3** · Move focus predictably after a choice, cancellation, error recovery, disclosure and Clear. Announce important new results, warning changes and failures once without reading the ticking age repeatedly or interrupting text entry.
- [ ] **CP4** · Exercise keyboard-only and touch navigation plus Android and Apple accessibility trees in both languages. Verify focus visibility, activation, return paths and no focus traps. Record actual TalkBack or VoiceOver observations separately from automated results and reuse [#38](https://github.com/Hayzee28/Weather/issues/38) for Apple hardware evidence.

**Source at audit**

[WeatherScreen.kt L46-57](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L46-L57) · [WeatherScreen.kt L113-130](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L113-L130) · [WeatherScreen.kt L329-358](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L329-L358) · [LocalControls.kt L23-58](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/LocalControls.kt#L23-L58) · [docs/engineering.md](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/docs/engineering.md)

---

## E4 · Adapt the layout to compact phones, large text and tablet windows

[#62](https://github.com/Hayzee28/Weather/issues/62) · **Medium priority** · Mobile layout and accessibility

The app uses the same vertically scrolling column capped at 760 dp across devices. The title shares a row with the language control and the temperature uses a large fixed text style. Current layout probes measure individual text but do not establish how usable the full page is with a keyboard or a split window.

**How to see it**

Compare a compact portrait phone, a short landscape window and a wide tablet with the long French La Fourche label, a negative decimal temperature and the keyboard open. This is a layout review, with no specific clipping failure claimed.

### Checkpointed blueprint

- [ ] **CP1** · Record how many actions and scrolls reach the area picker, first warning, Refresh and tonight at each size. Include enlarged text, display scaling, safe areas, keyboard and long bilingual labels.
- [ ] **CP2** · Allow header, language control, temperature and actions to wrap or stack when space is tight. Keep touch targets distinct and the active field and focused action reachable above the keyboard.
- [ ] **CP3** · Use available width to pair related sections when readable and return to one column in a narrow window. Preserve the same warning priority, logical reading order and one controller through resizing.
- [ ] **CP4** · Exercise compact, wide, split and rotated windows in both languages. Check actual bounds, overlap, scrolling, focus and touch access with long notices and URLs. Preserve draft, selected city and in-flight work. Keep example dimensions as test cases.

**Source at audit**

[WeatherScreen.kt L58-64](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L58-L64) · [WeatherScreen.kt L136-178](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L136-L178) · [WeatherScreen.kt L253-272](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L253-L272) · [CheckApp.kt L154-181](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/shared/src/displayCheck/kotlin/weather/CheckApp.kt#L154-L181) · [docs/acceptance.md](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/docs/acceptance.md)

---

## E5 · Make Weather recognizable in the Android launcher and recent apps

[#63](https://github.com/Hayzee28/Weather/issues/63) · **Low priority** · Mobile layout and accessibility

The Android manifest has no app-specific icon reference. Its one label combines both languages. This makes the test build harder to distinguish on a crowded home screen. The separate Apple project already has its own packaging work in [#39](https://github.com/Hayzee28/Weather/pull/39).

**How to see it**

Inspect the current Android package resources, then install a test build in English and French. Record its launcher and recent-apps presentation on the test launcher.

### Checkpointed blueprint

- [ ] **CP1** · Inspect the packaged label and icon choices on supported launchers, including the minimum supported Android configuration. Check the existing app identity and permission list.
- [ ] **CP2** · Provide an original, recognizable Weather launcher mark with an adaptive treatment and appropriate fallback. Keep the mark independent of current weather and avoid official government branding.
- [ ] **CP3** · Provide concise English and French Android display labels using platform resources. Preserve the package identifier, entry point, private storage, backup policy and permissions. Keep Apple files separate.
- [ ] **CP4** · Inspect the built APK and verify the launcher, recent apps and opening screen in both locales. Check common icon masks and ensure an in-place compatible update preserves a saved test area.

**Source at audit**

[AndroidManifest.xml L1-12](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/androidApp/src/main/AndroidManifest.xml#L1-L12) · [strings.xml](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/androidApp/src/main/res/values/strings.xml) · [androidApp/build.gradle.kts L6-15](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/androidApp/build.gradle.kts#L6-L15) · [androidApp/launch-check.sh](https://github.com/Hayzee28/Weather/blob/15ddbcf2bbd4b5258bd1cfac6762b8d859e22bd1540a6b6c58fc31439fb2921e/androidApp/launch-check.sh)
