# COLOSSEUM / LOGIN LAB
v0.2.0-probe: Android login feasibility test. Three lazily created retained WebViews (ChatGPT, Muse, Gemini), ordinary user agent, no injected scripts, credential capture or cookie extraction. No API calls, paid inference or autonomous chat. Previous API prototype source remains in the repository but is excluded from the APK.

Manual test: open each tab, verify the host, authenticate if allowed, send a normal manual message, switch tabs, then close/restart the app to test session persistence. Record via 判定記録. If OAuth is rejected, record failure; do not bypass it. 外部 opens the official home in an external browser for comparison; cookies are not transferred. WebViews share the app cookie store; third-party cookies are disabled. TLS errors cancel. Screenshot protection enabled. 初期化 clears cookies, storage and results. Debug build for personal testing only.

Build: Java 17, Gradle 8.9, SDK 35. Run gradle :app:assembleDebug. Actions > Android APK > Run workflow if no automatic run appears. Download COLOSSEUM-debug artifact and install app-debug.apk. Standard Ubuntu runner, no paid runner. Build and device compatibility not yet verified.
