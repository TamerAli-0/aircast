# AirCast Polish Notes (Pre-Phase 9)

## User Experience Audit — Things to Check

### Navigation & Flow
- Back button behavior on every screen — does it go where expected?
- What happens when user taps Cast with no device selected?
- What happens when cast fails mid-video?
- What if WiFi disconnects during casting?
- Loading states — are there spinners everywhere they're needed?
- Error messages — are they human-readable or stack traces?

### Browser
- What if user enters invalid URL?
- What if page takes forever to load — is there a timeout?
- What if video detection finds nothing — does the user know?
- Keyboard covers the URL bar?
- Back button in WebView vs Android back — both work?

### Casting
- What if Chromecast goes offline mid-cast?
- What if user switches WiFi networks?
- What if two users try to cast to same device?
- Volume at 0 — is there visual feedback?
- Seek to end — does it auto-advance or freeze?

### Subtitles
- What if SRT file has wrong encoding (Windows-1256 Arabic)?
- What if subtitle file is huge (>10MB)?
- What if OpenSubtitles API is down?
- Sync offset reset on new video?

### Queue
- Empty queue screen — does it tell user what to do?
- What if queued URL goes dead between add and play?

### General
- First launch experience — what does user see?
- No internet — does app crash or show offline state?
- Rotation — does UI handle landscape?
- Large fonts / accessibility — does layout break?
- Memory — does WebView leak on repeated navigation?

## Features to Add in Phase 9-11
- Smart Library with site folders + episode progress
- WebView ad blocker (domain blocklist + popup block)
- Notification seek forward/backward buttons
- Subtitle download folder setup on first launch
- Continue Watching section
- Overall polish pass — animations, transitions, error handling
