# Reaching the local forecast on a phone

## How to repeat the comparison

Use a 360 × 640 dp content area. Replay the public Ottawa sample in English at normal text size at 16:12:12 UTC and Montréal in French at 150% at 15:37:50 UTC on 27 December 2026. Use their matching warning samples. Start at the top and scroll down by 480 dp at a time. Count the first step at which the whole action or period heading fits inside the viewport. Zero means it fits on opening. These are measurements for the samples, not limits on provider text.

Repeat with the temperature removed, with the first daytime period removed, and with a saved report reopened offline. For a new selection, stop before requesting weather. Keep the provider's remaining labels and full paragraphs in order.

## Before the layout change, with observation ages

After a request the city, reading, observation time and age, download age and description came first. The originator, licence button and full address came before Refresh and Change area. The receipt and attempt followed, then warning status, any open official bulletin, the forecast issue time and finally the local periods. A cold restart had a receipt but no attempt or saved warnings. A new selection showed the city, Get weather and Change area without a reading or forecast.

| Sample | Weather action | First period | Tonight |
| --- | ---: | ---: | ---: |
| Ottawa | 0 | 1 | 1 |
| Ottawa without temperature | 0 | 1 | 1 |
| Ottawa starting tonight | 0 | 1 | 1 |
| Ottawa offline | 0 | 1 | 1 |
| Montréal | 1 | 7 | 7 |
| Montréal without temperature | 1 | 7 | 7 |
| Montréal starting tonight | 1 | 7 | 7 |
| Montréal offline | 1 | 2 | 3 |
| Either city before request | 0 | — | — |
