# Folio — product roadmap

Status: active development. The roadmap replaces the outdated backend-first proposals in Reference/ as the current implementation plan; those files remain historical. Do not mark work done until the relevant tests and device checks pass. Google sign-in is deferred by the owner; local-first work continues without requiring an account.

## P0 — Folio Core: reliability and offline reading

- [ ] P0.1 Reliable article capture
  - [x] Capture URLs and shared text through Android share and manual input; two extraction engines.
  - [x] Implement bounded retry for transient HTTP/network failures, propagate coroutine cancellation, reject empty extraction, and commit article, processor results and sync outbox atomically. Avoid exact local URL duplicates, including resolved redirect targets. Implementation only; validation below remains open.
  - [ ] Run regression tests for retry policy, successful fallback, empty output, concurrent duplicate captures and cancellation on device.
  - [ ] Persist a capture queue before network I/O; resume after process death/reboot, support offline submission and per-item retry/cancel/status.
  - [ ] Add bounded rendered-page fallback for JavaScript-dependent websites; test dynamic pages, tables, code, redirects and malformed HTML. Do not bypass authentication or paywalls.
- [ ] P0.2 Complete offline assets
  - [ ] Discover/download article images at capture time with bounded size, concurrency and timeout; persistent app-private storage, integrity checks, deduplication, URL-to-local mapping and safe cleanup.
  - [ ] Retry missing assets, expose completeness status, sync newly acquired assets, add storage usage and user controls.
  - [ ] Verify airplane-mode reading, including images, after app restart and cache eviction.
- [ ] P0.3 Data reliability and quality
  - [ ] Test duplicate links, interrupted writes, failed extraction, process death, migrations, large libraries and concurrent changes.
  - [ ] Add storage and snapshot recovery/cleanup, migration tests, instrumentation and performance evidence.
- [ ] P0.4 Sync V2 real-world validation (blocked/deferred until Google OAuth is resolved)
  - [ ] Two-device round trip, restore, conflicts, tombstones, interrupted uploads/downloads, media restoration, account isolation and measured latency/memory.
- [ ] P0.5 Google OAuth (deferred by owner; capture actual provider error and verify Android/Web client configuration).

## P1 — Folio Library
- [ ] Persistent per-article favorites and sync.
- [ ] Tags, collections and filters; multi-selection and bulk actions.
- [ ] Advanced search and duplicate management.

## P2 — Folio Reader
- [ ] Highlights and annotations with persistent anchors; index, in-article search and estimated reading time.
- [ ] Text-to-speech with speed/voice/background controls.
- [ ] More editorial typography options and reading profiles.
- [ ] Fullscreen image viewer, zoom and sharing.

## P3 — Sync & Backup
- [ ] Markdown export; independent full-library ZIP backup, encrypted backup and verified restore.
- [ ] Import Pocket exports and HTML bookmarks; evaluate PDF/EPUB export.
- [ ] Test restore independently of Drive sync.

## P4 — Folio Everywhere
- [ ] Chrome/Firefox capture extension; integration with Orbit, NOUS Hub and Updates by NOUS.
- [ ] Reuse shared NOUS Design System components; contribute missing reusable components upstream.

## P5 — Folio Intelligence (after Core/Library stability)
- [ ] Evaluate local-first summaries, tags, semantic search, translation, recommendations and article Q&A.

## Cross-cutting UI and engineering
- [ ] Verify compact navigation on scroll and hidden labels on device (implemented in code; original TODO not yet device-validated).
- [ ] Fix clipped settings labels; improve glass legibility, loading/error/empty states, accessibility, font scaling, tablets and foldables.
- [ ] Decompose MainActivity into product screens/state holders/ViewModels; expand automated tests.
- [ ] Update current architecture and documentation; avoid introducing an unnecessary Go/S3 backend.
- [ ] Final release gate: actual device tests, offline behavior, accessibility, performance, signing and reproducible releases.
