/**
 * AirCast WebExtension — background.js
 *
 * Responsibilities:
 * 1. Video URL detection — intercepts network requests and reports video URLs to Kotlin
 *    via the native messaging port (connectNative("aircast")).
 * 2. Ad blocking — loads blocked_domains.json at startup into an in-memory Set;
 *    cancels matching requests synchronously in the webRequest.onBeforeRequest listener.
 *
 * Contract:
 * - connectNative("aircast") nativeApp string MUST match the string in
 *   GeckoRuntimeHolder.setMessageDelegate(delegate, "aircast").
 * - blocked_domains.json is loaded via extension-relative URL at startup.
 * - No IPC is performed inside the blocking webRequest listener — all decisions are
 *   synchronous in-memory (pre-loaded Set).
 */

// ---------------------------------------------------------------------------
// Constants
// ---------------------------------------------------------------------------

/**
 * Matches video file extensions before the query string (case-insensitive).
 * Mirrors AdBlockEngine.VIDEO_EXTENSIONS on the Kotlin side.
 */
const VIDEO_EXTENSIONS = /\.(m3u8|mpd|mp4|webm|mkv|mov|avi|ts|m4v|flv)(\?|$)/i;

const VIDEO_MIME_TYPES = [
    "video/",
    "application/x-mpegurl",
    "application/vnd.apple.mpegurl",
    "application/dash+xml"
];

// ---------------------------------------------------------------------------
// State
// ---------------------------------------------------------------------------

/** Whether ad blocking is currently active (synced from Kotlin via port message). */
let adBlockEnabled = true;

/** In-memory set of blocked domains loaded from blocked_domains.json at startup. */
let blockedDomains = new Set();

/**
 * Deduplication set — tracks URLs already reported to Kotlin so that the same
 * URL is never sent twice. Mirrors BrowserViewModel.detectedUrlSet on the Kotlin side
 * as a first-pass filter to reduce unnecessary IPC.
 */
let sentUrls = new Set();

/** Native messaging port to Kotlin (null until connectNative resolves). */
let port = null;

// ---------------------------------------------------------------------------
// Native port setup
// ---------------------------------------------------------------------------

/**
 * Connect to the Kotlin native messaging host ("aircast").
 * The port delivers video URL detections and receives ad-block toggle commands.
 */
(function setupNativePort() {
    try {
        const p = browser.runtime.connectNative("aircast");
        port = p;

        p.onMessage.addListener(function (msg) {
            if (msg && msg.type === "setAdBlock") {
                adBlockEnabled = !!msg.enabled;
            }
        });

        p.onDisconnect.addListener(function () {
            port = null;
            // Re-connect after a short delay so video detection survives session restarts.
            setTimeout(setupNativePort, 2000);
        });
    } catch (e) {
        // connectNative may fail in non-GeckoView environments (e.g., desktop Firefox).
        // Swallow silently — ad blocking still works; video detection is disabled.
    }
})();

// ---------------------------------------------------------------------------
// Domain blocklist load
// ---------------------------------------------------------------------------

/**
 * Load blocked_domains.json (bundled alongside this script in the extension).
 * Runs once at startup; the listener is synchronous and reads from the pre-loaded Set.
 */
fetch(browser.runtime.getURL("blocked_domains.json"))
    .then(function (r) { return r.json(); })
    .then(function (list) {
        blockedDomains = new Set(list);
    })
    .catch(function (e) {
        // Degraded mode: ad blocking works via ContentBlocking ETP only.
    });

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

/**
 * Report a detected video URL to Kotlin via the native port.
 * Deduplicates using sentUrls to avoid redundant IPC calls.
 *
 * @param {string} url — the raw request URL
 */
function reportVideo(url) {
    // Normalize: strip fragment
    const normalized = url.split("#")[0].replace(/\/$/, "");
    if (sentUrls.has(normalized)) return;
    sentUrls.add(normalized);
    if (port) {
        port.postMessage({ type: "video", url: normalized });
    }
}

/**
 * Returns true if the given host should be blocked.
 *
 * Safety rules (mirror AdBlockEngine.shouldBlock):
 * - Never block first-party: host matches or is subdomain of documentUrl host.
 * - Never block video extension URLs (they go to the detection pipeline).
 * - Check exact + all parent domains against the pre-loaded Set.
 *
 * @param {string} host — lowercase hostname of the request
 * @param {string|undefined} documentUrl — URL of the document originating the request
 * @returns {boolean}
 */
function isDomainBlocked(host, documentUrl) {
    // First-party check
    if (documentUrl) {
        try {
            const pageHost = new URL(documentUrl).hostname.toLowerCase();
            if (
                host === pageHost ||
                host.endsWith("." + pageHost) ||
                pageHost.endsWith("." + host)
            ) {
                return false;
            }
        } catch (e) {
            // Malformed documentUrl — allow (safe default)
            return false;
        }
    }

    // Never block video extension URLs
    if (VIDEO_EXTENSIONS.test(host)) return false;

    // Exact match
    if (blockedDomains.has(host)) return true;

    // Parent domain walk (e.g., "cdn.doubleclick.net" → check "doubleclick.net")
    let remaining = host;
    while (true) {
        const dot = remaining.indexOf(".");
        if (dot === -1) return false;
        remaining = remaining.substring(dot + 1);
        if (!remaining) return false;
        if (blockedDomains.has(remaining)) return true;
    }
}

// ---------------------------------------------------------------------------
// webRequest.onBeforeRequest — video detection + ad blocking
// ---------------------------------------------------------------------------

browser.webRequest.onBeforeRequest.addListener(
    function (details) {
        const url = details.url;

        // Skip blob: and data: URLs — they are never real network requests.
        if (url.startsWith("blob:") || url.startsWith("data:")) {
            return {};
        }

        // 1. Video detection — check URL extension (before query string)
        const urlNoQuery = url.split("?")[0];
        if (VIDEO_EXTENSIONS.test(urlNoQuery)) {
            reportVideo(url);
        }

        // 2. Ad blocking — cancel if domain is in blocklist and blocking is enabled
        if (adBlockEnabled) {
            try {
                const host = new URL(url).hostname.toLowerCase();
                if (isDomainBlocked(host, details.documentUrl)) {
                    return { cancel: true };
                }
            } catch (e) {
                // Malformed URL — allow
            }
        }

        return {};
    },
    { urls: ["<all_urls>"] },
    ["blocking"]
);

// ---------------------------------------------------------------------------
// webRequest.onHeadersReceived — MIME-type based video detection
// ---------------------------------------------------------------------------

/**
 * Catches streaming responses that do not have a video extension in the URL
 * (e.g., an HLS manifest served from "/playlist" with Content-Type:
 *  application/x-mpegurl).
 */
browser.webRequest.onHeadersReceived.addListener(
    function (details) {
        const headers = details.responseHeaders || [];
        const contentTypeHeader = headers.find(function (h) {
            return h.name.toLowerCase() === "content-type";
        });

        if (contentTypeHeader) {
            const ct = contentTypeHeader.value.toLowerCase();
            const isVideo = VIDEO_MIME_TYPES.some(function (mime) {
                return ct.startsWith(mime) || ct.includes(mime);
            });
            if (isVideo) {
                reportVideo(details.url);
            }
        }

        return {};
    },
    { urls: ["<all_urls>"] },
    ["responseHeaders"]
);
