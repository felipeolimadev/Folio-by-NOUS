# Folio Core — P0 capture reliability

First implementation slice: exact validated URL reuse in the local repository (including redirect targets), serialized link capture, bounded retry for transient HTTP/I/O errors, cancellation propagation, nonempty extraction and atomic Room article/variant/outbox commit. Preserve the first successful engine, retain failed-engine diagnostics only when a readable article is committed, and keep the original HTML snapshot for reprocessing. Failed captures do not create an empty library row. Existing read/archived state is never reset by re-saving an exact URL. The Room schema is unchanged (DAO query only).

Three foreground attempts maximum. Retry only selected temporary HTTP responses and I/O failures; no TLS/protocol retry, no automatic wait for long Retry-After, no authentication/paywall bypass. HttpURLConnection remains bounded by existing connect/read timeouts; cancellation is checked between blocking reads (not instant during a blocked socket read). Deduplication is exact local URL matching, not tracking-parameter stripping, cross-device merge or canonical link detection.

A durable queue and rendered-page fallback are not yet implemented. Process death before the atomic commit still requires recapture; a crash between writing the snapshot and committing Room may leave an orphan for later cleanup. Images, asset persistence, and real-device Sync V2 validation remain subsequent tasks. OAuth is deliberately untouched.

Validation: unit retry-policy tests and Android repository regression tests added; CI FAST publishes after compilation, then runs unit tests and lint. Instrumentation tests must be run separately on a real or authorized emulator device. See TODO.md for open acceptance criteria.
