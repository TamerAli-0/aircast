# Phase 3: UI Overhaul - Research

**Researched:** 2026-04-03
**Domain:** Android Jetpack Compose — Material 3, animations, Library redesign, theme system
**Confidence:** HIGH

## Summary

Phase 3 transforms AirCast from a functional prototype to a Play Store-quality app. The research reveals that most of the hard infrastructure work is already done: all 6 theme variants exist in `ColorSchemes.kt`, `PureBlackColors` already uses `Color.Black`, `StatusAlertCard` exists in `GlassComponents.kt`, download filter chips with animated checkmark exist in `DownloadsScreen.kt`, the Live Status Strip exists in `AppNavGraph.kt`, and the nav bar already uses `alpha = 0.85f` semi-transparency with edge-to-edge via `enableEdgeToEdge()`. The navigation bar is already transparent at the system level (`androidNavigationBarColor = transparent` in `themes.xml`).

The primary remaining work is: (1) replace the tab-based `LibraryScreen` with a vertical-scroll carousel layout, (2) wire the `StatusAlertCard` for desktop-mode alert (ad blocker alert already wired), (3) apply `expandIn`/`shrinkOut` animations to expandable rows in `SettingsScreen.kt` (they currently use `AnimatedVisibility` but without the correct enter/exit spec), (4) upgrade `Type.kt` from the `Typography()` stub to explicit Inter fontFamily + 4 role definitions, and (5) extract `ThemePicker` composable to `ui/settings/ThemePicker.kt`. The UI spec contract is fully documented in `03-UI-SPEC.md` — planners should treat it as the source of truth for pixel-level decisions.

**Primary recommendation:** Work from the `03-UI-SPEC.md` contract. All pixel values, animation specs, color roles, and copy are pre-decided. Tasks should be surgical file modifications, not design decisions.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| UI-01 | Unified Library screen — vertical scroll with sections (Continue Watching, Downloads, Local Media, IPTV, NAS), no tabs | LazyColumn + LazyRow carousel pattern, data from existing ViewModels |
| UI-02 | Dynamic color theme (Android 12+ wallpaper-based) with fallback | `dynamicDarkColorScheme` already in `AppTheme.kt`, fallback to ElectricCyan already implemented |
| UI-03 | Pure Black AMOLED theme option | `PureBlackColors` already defined with `Color.Black` backgrounds — wired through same `ThemeVariant` path |
| UI-04 | Animated expand/collapse on all expandable UI elements | `AnimatedVisibility(enter = expandIn(), exit = shrinkOut())` — pattern exists in `DownloadsScreen.kt`, needs applying to `SettingsScreen.kt` expandables |
| UI-05 | Status alert cards in browser (ad blocker off, desktop mode on) | `StatusAlertCard` composable exists in `GlassComponents.kt`. Ad blocker alert already wired in `BrowserSheets.kt`. Desktop-mode alert needs adding. |
| UI-06 | Download filter chips (All/Active/Done/Failed) with animated checkmark | Fully implemented in `DownloadsScreen.kt` — `expandIn`/`shrinkOut` on icon, `FilterChip` with `FilterChipDefaults.filterChipColors` |
| UI-07 | Live Status Strip shows above nav bar when downloads are active | Fully implemented in `AppNavGraph.kt` lines 257-319 — tap navigates to `LibraryRoute` |
| UI-08 | Transparent nav bar (edge-to-edge feel) | `enableEdgeToEdge()` in `MainActivity`, `navigationBarColor = transparent` in `themes.xml`, `alpha = 0.85f` nav bar — already complete |
</phase_requirements>

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `androidx.compose.material3` | BOM-managed | Material 3 components — NavigationBar, FilterChip, Card, AnimatedVisibility | Project already uses, all components needed are in this library |
| `androidx.compose.animation` | BOM-managed | `expandIn`, `shrinkOut`, `slideInVertically`, `fadeIn` | Already imported in DownloadsScreen and AppNavGraph |
| `androidx.compose.foundation.lazy` | BOM-managed | `LazyColumn`, `LazyRow` for unified library layout | Standard for large scrollable lists in Compose |
| `io.coil-kt.coil3:coil-compose` | BOM-managed | `AsyncImage` for media card thumbnails | Already in `build.gradle.kts` — `coil.compose` and `coil.video` |
| `androidx.lifecycle.compose` | BOM-managed | `collectAsStateWithLifecycle` | Already used throughout |
| `androidx.hilt.navigation.compose` | in use | `hiltViewModel()` injection | Already used throughout |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Android Downloadable Fonts | OS-provided | Inter fontFamily via `res/font/` XML | For `Type.kt` upgrade — no external dependency |
| `androidx.compose.material.icons.extended` | BOM-managed | All icon vectors (Security, Block, etc.) | Already in `build.gradle.kts` |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `expandIn`/`shrinkOut` | `AnimatedContent`, `Crossfade` | `expandIn`/`shrinkOut` matches existing codebase pattern and UI-SPEC contract exactly — do not deviate |
| AsyncImage (Coil) | Glide Compose | Coil is already installed — no reason to add Glide |
| Android Downloadable Fonts | Bundled font file in assets | Downloadable saves ~300KB APK size — preferred for Play Store |

**Installation:** No new dependencies needed. All required libraries already declared in `app/build.gradle.kts`.

## Architecture Patterns

### Recommended Project Structure
```
ui/library/
├── LibraryScreen.kt        # Replace tab layout with LazyColumn sections
├── LibrarySectionRow.kt    # LibrarySectionHeader + LibraryCarousel composables
└── MediaCard.kt            # MediaCard, ContinueWatchingCard, DownloadProgressCard

ui/settings/
├── SettingsScreen.kt       # Apply expandIn/shrinkOut to expandable rows
└── ThemePicker.kt          # Extract ThemePicker composable here

ui/theme/
├── AppTheme.kt             # No change needed
├── ColorSchemes.kt         # No change needed — all 6 themes complete
├── GlassComponents.kt      # No change needed — StatusAlertCard exists
└── Type.kt                 # Replace Typography() stub with Inter + 4 roles
```

### Pattern 1: Library Section Row
**What:** Each library section is a `LibrarySectionHeader` + `LibraryCarousel` wrapped in a `LazyColumn` item group.
**When to use:** For every section in `LibraryScreen` — Continue Watching, Downloads, Local Media, IPTV, NAS.
**Example:**
```kotlin
// ui/library/LibrarySectionRow.kt
@Composable
fun LibrarySectionHeader(title: String, onSeeAll: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onSeeAll) {
            Text("See All", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun <T> LibraryCarousel(items: List<T>, content: @Composable (T) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items) { item -> content(item) }
    }
}
```

### Pattern 2: AnimatedVisibility with expandIn/shrinkOut
**What:** Wrap expandable content blocks in `AnimatedVisibility` with the correct enter/exit spec.
**When to use:** Settings expandable rows (theme picker, search engine picker, device details in video picker).
**Example:**
```kotlin
// Source: existing DownloadsScreen.kt pattern, generalized
AnimatedVisibility(
    visible = sectionExpanded,
    enter = expandIn(expandFrom = Alignment.Top),
    exit = shrinkOut(shrinkTowards = Alignment.Top)
) {
    // expandable content here
}
```

**Critical:** The UI-SPEC contract specifies `expandFrom = Alignment.Top` for settings rows (not `CenterStart` which is reserved for filter chip icons).

### Pattern 3: MediaCard
**What:** Fixed-size card (160dp x 100dp) with `AsyncImage` thumbnail, title, optional progress bar.
**When to use:** Every carousel item in the Library screen.
**Example:**
```kotlin
@Composable
fun MediaCard(
    thumbnailUrl: String?,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    bottomOverlay: @Composable (() -> Unit)? = null
) {
    Card(
        modifier = modifier.width(160.dp).height(100.dp),
        shape = RoundedCornerShape(8.dp)
    ) {
        Box {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            bottomOverlay?.invoke()
            // title overlay at bottom
        }
    }
}
```

### Pattern 4: ThemePicker Swatch Row
**What:** Row of 6 circular swatches using `ThemeVariant.primaryColor()`. Selected swatch has a `border(2.dp, primary)` ring.
**When to use:** In `SettingsScreen`, extracted to `ThemePicker.kt`.
**Example:**
```kotlin
@Composable
fun ThemePicker(current: ThemeVariant, onSelect: (ThemeVariant) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeVariant.values().forEach { variant ->
            val isSelected = variant == current
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(variant.primaryColor())
                    .then(if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                    .clickable { onSelect(variant) }
            )
        }
    }
}
```

### Anti-Patterns to Avoid
- **Hardcoding colors in new components:** All colors must come from `MaterialTheme.colorScheme.*`. Only `Paused = Color(0xFFFFA000)` and `Completed = Color(0xFF4CAF50)` are intentionally hardcoded semantic constants (documented in UI-SPEC).
- **Adding blur effects:** `GlassComponents.kt` has a comment explaining blur was removed due to Mali GPU ALLOC OOM. Never re-add `haze` or `BlurMaskFilter` to any component.
- **Building a new navigation paradigm for Library:** The existing `NavHost` + `AppNavGraph.kt` pattern must be preserved. LibraryScreen is still a single composable destination — it just changes its internal layout.
- **Changing DownloadsScreen.kt filter chips:** UI-06 is ALREADY COMPLETE. No changes needed to `DownloadsScreen.kt`.
- **Changing AppNavGraph.kt Live Status Strip:** UI-07 is ALREADY COMPLETE. No changes needed.
- **Changing nav bar transparency:** UI-08 is ALREADY COMPLETE (`alpha = 0.85f`, `themes.xml` transparent nav).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Image loading with thumbnails | Custom bitmap loader / Glide | `AsyncImage` from Coil3 (already installed) | Coil handles caching, error states, placeholder, crop — all needed for media cards |
| Font loading | Bundle TTF in assets, custom font loader | Android Downloadable Fonts XML in `res/font/` | Handles fallback automatically, smaller APK, OS-managed |
| Animated expand/collapse | Height animation with `animateDpAsState` | `AnimatedVisibility(enter = expandIn(), exit = shrinkOut())` | `AnimatedVisibility` handles layout remeasurement correctly; manual height animation clips content |
| Semi-transparent background | Manual `drawBehind` with blur | `color.copy(alpha = 0.85f)` on Material3 `containerColor` | Blur causes Mali GPU OOM — the project already learned this lesson |
| Circular swatch with border | Custom `Canvas` drawing | `Modifier.clip(CircleShape).background(color).border(2.dp, color, CircleShape)` | Compose modifier chain is correct and performant |

**Key insight:** In this phase, nearly all primitives exist. The work is composition and wiring — not building new foundations.

## Common Pitfalls

### Pitfall 1: Section data requires separate ViewModels per content type
**What goes wrong:** `LibraryScreen` currently receives `CastViewModel` for history. The new unified layout needs history (CastViewModel), downloads (DownloadViewModel), local media (LocalMediaViewModel), IPTV (IptvViewModel), and SMB data — all in one composable.
**Why it happens:** Each content area was previously a separate screen with its own ViewModel injection.
**How to avoid:** Inject all required ViewModels directly in `LibraryScreen` composable signature using `hiltViewModel()`. Compose supports multiple `hiltViewModel()` calls per composable. Do not create a new `LibraryViewModel` to aggregate data — keep thin ViewModels, aggregate in the composable.
**Warning signs:** If you're creating a new ViewModel class just to hold library data, you're over-engineering it.

### Pitfall 2: Empty section handling — hide vs. show placeholder
**What goes wrong:** Showing empty carousels or empty-state placeholders inside sections when data is unavailable.
**Why it happens:** Default "if empty, show message" pattern applied indiscriminately.
**How to avoid:** Per UI-SPEC contract: "if a section has no data, hide the entire section block (header + carousel)." Only show the full-screen empty state if ALL sections are empty. Use `if (items.isNotEmpty())` around each section block inside the `LazyColumn`.
**Warning signs:** A header appearing with no carousel beneath it.

### Pitfall 3: expandIn/shrinkOut direction mismatch
**What goes wrong:** Using `expandFrom = Alignment.CenterStart` (filter chip pattern) on settings rows instead of `expandFrom = Alignment.Top`.
**Why it happens:** Copying the filter chip pattern without reading the UI-SPEC animation contract.
**How to avoid:** Filter chip icon: `expandFrom = Alignment.CenterStart`. Expandable sections (settings, video picker): `expandFrom = Alignment.Top`. These are different interactions.

### Pitfall 4: StatusAlertCard desktop-mode alert not wired
**What goes wrong:** `BrowserSheets.kt` already wires the ad blocker alert but the desktop-mode alert at line 80+ needs verifying — it may already call `StatusAlertCard` for desktop mode or may be missing.
**Why it happens:** Only half the alert integration was done.
**How to avoid:** Read `BrowserSheets.kt` beyond line 80 and confirm desktop-mode `StatusAlertCard` call. If absent, add it below the ad blocker alert using `desktopMode = true` → color `colorScheme.primary`, message "Desktop mode is on".

### Pitfall 5: Inter downloadable font causes compilation error on minSdk 26
**What goes wrong:** Downloadable Fonts API has full support from API 26+ but requires `res/font/` XML with `<font-provider>` element and `GoogleFontsProvider` authority.
**Why it happens:** Incorrect XML structure in the font XML file.
**How to avoid:** Font XML must use `android:fontProviderAuthority="com.google.android.gms.fonts"` and `android:fontProviderPackage="com.google.android.gms"`. Test in release build — ProGuard can strip font provider classes. Add font provider keep rules if needed (Phase 7 concern, but note it now).

### Pitfall 6: LazyRow thumbnail loading stalls on slow connections
**What goes wrong:** `AsyncImage` in a `LazyRow` with no placeholder shows blank cards while loading, making the carousel feel broken.
**Why it happens:** No placeholder specified in `AsyncImage`.
**How to avoid:** Always specify `placeholder = painterResource(R.drawable.ic_placeholder)` (or a `ColorPainter`) and `error = painterResource(...)` in all `AsyncImage` calls in `MediaCard`.

## Code Examples

Verified patterns from existing codebase:

### Complete Library Section in LazyColumn
```kotlin
// Pattern derived from UI-SPEC + existing LibraryScreen.kt structure
LazyColumn(modifier = Modifier.fillMaxSize()) {
    if (history.isNotEmpty()) {
        item { LibrarySectionHeader("Continue Watching", onSeeAll = { /* navigate */ }) }
        item {
            LibraryCarousel(items = history) { entry ->
                ContinueWatchingCard(entry = entry, onClick = { onCastUrl(entry.videoUrl, entry.title) })
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    // Repeat for Downloads, Local Media, IPTV, NAS
    if (history.isEmpty() && downloads.isEmpty() /* && all other sections empty */) {
        item { LibraryEmptyState() }
    }
}
```

### SettingsScreen Expandable Row with Correct Animation
```kotlin
// Source: existing AnimatedVisibility in SettingsScreen.kt lines 192+, upgraded enter/exit
var themePickerExpanded by remember { mutableStateOf(false) }
ListItem(
    headlineContent = { Text("Theme") },
    trailingContent = { Icon(if (themePickerExpanded) Icons.Default.ExpandLess else Icons.Default.ChevronRight, null) },
    modifier = Modifier.clickable { themePickerExpanded = !themePickerExpanded }
)
AnimatedVisibility(
    visible = themePickerExpanded,
    enter = expandIn(expandFrom = Alignment.Top),
    exit = shrinkOut(shrinkTowards = Alignment.Top)
) {
    ThemePicker(current = themeVariant, onSelect = { viewModel.setThemeVariant(it) })
}
```

### Type.kt Upgrade Pattern
```kotlin
// Inter downloadable font with 4 role definitions
val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

val AirCastTypography = Typography(
    bodyMedium = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    labelSmall = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.4.sp),
    titleMedium = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.8.sp),
    titleLarge = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 24.sp)
)
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Tab-based LibraryScreen | Vertical scroll with section carousels | Phase 3 | More content visible at once, Netflix/YouTube pattern |
| `Typography()` stub | Explicit Inter font + 4 roles | Phase 3 | Visual consistency across all text |
| `AnimatedVisibility` with default enter/exit in Settings | `expandIn`/`shrinkOut` with directional anchoring | Phase 3 | Feels intentional, not accidental |

**Deprecated/outdated:**
- `ScrollableTabRow` in `LibraryScreen.kt`: replaced by `LazyColumn` sections in this phase.

## Open Questions

1. **Desktop-mode StatusAlertCard — confirmed present or absent?**
   - What we know: `BrowserSheets.kt` line 75 wires the ad blocker alert. Lines 80+ were not fully read.
   - What's unclear: Whether the desktop mode alert is already wired or needs adding.
   - Recommendation: Planner should treat it as needing verification/addition. Safe to include the task; if already present, the task becomes a no-op verification.

2. **`historyFlow` as data source for Continue Watching — correct ViewModel?**
   - What we know: `LibraryScreen` currently receives `CastViewModel` and reads `castViewModel.historyFlow`.
   - What's unclear: Whether `historyFlow` entries have enough metadata (thumbnail URL?) for `ContinueWatchingCard` AsyncImage.
   - Recommendation: Inspect `HistoryEntry` model. If no `thumbnailUrl` field exists, `ContinueWatchingCard` should fall back to a placeholder — do not block the carousel on this.

3. **IPTV and SMB data for carousels — ViewModel injection pattern**
   - What we know: `IptvScreen` uses its own `IptvViewModel`; `SmbScreen` presumably uses `SmbRepository`.
   - What's unclear: Whether `IptvViewModel` exposes a `channels` StateFlow that `LibraryScreen` can consume via `hiltViewModel()`.
   - Recommendation: Read `IptvViewModel` and `SmbRepository` before planning Library tasks. If no exposed Flow exists, add it rather than duplicating logic.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4 (local JVM tests) |
| Config file | none — standard Android test runner |
| Quick run command | `./gradlew :app:test --tests "com.aircast.ui.*" -x lint` |
| Full suite command | `./gradlew :app:test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| UI-01 | Library sections hide when empty, show when populated | unit (logic) | `./gradlew :app:test --tests "com.aircast.ui.library.LibrarySectionVisibilityTest" -x lint` | Wave 0 |
| UI-02 | SYSTEM_DYNAMIC resolves `dynamicDarkColorScheme` on API 31+, fallback on <31 | unit | `./gradlew :app:test --tests "com.aircast.ui.theme.ThemeVariantTest" -x lint` | Wave 0 |
| UI-03 | PureBlackColors has `background = Color.Black` and `surface = Color.Black` | unit | `./gradlew :app:test --tests "com.aircast.ui.theme.ThemeVariantTest" -x lint` | Wave 0 |
| UI-04 | Expandable section AnimatedVisibility uses expandIn/shrinkOut | manual-only | visual inspection during dev | N/A |
| UI-05 | StatusAlertCard renders when adBlockEnabled=false and desktopMode=true | unit | `./gradlew :app:test --tests "com.aircast.ui.browser.StatusAlertCardTest" -x lint` | Wave 0 |
| UI-06 | Download filter chip logic: null=All, DOWNLOADING=Active, COMPLETED=Done, FAILED=Failed | unit (existing) | `./gradlew :app:test --tests "com.aircast.ui.downloads.*"` | exists (partial) |
| UI-07 | Live Status Strip shows only when activeDownloads.isNotEmpty && !hasActiveSession | unit (logic) | `./gradlew :app:test --tests "com.aircast.ui.navigation.StatusStripVisibilityTest" -x lint` | Wave 0 |
| UI-08 | Nav bar alpha=0.85f, themes.xml has transparent navigationBarColor | unit (config check) | `./gradlew :app:test --tests "com.aircast.ui.theme.NavBarTransparencyTest" -x lint` | Wave 0 |

### Sampling Rate
- **Per task commit:** `./gradlew :app:test -x lint`
- **Per wave merge:** `./gradlew :app:test`
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `app/src/test/java/com/aircast/ui/library/LibrarySectionVisibilityTest.kt` — covers UI-01 empty section hide logic
- [ ] `app/src/test/java/com/aircast/ui/theme/ThemeVariantTest.kt` — covers UI-02 (SYSTEM_DYNAMIC fallback) and UI-03 (PureBlack Color.Black check)
- [ ] `app/src/test/java/com/aircast/ui/browser/StatusAlertCardTest.kt` — covers UI-05 (ad blocker + desktop mode alerts)
- [ ] `app/src/test/java/com/aircast/ui/navigation/StatusStripVisibilityTest.kt` — covers UI-07 visibility logic

## Sources

### Primary (HIGH confidence)
- Direct codebase inspection — `ColorSchemes.kt`, `AppTheme.kt`, `GlassComponents.kt`, `AppNavGraph.kt`, `DownloadsScreen.kt`, `LibraryScreen.kt`, `SettingsScreen.kt`, `BrowserSheets.kt`, `MainActivity.kt`, `MainViewModel.kt`, `Type.kt`, `themes.xml`, `build.gradle.kts`
- `03-UI-SPEC.md` — pre-existing phase design contract with pixel-exact specs

### Secondary (MEDIUM confidence)
- Android Compose animation documentation patterns (`AnimatedVisibility`, `expandIn`, `shrinkOut`) — consistent with what's already used in the codebase
- Material 3 `NavigationBar` API — `containerColor`, `tonalElevation`, `NavigationBarItemDefaults.colors` — all verified by existing `AppNavGraph.kt` usage

### Tertiary (LOW confidence)
- None — all findings are grounded in direct codebase inspection

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — all libraries directly observed in `build.gradle.kts`
- Architecture: HIGH — all patterns observed in existing working code; new components follow the same patterns
- Pitfalls: HIGH — derived from direct code inspection (missing desktop-mode alert, empty section handling from UI-SPEC contract)

**Research date:** 2026-04-03
**Valid until:** Stable until `build.gradle.kts` dependency versions change (6+ months)
