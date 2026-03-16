# Phase 3: Chromecast + Foreground Service - Research

**Researched:** 2026-03-16
**Domain:** Google Cast SDK + Media3 CastPlayer + MediaSessionService (Android)
**Confidence:** HIGH

---

## Summary

Phase 3 wires together three distinct systems: the Google Cast SDK (session management with the Chromecast hardware), Media3 CastPlayer (the Player interface that proxies commands to the Cast receiver), and MediaSessionService (the Android foreground service + media notification system). All three are stable, well-documented, and their integration path is officially blessed by the Media3 team.

The critical architectural insight from Media3 1.9.x is that `CastPlayer.Builder` now handles both local (ExoPlayer) and Cast playback in a single Player instance — no manual player-switching code is needed. The service holds one `CastPlayer` wrapping an `ExoPlayer`; the Cast SDK transparently routes commands to whichever side is active. `MediaSessionService` wraps that player, provides the notification automatically, and keeps the foreground service alive when the phone screen is off or the app is backgrounded.

The only sharp edge is the Google Play Services dependency: `CastContext` will throw a `RuntimeException` (wrapping a `DynamiteModule.LoadingException`) on devices without Play Services. This must be caught at init time and used to hide all Cast UI — never let it propagate as a crash.

**Primary recommendation:** Create `CastPlaybackService : MediaSessionService` holding a single `CastPlayer` (built with `CastPlayer.Builder.setLocalPlayer(ExoPlayer)`). Bind to it from a `CastViewModel` via `MediaController`. Guard all `CastContext` calls with a Play Services check. Declare `foregroundServiceType="mediaPlayback"` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` permission.

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| CAST-02 | User can cast video URL to Chromecast with play/pause/seek controls | CastPlayer.Builder + MediaController implements Player — same API for all three controls |
| CAST-07 | Cast session persists when app is backgrounded or phone screen is off | MediaSessionService foreground service keeps session alive; Cast SDK maintains TCP channel to receiver |
| CAST-08 | Foreground service with media notification (play/pause/seek/stop from notification) | MediaSessionService auto-generates MediaStyle notification from MediaSession metadata; no custom notification code needed |
</phase_requirements>

---

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `androidx.media3:media3-cast` | 1.9.2 | CastPlayer — bridges ExoPlayer and Chromecast via unified Player interface | Official Media3 module; 1.9.x rewrote cast to handle local+remote in one player |
| `androidx.media3:media3-exoplayer` | 1.9.2 | Local player held inside CastPlayer.Builder | Already in project; required by CastPlayer as local player fallback |
| `androidx.media3:media3-session` | 1.9.2 | MediaSession + MediaSessionService for notification and background persistence | Already in project; the foreground service abstraction |
| `com.google.android.gms:play-services-cast-framework` | 22.x (latest) | Underlying Cast SDK — CastContext, CastSession, remote media client | Required transitive dep of media3-cast; already declared in app |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `androidx.mediarouter:mediarouter` | latest | `MediaRouteButton` Compose integration | Cast device picker button in top-bar; pulled in transitively by media3-cast |
| `com.google.guava:guava` or `listenablefuture` | transitive | `ListenableFuture` for `MediaController.buildAsync()` | Already a transitive dep; use `Futures.addCallback` or coroutine `await()` wrapper |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `CastPlayer.Builder` (local + cast) | `RemoteCastPlayer` | RemoteCastPlayer is cast-only — no local fallback. Only if app is cast-exclusive with no on-device playback |
| `MediaSessionService` auto-notification | Custom `MediaNotification.Provider` | Custom gives full notification layout control but adds ~200 lines of boilerplate and is a breaking-change API (see Media3 1.10 notes) |
| `CastPlayer` | Raw `RemoteMediaClient` | RemoteMediaClient is the Cast SDK level; loses Media3 Player interface, forces custom UI plumbing |

### Gradle additions needed

```kotlin
// Add to libs.versions.toml
media3-cast = { group = "androidx.media3", name = "media3-cast", version.ref = "media3" }

// Add to app/build.gradle.kts
implementation(libs.media3.cast)
```

`play-services-cast-framework` is already declared and will be resolved transitively. The `media3-cast` module is the only new dependency.

---

## Architecture Patterns

### Recommended Project Structure

```
app/src/main/java/com/aircast/
├── cast/
│   ├── CastOptionsProvider.kt        # OptionsProvider impl — registered in manifest
│   ├── CastPlaybackService.kt        # MediaSessionService — owns CastPlayer + MediaSession
│   └── CastRepository.kt            # Singleton — CastContext wrapper, session state, Play Services guard
├── di/
│   └── CastModule.kt                # Hilt module — provides CastRepository, guarded CastContext
├── ui/
│   └── cast/
│       └── CastViewModel.kt         # MediaController binding + cast state flow
```

### Pattern 1: CastContext Play Services Guard

**What:** Wrap CastContext init in try-catch; if Play Services is unavailable, set a `castAvailable = false` flag that hides all Cast UI and skips all cast operations.

**When to use:** Always — the guard must run before any CastContext access.

```kotlin
// Source: https://issuetracker.google.com/issues/142698002 + Cast SDK docs
// In Application.onCreate() or CastRepository init

val castAvailable: Boolean = try {
    CastContext.getSharedInstance(context, Executors.newSingleThreadExecutor())
        .addOnSuccessListener { /* cast ready */ }
        .addOnFailureListener { /* cast unavailable */ }
    true
} catch (e: RuntimeException) {
    // Devices without Google Play Services throw RuntimeException wrapping DynamiteModule.LoadingException
    var cause: Throwable? = e
    var isPlayServicesMissing = false
    while (cause != null) {
        if (cause.javaClass.name.contains("DynamiteModule") ||
            cause.javaClass.name.contains("ModuleUnavailableException")) {
            isPlayServicesMissing = true
            break
        }
        cause = cause.cause
    }
    if (!isPlayServicesMissing) throw e  // unknown error — propagate
    false
}
```

### Pattern 2: CastPlaybackService (MediaSessionService)

**What:** A `MediaSessionService` subclass that creates `ExoPlayer` and `CastPlayer` together, builds a `MediaSession`, and exposes it to system and MediaControllers.

**When to use:** Always — this is the foreground service that keeps cast alive when app is backgrounded.

```kotlin
// Source: https://developer.android.com/media/media3/cast/create-castplayer
//         https://developer.android.com/media/media3/session/background-playback

@AndroidEntryPoint
class CastPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val exoPlayer = ExoPlayer.Builder(this).build()
        val castPlayer = CastPlayer.Builder(this)
            .setLocalPlayer(exoPlayer)
            .build()
        mediaSession = MediaSession.Builder(this, castPlayer)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    // Optional: stop when user swipes app away (avoids phantom notification)
    @OptIn(UnstableApi::class)
    override fun onTaskRemoved(rootIntent: Intent?) {
        pauseAllPlayersAndStopSelf()
    }
}
```

### Pattern 3: MediaController binding in ViewModel

**What:** ViewModel builds a `MediaController` asynchronously using `SessionToken`. MediaController implements `Player` — use it directly for play/pause/seek.

**When to use:** Any ViewModel that needs to send cast commands or observe cast state.

```kotlin
// Source: https://developer.android.com/media/media3/session/connect-to-media-app

@HiltViewModel
class CastViewModel @Inject constructor(
    @ApplicationContext private val context: Context
) : ViewModel() {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val _player = MutableStateFlow<Player?>(null)
    val player: StateFlow<Player?> = _player.asStateFlow()

    fun connectToService() {
        val token = SessionToken(
            context,
            ComponentName(context, CastPlaybackService::class.java)
        )
        controllerFuture = MediaController.Builder(context, token).buildAsync()
        controllerFuture!!.addListener(
            { _player.value = controllerFuture!!.get() },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun castUrl(url: String, title: String) {
        val item = MediaItem.Builder()
            .setUri(url)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
            .build()
        _player.value?.apply {
            setMediaItem(item)
            prepare()
            play()
        }
    }

    override fun onCleared() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
```

### Pattern 4: DefaultCastOptionsProvider via manifest meta-data

**What:** Register `CastOptionsProvider` in AndroidManifest so Cast SDK auto-discovers it. Use `DefaultCastOptionsProvider` for the default media receiver (no custom receiver app needed).

```kotlin
// Source: https://developer.android.com/media/media3/cast/create-castplayer
// Uses DefaultCastOptionsProvider — receiver app ID CC1AD845 is the Default Media Receiver

// In AndroidManifest.xml (application block):
// <meta-data
//   android:name="com.google.android.gms.cast.framework.OPTIONS_PROVIDER_CLASS_NAME"
//   android:value="androidx.media3.cast.DefaultCastOptionsProvider" />
//
// <receiver android:name="androidx.mediarouter.media.MediaTransferReceiver" />
```

If a custom receiver is needed in the future, replace `DefaultCastOptionsProvider` with a custom `OptionsProvider` that sets `.setReceiverApplicationId(YOUR_APP_ID)`.

### Pattern 5: MediaRouteButton in Compose top bar

**What:** The cast device picker icon — tapping it opens the system cast dialog.

```kotlin
// Source: https://developer.android.com/media/media3/cast/create-castplayer
// media3-cast 1.9.0 added Compose MediaRouteButton support

// In top bar Composable (only show if castAvailable == true):
if (castAvailable) {
    MediaRouteButton(modifier = Modifier.size(24.dp))
}
```

### Anti-Patterns to Avoid

- **Calling `CastContext.getSharedInstance(context)` (sync, no executor):** Deprecated since Cast SDK 21.1.0. Can ANR on slower devices. Always use the async overload with executor.
- **Creating CastPlayer in an Activity:** Leads to session loss on rotation. Always create in `MediaSessionService`.
- **Not calling `MediaController.releaseFuture()`:** Leaks the service binding. Always release in `onCleared()`.
- **Holding MediaController reference past service lifecycle:** MediaController auto-disconnects when service dies; listen for disconnection via `MediaController.Listener.onDisconnected`.
- **Network security config missing local IPs:** Cleartext must be permitted for cast commands over local LAN. Current `network_security_config.xml` only covers 192.168.0.0 and 10.0.0.0 subnets — verify the actual Chromecast IP range is covered.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Media notification with controls | Custom notification builder + RemoteViews | `MediaSessionService` auto-notification | Auto-syncs with MediaSession state; handles Android 12 notification permission; handles lock screen / quick settings |
| Cast device picker dialog | Custom device list dialog | `MediaRouteButton` + Cast SDK dialog | SDK handles mDNS discovery, device filtering, connection UX, and accessibility |
| Play/pause/seek from notification | `BroadcastReceiver` + `PendingIntent` | Media3 auto-handles via `MediaSession.setCallback` | Media3 wires notification buttons to session commands without any receiver code |
| Local↔Cast player switching | Manual `setPlayer()` / `Player` swapping | `CastPlayer.Builder.setLocalPlayer(exoPlayer)` | Media3 1.9.x handles the transition automatically including state handoff |
| Session persistence across background | `Service.startForeground()` + wake lock | `MediaSessionService` | Foreground service lifetime, wakelock, and notification binding all handled internally |
| Play Services check | `PackageManager.resolveService()` | `CastContext.getSharedInstance(executor).addOnFailureListener` | SDK-provided check is authoritative; manual checks may give false positives |

**Key insight:** Media3's MediaSessionService + CastPlayer handles the entire stack from foreground service → notification → Cast session → local fallback. Every piece of boilerplate you'd write by hand has a known bug (ANR on sync init, session drop on rotation, wrong foreground service type on Android 14). Use the stack, don't fight it.

---

## Common Pitfalls

### Pitfall 1: Missing `media3-cast` dependency

**What goes wrong:** `CastPlayer` class not found at compile time. `play-services-cast-framework` is in the project but `media3-cast` is not — they are separate.
**Why it happens:** `play-services-cast-framework` was added for Phase 2 discovery; `media3-cast` is the Media3 integration layer on top of it.
**How to avoid:** Add `implementation(libs.media3.cast)` to `app/build.gradle.kts` and add the entry to `libs.versions.toml`.
**Warning signs:** `ClassNotFoundException: androidx.media3.cast.CastPlayer` at startup.

### Pitfall 2: CastContext crash on non-Play-Services devices

**What goes wrong:** App crashes with `RuntimeException` on Amazon Fire, Huawei (no HMS), or custom AOSP devices.
**Why it happens:** `CastContext.getSharedInstance()` throws when the Cast SDK module can't load from Play Services.
**How to avoid:** Wrap CastContext init in try-catch (see Pattern 1). Set `castAvailable = false`; hide all Cast UI; skip `CastPlaybackService` start.
**Warning signs:** Firebase Crashlytics showing `RuntimeException: DynamiteModule` in production.

### Pitfall 3: Android 14 `MissingForegroundServiceTypeException`

**What goes wrong:** Service crashes immediately on Android 14 devices when calling `startForeground()` without the correct manifest declaration.
**Why it happens:** Android 14 (API 34) requires `android:foregroundServiceType="mediaPlayback"` on the `<service>` tag AND `<uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />`. Missing either one causes a hard crash.
**How to avoid:** Add both the permission and the service type to `AndroidManifest.xml`.
**Warning signs:** `android.app.MissingForegroundServiceTypeException` in logcat immediately on service start.

### Pitfall 4: `ForegroundServiceStartNotAllowedException` on Cast media item transition

**What goes wrong:** Service cannot start in foreground when it's triggered from a background transition (Cast auto-advancing to next item).
**Why it happens:** When `CastPlayer` transitions between playlist items, it briefly enters `STATE_IDLE` then `STATE_READY`, which causes MediaSessionService to restart the foreground state. On Android 12+, services cannot start in foreground from the background unless an exemption applies.
**How to avoid:** This was a known issue (androidx/media #245) that was fixed in Media3. Using 1.9.2 (already the project version) means the fix is present. Do not downgrade.
**Warning signs:** `ForegroundServiceStartNotAllowedException` in crashlytics on playlist transitions.

### Pitfall 5: Network security config doesn't cover all Cast device IPs

**What goes wrong:** Cast commands silently fail on devices at IPs outside the configured cleartext ranges.
**Why it happens:** `network_security_config.xml` currently only covers `192.168.0.0` and `10.0.0.0` subnets. Some routers assign Chromecast devices IPs in `192.168.1.x` or `172.16.x.x`.
**How to avoid:** Update `network_security_config.xml` to cover the full private IP space, or switch to hostname-matching for the local network. Chromecast always communicates over local LAN so cleartext is fine.
**Warning signs:** Cast connection appears to succeed (Cast SDK shows device as connected) but `setMediaItem` + `play()` silently does nothing.

### Pitfall 6: `MediaController.buildAsync()` result used before ready

**What goes wrong:** `NullPointerException` or `IllegalStateException` when calling `player.play()` immediately after `buildAsync()` on a cold start.
**Why it happens:** `buildAsync()` returns a `ListenableFuture` — the MediaController is not ready until the listener fires.
**How to avoid:** Only expose the MediaController through a StateFlow that is `null` until the future completes. ViewModel consumers guard with `?.` or use `collectLatest` from a non-null emission.
**Warning signs:** `IllegalStateException: Controller is released` on first cast attempt.

### Pitfall 7: `DefaultCastOptionsProvider` device discovery filtering

**What goes wrong:** Chromecast devices that use custom namespaces are not discovered.
**Why it happens:** `DefaultCastOptionsProvider` has no `supportedNamespaces` filter — it discovers all Cast-capable devices, which is correct for the default receiver.
**How to avoid:** No action needed for Phase 3. If Phase 4+ adds a custom receiver, supply `setReceiverApplicationId` in a custom `OptionsProvider`. For now, `DefaultCastOptionsProvider` is correct.
**Warning signs:** Not applicable for Phase 3.

---

## Code Examples

### Full Manifest additions for Phase 3

```xml
<!-- Source: https://developer.android.com/media/media3/session/background-playback
             https://developer.android.com/about/versions/14/changes/fgs-types-required -->

<!-- Permissions — add to existing permission block -->
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />

<!-- Inside <application> block -->

<!-- Cast OptionsProvider -->
<meta-data
    android:name="com.google.android.gms.cast.framework.OPTIONS_PROVIDER_CLASS_NAME"
    android:value="androidx.media3.cast.DefaultCastOptionsProvider" />

<!-- MediaRouter receiver for Cast output switcher -->
<receiver android:name="androidx.mediarouter.media.MediaTransferReceiver" />

<!-- MediaButtonReceiver for hardware media buttons + playback resumption -->
<receiver android:name="androidx.media3.session.MediaButtonReceiver"
    android:exported="true">
    <intent-filter>
        <action android:name="android.intent.action.MEDIA_BUTTON" />
    </intent-filter>
</receiver>

<!-- CastPlaybackService -->
<service
    android:name=".cast.CastPlaybackService"
    android:foregroundServiceType="mediaPlayback"
    android:exported="true">
    <intent-filter>
        <action android:name="androidx.media3.session.MediaSessionService" />
        <action android:name="android.media.browse.MediaBrowserService" />
    </intent-filter>
</service>
```

### CastOptionsProvider (custom, when not using DefaultCastOptionsProvider)

```kotlin
// Source: https://developers.google.com/cast/codelabs/cast-videos-android
// Only needed if switching away from DefaultCastOptionsProvider in future phases

class CastOptionsProvider : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions =
        CastOptions.Builder()
            .setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID)
            .build()

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider> =
        emptyList()
}
```

### CastRepository — central cast state + Play Services guard

```kotlin
// Pattern for the singleton that all ViewModels talk to

@Singleton
class CastRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val castAvailable: Boolean = checkPlayServicesAvailable()

    private fun checkPlayServicesAvailable(): Boolean = try {
        CastContext.getSharedInstance(context, Executors.newSingleThreadExecutor())
        true
    } catch (e: RuntimeException) {
        // DynamiteModule.LoadingException means no Play Services
        false
    }

    fun getCastContext(): CastContext? {
        if (!castAvailable) return null
        return try {
            CastContext.getSharedInstance(context)
        } catch (_: Exception) {
            null
        }
    }
}
```

### SessionAvailabilityListener for connectivity resilience

```kotlin
// Source: https://developer.android.com/reference/androidx/media3/cast/CastPlayer
// Attach to CastPlayer to know when Cast session connects/disconnects

castPlayer.setSessionAvailabilityListener(object : CastPlayer.SessionAvailabilityListener {
    override fun onCastSessionAvailable() {
        // Cast session established — player is now routing to Chromecast
    }
    override fun onCastSessionUnavailable() {
        // Cast session lost — CastPlayer falls back to ExoPlayer (local)
    }
})
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `CastPlayer(castContext)` (cast-only) | `CastPlayer.Builder(context).setLocalPlayer(exoPlayer)` | Media3 1.9.0 (Dec 2025) | One player object handles both local and remote — no manual switching |
| `CastContext.getSharedInstance(context)` (sync) | `CastContext.getSharedInstance(context, executor)` (async Task) | Cast SDK 21.1.0 | Eliminates ANR risk; use `addOnSuccessListener/addOnFailureListener` |
| `ExoPlayer2` + `MediaSessionConnector` | `Media3 MediaSession` | Media3 1.0.0 (2022) | Unified API; `MediaSessionService` replaces the old connector pattern entirely |
| Manual foreground service + notification | `MediaSessionService` auto-notification | Media3 1.0.0 | 0 notification boilerplate; fully system-managed |
| `RemoteMediaClient` directly | `CastPlayer` implementing `Player` | Media3 first release | Same Player interface for local and cast; UI code is unchanged |

**Deprecated/outdated:**
- `CastPlayer(CastContext)` constructor: Deprecated in 1.9.0, replaced by `CastPlayer.Builder`. Still works but logs deprecation warning.
- `CastContext.getSharedInstance(Context)` (no executor): Deprecated in Cast SDK 21.1.0. Use async overload.
- `MediaSessionConnector` (from `media2`): Replaced entirely by Media3 `MediaSession`. Do not use.

---

## Validation Architecture

`workflow.nyquist_validation` is not present in `.planning/config.json`, treated as enabled.

### Test Framework

| Property | Value |
|----------|-------|
| Framework | No test framework configured yet |
| Config file | None — Wave 0 gap |
| Quick run command | `./gradlew :app:testDebugUnitTest` |
| Full suite command | `./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| CAST-02 | CastViewModel.castUrl() sends correct MediaItem to player | Unit (mock Player) | `./gradlew :app:testDebugUnitTest --tests "*.CastViewModelTest"` | Wave 0 |
| CAST-07 | CastPlaybackService stays alive when no activity bound | Manual — requires physical Chromecast | N/A — hardware required | Manual only |
| CAST-08 | Foreground service notification appears with correct controls | Instrumented or manual | `./gradlew :app:connectedDebugAndroidTest --tests "*.CastNotificationTest"` | Wave 0 |

### Sampling Rate

- **Per task commit:** `./gradlew :app:testDebugUnitTest`
- **Per wave merge:** `./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest`
- **Phase gate:** Full suite green + manual cast test on physical device

### Wave 0 Gaps

- [ ] `app/src/test/java/com/aircast/cast/CastViewModelTest.kt` — covers CAST-02 (mock Player via Robolectric or manual fake)
- [ ] `app/src/test/java/com/aircast/cast/CastRepositoryTest.kt` — covers Play Services guard logic
- [ ] `app/src/androidTest/java/com/aircast/cast/CastNotificationTest.kt` — covers CAST-08 notification appearance
- [ ] `app/src/test/java/com/aircast/ExampleUnitTest.kt` — placeholder only, no real tests currently exist

---

## Open Questions

1. **`play-services-cast-framework` version to declare explicitly**
   - What we know: `media3-cast` pulls it in transitively; current project declares it without a version ref in `libs.versions.toml`
   - What's unclear: Whether the transitively resolved version (likely 22.x) conflicts with any other Play Services lib in the project
   - Recommendation: Check `./gradlew :app:dependencies | grep cast-framework` after adding `media3-cast`; pin in `libs.versions.toml` only if there's a version conflict

2. **Network security config subnet coverage for all Chromecast IPs**
   - What we know: Current config covers `192.168.0.0` and `10.0.0.0` but not `192.168.1.x`, `192.168.2.x`, etc.
   - What's unclear: Whether the Cast SDK uses HTTP (cleartext) for media transport or only for control — if media URLs are HTTPS this may not matter
   - Recommendation: Broaden to cover all RFC-1918 private space (`192.168.0.0/16`, `10.0.0.0/8`, `172.16.0.0/12`) in `network_security_config.xml` to be safe

3. **Session resilience on reconnect after keep-alive signal**
   - What we know: `DeviceDiscoveryRepository.startKeepAlive()` already sets `prefsRepository.setSelectedDevice()` when a device comes back online
   - What's unclear: Whether `CastPlayer` auto-reconnects when `SessionAvailabilityListener.onCastSessionAvailable()` fires after a drop, or whether the ViewModel must explicitly re-send `setMediaItem + play`
   - Recommendation: Implement `onCastSessionAvailable` in the service to re-send the last known MediaItem from a stored state; this ensures seamless resume after a brief WiFi blip

---

## Sources

### Primary (HIGH confidence)

- Official Android docs — https://developer.android.com/media/media3/cast/create-castplayer — CastPlayer.Builder, manifest setup, Compose MediaRouteButton
- Official Android docs — https://developer.android.com/media/media3/session/background-playback — MediaSessionService lifecycle, manifest declarations, auto-notification
- Official Android docs — https://developer.android.com/media/media3/session/connect-to-media-app — MediaController.buildAsync, SessionToken, lifecycle management
- Official Android docs — https://developer.android.com/about/versions/14/changes/fgs-types-required — Android 14 foreground service type requirements, FOREGROUND_SERVICE_MEDIA_PLAYBACK
- Media3 release notes — https://developer.android.com/jetpack/androidx/releases/media3 — 1.9.x cast changes, LifecycleService for MediaSessionService, ForegroundServiceStartNotAllowedException fixes

### Secondary (MEDIUM confidence)

- Google Cast developer docs — https://developers.google.com/android/reference/com/google/android/gms/cast/framework/CastContext — async init pattern, OptionsProvider registration
- androidx/media GitHub issue #245 (CLOSED/COMPLETED) — ForegroundServiceStartNotAllowedException on CastPlayer item transition; confirmed fixed in post-beta03 releases

### Tertiary (LOW confidence)

- Google Issue Tracker #142698002 — `CastContext.getSharedInstance()` ANR; corroborates async init requirement (not an official doc but widely referenced)
- Medium articles on MediaSessionService + Hilt patterns — corroborate SessionToken binding approach; not primary sources

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — verified against official Media3 and Cast SDK docs; versions match project's existing `libs.versions.toml`
- Architecture patterns: HIGH — code examples sourced from official Android developer documentation
- Pitfalls: HIGH (pitfalls 1-4) / MEDIUM (pitfalls 5-7) — core pitfalls verified with official docs; network config and reconnect pitfalls from code inspection + best practices

**Research date:** 2026-03-16
**Valid until:** 2026-04-16 (Media3 is actively updated; check release notes if >30 days old)
