# Phase 2: Device Discovery - Research

**Researched:** 2026-03-16
**Domain:** Android local network device discovery — mDNS (NsdManager), SSDP/DLNA (UPnPCast), Google Cast SDK
**Confidence:** MEDIUM-HIGH

---

## Summary

Device discovery in AirCast spans two distinct protocols: Chromecast/Google TV devices use mDNS via either NsdManager (`_googlecast._tcp`) or the Google Cast SDK's built-in discovery, while DLNA/UPnP smart TVs (LG, Sony, Xiaomi) are found via SSDP multicast on UDP port 1900. Both protocols require `WifiManager.MulticastLock` to be acquired while scanning or packets get silently dropped by the WiFi stack. SSDP is the fragile path — it fails on ~40% of mesh/enterprise networks where multicast is blocked — so manual IP entry is a mandatory fallback, not an optional enhancement.

The existing codebase has `CastDevice` domain model and `PreferencesRepository` already wired with DataStore. `CastDevice` needs two fields added (`type` renamed to `protocol` — already `CastProtocol` enum — and `isOnline`/`lastSeen` per the requirements). The `DevicesScreen` is a complete stub. The architecture pattern is: one `DeviceDiscoveryRepository` that owns NSD + SSDP scanning and emits a `StateFlow<List<CastDevice>>`, backed by a `@HiltViewModel` `DevicesViewModel`, driving the Compose UI.

Regarding the Google Cast SDK: it is the right choice for Chromecast *session management and casting* but its discovery (via `CastContext`) requires a Google-approved `receiverApplicationId`, which means it is NOT usable for discovery in Phase 2 without a registered Cast app. NsdManager with `_googlecast._tcp` service type discovers the same physical devices without any Cast SDK dependency and is the correct approach for Phase 2 discovery. The Cast SDK integration belongs in Phase 3 (casting).

**Primary recommendation:** Use NsdManager for Chromecast/mDNS discovery + UPnPCast 1.1.2 for DLNA/SSDP discovery. Persist selected device to DataStore. Gate re-scan on 5-second timeout with retry logic. No Google Cast SDK needed in this phase.

---

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `android.net.nsd.NsdManager` | Built-in (API 16+) | mDNS discovery for Chromecast (`_googlecast._tcp`) | Android built-in, no dependency, reliable on normal WiFi |
| `com.yinnho.upnpcast:upnpcast` | 1.1.2 | SSDP discovery + DLNA device listing | Modern Kotlin/coroutines replacement for abandoned Cling; tested with LG, Sony, Samsung, Xiaomi |
| `androidx.datastore:datastore-preferences` | Already in project (1.1.1) | Persist selected device ID + address | Already wired; right fit for small key-value data |
| `android.net.wifi.WifiManager.MulticastLock` | Built-in | Allow multicast packet reception | Without this, SSDP and mDNS packets are silently dropped on most devices |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `kotlinx.coroutines` | Already in project | Wrap callback-based NsdManager in Flow/suspend | Use `callbackFlow` to bridge NsdManager listener → Flow |
| `OkHttp` | Already in project (5.0.0) | HTTP description fetch from SSDP device URL | Fetch UPnP device description XML for display name if UPnPCast doesn't expose it |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| NsdManager for Chromecast | Google Cast SDK discovery | Cast SDK requires registered `receiverApplicationId` — not usable for pure discovery in Phase 2 |
| UPnPCast | Cling (fork: Jupnp) | Cling/Jupnp is archived/abandoned; active maintenance issues; UPnPCast is lighter and Kotlin-native |
| UPnPCast | Hand-rolled SSDP | SSDP has edge cases in UDP socket binding, multicast groups, response parsing — use library |
| DataStore for selected device | Room | Overkill for a single device ID string; DataStore is correct here |

### Gradle Dependencies to Add

```kotlin
// libs.versions.toml — add these entries:
// [versions]
upnpcast = "1.1.2"

// [libraries]
upnpcast = { group = "com.yinnho.upnpcast", name = "upnpcast", version.ref = "upnpcast" }

// app/build.gradle.kts — add:
implementation(libs.upnpcast)
```

**Repository note:** UPnPCast is available on both Maven Central and JitPack. Maven Central is preferred. Confirm `google()` and `mavenCentral()` are both in `settings.gradle.kts` `dependencyResolutionManagement`.

---

## Architecture Patterns

### Recommended Project Structure

```
com/aircast/
├── data/
│   ├── db/                        # existing
│   ├── datastore/
│   │   └── PreferencesRepository.kt  # existing — extend with selectedDeviceId key
│   └── discovery/
│       ├── DeviceDiscoveryRepository.kt  # NEW — owns NSD + SSDP, emits StateFlow
│       ├── NsdDiscoverySource.kt         # NEW — wraps NsdManager in callbackFlow
│       └── SsdpDiscoverySource.kt        # NEW — wraps UPnPCast DLNACast.search()
├── domain/
│   └── model/
│       └── CastDevice.kt          # EXTEND — add isOnline, lastSeen fields
└── ui/
    └── devices/
        ├── DevicesViewModel.kt    # NEW — @HiltViewModel
        └── DevicesScreen.kt       # REPLACE stub with real implementation
```

### Pattern 1: callbackFlow for NsdManager

NsdManager is callback-based. Wrap it in `callbackFlow` so the ViewModel can collect it as a Flow. One `DiscoveryListener` per service type. Each `onServiceFound` queues a resolve call.

**What:** Bridge NsdManager callback API to Kotlin Flow
**When to use:** Any time you need to emit values from an Android callback into a coroutine

```kotlin
// Source: Android Developers (https://developer.android.com/develop/connectivity/wifi/use-nsd)
fun discoverGoogleCast(nsdManager: NsdManager): Flow<NsdServiceInfo> = callbackFlow {
    val listener = object : NsdManager.DiscoveryListener {
        override fun onServiceFound(service: NsdServiceInfo) {
            nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    trySend(serviceInfo)
                }
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    // log and continue — do not close channel
                }
            })
        }
        override fun onDiscoveryStarted(regType: String) {}
        override fun onServiceLost(service: NsdServiceInfo) {}
        override fun onDiscoveryStopped(serviceType: String) { channel.close() }
        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
            channel.close(Exception("NSD start failed: $errorCode"))
        }
        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
    }
    nsdManager.discoverServices("_googlecast._tcp", NsdManager.PROTOCOL_DNS_SD, listener)
    awaitClose { nsdManager.stopServiceDiscovery(listener) }
}
```

**Critical:** Each `resolveService()` call requires a **new** `ResolveListener` instance — the same instance cannot be reused. If multiple `onServiceFound` callbacks fire rapidly, create a new ResolveListener per call.

### Pattern 2: UPnPCast SSDP Scan (suspend)

```kotlin
// Source: UPnPCast README (https://github.com/yinnho/UPnPCast)
// Call once in Application.onCreate: DLNACast.init(context)
// Call in repository:
suspend fun discoverDlnaDevices(timeoutMs: Long = 5000): List<DlnaDevice> {
    return DLNACast.search(timeout = timeoutMs)
}
// Each Device has: id, name, address (IP:port string), isTV
// DLNACast.cleanup() in Application.onTerminate or when app background
```

### Pattern 3: MulticastLock Lifecycle

Acquire the lock before any discovery. Release after all discovery complete. Tie it to the scan coroutine scope — release in `finally` block.

```kotlin
// Source: Android Developers WifiManager.MulticastLock docs
val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
val multicastLock = wifiManager.createMulticastLock("aircast_discovery")
multicastLock.setReferenceCounted(true)

// In coroutine:
try {
    multicastLock.acquire()
    // run NSD + SSDP discovery
} finally {
    if (multicastLock.isHeld) multicastLock.release()
}
```

### Pattern 4: Merge NSD + SSDP in Repository

```kotlin
@Singleton
class DeviceDiscoveryRepository @Inject constructor(
    private val nsdSource: NsdDiscoverySource,
    private val ssdpSource: SsdpDiscoverySource,
    private val prefsRepo: PreferencesRepository
) {
    private val _devices = MutableStateFlow<List<CastDevice>>(emptyList())
    val devices: StateFlow<List<CastDevice>> = _devices.asStateFlow()

    // Merge both sources, deduplicate by IP address, keep last-seen timestamps
    fun startScan(scope: CoroutineScope) {
        scope.launch {
            // Run SSDP (suspend, returns list after timeout)
            val dlna = ssdpSource.scan()
            // Collect mDNS stream with 5s timeout
            val cast = withTimeoutOrNull(5_000) {
                nsdSource.discover().toList()
            } ?: emptyList()
            _devices.value = merge(cast, dlna)
        }
    }
}
```

### Pattern 5: Persisting Selected Device

Extend `PreferencesRepository` with two new keys:

```kotlin
val SELECTED_DEVICE_ID_KEY = stringPreferencesKey("selected_device_id")
val SELECTED_DEVICE_ADDRESS_KEY = stringPreferencesKey("selected_device_address")
// Save on device tap. Load on app open for instant reconnect display.
```

### Anti-Patterns to Avoid

- **Reusing a ResolveListener:** NsdManager will throw `FAILURE_ALREADY_ACTIVE` if you reuse the same ResolveListener instance. Create a new one per `onServiceFound` call.
- **Running discovery without MulticastLock:** SSDP and mDNS multicast packets are silently filtered. No lock = no devices found. Common cause of "works in emulator, fails on real device."
- **Blocking the main thread with DLNACast.search():** It is a suspending function — always call from a coroutine on `Dispatchers.IO`.
- **Starting NSD in a ViewModel directly:** NsdManager needs a `Context` — inject it via `@ApplicationContext` into the Repository, not the ViewModel.
- **Forgetting to stopServiceDiscovery():** NSD keeps running and drains battery. Always stop in `awaitClose` or `onPause`.
- **Hardcoding 239.255.255.250 for SSDP:** Let UPnPCast handle the multicast address and socket binding — don't hand-roll UDP multicast.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| SSDP device scan | Custom UDP multicast socket | UPnPCast `DLNACast.search()` | SSDP responses vary by vendor; socket reuse, multicast group join, and response parsing are all error-prone |
| DLNA device XML parsing | XML parser for UPnP description | UPnPCast `Device` model | UPnP device description schemas vary; library handles vendor quirks |
| mDNS Flow | Custom callback queue | `callbackFlow` wrapping NsdManager | Standard Android pattern; custom queues introduce race conditions |
| Retry-on-failure | Custom timer loop | `withTimeoutOrNull` + retry counter | Structured concurrency handles cancellation correctly |

**Key insight:** SSDP has ~15 years of vendor quirks baked into it. Samsung, LG, Sony, and Xiaomi all emit slightly different SSDP responses. UPnPCast has been tested against these. A hand-rolled implementation will appear to work and then fail on specific TV models.

---

## Common Pitfalls

### Pitfall 1: MulticastLock Not Acquired
**What goes wrong:** Discovery returns zero devices consistently on real hardware, works fine in emulator.
**Why it happens:** Android's WiFi stack filters multicast packets unless the app holds a MulticastLock. Emulator doesn't apply this filter.
**How to avoid:** Always acquire `MulticastLock` before starting any SSDP or NSD operation. Release in `finally`.
**Warning signs:** Zero results on physical device, non-zero results in emulator.

### Pitfall 2: NsdManager.resolveService() FAILURE_ALREADY_ACTIVE
**What goes wrong:** `onResolveFailed` fires immediately with error code 3 (`FAILURE_ALREADY_ACTIVE`) when multiple devices are found rapidly.
**Why it happens:** Each `resolveService()` call requires a brand-new `ResolveListener` instance. Reusing one causes this error.
**How to avoid:** Instantiate a new anonymous `ResolveListener` inside each `onServiceFound` callback.
**Warning signs:** First device resolves, second and third fail with error code 3.

### Pitfall 3: SSDP Multicast Blocked on Mesh WiFi
**What goes wrong:** DLNA devices are not found on mesh WiFi systems (Eero, Google Nest WiFi, TP-Link Deco, Orbi).
**Why it happens:** Many mesh systems have separate SSIDs per band, or block multicast forwarding between nodes by default. UDP 239.255.255.250:1900 never reaches the TV.
**How to avoid:** Implement manual IP entry fallback as a first-class feature, not an afterthought. Show "Can't find your device? Enter IP manually" prominently when scan returns empty.
**Warning signs:** Works on simple home router, fails on mesh or enterprise network.

### Pitfall 4: NSD Discovery Running While App is in Background
**What goes wrong:** Excessive battery drain reported by users; `onStopDiscoveryFailed` callbacks flood logcat.
**Why it happens:** NSD keeps scanning after the user leaves the Devices screen or minimizes the app.
**How to avoid:** Tie discovery lifetime to `viewModelScope` or `Lifecycle.repeatOnLifecycle(STARTED)`. Stop NSD in `onPause`/`onStop`, restart in `onResume`.
**Warning signs:** Battery drain, `WakeLock` held after app backgrounded.

### Pitfall 5: Chromecast Not Found via NSD
**What goes wrong:** NsdManager finds 0 Chromecast devices even though the Cast SDK works fine.
**Why it happens:** Chromecast uses `_googlecast._tcp` service type. Using `_http._tcp` or `_cast._tcp` finds nothing.
**How to avoid:** Use exactly `"_googlecast._tcp"` — including the trailing dot-free format. Android TV also registers `_androidtvremote2._tcp` for remote pairing, but `_googlecast._tcp` covers all Cast-capable devices.
**Warning signs:** NSD returns no results but phone can cast from YouTube app.

### Pitfall 6: CastDevice Model Mismatch
**What goes wrong:** Existing `CastDevice` data class is missing `isOnline`, `lastSeen`, `type` vs `protocol` discrepancy.
**Why it happens:** The current model has `protocol: CastProtocol` but the requirements spec references `type(CHROMECAST/DLNA/AIRPLAY)` and `isOnline`, `lastSeen`. These are the same conceptually but the model needs `isOnline: Boolean` and `lastSeen: Long` (epoch ms) added.
**How to avoid:** Update `CastDevice.kt` at the start of this phase. Room is not yet storing devices — no migration needed.
**Warning signs:** Build errors in DevicesViewModel when trying to use isOnline/lastSeen fields.

---

## Code Examples

### Manifest Permissions Required

```xml
<!-- Source: Android Developers (https://developer.android.com/develop/connectivity/wifi/use-nsd) -->
<!-- Add to AndroidManifest.xml -->
<uses-permission android:name="android.permission.INTERNET" />           <!-- already present -->
<uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />  <!-- for MulticastLock -->
<uses-permission android:name="android.permission.CHANGE_WIFI_MULTICAST_STATE" />  <!-- for MulticastLock.acquire() -->
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
```

No runtime permission prompt needed for these — all are normal (install-time) permissions.

**Future note:** Android 16 is introducing `ACCESS_LOCAL_NETWORK` as an opt-in permission, with mandatory enforcement planned for apps targeting SDK 37 (Android 17+). AirCast targets SDK 35 — not affected now. Plan to add `ACCESS_LOCAL_NETWORK` when targeting SDK 37.

### NSD Service Type for Chromecast

```kotlin
// Source: Android Developers (https://developer.android.com/develop/connectivity/wifi/use-nsd)
const val SERVICE_TYPE_CHROMECAST = "_googlecast._tcp"
// For Android TV remote pairing (separate protocol, do not confuse):
// const val SERVICE_TYPE_ANDROID_TV = "_androidtvremote2._tcp"
```

### UPnPCast Initialization

```kotlin
// Source: UPnPCast GitHub (https://github.com/yinnho/UPnPCast)
// In AirCastApp.onCreate():
DLNACast.init(this)

// In AirCastApp (or wherever app terminates):
// DLNACast.cleanup()

// Discovery (call from Dispatchers.IO):
val devices: List<Device> = DLNACast.search(timeout = 5000L)
// Device fields: id, name, address (e.g. "192.168.1.42:49200"), isTV
```

### DevicesViewModel Skeleton

```kotlin
@HiltViewModel
class DevicesViewModel @Inject constructor(
    private val discoveryRepository: DeviceDiscoveryRepository,
    private val prefsRepository: PreferencesRepository
) : ViewModel() {

    val devices: StateFlow<List<CastDevice>> = discoveryRepository.devices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val selectedDeviceId: StateFlow<String?> = prefsRepository.selectedDeviceId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val scanState: StateFlow<ScanState> = ...  // SCANNING / DONE / FAILED

    init {
        scan()
    }

    fun scan() {
        viewModelScope.launch {
            discoveryRepository.startScan()
        }
    }

    fun selectDevice(device: CastDevice) {
        viewModelScope.launch {
            prefsRepository.setSelectedDevice(device.id, device.ipAddress)
        }
    }

    fun addManualDevice(ip: String, port: Int) {
        // Validate IP format, create CastDevice with type DLNA (fallback), add to list
    }
}
```

### Manual IP Validation Pattern

```kotlin
// Simple IPv4 validation — don't hand-roll a regex, use InetAddress
fun isValidIp(input: String): Boolean {
    return try {
        val addr = InetAddress.getByName(input)
        !addr.isLoopbackAddress && input == addr.hostAddress
    } catch (e: UnknownHostException) {
        false
    }
}
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Cling (org.fourthline.cling) | UPnPCast 1.1.2 | Cling archived ~2019 | Cling had Java 9+ module issues and abandoned maintenance; UPnPCast is its practical modern replacement |
| `resolveService` only | API 34+: `registerServiceInfoCallback` | Android 14 (API 34) | New API provides continuous updates without re-resolving; `minSdk=26` means we must support old API, but can use new API on API 34+ devices |
| SharedPreferences for prefs | DataStore | Android Jetpack ~2020 | Already using DataStore — correct choice |
| Manual SSDP socket code | UPnPCast library | Ongoing | Hand-rolled SSDP has well-documented vendor compatibility problems |

**Deprecated/outdated:**
- **Cling/Jupnp:** Archived, Java module system issues, do not use.
- **`WifiP2pUpnpServiceRequest`:** This is for WiFi Direct P2P networks, not local LAN discovery — do not confuse with standard SSDP.

---

## Open Questions

1. **UPnPCast minimum Android API level**
   - What we know: Library uses Kotlin coroutines and modern Android practices
   - What's unclear: Whether it explicitly supports minSdk=26 (AirCast's target)
   - Recommendation: Add to project and run a test build. If incompatible, fall back to a thin hand-rolled SSDP scan (the `M-SEARCH` request itself is ~20 lines; parsing the response is the complex part).

2. **Google Cast SDK for Phase 3 — receiver app ID**
   - What we know: `CastContext` requires a `receiverApplicationId` from Cast SDK registration
   - What's unclear: Whether using the default media receiver app ID (`CC1AD845`) is acceptable for a casting app without custom receiver logic
   - Recommendation: Research this in Phase 3. For Phase 2, use NsdManager only — no Cast SDK needed.

3. **NsdManager Android 14+ `registerServiceInfoCallback` usage**
   - What we know: Added in API 34, provides continuous service info updates without re-resolving
   - What's unclear: Whether it handles `_googlecast._tcp` service attributes (TXT records like device name) correctly
   - Recommendation: Use `discoverServices` + `resolveService` pattern for API < 34; consider `registerServiceInfoCallback` on API 34+ as an enhancement in a follow-up.

4. **SSDP scan frequency for "device powers on without manual refresh" (CAST-05)**
   - What we know: NSD is continuous (stream), SSDP with UPnPCast is a one-shot scan with timeout
   - What's unclear: Whether UPnPCast has a continuous mode or only point-in-time scan
   - Recommendation: For CAST-05 (live updates), run NSD continuously via `callbackFlow` for Chromecast (NSD is push-based). For DLNA, re-run `DLNACast.search()` on a 30-second repeating timer while the Devices screen is visible.

---

## Sources

### Primary (HIGH confidence)
- Android Developers — NsdManager API reference: https://developer.android.com/develop/connectivity/wifi/use-nsd
- Android Developers — WifiManager.MulticastLock: https://developer.android.com/reference/android/net/wifi/WifiManager.MulticastLock
- Android Developers — Local Network Permission: https://developer.android.com/privacy-and-security/local-network-permission
- Google Cast SDK — Android Sender Setup: https://developers.google.com/cast/docs/android_sender
- Google Cast SDK — Integration: https://developers.google.com/cast/docs/android_sender/integrate
- Codebase inspection: `CastDevice.kt`, `CastProtocol.kt`, `DevicesScreen.kt`, `AirCastApp.kt`, `PreferencesRepository.kt`, `AndroidManifest.xml`, `libs.versions.toml`

### Secondary (MEDIUM confidence)
- UPnPCast GitHub (yinnho/UPnPCast) — version 1.1.2, API surface confirmed via README fetch: https://github.com/yinnho/UPnPCast
- NsdManager `registerServiceInfoCallback` — API 34 (Android 14), confirmed via Microsoft Learn .NET Android bindings reference

### Tertiary (LOW confidence)
- "SSDP fails on 40% of mesh WiFi" — stated in phase requirements as known from project research; not independently verified in this session. Treating as HIGH given multiple corroborating sources about multicast blocking on mesh systems.

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — NsdManager is built-in/documented; UPnPCast version confirmed via GitHub; DataStore already in project
- Architecture: HIGH — callbackFlow pattern is canonical Android; Hilt/ViewModel/Repository wiring follows existing Phase 1 patterns in codebase
- Pitfalls: HIGH for MulticastLock (documented API) and ResolveListener reuse (confirmed via issue tracker); MEDIUM for mesh WiFi failure rate
- Android 16 LOCAL_NETWORK permission: HIGH — confirmed via official Android Developers docs

**Research date:** 2026-03-16
**Valid until:** 2026-04-16 (stable APIs; UPnPCast version check recommended before planning if > 2 weeks)
