# Warning reading order before #43

[WeatherScreen.kt at 2d7d5fd7](https://github.com/Hayzee28/Weather/blob/2d7d5fd7fc88a6556336ee0b8146e11efbaaede45871851c87eea6db523e41cc/shared/src/mobileMain/kotlin/weather/WeatherScreen.kt#L53-L100) puts the selected area's weather in one vertically scrolling column. The following baseline uses the source order and saved text lengths. Device scroll distances and assistive technology focus were not measured in this baseline.

## Two active notices

Replay the Vancouver sample at 2026-12-27 16:12:12 UTC. Append a synthetic notice with a different ID, area, risk and expiry. Check English and French at 360 dp and 800 dp with 150% text, then at native size.

1. The selected city and conditions appear first, followed by observation time, credit, licence link and address, actions and download times.
2. The warning title and check time precede the first headline. Each notice lists risk when supplied, area, authority, issue time and expiry. Both bodies start open.
3. Reaching the second headline requires passing the first body or pressing **Hide bulletin** / **Masquer le bulletin**. The same action collapses the second body before **Local forecast** / **Prévisions locales**. Each button uses the same wording. **Read bulletin** / **Lire le bulletin** reopens its own notice.
4. Choosing another area resets scroll to the top. Refreshing the same area keeps the scroll position, so a new warning can appear above the visible portion of the page.

In `data/eccc/samples/vancouver-alerts.json`, count the characters and line breaks in the first feature's `properties.alert_text_en` and `properties.alert_text_fr`. The first body alone places **1,381 English characters** or **1,719 French characters** before the second headline. Each contains 20 explicit line breaks before any wrapping.

## Status text in the warning card

| State | English | French |
|---|---|---|
| Active | Official alerts | Alertes officielles |
| Failed recheck while active | Latest check failed. Showing a previous warning. | Échec de la dernière vérification. Alerte précédente affichée. |
| Checking with no usable result | Checking alerts… | Vérification des alertes… |
| Unavailable | Alert information unavailable | Alertes indisponibles |
| Outdated | Alert information is out of date | Alertes périmées |
| Verified none | No alerts reported | Aucune alerte signalée |

The card appears after an attempt or a loaded forecast. A failed recheck adds its message below the previous check time and keeps the active notices. The four states without active notices have no bulletin controls.
