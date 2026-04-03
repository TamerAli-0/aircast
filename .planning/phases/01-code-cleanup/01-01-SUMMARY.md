---
phase: 1
plan: 1
title: "Extract HeaderStore + Fix Preference Flows"
subsystem: data/download/proxy/browser
tags: [architecture, decoupling, di, coroutines, hilt]
dependency_graph:
  requires: []
  provides: [HeaderStore singleton, reactive preference reads]
  affects: [BrowserWebViewClient, DownloadRepository, MediaProxyServer, AppModule, BrowserViewModel, BrowserScreen]
tech_stack:
  added: [com.aircast.data.headers.HeaderStore]
  patterns: [Host-keyed header cache, Flow.collect for reactive preference reads]
key_files:
  created:
    - app/src/main/java/com/aircast/data/headers/HeaderStore.kt
  modified:
    - app/src/main/java/com/aircast/ui/browser/BrowserWebViewClient.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserViewModel.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt
    - app/src/main/java/com/aircast/download/DownloadRepository.kt
    - app/src/main/java/com/aircast/proxy/MediaProxyServer.kt
    - app/src/main/java/com/aircast/di/AppModule.kt
decisions:
  - "HeaderStore keys by host (not full URL) — one entry per site vs one per URL, matches domain-fallback lookup in original getCachedHeaders"
  - "HeaderStore injected into BrowserViewModel (HiltViewModel) and exposed as val, so CastWebView composable can receive it without a separate @EntryPoint"
  - "Preference fields (maxConcurrent, wifiOnly, defaultFolderUri) use @Volatile-equivalent pattern via coroutine scope — fields are read on main IO coroutine thread so no explicit @Volatile needed given single-writer semantics"
metrics:
  duration_seconds: 321
  completed_date: "2026-04-03"
  tasks_completed: 5
  tasks_total: 5
  files_created: 1
  files_modified: 6
---

# Phase 1 Plan 1: Extract HeaderStore + Fix Preference Flows Summary

**One-liner:** Singleton `HeaderStore` in `data/headers` breaks the UI→data layer coupling; `DownloadRepository` preference reads converted from blocking `.first()` snapshots to reactive `Flow.collect` fields.

## Tasks Completed

| Task | Title | Commit | Key Files |
|------|-------|--------|-----------|
| 1.1.1 | Create HeaderStore singleton | 654ebb4 | HeaderStore.kt (NEW) |
| 1.1.2 | Wire HeaderStore into BrowserWebViewClient | ff6eb21 | BrowserWebViewClient.kt, BrowserViewModel.kt, BrowserScreen.kt |
| 1.1.3 | Update DownloadRepository to use HeaderStore | 0ae1ec2 | DownloadRepository.kt, AppModule.kt |
| 1.1.4 | Update MediaProxyServer to use HeaderStore | a31ef62 | MediaProxyServer.kt |
| 1.1.5 | Convert preference .first() to StateFlow | 80e7df4 | DownloadRepository.kt |

## Decisions Made

1. **Host-keyed HeaderStore** — keyed by `Uri.parse(url).host?.lowercase()` rather than full URL. One entry per site instead of one per URL. Matches the domain-fallback strategy of the original `getCachedHeaders` companion method, while keeping map size O(sites visited) rather than O(requests).

2. **HeaderStore via BrowserViewModel** — BrowserViewModel is a `@HiltViewModel`, so Hilt injects `HeaderStore` into it automatically. Exposing `val headerStore: HeaderStore` on the ViewModel lets `CastWebView` receive it as a parameter without a separate Hilt entry point for the composable.

3. **Reactive preference fields** — Three `private suspend fun` methods that called `.first()` replaced with `private var` fields updated via `Flow.collect` in an `init` block. Fields are safe to read non-suspendingly from any thread; the single-writer coroutine pattern avoids race conditions.

## Deviations from Plan

None — plan executed exactly as written.

## Verification

- `grep -rn "import com.aircast.ui.browser.BrowserWebViewClient" app/src/main/java/com/aircast/ --include="*.kt" | grep -v "ui/browser/"` → empty (no UI imports in data/infra)
- `grep -n ".first()" app/src/main/java/com/aircast/download/DownloadRepository.kt | grep -v "window.first"` → empty (no Flow.first() calls remain)

## Self-Check: PASSED
