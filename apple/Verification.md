# Apple build evidence for #38

## Base

The base is `15ddbcf2bbd4`. Its Git tree `b7e430827383` is identical to `1aa2da5c3f1f`, the [verified run for #37](https://github.com/Hayzee28/Weather/actions/runs/52181941112). This establishes the following **baseline only**. Record fresh candidate evidence in the PR.

| Check | Baseline |
| --- | --- |
| Catalogue and acceptance | 13 + 11 Python checks. Regeneration found 819 routes and 28 gaps in 847 locations. |
| Shared tests | 86 Android local, 83 JVM, 83 Node.js, 86 iOS simulator |
| Layout harness | 33 layouts apiece on Android, iPhone and iPad |
| Delivery | Standard Android debug APK, digest and BUILD.txt. Android live verification and Apple simulator startup. |

The starting tree contains no Linux or Windows installer. Both use the desktop JVM tests for portability. There were no open platform PRs at branch creation. Check the latest integration base again before merging. Keep Android device acceptance under #7.

Use [the foundation commands](../docs/foundation.md) and [acceptance steps](../docs/acceptance.md) for comparison. Keep live, simulated, physical and repeatable results separate. Only record public sample data and aggregate results.

## CP9.1 · Signed iPhone and live data

Use the [device instructions](README.md) on a disposable test installation. Record model, OS, Git revision, version/build, executable or IPA digest and installation route. Keep device IDs, addresses, credentials and raw captures off GitHub.

- [ ] Verify the signed product for this device. Install it, launch it from the home screen and confirm the empty picker, with no location or account prompt.
- [ ] Search Ottawa, request weather, switch to Montréal by typing Montreal, and request weather again. Check the local observation and issue time, temperature, periods and warnings against the [same official Montréal issuance](https://weather.gc.ca/en/location/index.html?coords=45.51,-73.55). Compare advisories separately. A provider outage leaves the comparison open.
- [ ] Note the successful download time. Wait for the next second, refresh once and confirm a later accepted receipt for the same area. Report any explicit retry separately. Confirm the request details correspond to the chosen location and purpose.
- [ ] In French and English, verify VoiceOver speaks the city, reading, time, alert status and controls in order. Test error focus, a long bulletin when available, lock/unlock and background return. A retained session should not cause an automatic fetch.

## CP9.2 · Recovery, update and deletion

- [ ] Save the accepted area. Terminate Weather and disable all network access including Wi-Fi. Relaunch from the home screen. Confirm a cached label and age, the same download time, unavailable warning status and no last-request details.
- [ ] Reconnect and refresh. Confirm a new receipt. Switch away without replacing the save, terminate and verify the original area returns. Explicitly replace it and verify only the replacement returns.
- [ ] Clear all local data, terminate and reopen offline. Confirm no saved selection, request, warning or cached report. Reconnect and save a fresh test report.
- [ ] Install a higher build with the same identity over the first app without removing it. Reopen offline and check the saved area and receipt again. Clear, force quit and reopen once more. A failed deletion must be visible.

## CP9.3 · Signed iPad and device record

Repeat CP9.1 and CP9.2 on the iPad. With a session-only selection and then a saved report, rotate, narrow and widen the app alongside another window, show the keyboard and change Dynamic Type. Confirm the same city, readable text, reachable controls and no extra requests. Check spoken navigation and recovery after returning from the background.

Copy this table into the review. Keep the physical results separate from simulated runs.

| Hardware | Model, OS and build identity | Live and first refresh | Offline, update and reset | Window and VoiceOver |
| --- | --- | --- | --- | --- |
| iPhone | Pending | Unverified | Unverified | Unverified |
| iPad | Pending | Unverified | Unverified | Unverified |

## CP10 · Isolation and rollback

1. Compare the PR with the latest base. Review every path outside `apple/`. Expected exceptions are `.github/workflows/apple-device.yml`, `shared/build.gradle.kts` and Apple source sets under `shared/src/ios*`. The only new device target is iosArm64. The audit flag is opt-in. Keep the existing APK identity, output names, signing and desktop jobs independent.
2. Run the existing foundation workflow and the Apple device workflow. Check the standard Android package, Android replay, JVM on both Windows and Linux, JS, legacy Apple launch and all layout counts. Verify offline and live totals separately. Use the PR tokens `[live-weather]` and `[live-apple]` for the two explicit live comparisons. Repeat any native desktop packaging that now exists.
3. For rollback, revert this PR's merge in a separate review branch. For a merge commit use `git revert -m 1 <merge-commit>` with the mainline parent verified first. Preserve concurrent work and the pre-existing Apple simulator files. Rerun the original foundation checks. Do not reset main, overwrite a platform package or remove installed apps.
4. A source revert does not roll back already installed apps. For a device regression, rebuild the last compatible Apple source using the same identifier, signing team and a higher build number. Exercise the saved-area upgrade before distributing it. Never downgrade a stored format by deleting an unreadable save.
