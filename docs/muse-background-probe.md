# v0.39.1 Muse background probe

Read-only diagnostic preview. Normal Muse waitReply result remains authoritative. Samples nominal two-second polls, including raw/visible DOM, reply IDs, flags, and character counts, not message text. No page reload or visibility spoofing. Compare MUSE DIAG, LIFECYCLE and COMMIT in A's relay log after reproducing in two arenas. freshRaw and receiptRaw distinguish old replies; Muse may replace IDs so receiptRaw false alone is not failure. Real-device timing remains unverified.
