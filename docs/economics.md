# Is a Canadian weather tool worth building?

[Project index](../README.md) · [Data flows](data-sovereignty.md) · [Product plan](product.md)

**Proposed decision for 20 December 2026** · Try a small public demonstration. Keep the useful forecast free. Spend more only when people return to use it or a specific customer wants to pay for a workflow.

All figures are **Canadian dollars**. These are planning scenarios. No installs, sales, customer commitments, funding or build times are claimed.

## Three ways to win

1. **Personal utility and the flex.** A working forecast, a reusable extension skeleton and a public demonstration of what leaves the device have value even at $0 revenue and 20 installs. A visitor should be able to see the forecast request, reproduce it and challenge the claims.
2. **Distribution.** Publish the investigation and a usable alternative together. Give each release a stable public link back to the project and its creator. A journalist, privacy advocate, Canadian community, contributor or prospective client can find that work long after a promoted post expires.
3. **Sustainable maintenance.** Test willingness to pay for planning features or customization. Keep forecasts, official warnings and privacy protections outside the paywall.

The original subjective scores were 9/10 each for personal utility, investigative value and feasibility, 3/10 for standalone extension profitability, 5/10 for consumer subscriptions and 8/10 for specialized tools. Use these scores to rank priorities. They do not predict success. The main opportunity cost is time diverted from other work.

## Time and cash limits

| Stage | Planning allowance | Decision |
|---|---:|---|
| Quick experiment | 15–30 minutes of active attention ($7.50–15 at $30/hour) | Aim for one city, an actual forecast and observable network behaviour. Record elapsed and hands-on time separately. |
| Pilot | Up to 20 active hours and $50 cash in total | Validate demand before adding hosting, billing or a large feature set. At the time cap, labour alone is $600. |
| Full first-year scenario | 64 hours and $120 cash | $1,920 of labour plus $120 cash gives a $2,040 recovery target. This supersedes the pilot budget only if the project expands. |

The $120 allowance includes $10 for Chrome registration, $25 for an optional domain and $85 contingency. The [Chrome Web Store](https://developer.chrome.com/docs/webstore/register) requires a one-time registration fee. The $10 is a budget allowance. The model assumes $0 incremental cost for existing development tools, repository, static hosting and direct forecast requests without a dedicated backend. [Environment and Climate Change Canada’s data licence](https://eccc-msc.github.io/open-data/en/licence/) permits commercial use on a royalty-free basis subject to conditions, including attribution and preserving official alert content and intent. Check terms for each data product.

| First-year task | Hours |
|---|---:|
| Functional extension | 8 |
| Weather interface | 8 |
| Privacy and permissions | 4 |
| Tests and debugging | 8 |
| English and French | 4 |
| Publication and launch campaign | 8 |
| Maintenance | 24 |
| **Total** | **64** |

### How to test the AI time estimate

The early optimistic estimate for one well-specified agent run was 2–5 minutes for planning, 5–15 for a prototype and 10–30 for refinement, with translation, themes, tests and privacy documentation bundled. The resulting 20–60 minutes elapsed and 5–15 minutes of human input are stretch targets. The more cautious competing-MVP estimate was 1–3 hours elapsed. A separate estimate allowed 10–30 minutes for test setup and 5–15 for localization. These ranges overlap. Do not add them together or assume store review is included.

The original 2–5 hour casual-AI and 15–50 hour manual comparison had no controlled benchmark. The suggested 60–600× multiplier compared estimated active labour only. It says nothing reliable about another developer's actual effort. Measure time to a working feed, a verified package and a published release separately. Count human minutes, agent runs, retries, test failures and elapsed time. Include feed changes, translation review, permission audits and maintenance in the actual cost record.

#### Historical estimates to benchmark

These were informal guesses from the planning conversation, not observed developer performance. The rows overlap. Bundling is an instruction to the agent to attempt several tasks in one run, with separate acceptance tests for each.

| Activity | Manual scenario | Casual AI scenario | One well-specified agent task |
|---|---:|---:|---:|
| Planning | Unspecified | 20–40 min | 2–5 min |
| Prototype | 4–20 hours | 20–60 min | 5–15 min, initially estimated at 5–20 |
| English and French | 1–4 hours | 10–20 min | Bundled |
| Dark and light themes | Unspecified | 10–20 min | Bundled |
| Automated test setup | 2–6 hours | 20–40 min | Bundled |
| Privacy documentation | Unspecified | 15–30 min | Bundled |
| Debug and refine | Unspecified | 30–90 min | 10–30 min |
| End to end, elapsed | 15–50 hours | 2–5 hours | 20–60 min optimistic, 1–3 hours more cautious |

The separate hands-on scenarios were 15–50 hours manual, 1–3 hours for a casual AI workflow, 20–45 minutes for an experienced operator and 5–15 minutes in the best case. Human attention is different from agent execution. One detailed prompt can reduce handoffs, but cannot guarantee feed availability, tool access, passing tests, accurate translations or timely store review. Compare against a 30-minute pilot rather than treating the best case as a budget commitment.

## Seven business models

Gross scenarios at an illustrative 10,000 active users. Each row stands alone. Sales to businesses and sponsors require separate outreach.

| Model | Assumption | Gross |
|---|---|---:|
| Voluntary support | 1% give $10 once per year | $1,000/year |
| Lifetime purchase | 3% buy at $15 | $4,500 once per cohort |
| Annual premium | 3% buy at $24 | $7,200/year |
| Monthly premium | 3% pay $2.99 for all 12 months | $10,764/year |
| Fixed sponsorship | Four $1,500 agreements | $6,000/year |
| Commercial licensing or support | 20 contracts at $600 | $12,000/year |
| Advertising benchmark, excluded from proposed product | 10,000 daily users × 2 impressions × 365 days × $3 per 1,000, full delivery | $21,900/year |

**Preferred test** · Free current conditions, seven-day forecast, unmodified official warnings, English and French, manual city selection, local settings, a limited number of saved places and no ads, GPS requirement or behavioural tracking. Offer optional $24/year tools for more saved places, custom thresholds, garden planning, frost and planting windows, historical comparisons and dashboards. Open-source users can build their own tools, so make the paid value clear through convenience, maintained data products, support or customization.

Keep payment processing separate from forecast requests. A sponsor could receive a disclosed acknowledgement on the project page, with no access to users or influence over forecasts. Never charge people to avoid tracking. Publish funding arrangements and costs. Do not sell or license personal data, embed third-party analytics or cross-device tracking, or publish people's locations or requests. Publish only sanitized engineering evidence.

### Annual subscription sensitivity

[Stripe Canada](https://stripe.com/en-ca/pricing) lists 2.9% + $0.30 per successful domestic card transaction. The simplified annual model uses `$24 × (1 − 0.029) − $0.30 = $23.004` before rounding. The table preserves the three-decimal model until the final rounding step. An individual charge rounds to about $23 net. Separate billing fees, taxes, refunds, support, churn and operating costs are excluded. A $2.99 monthly subscription also incurs the fixed transaction charge every month.

| Active users | 1% pay | 3% pay | 5% pay |
|---:|---:|---:|---:|
| 100 | $23 | $69 | $115 |
| 500 | $115 | $345 | $575 |
| 1,000 | $230 | $690 | $1,150 |
| 5,000 | $1,150 | $3,451 | $5,751 |
| 10,000 | $2,300 | $6,901 | $11,502 |
| 25,000 | $5,751 | $17,253 | $28,755 |
| 50,000 | $11,502 | $34,506 | $57,510 |
| 100,000 | $23,004 | $69,012 | $115,020 |
| 500,000 | $115,020 | $345,060 | $575,100 |

Round subscriptions up first, then divide by 3% and round the audience up again. The monthly equivalents below describe annual receipts divided by 12.

| Annual proceeds target | Subscribers | Active audience at 3% |
|---|---:|---:|
| $120 cash recovery | 6 | 200 |
| $2,040 full first-year recovery | 89 | 2,967 |
| $6,000 ($500/month) | 261 | 8,700 |
| $12,000 ($1,000/month) | 522 | 17,400 |
| $60,000 ($5,000/month) | 2,609 | 86,967 |
| $100,000 | 4,348 | 144,934 |

### Test specialist demand before building it

| Potential customer | Workflow | Annual price hypothesis |
|---|---|---:|
| Home gardeners | Frost, planting and growing windows | $24 |
| Landscapers | Outdoor job calendar | $120 |
| Snow removal operators | Accumulation thresholds | $240 |
| Roofers | Wind and rain windows | $240 |
| Small farms | Growing degree days and frost monitoring | $360 |
| Property managers | Multiple properties and thresholds | $600 |

100 snow removal customers paying $240 each generate $24,000 in gross revenue. The same gross at $24 requires 1,000 subscribers or about 33,334 active users at 3% conversion. Factor in sales time, reliability, support and customer-specific needs. Test interest with sample reports before promising operational alerts.

## Distribution experiment

A desktop extension adds friction for a reader on a phone. Test a mobile-friendly web demonstration or installable web app using the same forecast code. Give readers a place to try it immediately. Compare store-reported totals and public engagement with a prelaunch baseline. Use opt-in feedback for repeat use. Avoid tracking individual readers across platforms.

A hypothetical $15 promoted post yielding 700 views implies $21.43 per thousand views. At $30/hour, 30 minutes of attention has the same nominal cost. This is a comparison of exposure at comparable audience quality. Only **incremental** views count. There is no cash return unless someone pays.

| Additional comparable views | Equivalent spend | Multiple of $15 |
|---:|---:|---:|
| 700 | $15 | 1.0× |
| 1,000 | $21 | 1.4× |
| 5,000 | $107 | 7.1× |
| 10,000 | $214 | 14.3× |
| 25,000 | $536 | 35.7× |
| 50,000 | $1,071 | 71.4× |
| 100,000 | $2,143 | 142.9× |
| 1,000,000 | $21,429 | 1,428.6× |

Eight possible posts cover the investigation, cookies, public procurement, building the alternative, launch, a reproducible network comparison, a verified first 100 installs and a requested feature. At 500 extra views each, 4,000 views equate to $85.71 or 5.7× the initial $15. At $30/hour, **all** work must stay below about 2 hours 51 minutes for that exposure alone to cover time, even with zero cash costs. Count writing and support too. A full $2,040 year would require 95,200 comparable extra views at the same benchmark.

### From impressions to subscriptions

Assume 3% click, 25% of clicks install, 60% of installs remain active and 3% of retained users pay. Terms like “active” need a fixed measurement period before testing. Fractions represent mathematical expectations across repeated trials.

| Impressions | Clicks | Installs | Retained | Expected payers | Annual proceeds |
|---:|---:|---:|---:|---:|---:|
| 10,000 | 300 | 75 | 45 | 1.35 | $31 |
| 100,000 | 3,000 | 750 | 450 | 13.5 | $311 |
| 1,000,000 | 30,000 | 7,500 | 4,500 | 135 | $3,106 |

Even a million impressions in this scenario yield about $259/month equivalent. For scale only, fractions of a historical eight-million-user reference audience of 0.001%, 0.01%, 0.1%, 1% and 5% correspond to 80, 800, 8,000, 80,000 and 400,000 people. Mobile audiences and desktop store counts use different measures. No transfer of users is assumed.

### The luck factor

Each useful public project gives people a reason to find the creator, audit the work, share it, contribute a fix, commission an adaptation or explore related projects. A credible public response to the research could also attract readers. Keep the evidence accessible even if the first post gets little attention.

If each independent release had a hypothetical 1% chance of a meaningful opportunity, the chance of at least one after `n` releases would be `1 − 0.99^n`.

| Releases | 1 | 5 | 10 | 25 | 50 | 100 |
|---|---:|---:|---:|---:|---:|---:|
| Illustrative chance | 1% | 4.9% | 9.6% | 22.2% | 39.5% | 63.4% |

The 1% is invented for sensitivity analysis. Similar audiences and shared distribution make real launches correlated. Count actual inbound requests, citations, contributions and repeat-use reports separately from impressions.

**Decision after the pilot** · Keep it as a personal utility if the demonstration works and maintenance is cheap. Expand only when the evidence supports a specific use case. If maintenance grows without adoption, freeze scope or archive with a visible status notice. Protect users from a stale forecast and protect the privacy commitments from pressure to cover costs.
