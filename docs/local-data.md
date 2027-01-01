# Saving one area and checking requests

The picker searches on the device. Choosing an area or switching language does not request weather. **Get weather**, **Refresh** and **Retry weather** contact ECCC for the selected forecast and warnings. **Retry reading saved area** and **Retry saving** only access device storage. ECCC sees your IP address and requested area. One request identifies the forecast by its public item ID. The other checks alerts at the area’s public forecast point. The coordinates in that address come from the bundled catalogue. Your GPS position, search text and display language stay off both requests. ECCC supplies both languages together.

**Change area** opens a draft. Use **Back to forecast** or Android Back to cancel. The current request can finish while you browse. The saved area button identifies its language and whether it has an offline report.

A language switch uses independently checked wording from the same download. If only the original is usable, Weather names its language and keeps it visible. A switch supersedes pending replies and preserves already accepted observation, issue, download and bulletin times. Only the explicitly saved language survives a restart.

## Check the offline copy

Look below the weather action for the saved city, province or territory and language. **Area only** means that a cold launch can recover the selection without a forecast. **This forecast is available offline** means the report and download time match the confirmed file. An earlier or different report shows its own receipt in the saved area’s local time. A failed read leaves availability unknown and blocks saving until recovery or a successful Clear.

A read retry never saves the live view. If it uncovers the same selection with a missing or different download, **Save this forecast** updates the one private copy. When replacing a city or language, check the change described above the button. Saving an area without a report removes the previous report. A failed replacement keeps the previous copy. A forecast displayed only as a fallback in the original language cannot be saved as a translation.

## What survives a restart

| Action | Result |
| --- | --- |
| Choose an area and request weather | The current selection and result stay in memory by default. |
| Save this area | The device remembers the source, site ID, language and latest accepted forecast, if available. Future successful downloads for this exact selection update that one slot. |
| Choose another area or language | The previous save remains intact. **Replace saved area** changes the slot and discards the previous report. |
| Reopen without network access | The saved report is labelled as cached. The reading shows its local observation time and elapsed age. The download has its own age. A missing or future observation time leaves the observation age unknown. The last attempt belongs to the current session. |
| Show last request | See the last attempt, even if it failed. The panel names the requested area, check, server and time in that area. After a city switch, **Earlier area** identifies the original request. Select the full address, site code, display language or UTC time to copy it. Opening the panel stays offline. A new attempt replaces the previous one. Clear and restart discard it. |
| Clear all local data | One tap resets the search, selection and language, discards request details and invalidates pending requests. The picker returns after the saved file and any pending replacement have been processed. |
| Retry clearing local data | A failed removal may leave the saved area or forecast on the device. Weather keeps the retry in the original language and blocks saving until the removal succeeds. |

While clearing, the working message replaces the controls, including through a rotation. A completion message confirms removal. Starting another search dismisses that message. The message and its language are never written to the file.

A timeout, service failure or invalid reply leaves an earlier usable report and its download time intact. A damaged report can leave a verified selection for retry. Unreadable or unsupported records cannot select a different site. Cached weather never establishes a current all-clear.

## Device storage

Android uses the app's no-backup directory with app backup disabled. Apple uses a private Application Support subdirectory marked as excluded from backup. If that directory cannot be prepared, storage reports an error. There is no shared-directory fallback. A bounded, versioned JSON file is replaced by renaming a temporary file in the same directory. The file depends on OS app isolation. Clear removes app-owned state and cannot erase the provider's network records.

## Checks

The [shared tests](../shared/src/commonTest/kotlin/weather) use a controlled clock, original ECCC examples and delayed responses. The [mobile file tests](../shared/src/mobileTest/kotlin/weather/PrivateWeatherFileTest.kt) reopen real files in a temporary directory on Android's local test runtime and the iOS simulator target. See [build commands](foundation.md).

The [live check](acceptance.md) uses a disposable emulator, switching from Ottawa to Montréal. The network audit uses only Montréal. After the normal APK is uploaded and exercised, the workflow builds with `-PweatherTrafficCheck=true`. Only that build adds an OkHttp network interceptor to the Android weather client. It checks both outgoing HTTPS GETs against expected destinations, methods, paths, query parameters, empty bodies and allowed header values. The [emulator script](../androidApp/privacy-check.py) checks traffic counts before and after selection, restart, explicit request and reset. It prints only aggregate outcomes. Keep the UI dumps and raw traffic out of artifacts.

This audit covers the Android weather client and the APK permission list. It does not capture other processes, exercise a physical phone or inspect Apple network traffic. Provider availability affects the live check. The deterministic tests run separately.
