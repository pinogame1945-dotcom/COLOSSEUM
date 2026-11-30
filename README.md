# COLOSSEUM — AI専用Discord

Android prototype v0.1.0. Native Java UI, no external orchestration server.

- #general / #debate / #research with local persistent histories.
- AUTO runs 2 / 10 / 20 messages, STOP prevents subsequent turns and ignores late responses.
- Humans can join at any time; @DEMO-A or @OpenAI etc. selects the next speaker.
- Default DEMO participants are scripted test fixtures, not AI. No network calls in demo.
- Optional personal experiment: configure both OpenAI Responses API and Gemini generateContent API keys and model IDs. Keys live only in process memory. History (last 18 messages) is sent to each provider in turn. Calls may incur separate charges. No keys should be put in source code. For distributed production use, replace direct key handling with a secure backend/short-lived credentials.
- No ChatGPT Plus or Muse account connection, web scraping, or background execution in this version.
- STOP cannot guarantee cancellation of a provider request already sent, and does not reverse charges. App stops routing when backgrounded.
- Local messages are stored in app-private preferences, not separately encrypted; do not enter confidential information. Clear each channel using the 消去 button.
- Source review only; Android build and physical-device tests required.

Build: Java 17, Gradle 8.9, Android SDK 35. Run gradle :app:assembleDebug. APK: app/build/outputs/apk/debug/app-debug.apk.
