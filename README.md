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

## v0.5 approved relay
Open both logged-in chat pages in BROWSER. Tap 発言を承認中継 on ChatGPT to preview the latest identifiable assistant response, or long-press/select text and choose AIへ中継 on either service. Muse currently requires selection, since its actual message DOM is not verified. Choose 承認して送信 or 入力のみ. Only one transfer per confirmation. The destination must already be open on its HTTPS service origin; nonempty drafts are protected. A unique recognized send button is clicked only after confirmation and text verification. If not recognized, the response is left in the composer for manual send. No automatic retries, polling, ongoing relay or login bypass. A send-button click is not proof of delivery. Approved relay is recorded in #debate; the user must verify the displayed content and target. Actual device/service UI tests are outstanding. The user has acknowledged the terms uncertainty concerning programmatic output retrieval; this does not establish provider permission.

## v0.6 DOM inspector
Open a test conversation in either browser tab and press DOM解析. Choose 構造のみ (default no text) or 本文付き for a one-time structural report with bounded visible text fragments. Review the report then copy it manually if needed. The inspector reports the actual host, document readiness, visible message markers, content regions, composer structures, button structures and candidate ancestor chains. Attribute values are allowlisted and dynamic-looking tokens redacted; no raw HTML, form values, cookies, storage, network requests, background polling, or automatic uploads. Visible text may still contain private information if displayed, so use a nonsensitive test conversation and review before sharing. Text fragments are not necessarily full responses; iframes and shadow DOM are not inspected. Existing relay behavior is unchanged except more specific failure statuses. Same signing secret and application ID; incremented versionCode.

## v0.7 diagnostic suite
DOM inspection searches across the current document rather than only the first main element. Reports distinguish DOM totals, rendered and on-screen counts; display allowlisted state values, relevant structural attributes, composer-local controls and recognized accessibility labels. Unknown attribute/label values and identifiers are omitted or redacted. Optional test-text fragments are bounded and limited to on-screen text outside input/control regions; not a transcript. Press 状態記録 during generation, after completion, or with a manually entered draft to record compact read-only structural snapshots (six per tab, memory only). Then run DOM解析, review, and copy either the current report or both AI reports at once. No polling, automatic transmission, new relay selectors, or unattended sending added. Existing signed application ID and login data unchanged. Actual service DOM behavior remains to be verified.
