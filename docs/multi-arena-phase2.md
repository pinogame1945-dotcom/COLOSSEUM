# v0.39.0 — two-ARENA preview

- Two independently owned BrowserActivity instances, including their own WebViews,
  LiveRelay, queue, checkpoint, attachment state and diagnostics.
- The room catalog and active endpoint ownership registry are shared in-process.
- Switch to a registered distinct room while the current one runs: open the other
  slot instead of stopping the current relay. Return to an already loaded room.
- One notification tracks both owners. Room STOP stops the selected room; menu
  "全ARENA STOP" and notification STOP ALL stop both.
- Existing history and engineVersion 37 checkpoints are unchanged.
- Two slots are a test scope, not a design limit. Close an idle slot from the menu
  to reclaim WebViews. New creation still stops the current room if running.
- No external triggers, unattended startup, limit bypass, or automatic restart.
- Service and renderer lifecycle, Android background WebView throttling, shared
  renderer failures and resource use require real-device verification. Unit tests
  cover routing and lease ownership, not WebView concurrency.
