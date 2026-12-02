# COLOSSEUM REMOTE v0.1.0

A separate Android client for COLOSSEUM SERVER v0.6.3. No WebView or AI browser automation is included in this client. It operates the authenticated ARENA API over a user-selected Tailscale IPv4 address (100.64.0.0/10), port 8768.

- Separate application ID: com.colosseum.remote
- Native chat list, participant selection, conversation history, input, status, round preview and user-approved send, stop.
- Uses existing server Basic authentication and server-issued CSRF token from GET /live. POST /api/live with existing Origin and CSRF checks. No redirect following, no auto resend.
- Host saved locally; credentials retained only for the current process. Do not enter credentials unless Tailscale is connected to the expected private VPS.
- Browser login/management opens the external browser only on explicit request.
- Existing server database and Android app are unchanged. This client does not fix server-side relay or navigation faults.

## Build
JDK 17, Gradle 8.9, Android SDK 35:
`gradle -p remote --no-daemon :app:assembleDebug`

The Remote APK workflow builds the remote-client branch and publishes an artifact if the existing signing bundle is available. Existing COLOSSEUM app signing identity is reused with the distinct application ID. No signing material is checked in.

## First-use test
1. Open app, enter VPS Tailscale IPv4 and existing ARENA admin password.
2. Open an existing room. Verify its history; reconnect if needed.
3. Send a short test prompt. Verify responses.
4. Verify a manually approved round preview or stop. Known server verify_pending fault can still prevent delivery.
