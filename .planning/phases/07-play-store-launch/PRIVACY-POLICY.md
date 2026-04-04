# AirCast Privacy Policy

> **Before submitting to Play Store:** Host this file on GitHub Pages and paste the public URL into Play Console > Store presence > Privacy policy. A common approach: create a repository named `aircast-privacy`, add this content as `index.html` (or `index.md` with Jekyll enabled), and the URL will be `https://[your-github-username].github.io/aircast-privacy/`.

---

**App name:** AirCast
**Effective date:** 2026-04-03
**Contact:** privacy@aircast.app

---

## Overview

AirCast is a video casting and offline viewing app. This policy explains what information the app accesses, why it accesses it, and what happens with that information.

**Short version:** AirCast does not collect, store, or transmit any personal data. Everything the app stores stays on your device.

---

## Information We Collect

AirCast collects **no personal information**.

The app stores the following data **locally on your device only**:

- **App preferences** — theme selection, ad blocker toggle state, download folder location, playback settings (skip interval, subtitle language, etc.). These are stored in Android's DataStore on your device and are never transmitted anywhere.
- **Browsing history** — the URLs and titles of videos you have played or cast, stored locally in a Room database on your device. This data is used to populate the "Continue Watching" section in the Library screen. It never leaves your device.
- **Downloaded files** — videos you choose to save for offline viewing are stored in the folder you select on your device. The app records metadata (filename, size, download status) in a local database. No file content or metadata is sent to any external server.

No account is required. No sign-in is requested. No usage analytics, crash reports, or behavioral data are collected or transmitted by AirCast itself.

---

## Permissions We Request

AirCast requests the following Android permissions. Each permission is explained below.

| Permission | Why it is needed |
|-----------|-----------------|
| `INTERNET` | Required to load websites in the built-in browser. Without this permission the browser cannot fetch any web page. |
| `READ_MEDIA_VIDEO` | Required on Android 13+ to read video files you have downloaded and stored in the Library. |
| `READ_MEDIA_AUDIO` | Required on Android 13+ to read audio tracks associated with downloaded video files. |
| `ACCESS_WIFI_STATE` | Required to detect the local network, which is needed to discover Chromecast and DLNA devices on your home network. |
| `CHANGE_WIFI_MULTICAST_STATE` | Required to receive multicast network traffic used by Chromecast (mDNS) and DLNA (SSDP) device discovery protocols. |
| `FOREGROUND_SERVICE` | Required to show a persistent notification while a download is in progress, so the download continues when you switch to another app. |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Required to maintain the cast session notification while video is playing on an external device. |
| `FOREGROUND_SERVICE_CONNECTED_DEVICE` | Required for Android 14+ when communicating with an external Chromecast or DLNA device via the network. |

No permission is used for purposes beyond what is described above.

---

## Third-Party Services

AirCast uses **Google AdMob** to display advertisements. AdMob is a Google service. When ads are shown, Google's systems may process information about your device and ad interactions in accordance with Google's own privacy policy.

- Google's Privacy Policy: https://policies.google.com/privacy
- Google's Ad Technologies: https://policies.google.com/technologies/ads

No other third-party analytics, tracking, or data-sharing services are integrated into AirCast.

---

## Data Retention and Deletion

All data stored by AirCast exists only on your device. To delete it:

- **Clear app data:** Go to Android Settings > Apps > AirCast > Storage > Clear Data. This removes all preferences, history, and the local database.
- **Uninstall the app:** Uninstalling AirCast removes all app data from your device. Downloaded video files remain in the folder you selected unless you delete them manually.

---

## Contact

If you have questions about this privacy policy, contact us at:

**privacy@aircast.app**

---

## Changes to This Policy

If this policy changes, the updated version will be posted at the same URL with a new effective date. Continued use of the app after a policy update constitutes acceptance of the updated policy.
