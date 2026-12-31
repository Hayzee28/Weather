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

## After the layout change

The city and weather actions lead the screen. Warning status and any active headlines, risk, affected area and expiry precede the reading. Use **Read bulletin** or **Lire le bulletin** for the issuer, publication time and complete official text. Local periods follow the reading and its two ages, in provider order. A report beginning with tonight starts there.

The originator remains visible after the periods. **Forecast details and licence** or **Détails des prévisions et licence** reveals the issue, receipt, any attempt in this session and the selectable approved address. This works offline. Opening the external licence page takes a separate tap. If that fails, the address remains available to copy.

| Sample | Weather action | First period | Tonight |
| --- | ---: | ---: | ---: |
| Ottawa | 0 | 0 | 0 |
| Ottawa without temperature | 0 | 0 | 0 |
| Ottawa starting tonight | 0 | 0 | 0 |
| Ottawa offline | 0 | 0 | 0 |
| Montréal | 0 | 2 | 2 |
| Montréal without temperature | 0 | 2 | 2 |
| Montréal starting tonight | 0 | 2 | 2 |
| Montréal offline | 0 | 1 | 1 |
| Either city before request | 0 | — | — |

A headless Compose JVM test used the screen’s scroll action and measured the bounds of each label and the first line of its paragraph. The first full line needed the same number of scrolls as the heading in each row above. The exercise also opened the bulletin and local details, simulated a failed external link and checked an unapproved stored URL in each language. Only an explicit licence tap called the external handler. Opening details and bulletins made zero weather requests.
