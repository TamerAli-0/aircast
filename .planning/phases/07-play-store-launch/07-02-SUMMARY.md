---
phase: 07-play-store-launch
plan: 02
subsystem: infra
tags: [play-store, store-listing, privacy-policy, android, admob]

requires:
  - phase: 07-play-store-launch
    provides: Phase 7 research (07-RESEARCH.md) — store listing framing rules, screenshot spec, privacy policy requirements

provides:
  - STORE-LISTING.md — complete Play Store listing copy (title, short desc, full desc, 6-screen screenshot spec, feature graphic spec, category, ASO keywords)
  - PRIVACY-POLICY.md — plain-language privacy policy ready to host on GitHub Pages

affects:
  - 07-03 (manual test matrix) — screenshot checklist from STORE-LISTING.md defines what to capture during device testing

tech-stack:
  added: []
  patterns:
    - "Store listing framing: casting as hero feature, downloading as secondary — no streaming service names mentioned"
    - "Privacy policy: no-data-collection, permissions-table format, AdMob as sole third party"

key-files:
  created:
    - .planning/phases/07-play-store-launch/STORE-LISTING.md
    - .planning/phases/07-play-store-launch/PRIVACY-POLICY.md
  modified: []

key-decisions:
  - "Store listing copy uses only neutral casting/browser language — no YouTube, Netflix, Twitch, bypass, or DRM mentions anywhere in the description"
  - "Privacy policy hosted on GitHub Pages (not in-app) — URL template provided as https://[username].github.io/aircast-privacy/"
  - "Screenshot spec: Pure Black theme + 6 specific screens covering all major features (browser with FAB badge, cast picker, downloads, library, settings, video picker)"
  - "AdMob identified as the only third-party data processor; all other data stays on-device only"

patterns-established:
  - "Play Console field mapping table: each document maps directly to the exact Play Console UI field so there is no ambiguity at submission time"

requirements-completed: [STORE-05]

duration: 2min
completed: 2026-04-04
---

# Phase 7 Plan 02: Store Listing Assets Summary

**Copy-paste-ready Play Store listing (title, descriptions, 6-screen screenshot spec) and GitHub Pages-ready privacy policy — casting-first framing, zero forbidden streaming service mentions**

## Performance

- **Duration:** ~2 min
- **Started:** 2026-04-04T21:31:30Z
- **Completed:** 2026-04-04T21:33:12Z
- **Tasks:** 2/2
- **Files modified:** 2

## Accomplishments

- STORE-LISTING.md: 30-char title (under 50 limit), 79-char short description (at 80-char limit), full description leading with casting, six-screen screenshot capture checklist with exact UI state per shot, feature graphic spec, Play Console field mapping table
- PRIVACY-POLICY.md: 669 words, all 8 Android permissions explained in plain language, AdMob documented as sole third-party processor, GitHub Pages hosting instructions with URL template, data deletion steps included
- Both documents are copy-paste-ready with no editing required except swapping in the actual GitHub username for the privacy policy URL

## Task Commits

Each task was committed atomically:

1. **Task 1: Write store listing copy (title, descriptions, screenshot spec)** - `a3e9ef4` (feat)
2. **Task 2: Write privacy policy text** - `4c22e15` (feat)

**Plan metadata:** (docs commit — see state updates below)

## Files Created/Modified

- `.planning/phases/07-play-store-launch/STORE-LISTING.md` — Play Store listing copy with 6-screen screenshot checklist and Play Console field mapping
- `.planning/phases/07-play-store-launch/PRIVACY-POLICY.md` — Privacy policy ready to paste into GitHub Pages HTML

## Decisions Made

- Store listing copy uses only neutral casting/browser language — no YouTube, Netflix, Twitch, bypass, or DRM mentions anywhere in the description. Framing is "browse any website and cast to your TV" with downloading as a secondary capability.
- Privacy policy hosted on GitHub Pages (not in-app) — URL template provided so Tamer only needs to swap in their GitHub username.
- Screenshot spec covers 6 screens: browser with detected video badge, cast device picker, active + completed downloads, library continue-watching, settings theme section, video picker bottom sheet with all three action buttons visible.
- AdMob documented as the only third-party data processor; all app-generated data (preferences, history, downloads metadata) stays on-device only and is never transmitted.

## Deviations from Plan

None — plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

**Privacy policy hosting required before Play Console submission:**
1. Create a GitHub repository named `aircast-privacy`
2. Enable GitHub Pages on the repository (Settings > Pages > Deploy from branch > main)
3. Create `index.html` with the content from PRIVACY-POLICY.md (wrap in minimal HTML boilerplate)
4. Paste the resulting URL (`https://[username].github.io/aircast-privacy/`) into Play Console > Store presence > Privacy policy

No other external configuration needed for this plan.

## Next Phase Readiness

- STORE-LISTING.md is ready for copy-paste into Play Console Main Store Listing fields
- PRIVACY-POLICY.md is ready to host at a public URL (GitHub Pages instructions included)
- Screenshot spec (6 screens) in STORE-LISTING.md defines what to capture during the device test matrix in Plan 03
- Plan 03 (manual test matrix + release build verification) can proceed immediately

## Self-Check

- [x] STORE-LISTING.md exists (6,694 bytes) — FOUND
- [x] PRIVACY-POLICY.md exists (4,474 bytes) — FOUND
- [x] Task 1 commit a3e9ef4 — FOUND
- [x] Task 2 commit 4c22e15 — FOUND
- [x] No forbidden words (YouTube, Netflix, Twitch, bypass, DRM) in STORE-LISTING.md — CONFIRMED (grep returned 0 matches)
- [x] Title under 50 chars: "AirCast — Cast & Stream to TV" = 30 chars — CONFIRMED
- [x] Short description at/under 80 chars: 79 chars — CONFIRMED
- [x] Privacy policy 300+ words: 669 words — CONFIRMED

## Self-Check: PASSED

---
*Phase: 07-play-store-launch*
*Completed: 2026-04-04*
