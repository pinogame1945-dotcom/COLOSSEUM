# COLOSSEUM / ARENA

v0.3.0-arena adds a native manual group-chat timeline to the verified v0.2 browser probe. ChatGPT and Muse are the first two participants; Gemini browser tab remains available for later testing.

- BROWSER > ARENA opens 3 local channels (#general, #debate, #research).
- Select the author, manually type/paste a message and press 記録. Author labels are user-entered; no automatic capture or verified identity.
- Tap a recorded message to copy it. ChatGPTへ / モガドールへ returns to the corresponding existing browser tab. Paste and send manually in the service UI.
- No automated DOM access, background polling, credential extraction, API calls, or automatic AI replies. History stays in app-private preferences (not separately encrypted), maximum 200 entries per channel.
- Existing WebView implementation and cookie store preserved. Browser initialisation unchanged. Android may reclaim WebViews if the activity/process is killed. No cross-app cookie transfer.
- Same application ID; debug signing keys from fresh CI runners may differ. If Android refuses an in-place update, do not uninstall until you accept losing local login state; no signing-key migration is available yet.
- v0.2 build succeeded (run 46426519854); user reported ChatGPT and Muse login success. v0.3 build and device tests are separate.

Build: Java 17 / Gradle 8.9 / Android SDK 35, Ubuntu 24.04 standard runner. Artifact COLOSSEUM-debug.

## v0.4 AUTO LAB
ARENA > AUTO LAB tests 20 alternating turns (10 round trips) between two isolated local WebViews. The fixtures return simulated text, not AI inference. No third-party website is automated. STOP, timeout, duplicate and stale callback handling are built in. Leaving the activity stops the test. No API charges. Real account automation is not implemented; use only authorized integration methods.
### Fixed signing
Set repository Actions secret COLOSSEUM_SIGNING_BUNDLE to the private JSON bundle provided to the owner (never commit it). The workflow verifies the APK certificate SHA-256 426e95200113c85b68cbef6feaa8942d74830bfade4f33714bbf00da8585e2a2. Without secret the workflow compiles but publishes no APK. Once installed with this key, later APKs signed with it can update in place. The old random debug-key build will normally require one final reinstall; this deletes its local sessions and history. Keep a private backup of the bundle.
