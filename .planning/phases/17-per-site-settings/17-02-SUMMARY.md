---
phase: 17-per-site-settings
plan: 02
subsystem: browser
tags: [per-site-settings, user-agent, webviewclient, bookmarks]
dependency_graph:
  requires: [17-01]
  provides: [custom-UA-per-domain, site-settings-sheet]
  affects: [BrowserViewModel, BrowserWebViewClient, BookmarksSheet, BrowserScreen]
tech_stack:
  added: []
  patterns: [combinedClickable-long-press, LaunchedEffect-state-sync, volatile-webview-property]
key_files:
  created: []
  modified:
    - app/src/main/java/com/aircast/ui/browser/BrowserViewModel.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserWebViewClient.kt
    - app/src/main/java/com/aircast/ui/browser/BookmarksSheet.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt
decisions:
  - "[17-02]: originalUserAgent captured lazily on first onPageStarted — avoids passing Context to BrowserWebViewClient constructor"
  - "[17-02]: webViewClientRef captured via onWebViewClientCreated callback — exposes the anonymous BrowserWebViewClient subclass without changing CastWebView's factory signature"
  - "[17-02]: LaunchedEffect(uiState.currentCustomUserAgent) syncs to webViewClientRef — decouples Compose state from WebView thread; @Volatile var ensures visibility"
  - "[17-02]: onPageChanged uses viewModelScope.launch for per-site UA lookup — avoids blocking main thread with Room query on every navigation"
metrics:
  duration: 255s
  completed: "2026-03-17"
  tasks: 2
  files: 4
---

# Phase 17 Plan 02: Per-Site Custom User Agent Summary

UA editor bottom sheet accessible via bookmark long-press; BrowserWebViewClient applies per-domain custom UA on every page start.

## What Was Built

**Task 1 — BrowserViewModel site settings state + SiteSettingsRepository injection**

- Injected `SiteSettingsRepository` into `BrowserViewModel`
- Added to `BrowserUiState`: `showSiteSettingsSheet`, `siteSettingsDomain`, `siteSettingsUserAgent`, `currentCustomUserAgent`
- Added methods: `openSiteSettings()`, `saveSiteUserAgent()`, `clearSiteUserAgent()`, `dismissSiteSettings()`
- Updated `onPageChanged()` to async-load per-domain custom UA via `SiteSettingsRepository` on every navigation
- Added `extractDomain()` private helper (strips scheme + www prefix)

**Task 2 — BookmarksSheet long-press + SiteSettingsSheet + BrowserWebViewClient UA application**

- `BrowserWebViewClient`: `@Volatile var customUserAgent` property; `@Volatile private var originalUserAgent` captured on first `onPageStarted`; applied in `onPageStarted` via `customUserAgent ?: originalUserAgent`
- `BookmarksSheet`: replaced `Modifier.clickable` with `Modifier.combinedClickable(onClick = navigate, onLongClick = openSiteSettings)`; added `onSiteSettings` callback parameter
- `BrowserScreen`: added `webViewClientRef` var, `onWebViewClientCreated` callback in `CastWebView`; `LaunchedEffect(uiState.currentCustomUserAgent)` syncs to `webViewClientRef?.customUserAgent`; `SiteSettingsSheet` shown when `uiState.showSiteSettingsSheet = true`
- `SiteSettingsSheet`: `ModalBottomSheet` with domain title, `OutlinedTextField` for custom UA, "Reset to Default" `OutlinedButton` + "Save" `Button`

## Commits

| Task | Commit | Description |
|------|--------|-------------|
| 1 | 2b32001 | feat(17-02): inject SiteSettingsRepository + per-site UA state in BrowserViewModel |
| 2 | 27e047b | feat(17-02): UA editor sheet on bookmark long-press + WebViewClient UA injection |

## Deviations from Plan

None — plan executed exactly as written.

## Self-Check: PASSED
