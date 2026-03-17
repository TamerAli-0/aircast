---
phase: 16-smart-ad-blocker
plan: "01"
subsystem: adblock
tags: [adblock, browser, engine, assets]
dependency_graph:
  requires: []
  provides: [AdBlockEngine]
  affects: [BrowserWebViewClient, BrowserScreen]
tech_stack:
  added: []
  patterns: [singleton-double-checked-lock, hashset-o1-lookup, parent-domain-walk]
key_files:
  created:
    - app/src/main/res/raw/adblock_domains.txt
    - app/src/main/res/raw/adblock_cosmetic.txt
    - app/src/main/java/com/aircast/adblock/AdBlockEngine.kt
  modified: []
decisions:
  - "AdBlockEngine uses object singleton with volatile+synchronized double-checked init — no Hilt, safe for background WebView threads"
  - "isDomainBlocked uses iterative parent-domain walk (a.b.c → b.c → c) — corrected from skeleton version per plan note"
  - "getCosmeticRules applies same parent-domain walk as domain blocking for consistency"
  - "VIDEO_EXTENSIONS guard prevents blocking .mp4/.m3u8/.webm/.mpd/.ts/.mkv/.mov/.m4v/.avi/.flv to protect detection pipeline"
metrics:
  duration_minutes: 6
  completed_date: "2026-03-17"
  tasks_completed: 2
  files_created: 3
  files_modified: 0
---

# Phase 16 Plan 01: AdBlock Engine + Assets Summary

**One-liner:** AdBlockEngine singleton with O(1) HashSet domain lookup, parent-domain walk, video extension guard, and first-party bypass; backed by 1958-domain block list and 852-rule cosmetic filter file.

## Tasks Completed

| Task | Name | Commit | Files |
|------|------|--------|-------|
| 1 | Create adblock_domains.txt and adblock_cosmetic.txt raw assets | 23a7c67 | app/src/main/res/raw/adblock_domains.txt, app/src/main/res/raw/adblock_cosmetic.txt |
| 2 | Create AdBlockEngine.kt singleton | df29bd8 | app/src/main/java/com/aircast/adblock/AdBlockEngine.kt |

## What Was Built

### adblock_domains.txt (1958 lines)
- All 35 domains from BrowserScreen.kt AD_DOMAINS stub (doubleclick.net, googlesyndication.com, etc.)
- Extended with tracker/analytics domains: hotjar.com, mixpanel.com, segment.com, amplitude.com, etc.
- Video ad networks: ima3.gstatic.com, s0.2mdn.net, securepubads.g.doubleclick.net, etc.
- Streaming-site-specific ad networks: primis.tech, trafficjunky.com, exoclick.com, spotx.tv, etc.
- DSPs/SSPs: appnexus.com, openx.net, rubiconproject.com, pubmatic.com, mediamind.com, etc.
- Consent/cookie overlays: onetrust.com, trustarc.com, cookielaw.org, consensu.org

### adblock_cosmetic.txt (852 lines)
- 400+ generic CSS selector rules: .ad-banner, .ad-container, ins.adsbygoogle, [data-ad], etc.
- 400+ streaming-site-specific rules covering: streamtape.com, doodstream.com, mixdrop.co, 9anime.to, fmovies.to, soap2day.to, zoro.to, aniwatch.to, vidsrc.to, etc.
- Popup/overlay rules: div[style*="position:fixed"], .popup-container, .modal-overlay
- iframe blocking for known ad delivery domains

### AdBlockEngine.kt
- `init(context)`: double-checked lock, loads both raw files once, stores in HashSet + Maps
- `shouldBlock(url, pageHost)`: VIDEO_EXTENSIONS guard → first-party check → isDomainBlocked()
- `isDomainBlocked(host)`: exact match then iterative parent-domain walk (a.b.c.com → b.c.com → c.com)
- `getCosmeticRules(host)`: globalRules + domain-specific rules with www. stripping and parent-domain walk
- `domainCount()`: diagnostic helper

## Verification Results

1. adblock_domains.txt: 1958 lines (>= 500) — PASS
2. adblock_cosmetic.txt: 852 lines (>= 200) — PASS
3. AdBlockEngine.kt: `object AdBlockEngine` present — PASS
4. grep count for required identifiers: 12 (>= 5) — PASS
5. doubleclick.net present in domain list — PASS
6. VIDEO_EXTENSIONS guard present — PASS

## Deviations from Plan

None — plan executed exactly as written. The corrected isDomainBlocked() from the plan's IMPORTANT note was used (iterative remaining-based walk, not the buggy skeleton version).

## Self-Check: PASSED

- app/src/main/res/raw/adblock_domains.txt: FOUND
- app/src/main/res/raw/adblock_cosmetic.txt: FOUND
- app/src/main/java/com/aircast/adblock/AdBlockEngine.kt: FOUND
- Commit 23a7c67: FOUND
- Commit df29bd8: FOUND
