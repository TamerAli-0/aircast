---
phase: 02
slug: bug-sweep-settings-sync
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-04-04
---

# Phase 02 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | Android Instrumented Tests (JUnit 4 + Compose UI testing) |
| **Config file** | app/build.gradle.kts |
| **Quick run command** | `./gradlew compileDebugKotlin` |
| **Full suite command** | `./gradlew compileDebugKotlin` |
| **Estimated runtime** | ~30 seconds |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew compileDebugKotlin`
- **After every plan wave:** Run `./gradlew compileDebugKotlin`
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** 30 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| TBD | TBD | TBD | FIX-01..06, SYNC-01..04 | compile | `./gradlew compileDebugKotlin` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Note: Most Phase 2 requirements are behavioral (UI state, toggle sync, cast bar visibility). Automated unit tests are limited — primary verification is compilation + manual device testing.*

---

## Wave 0 Requirements

*Existing infrastructure covers all phase requirements — compilation is the automated gate.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Cast bar shows only during active cast | FIX-01 | Requires cast device | Connect Chromecast, cast video, verify bar appears/disappears |
| Shield icon syncs with ad blocker toggle | FIX-02 | UI visual check | Toggle ad blocker in Settings, verify shield icon updates |
| WebView casting sends Referer + cookies | FIX-03 | Requires streaming site + cast device | Cast from 3 streaming sites, verify proxy headers |
| Download operations (delete/cancel/clear) | FIX-04 | UI interaction | Start download, test all 4 operations |
| Video picker card layout | FIX-05 | UI visual check | Navigate to video page, verify picker shows Cast/Play/Save |
| Settings toggle immediate reflection | SYNC-01 | UI interaction | Toggle each setting, verify immediate UI change |
| Download preferences (folder/segments/etc) | SYNC-02 | Requires download test | Change preferences, start download, verify applied |
| Cast preferences (auto-connect/resume/skip) | SYNC-03 | Requires cast device | Change preferences, cast video, verify behavior |
| Advanced toggles (MSE/proxy/subtitle) | SYNC-04 | Requires browsing + cast | Toggle each, verify feature behavior changes |
| State consistency after 5 toggles | FIX-06 | UI interaction | Toggle each setting 5 times, verify no stale state |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 30s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
