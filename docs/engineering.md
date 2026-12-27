# Engineering, privacy checks and release evidence

[Project index](../README.md) · [Product plan](product.md) · [Public claims](launch.md)

**Status** · Phase 1 includes the [ECCC source evidence and searchable catalogue](eccc.md) and [shared reader and mobile HTTPS adapters](reader.md). The [coverage report](coverage.md) is generated from the dated inputs. Both mobile launchers use [one private file](local-data.md) for an explicitly saved area. The [build and device checklist](acceptance.md) separates a standard Android APK, the offline display checks on three simulated devices and an opt-in live Android job. The live comparison uses the archived APK. The Android network audit uses a separate test build. The release plan below remains a proposal. Public source, passing tests, reproducibility and a privacy review are four distinct claims.

## Git and agent workflow

The founding repository uses 64-character object identifiers. Recreating its initial README as a Git SHA-256 blob produced the exact object ID returned by GitHub. For any new checkout, verify its format directly with `git rev-parse --show-object-format`.

- [GitHub's repository guide](https://docs.github.com/en/repositories/creating-and-managing-repositories/about-repositories#about-sha-256-repositories) describes SHA-256 as a public preview. Full object IDs are 64 hexadecimal characters versus 40 for SHA-1. The algorithm is fixed at creation. Clones and forks inherit it. A direct Git push or fetch between different formats is unsupported.
- Git 2.30+ supports working with these repositories. Cloning an empty SHA-256 repository requires 2.41+. Use a current version for CI. Prefer native Git operations and input validation that respects the repository format, including all-zero create/delete event IDs. Avoid fixed offsets, truncation and 40-character-only patterns.
- [actions/checkout v6.0.3](https://github.com/actions/checkout/releases/tag/v6.0.3) includes fixes for SHA-256 initialization and merge recognition. Select a maintained compatible revision, review it and pin it for automation. A third-party action's own reference belongs to its own repository. Test the actual runner and connectors.
- The December local test used Git 2.56.1 in a temporary repository. Initialization, clone, branch, commit, push to a local Git remote, a two-parent merge and integrity verification passed. That result covers seven local operations. It does not certify hosted Actions, browser-store packaging or external coding agents. The earlier 2–5 minute setup allowance assumes compatible tooling.
- This choice concerns Git object integrity. A release file has its own digest. Neither property encrypts a forecast request, verifies the publisher on its own or prevents personal information collection.

### Proposed instructions for future implementation work

1. Read the current project scope and applicable repository instructions. Work from the latest base. Define acceptance tests before changing behaviour.
2. Break changes into verifiable checkpoints. Use a branch, descriptive commits and a PR for implementation. Record actual tests and limitations, then stop for review. Preserve individual commits when merging. Avoid squash merges.
3. For images added to GitHub through its API, supply Base64-encoded file bytes. Never place personal screenshots or secrets in test evidence.
4. Keep public forecast requests separate from any future support or payment systems. Review changes to hosts, permissions, local records, dependencies and network behaviour in the PR.
5. Use a fresh-profile smoke test when onboarding a new agent, runner or store tool. Log success, failure and measured effort. Estimate engineering speed from completed runs.

### First implementation brief

> Build a local, unpacked bilingual weather extension for a manually chosen Canadian municipality. Start with a real, attributed ECCC response and synthetic test fixtures. Keep search local. Request no GPS, account, analytics or advertising access. Include clear freshness, missing-data, offline and warning states. Show the last forecast request in understandable terms and provide a local reset. Test the package in a clean browser, listing every required permission and observed host. Report hands-on and elapsed time separately. Leave unverified features labelled as such.

## Threat model

| What could go wrong | Design response | Test or limitation |
|---|---|---|
| Repeated location checks become a movement trail | No GPS calls, background location permission, address history or client-generated ID | Reject geolocation APIs in the review. Verify browser prompts and outgoing fields. A requested city can still be sensitive. |
| Search keystrokes or selected places leak | Bundle the area index and run searches locally. Store preferences locally only, avoid sync storage | Type a partial city with requests monitored. Verify persistent records before and after reset. |
| Tracking enters through a library, remote font, pixel, analytics or error reporter | Package static assets, limit dependencies, request only specific weather origins and capabilities | Check the package, host list, redirects and real browser traffic. Shared network origins may have multiple purposes. |
| Provider observes IP, timing and requested locations | Disclose metadata, cache the latest response and refresh only as needed | Provider logs are outside local deletion. A proxy would introduce a new data holder and needs review. |
| Cached or partial warnings create false confidence | Preserve source wording and timing, flag unavailable and stale feeds, expire outdated notices | Cover offline, malformed responses, restored connectivity, partial feeds and boundary times. |
| Public transparency leaks private data | Synthetic fixtures and redacted engineering logs only | Exclude tokens, cookies, personal paths, IPs, GPS, identifiers, real user query history and private attachments from builds, screenshots and CI output. |
| Subscription creates a second tracking channel | Separate payment and support contact data from lookup activity | Review vendor, receipts, retention and premium entitlement before adding billing. No account requirement for the free forecast. |

## Proposed automated checks

| Area | Acceptance evidence |
|---|---|
| Forecast parsing | Compare representative English and French cases, accented names, duplicate place names, missing values, negative temperatures, units, observation time and local daylight-saving changes |
| Warnings | Compare source and display text including severity, region, expiry, overlapping alerts and cancellations. Distinguish no alerts from no data |
| UI | Keyboard-only city selection, focus order, screen-reader names, text zoom, narrow displays, contrast and both themes |
| Privacy | Start with no saved place. Inspect launch, city search, first selection, manual refresh, reopen, offline and reset. Check for forbidden identifiers and unapproved hosts, redirects or unexpected background requests |
| Local state | Verify session-only use, explicit save, export, removal and restart. Recheck caches, local databases, service worker storage and settings |
| Supply chain | Compare the manifest against the last release, enumerate permissions and destinations, review dependency changes, create a software bill of materials (SBOM), run tests against packaged files |
| Repeatability | Pin dependencies and tools. Normalize file order, timestamps and permissions. Build twice in clean environments and compare the exact unsigned ZIP bytes. Record differences instead of claiming reproducibility prematurely |

Run deterministic fixture tests separately from live feed checks. A provider outage and a parsing regression need different diagnoses. Include date, revision, browser, platform, fixture version, test totals and uncovered cases. Publish coverage only when actually measured.

## Transparency centre proposed for each release

- Public changes, issues, fixes, known limitations and release notes. Keep a private route for vulnerabilities or accidental disclosure.
- A destination register with origin, purpose, triggering action, fields transmitted, consent, retention knowledge and opt-out. Separate forecast, website, store update and external link traffic.
- Machine-readable manifest comparison and a human summary of new access. Require explicit review when an additional permission or destination appears.
- Build log, test results, dependency inventory and reproducible instructions. State what the tests did and did not exercise.
- A SHA-256 checksum of the exact downloadable artifact. Publish it alongside the version, revision and build provenance. A matching hash identifies matching bytes. For authenticity, establish trust in the publication channel and consider signing or attestations.
- Keep browser-store signing and repackaging separate from the project's own artifact. Claim store equivalence only after checking the relevant distributed contents independently.

### Proposed manual verification

For a future release named `Weather.zip`, compare the entire value against the digest published for that exact version. Never use a Git commit ID as the expected package checksum.

```powershell
Get-FileHash -Algorithm SHA256 -LiteralPath .\Weather.zip
```

```sh
sha256sum Weather.zip
```

## Licensing and governance decisions

The design calls for inspectable, reusable source. A public repository alone does not grant a general software reuse licence. [MPL 2.0](https://www.mozilla.org/en-US/MPL/2.0/) and [AGPL v3](https://www.gnu.org/licenses/agpl-3.0.html) were candidates. Compare file-level obligations and network-service implications against a local-first client with possible hosted tools. The project owner has not selected a licence in this record. Before distributing, settle the code licence, publish third-party notices, verify ECCC credits and review the exact store privacy declaration. Do not infer a licence for another browser edition or copy a comparator's code or assets.

No external certification, paid service, security audit, store approval or IEEE compliance is claimed.
