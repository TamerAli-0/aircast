# Phase 8: Gesture Remote + Polish - Research

**Researched:** 2026-03-16
**Domain:** Compose gesture detection, ambient UI, volume/seek cast control
**Confidence:** HIGH

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| GEST-01 | Swipe left/right to seek forward/backward on TV | `detectHorizontalDragGestures` accumulates X delta; threshold triggers seekTo(position ± offset) |
| GEST-02 | Swipe up/down to control volume on TV | `detectVerticalDragGestures` accumulates Y delta; maps to DLNACast.setVolume() or CastPlayer.setDeviceVolume() |
| GEST-03 | Tap to play/pause | `detectTapGestures(onTap = ...)` — must be separate `pointerInput` block from drag detector |
| GEST-04 | Double-tap to skip forward/backward | `detectTapGestures(onDoubleTap = ...)` with Offset.x check for left vs right half |
| GEST-05 | Remote control screen with traditional buttons as alternative | Standard Compose layout with IconButton D-pad grid; calls same CastViewModel methods |
| UI-04 | Ambient Now Playing screen with glassmorphism while casting | CastControlScreen full redesign: artwork → Haze hazeSource + blurred GlassSurface overlay |
</phase_requirements>

---

## Summary

Phase 8 is the final phase — a gesture touchpad, a D-pad remote screen, and an ambient Now Playing UI upgrade. All three build on top of an already-functioning cast session (CastViewModel + ICastProtocol already expose pause/resume/seekTo) and the Haze glassmorphism already wired into the app's theme system.

The gesture work is purely Compose input handling. `detectHorizontalDragGestures`, `detectVerticalDragGestures`, and `detectTapGestures` each run in separate `pointerInput` modifier instances because each is a blocking detector — stacking them in one block silently starves the later ones. Seek and volume both work through the existing `ICastProtocol` interface with minor additions: `seekTo(positionMs)` already exists; volume needs a new `setVolume(level: Float)` method added to `ICastProtocol`, implemented in `ChromecastProtocol` via `CastPlayer.setDeviceVolume()` and in `DlnaProtocol` via `DLNACast.setVolume()`.

The ambient Now Playing screen replaces the current plain `CastControlScreen` (which uses a large Cast icon and plain background) with a full-screen artwork layout. The existing `GlassSurface` and `GlassCard` components plus Haze 1.5.4 are already in place — the work is layout and image loading, not new blur infrastructure. Coil 3.1.0 is already a dependency; artwork is loaded via `AsyncImage`. The Android Palette API (`androidx.palette:palette`) extracts dominant color from artwork to tint the background dynamically.

**Primary recommendation:** Extend `ICastProtocol` with `setVolume(Float)`, build `GestureTouchpad` as a standalone composable with three `pointerInput` blocks, replace `CastControlScreen`'s center area with the ambient layout, and add a `RemoteScreen` navigated to from the Now Playing screen. No new dependencies are needed beyond `androidx.palette:palette`.

---

## Standard Stack

### Core (already in project)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Compose Foundation | via BOM 2024.12.01 | `pointerInput`, `detectDragGestures`, `detectTapGestures` | Built-in Compose gesture API |
| Compose Animation | via BOM 2024.12.01 | `AnimatedVisibility`, `animateFloatAsState` for gesture feedback indicators | Built-in Compose animation |
| Haze | 1.5.4 | `hazeSource` / `hazeEffect` for glassmorphism blur | Already in project, wired via `LocalHazeState` |
| Coil 3 | 3.1.0 | `AsyncImage` for artwork loading | Already in project |
| Media3 Cast | 1.9.2 | `CastPlayer.setDeviceVolume()` for Chromecast volume | Already in project |
| UPnPCast | 1.1.2 | `DLNACast.setVolume(Int)` for DLNA volume | Already in project |

### New Dependency Required
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| androidx.palette:palette | 1.0.0 | Extract dominant color from artwork Bitmap to animate background tint | Only for ambient Now Playing screen |

**Installation:**
```kotlin
// In app/build.gradle.kts
implementation("androidx.palette:palette:1.0.0")
```

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `detectHorizontalDragGestures` + `detectVerticalDragGestures` separately | `detectDragGestures` with angle math | Two specialized detectors are cleaner and self-documenting; `detectDragGestures` requires manual direction classification |
| `androidx.palette:palette` | kmpalette multiplatform library | kmpalette is KMP overhead for an Android-only project; `androidx.palette` is simpler and already in the Android Jetpack universe |
| `CastPlayer.setDeviceVolume()` | `CastPlayer.setVolume()` (stream volume) | `setDeviceVolume()` controls physical TV speaker volume; `setVolume()` controls stream signal level — device volume is what users expect from a remote |

---

## Architecture Patterns

### Recommended File Layout for Phase 8
```
ui/
├── cast/
│   ├── CastControlScreen.kt      # REPLACE with ambient Now Playing — full rewrite
│   ├── CastViewModel.kt          # ADD setVolume(), extend CastUiState with volumeLevel
│   ├── GestureTouchpad.kt        # NEW — standalone touchpad composable
│   └── RemoteScreen.kt           # NEW — traditional D-pad remote UI
cast/
│   ├── ICastProtocol.kt          # ADD fun setVolume(level: Float)
│   ├── ChromecastProtocol.kt     # IMPLEMENT setVolume via CastPlayer.setDeviceVolume
│   └── DlnaProtocol.kt           # IMPLEMENT setVolume via DLNACast.setVolume
```

### Pattern 1: Multiple Gesture Detectors (CRITICAL)

**What:** Each top-level gesture detector blocks its coroutine. To combine tap detection with drag detection, use separate `pointerInput` modifier instances, not nested calls.

**When to use:** Whenever `GestureTouchpad` needs to handle both taps and swipes simultaneously.

**Example:**
```kotlin
// Source: https://developer.android.com/develop/ui/compose/touch-input/pointer-input/understand-gestures
Box(
    modifier = Modifier
        .fillMaxSize()
        // Block 1: tap + double-tap (must NOT share with drag detector)
        .pointerInput(onTap, onDoubleTapLeft, onDoubleTapRight) {
            detectTapGestures(
                onTap = { onTap() },
                onDoubleTap = { offset ->
                    val isRightHalf = offset.x > size.width / 2
                    if (isRightHalf) onDoubleTapRight() else onDoubleTapLeft()
                }
            )
        }
        // Block 2: horizontal drag (seek) — separate pointerInput
        .pointerInput(onSeek) {
            detectHorizontalDragGestures(
                onDragEnd = { /* commit accumulated delta */ }
            ) { change, dragAmount ->
                change.consume()
                onSeek(dragAmount)
            }
        }
        // Block 3: vertical drag (volume) — separate pointerInput
        .pointerInput(onVolume) {
            detectVerticalDragGestures { change, dragAmount ->
                change.consume()
                onVolume(-dragAmount) // negative: swipe up = increase volume
            }
        }
)
```

### Pattern 2: Threshold-Based Seek Delta

**What:** Accumulate gesture delta in a local var; only fire `seekTo` when a threshold is crossed, then reset accumulator. This prevents spamming the cast session with tiny seeks.

**When to use:** Horizontal drag for seek — raw pixel deltas are too fine-grained for seek commands.

**Example:**
```kotlin
// Inside GestureTouchpad
var accumulatedSeekDelta by remember { mutableFloatStateOf(0f) }

// Horizontal drag handler:
onSeek = { rawDelta ->
    accumulatedSeekDelta += rawDelta
    val seekThresholdPx = 60f
    if (kotlin.math.abs(accumulatedSeekDelta) >= seekThresholdPx) {
        val direction = if (accumulatedSeekDelta > 0) 1 else -1
        viewModel.seekRelative(direction * 10_000L) // 10-second increments
        accumulatedSeekDelta = 0f
        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
}
```

### Pattern 3: Volume Delta Smoothing

**What:** DLNA volume is 0–100 Int; Chromecast volume is 0.0–1.0 Float. Map vertical swipe pixels to a normalized delta, apply to cached current volume. For DLNA: read current volume from `DLNACast.getVolume()`, clamp to 0–100, call `DLNACast.setVolume(newLevel)`. For Chromecast: use `CastPlayer.deviceVolume` / `CastPlayer.deviceVolumeRange`.

**When to use:** Vertical drag for volume in `GestureTouchpad`.

### Pattern 4: Ambient Now Playing Layout

**What:** Full-screen dark background with blurred artwork behind, GlassSurface overlay holding controls. The existing `hazeSource`/`hazeEffect` pattern from `AppNavGraph` and `GlassComponents.kt` applies directly.

**When to use:** Replacing current `CastControlScreen` center content for UI-04.

**Example structure:**
```kotlin
// Source: Existing GlassComponents.kt pattern + Palette API
Box(modifier = Modifier.fillMaxSize()) {
    // Layer 1: blurred artwork background
    AsyncImage(
        model = artworkUrl,
        modifier = Modifier
            .fillMaxSize()
            .hazeSource(hazeState)  // makes this the blur source
            .blur(radius = 40.dp),  // Compose BlurEffect (API 31+)
        contentScale = ContentScale.Crop
    )
    // Layer 2: dark scrim for contrast
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
    // Layer 3: glass controls panel
    GlassSurface(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
        // seekbar, play/pause, volume, subtitle button, queue button, sleep timer
    }
}
```

### Pattern 5: Dominant Color Background Animation

**What:** Extract artwork dominant color via Palette API, animate background tint with `animateColorAsState`.

**Example:**
```kotlin
// Source: https://developer.android.com/develop/ui/views/graphics/palette-colors
var dominantColor by remember { mutableStateOf(MaterialTheme.colorScheme.background) }
val animatedColor by animateColorAsState(dominantColor, animationSpec = tween(800))

// After Coil AsyncImage success callback:
val bitmap = (painter.state.painter as? BitmapPainter)?.image?.asAndroidBitmap()
bitmap?.let {
    Palette.from(it).generate { palette ->
        dominantColor = Color(
            palette?.getDarkMutedColor(defaultColor) ?: defaultColor
        )
    }
}
```

### Pattern 6: CastViewModel seekRelative

**What:** Phase 8 needs seek-by-offset, not seek-to-absolute. Add a convenience function that reads `uiState.positionMs` and calls the existing `seekTo`.

**Example:**
```kotlin
// In CastViewModel.kt — ADD:
fun seekRelative(offsetMs: Long) {
    val newPosition = (_uiState.value.positionMs + offsetMs).coerceAtLeast(0L)
    seekTo(newPosition)
}
```

### Pattern 7: D-pad Remote Screen

**What:** A simple Compose screen with a D-pad grid (Up/Down/Left/Right/OK buttons) plus volume up/down and play/pause. The D-pad commands route to the existing cast controls. No directional navigation is sent to the TV (Chromecast doesn't support D-pad navigation; DLNA also doesn't — this remote controls playback, not TV cursor).

**When to use:** GEST-05, accessible from a button on the Now Playing screen.

### Anti-Patterns to Avoid

- **Stacking gesture detectors in one `pointerInput` block:** The second detector silently never executes. Always use separate modifier instances. Confirmed by official Android docs.
- **Calling `seekTo` on every pixel of drag:** Will flood the cast session. Use threshold accumulation (Pattern 2).
- **Using `CastPlayer.setVolume()` instead of `setDeviceVolume()`:** `setVolume()` controls the signal level fed to the receiver, not the physical speaker. Users expect to control TV speaker volume.
- **Blocking the main thread in Palette generation:** `Palette.from(bitmap).generate(listener)` runs asynchronously with a callback — use the async form, not `.generate()` (synchronous) on the main thread.
- **Applying `hazeSource` to the hazeEffect composable:** The blur source must be a parent/sibling that renders the background. `GlassSurface` applies `hazeEffect` — it reads from whatever has `hazeSource` applied upstream.
- **Using `Modifier.blur()` on API < 31:** `Modifier.blur()` uses RenderEffect which is Android 12+ only. Haze handles this gracefully (falls back to scrim) but direct `Modifier.blur()` usage will crash on API 26–30. Use Haze's `hazeSource`/`hazeEffect` instead.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Glassmorphism blur | Custom RenderEffect wrapper | Haze 1.5.4 (already in project) | API level fallback, tint layering, noise factor — all handled |
| Image loading with async states | Custom ImageLoader | Coil 3 `AsyncImage` | Caching, error states, content scale, transformations |
| Dominant color extraction | Custom bitmap pixel sampling | `androidx.palette:palette` | Handles saturation/luminance scoring, not just most-frequent color |
| Haptic feedback throttling | Custom vibration timing | `LocalHapticFeedback.performHapticFeedback()` | Respects user haptic settings; no VIBRATE permission needed |
| Seek accumulation with velocity | Custom fling detector | Simple threshold accumulator | Seek is discrete (10s jumps); fling physics would overshoot and feel wrong for a remote |

**Key insight:** This phase is primarily layout + wiring. The entire tech stack (Haze, Coil, Media3, Compose gestures) is already present. The delta is integrating them with the gesture callbacks and the new ambient layout.

---

## Common Pitfalls

### Pitfall 1: Multiple Gesture Detectors in One pointerInput Block
**What goes wrong:** You add `detectTapGestures` then `detectDragGestures` in the same `pointerInput` block. Drag gestures never fire. No error is thrown.
**Why it happens:** `detectTapGestures` is a suspending function that loops forever — it never returns, so the line after it is unreachable.
**How to avoid:** Always use one `pointerInput` per top-level detector. Each block runs in its own coroutine.
**Warning signs:** Gestures that work in isolation but stop working when combined.

### Pitfall 2: Volume Control Crashes on Devices Without CastPlayer.setDeviceVolume Support
**What goes wrong:** `CastPlayer.setDeviceVolume()` requires the Cast device to support device volume commands. Some older Chromecast models only support stream volume.
**Why it happens:** Media3's CastPlayer added full volume support in 1.9.0 (already in project) but command availability is device-dependent.
**How to avoid:** Check `castPlayer.isCommandAvailable(Player.COMMAND_SET_DEVICE_VOLUME)` before calling; fall back to `setVolume()` (stream volume) if not available.
**Warning signs:** IllegalStateException or silent no-ops on older devices.

### Pitfall 3: DLNA Volume is Synchronous Polling
**What goes wrong:** You read DLNA volume with `DLNACast.getVolume()` (synchronous) from the main thread to compute the new volume level before calling `setVolume()`. This blocks the UI thread.
**Why it happens:** `DLNACast.getVolume()` performs a network call synchronously.
**How to avoid:** Cache the last-known volume level in `DlnaProtocol` (or `CastUiState`). Update it on a background coroutine with a polling interval (already done in `DlnaProtocol.startProgressPolling()`). Use the cached value in the gesture handler.
**Warning signs:** UI jank or ANR during swipe-up gestures on DLNA sessions.

### Pitfall 4: Palette API on Large Bitmaps
**What goes wrong:** Calling `Palette.from(fullSizeBitmap).generate()` on a 1080p artwork image blocks for 200–400ms.
**Why it happens:** Palette scans all pixels to build color histograms.
**How to avoid:** Use `Palette.Builder(bitmap).resizeBitmapArea(112 * 112)` to downsample before analysis, or let Coil scale the image down (use a small `AsyncImage` size for the palette source).
**Warning signs:** Frame drops or janky animation when artwork first loads.

### Pitfall 5: hazeSource Must Be on the Background Layer
**What goes wrong:** You apply `hazeSource` to the GlassSurface itself, expecting it to blur its own content.
**Why it happens:** Haze requires the source to be a separate composable behind the effect composable — the source captures the rendered content below it.
**How to avoid:** Apply `hazeSource(LocalHazeState.current)` to the `AsyncImage` or background `Box`. Apply `hazeEffect` (via `GlassSurface`) to the overlay. The existing pattern in `AppNavGraph.kt` (`NavHost` has `hazeSource`, `NavigationBar` has `hazeEffect`) is the correct model.
**Warning signs:** Blur has no visible effect — just a tinted overlay.

### Pitfall 6: seekRelative Going Negative
**What goes wrong:** User swipes right aggressively at position 0:00. `positionMs - 10_000 = -10_000`. Some cast implementations crash or behave unexpectedly with negative seek positions.
**Why it happens:** Not clamping the new position.
**How to avoid:** `seekTo(max(0L, currentPositionMs + offsetMs))`. Use Kotlin's `coerceAtLeast(0L)`.

---

## Code Examples

Verified patterns from official sources:

### GestureTouchpad Skeleton
```kotlin
// Source: https://developer.android.com/develop/ui/compose/touch-input/pointer-input/understand-gestures
@Composable
fun GestureTouchpad(
    onTap: () -> Unit,
    onDoubleTapLeft: () -> Unit,
    onDoubleTapRight: () -> Unit,
    onSeekDelta: (Float) -> Unit,
    onVolumeDelta: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .pointerInput(onTap, onDoubleTapLeft, onDoubleTapRight) {
                detectTapGestures(
                    onTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTap()
                    },
                    onDoubleTap = { offset ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (offset.x > size.width / 2f) onDoubleTapRight()
                        else onDoubleTapLeft()
                    }
                )
            }
            .pointerInput(onSeekDelta) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    onSeekDelta(dragAmount)
                }
            }
            .pointerInput(onVolumeDelta) {
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    onVolumeDelta(-dragAmount) // negative: up = louder
                }
            }
    )
}
```

### ICastProtocol Volume Extension
```kotlin
// Add to ICastProtocol.kt
/**
 * Set volume as a fraction 0.0–1.0.
 * Chromecast: maps to CastPlayer device volume.
 * DLNA: maps to DLNACast.setVolume() (0–100 Int).
 */
fun setVolume(level: Float)

/** Get current volume as 0.0–1.0. Returns null if not supported/known. */
fun getVolume(): Float?
```

### CastUiState Volume Field
```kotlin
data class CastUiState(
    // ... existing fields ...
    val volumeLevel: Float = 0.5f,    // ADD: 0.0–1.0, shown in Now Playing UI
)
```

### Artwork Loading with Palette
```kotlin
// Source: https://developer.android.com/develop/ui/views/graphics/palette-colors
var dominantColor by remember { mutableStateOf(Color.Transparent) }
val animatedBgColor by animateColorAsState(
    targetValue = dominantColor,
    animationSpec = tween(durationMillis = 600)
)

AsyncImage(
    model = ImageRequest.Builder(LocalContext.current)
        .data(artworkUrl)
        .size(128, 128)  // downsample for Palette
        .allowHardware(false) // Palette requires software bitmap
        .build(),
    contentDescription = null,
    onSuccess = { state ->
        val bmp = (state.result.image as? BitmapImage)?.bitmap
        bmp?.let {
            Palette.from(it).generate { palette ->
                palette?.getDarkMutedColor(0xFF0A0A0F.toInt())?.let { c ->
                    dominantColor = Color(c)
                }
            }
        }
    }
)
```

Note: `allowHardware(false)` is required for Palette because `Palette.from()` needs a software-backed bitmap. Hardware-backed bitmaps cannot be read pixel-by-pixel.

### CastViewModel seekRelative
```kotlin
// Add to CastViewModel.kt
fun seekRelative(offsetMs: Long) {
    val current = _uiState.value.positionMs
    seekTo((current + offsetMs).coerceAtLeast(0L))
}
```

### Haptic Feedback in Compose (no VIBRATE permission needed)
```kotlin
// Source: https://developer.android.com/develop/ui/views/haptics/haptic-feedback
val haptic = LocalHapticFeedback.current
// On each threshold cross:
haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
// On tap:
haptic.performHapticFeedback(HapticFeedbackType.LongPress)
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `GestureDetector` (View system) | `pointerInput` + `detectXxxGestures` (Compose) | Compose 1.0 (2021) | Pure Kotlin, no View inflation |
| `RemoteMediaClient.setStreamVolume()` | `CastPlayer.setDeviceVolume()` via Media3 | Media3 1.9.0 (2025) | Unified Player interface; setStreamVolume on CastPlayer is confirmed to not work reliably |
| Blocking `Palette.generate()` | `Palette.generate(listener)` async callback | Palette 1.0+ | Non-blocking UI thread |
| `hazeChild` / `hazeBackground` modifiers | `hazeEffect` / `hazeSource` modifiers | Haze 1.0 (2024) | API renamed — old names deprecated |

**Deprecated/outdated:**
- `hazeChild()` modifier: Renamed to `hazeEffect()` in Haze 1.0. The project already uses the correct `hazeEffect` name in `GlassComponents.kt`.
- `RemoteMediaClient.setStreamVolume()` directly: Confirmed by Media3 GitHub to not work reliably on most Chromecast devices. Use `CastPlayer.setDeviceVolume()`.

---

## Open Questions

1. **Does CastViewModel currently update `positionMs` in `CastUiState` from a polling loop?**
   - What we know: `CastUiState` has `positionMs` and `durationMs` fields. `CastViewModel.observePlayerState()` listens via `Player.Listener` but does not show a position polling loop.
   - What's unclear: Without a 1-second position tick, `positionMs` may stay stale. Seek-relative gestures read this value. A stale value means gestures calculate wrong seek targets.
   - Recommendation: Wave 1 of the gesture plan should add a `while(isActive) { update positionMs; delay(1000) }` coroutine in `CastViewModel`, or use `MediaController.currentPosition` directly in the gesture callback instead of reading from `uiState`.

2. **Does the project have `coil3.decode.BitmapImage` or `BitmapPainter` available for Palette extraction?**
   - What we know: Coil 3.1.0 is in the project. Coil 3 uses `coil3.Image` abstraction, not `android.graphics.Bitmap` directly. The `onSuccess` callback returns `AsyncImagePainter.State.Success`.
   - What's unclear: The exact import path for `BitmapImage` in coil3 vs coil2 changed. `coil3.decode.BitmapImage` exists in coil3 but needs to be imported correctly.
   - Recommendation: Use `allowHardware(false)` in the request and cast `result.image` to `coil3.decode.BitmapImage`. Access `.bitmap` property. Verify at implementation time.

3. **Does `DlnaProtocol` need a volume cache, or can it poll on-demand?**
   - What we know: `DlnaProtocol.startProgressPolling()` already runs a 1-second loop checking `DLNACast.getState()`. The state object includes volume.
   - What's unclear: Whether `DLNACast.getState().volume` (Int 0–100) is populated reliably across device brands.
   - Recommendation: Extend the existing polling loop to update `CastUiState.volumeLevel` from `DLNACast.getState().volume / 100f`. For the gesture handler, read from `CastUiState.volumeLevel` (cached), compute new level, call `DLNACast.setVolume(newInt)`.

---

## Validation Architecture

> `workflow.nyquist_validation` is not explicitly set to false in config.json — treating as enabled.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4 (junit:junit:4.13.2 in project) |
| Config file | None — standard Android test runner |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "com.aircast.ui.cast.*"` |
| Full suite command | `./gradlew :app:testDebugUnitTest` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| GEST-01 | seekRelative computes correct absolute position | unit | `./gradlew :app:testDebugUnitTest --tests "*.CastViewModelTest"` | Wave 0 |
| GEST-02 | Volume delta correctly maps to 0–100 Int for DLNA | unit | `./gradlew :app:testDebugUnitTest --tests "*.DlnaProtocolTest"` | Wave 0 |
| GEST-03 | tap gesture → pause/resume toggle | manual-only | N/A — requires physical device with touch | N/A |
| GEST-04 | double-tap left → skip back 10s; double-tap right → skip forward 10s | manual-only | N/A — requires physical touch input | N/A |
| GEST-05 | D-pad buttons call correct cast methods | unit | `./gradlew :app:testDebugUnitTest --tests "*.CastViewModelTest"` | Wave 0 |
| UI-04 | Now Playing screen renders without crash | manual-only | N/A — Compose UI test would require instrumented test | N/A |

### Sampling Rate
- **Per task commit:** `./gradlew :app:testDebugUnitTest`
- **Per wave merge:** `./gradlew :app:testDebugUnitTest`
- **Phase gate:** All unit tests green + manual gesture verification on device

### Wave 0 Gaps
- [ ] `app/src/test/java/com/aircast/ui/cast/CastViewModelTest.kt` — covers GEST-01 (`seekRelative` math), GEST-05 (volume clamping 0–1)
- [ ] `app/src/test/java/com/aircast/cast/DlnaProtocolVolumeTest.kt` — covers GEST-02 (Float → Int conversion, coercion at 0/100 boundaries)

---

## Sources

### Primary (HIGH confidence)
- Official Android docs — https://developer.android.com/develop/ui/compose/touch-input/pointer-input/understand-gestures — `pointerInput`, `detectTapGestures`, `detectDragGestures`, multiple detector pattern
- Official Android docs — https://developer.android.com/reference/androidx/media3/cast/CastPlayer — `setDeviceVolume`, `seekTo` signatures
- Haze official docs — https://chrisbanes.github.io/haze/latest/usage/ — `hazeSource`/`hazeEffect` modifiers, HazeTint, progressive blur, noise factor
- Official Android docs — https://developer.android.com/develop/ui/views/graphics/palette-colors — Palette async generation, `getDarkMutedColor`
- Official Android docs — https://developer.android.com/develop/ui/views/haptics/haptic-feedback — `LocalHapticFeedback`, `performHapticFeedback` — no VIBRATE permission required
- UPnPCast GitHub — https://github.com/yinnho/UPnPCast — `DLNACast.setVolume()`, `getVolume()`, `getState().volume` (0–100 Int)

### Secondary (MEDIUM confidence)
- Media3 PR #2279 — https://github.com/androidx/media/pull/2279 — confirms `setStreamVolume` doesn't work on Chromecast, `setDeviceVolume()` added
- Media3 1.9.0 blog — https://android-developers.googleblog.com/2025/12/media3-190-whats-new.html — CastPlayer volume support confirmed
- Coil docs — https://coil-kt.github.io/coil/compose/ — AsyncImage, `onSuccess` callback, `allowHardware(false)` for bitmap access

### Tertiary (LOW confidence)
- Medium article — `allowHardware(false)` required for Palette from Coil — confirmed by multiple sources but Coil 3 BitmapImage import path needs verification at implementation time

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — all libraries already in project except `androidx.palette`; APIs verified via official docs
- Architecture (gesture patterns): HIGH — `pointerInput` multiple-block pattern confirmed via official Android docs
- Volume control: HIGH for DLNA (UPnPCast API verified), HIGH for Chromecast via Media3 1.9.0 `setDeviceVolume`
- Ambient UI (Haze + Palette): HIGH for Haze (already in project, pattern verified), MEDIUM for Palette integration (Coil 3 BitmapImage import path needs confirmation at implementation)
- Pitfalls: HIGH — multiple-detector pitfall and `allowHardware(false)` are well-documented

**Research date:** 2026-03-16
**Valid until:** 2026-04-16 (stable Jetpack/Compose ecosystem; Haze 1.5.4 API stable)
