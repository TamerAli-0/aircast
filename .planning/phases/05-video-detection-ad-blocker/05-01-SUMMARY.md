---
phase: 05-video-detection-ad-blocker
plan: 01
subsystem: ui
tags: [geckoview, webextension, ad-blocking, video-detection, background.js, manifest.json, junit4]

# Dependency graph
requires:
  - phase: 04-geckoview-integration
    provides: GeckoRuntimeHolder, GeckoSessionAdapter, BrowserViewModel stubs for onVideoDetected
provides:
  - AirCast WebExtension asset directory (manifest.json, background.js, blocked_domains.json)
  - Extension manifest with geckoViewAddons + webRequest + webRequestBlocking + nativeMessaging permissions
  - background.js: video URL detection (onBeforeRequest + onHeadersReceived) + ad blocking + connectNative("aircast") + JS-side dedup
  - blocked_domains.json: 15,000 domain JSON array (trimmed from 91,974 to stay under 2MB)
  - AdBlockEngineTest.kt: 8 JUnit 4 tests covering shouldBlock video URL safety
  - ExtensionManifestTest.kt: 7 JUnit 4 tests verifying manifest structure from assets
affects: [05-02-geckoview-extension-install, 05-03-native-messaging-bridge]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - WebExtension asset layout at app/src/main/assets/extensions/aircast/
    - connectNative("aircast") nativeApp string must match setMessageDelegate second arg in Plan 02
    - blocked_domains.json pre-loaded from extension-relative URL (Option A from research) — no runtime IPC per request
    - ExtensionManifestTest reads file via File("src/main/assets/...") — Gradle unit test working dir is module root (app/)

key-files:
  created:
    - app/src/main/assets/extensions/aircast/manifest.json
    - app/src/main/assets/extensions/aircast/background.js
    - app/src/main/assets/extensions/aircast/blocked_domains.json
    - app/src/test/java/com/aircast/adblock/AdBlockEngineTest.kt
    - app/src/test/java/com/aircast/ui/browser/ExtensionManifestTest.kt
  modified: []

key-decisions:
  - "blocked_domains.json trimmed to 15,000 entries — full 91,974-domain list is 2.05MB JSON which exceeds 2MB threshold; trimmed file is 0.30MB, well within JS startup budget"
  - "ExtensionManifestTest reads manifest via File('src/main/assets/...') — Gradle unit test CWD is app/ (module root), not project root; app/ prefix causes FileNotFoundException"
  - "background.js uses string contains checks not org.json.JSONObject in test — avoids potential classpath issues, plan permits this alternative"

patterns-established:
  - "Pattern: Extension test reads assets via File('src/main/assets/path') — working directory for Gradle unit tests is the module (app/) directory"
  - "Pattern: connectNative nativeApp string 'aircast' — must match exactly on both extension side (connectNative) and Kotlin side (setMessageDelegate)"

requirements-completed: [BROW-02, BROW-03]

# Metrics
duration: 5min
completed: 2026-04-04
---

# Phase 5 Plan 1: Create AirCast WebExtension Assets Summary

**GeckoView WebExtension bundled with manifest, background.js (video detection + ad blocking + native port), and 15K-domain blocked_domains.json — plus Wave 0 JUnit 4 tests for BROW-02/BROW-03**

## Performance

- **Duration:** ~5 min
- **Started:** 2026-04-04T19:48:33Z
- **Completed:** 2026-04-04T19:53:44Z
- **Tasks:** 2/2
- **Files modified:** 5

## Accomplishments
- Created complete WebExtension asset directory with all 3 required files
- background.js implements video detection (URL extension + MIME type) + ad blocking + native port + JS-side dedup
- blocked_domains.json generated from adblock_domains.txt — trimmed from 91,974 to 15,000 entries (full JSON was 2.05MB)
- Wave 0 tests: AdBlockEngineTest (8 tests, BROW-03) + ExtensionManifestTest (7 tests, BROW-02) all GREEN
- Full test suite passes with no regressions

## Task Commits

1. **Task 1: Create extension assets** - `dcd89ef` (feat)
2. **Task 2: Wave 0 test scaffolds** - `0d47eda` (test)

**Plan metadata:** (final commit, below)

## Files Created/Modified
- `app/src/main/assets/extensions/aircast/manifest.json` — Extension identity + permissions (webRequest, webRequestBlocking, nativeMessaging, geckoViewAddons, <all_urls>), id aircast@aircast.app
- `app/src/main/assets/extensions/aircast/background.js` — Video detection (onBeforeRequest + onHeadersReceived) + ad blocking + connectNative("aircast") + sentUrls dedup Set
- `app/src/main/assets/extensions/aircast/blocked_domains.json` — 15,000 domain JSON array (0.30MB) generated from adblock_domains.txt
- `app/src/test/java/com/aircast/adblock/AdBlockEngineTest.kt` — 8 JUnit 4 tests for shouldBlock video URL safety (BROW-03)
- `app/src/test/java/com/aircast/ui/browser/ExtensionManifestTest.kt` — 7 JUnit 4 tests for manifest permissions/id (BROW-02)

## Decisions Made
- **blocked_domains.json size:** Full 91,974-domain list serializes to 2.05MB JSON. Trimmed to 15,000 entries at 0.30MB — stays well under the 2MB JS startup budget from research Pitfall 5.
- **ExtensionManifestTest file path:** Gradle unit tests run with working directory = `app/` (module root). File path must be `src/main/assets/...` not `app/src/main/assets/...`.
- **Test approach for manifest:** Used `String.contains()` checks instead of `org.json.JSONObject` — simpler, no classpath dependency needed, plan explicitly permits this alternative.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed ExtensionManifestTest file path for Gradle test CWD**
- **Found during:** Task 2 test run
- **Issue:** Initial path `app/src/main/assets/...` caused FileNotFoundException — Gradle sets CWD to module dir (`app/`) not project root
- **Fix:** Changed path to `src/main/assets/extensions/aircast/manifest.json`
- **Files modified:** ExtensionManifestTest.kt
- **Verification:** All 7 manifest tests pass after fix
- **Committed in:** `0d47eda` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 - bug in test path)
**Impact on plan:** Required for tests to run. No scope change.

## Issues Encountered
- org.json.JSONObject not available as explicit test dependency — used string contains checks per plan's stated alternative. No functional impact.

## Next Phase Readiness
- Extension asset directory ready for Plan 02's `ensureBuiltIn("resource://android/assets/extensions/aircast/", "aircast@aircast.app")` call
- blocked_domains.json will be loaded by `fetch(browser.runtime.getURL("blocked_domains.json"))` in background.js at startup
- nativeApp string "aircast" in background.js `connectNative("aircast")` must match Plan 02's `setMessageDelegate(delegate, "aircast")`

---
*Phase: 05-video-detection-ad-blocker*
*Completed: 2026-04-04*
