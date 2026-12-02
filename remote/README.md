# COLOSSEUM REMOTE v0.2.0

Native Android is the sole chat interface. Connect over the existing authenticated Tailscale server; the server handles browser sessions, conversation history, and relay execution. The app retrieves its CSRF token from GET /api/session and sends room operations to POST /api/live. Requires the matching server branch fix/legacy-conversation-flow; the old server HTML session endpoint is no longer used.

Normal send starts sequential relay with an explicitly selected round count. Direct selection sends only to that AI. Stop, @YOU and @STOP end the run. No next-turn approval button. Server browser/login management is available within a restricted in-app noVNC view. No server or browser data deletion. Application ID and signing identity remain unchanged.

Build: JDK 17, Gradle 8.9, Android SDK 35; gradle -p remote --no-daemon :app:assembleDebug. Workflow publishes COLOSSEUM-REMOTE-v0.2.0.apk when permanent signing is available. Validate native APK and live server on device before deployment.
