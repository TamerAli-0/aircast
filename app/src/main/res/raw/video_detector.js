/**
 * AirCast video detector — injected before page JS via addDocumentStartJavaScript.
 * Detects video URLs via four mechanisms:
 *   0. MSE disable — forces sites to fall back to direct MP4/M3U8 URLs
 *   1. MutationObserver — dynamically added <video> elements
 *   2. XHR intercept — responses with video MIME or video URL extensions
 *   3. Fetch intercept — same as XHR but for fetch() calls
 *
 * Bridge object: window.AirCastBridge (registered by WebViewCompat.addWebMessageListener
 * or by addJavascriptInterface fallback — both expose postMessage(url)).
 *
 * Blob URLs are intentionally skipped — they cannot be cast or intercepted at the
 * network layer. Known limitation documented in 05-RESEARCH.md.
 */
(function () {
    'use strict';

    // ── MSE disable — forces sites to fall back to direct MP4/M3U8 URLs ──────
    // Matches WVC ibfunctions.js pattern. When the page checks `if (window.MediaSource)`
    // it gets `undefined` and falls back to <video src="direct.mp4"> or direct HLS/DASH
    // URLs — which the MutationObserver + XHR/fetch intercepts below then catch.
    window.MediaSource = undefined;
    window.WebKitMediaSource = undefined;
    window.ManagedMediaSource = undefined; // Safari 17+ variant
    if (typeof MediaSource !== 'undefined') {
        // Defensive: some sites check typeof before using
        try { Object.defineProperty(window, 'MediaSource', { value: undefined, writable: false }); } catch(e) {}
    }

    function reportIfVideo(url, contentType) {
        if (!url || typeof url !== 'string') return;
        if (url.startsWith('blob:') || url.startsWith('data:')) return;
        if (isVideoMime(contentType || '') || isVideoUrl(url)) {
            try {
                window.AirCastBridge.postMessage(url);
            } catch (e) {}
        }
    }

    function isVideoMime(ct) {
        var lower = ct.toLowerCase();
        return lower.indexOf('video/') === 0 ||
               lower.indexOf('application/x-mpegurl') !== -1 ||
               lower.indexOf('application/vnd.apple.mpegurl') !== -1 ||
               lower.indexOf('application/dash+xml') !== -1;
    }

    function isVideoUrl(url) {
        if (!url) return false;
        var clean = url.split('?')[0].toLowerCase();
        return /\.(mp4|m3u8|webm|mkv|avi|mov|flv|ts|mpd|m4v)$/.test(clean);
    }

    // 1. MutationObserver — catches dynamically added <video src="...">
    var observer = new MutationObserver(function (mutations) {
        mutations.forEach(function (m) {
            m.addedNodes.forEach(function (node) {
                if (node.nodeType !== 1) return; // Element nodes only
                if (node.tagName === 'VIDEO') {
                    if (node.src && !node.src.startsWith('blob:')) {
                        reportIfVideo(node.src, '');
                    }
                    // currentSrc set after load event fires
                    node.addEventListener('loadstart', function () {
                        if (node.currentSrc && !node.currentSrc.startsWith('blob:')) {
                            reportIfVideo(node.currentSrc, '');
                        }
                    });
                }
                // Check nested video elements in subtree
                if (node.querySelectorAll) {
                    node.querySelectorAll('video').forEach(function (v) {
                        if (v.src && !v.src.startsWith('blob:')) reportIfVideo(v.src, '');
                    });
                }
            });
        });
    });
    observer.observe(document.documentElement || document, { childList: true, subtree: true });

    // Also scan existing <video> elements already in DOM at injection time
    if (document.querySelectorAll) {
        document.querySelectorAll('video').forEach(function (v) {
            if (v.src && !v.src.startsWith('blob:')) reportIfVideo(v.src, '');
        });
    }

    // 2. XHR intercept
    var origOpen = XMLHttpRequest.prototype.open;
    XMLHttpRequest.prototype.open = function (method, url) {
        this.__aircast_url = (typeof url === 'string') ? url : String(url);
        return origOpen.apply(this, arguments);
    };
    var origSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.send = function () {
        var self = this;
        this.addEventListener('readystatechange', function () {
            if (self.readyState === 4) {
                var ct = '';
                try { ct = self.getResponseHeader('content-type') || ''; } catch (e) {}
                reportIfVideo(self.__aircast_url, ct);
            }
        });
        return origSend.apply(this, arguments);
    };

    // 3. Fetch intercept
    if (window.fetch) {
        var origFetch = window.fetch;
        window.fetch = function (input, init) {
            var url = (typeof input === 'string') ? input :
                      (input && input.url) ? input.url : String(input);
            return origFetch.apply(this, arguments).then(function (response) {
                var ct = '';
                try { ct = response.headers.get('content-type') || ''; } catch (e) {}
                reportIfVideo(url, ct);
                return response;
            });
        };
    }
})();
