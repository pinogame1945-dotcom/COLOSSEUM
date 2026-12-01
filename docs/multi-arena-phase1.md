# Multi-ARENA migration — phase 1

Runtime ownership uses the existing conversation pair fingerprint and rejects
simultaneous ownership of the same known conversation endpoint. A stale run
cannot stop or release a later run. Existing checkpoint format (engineVersion
37), history keys, human approval, STOP behavior and service restrictions remain.

The registry supports more than one independent lease, but BrowserActivity still
starts only one live session. This branch is **not** multi-ARENA execution.

Next: move WebView collection and UI-independent state to ArenaRuntime, validate
callbacks against the captured runtime, separate UI selection from execution,
use an app-level foreground owner with per-run stop and global STOP, and test
two rooms for routing, recovery, timeouts and renderer/memory failures. Do not
enable unattended startup before supported integration and lifecycle validation.
The explicitly approved preview build is signed with the existing release-compatible key and published as a CI artifact; main remains unchanged.
