# DIKORA 6.2 — Restore implementation (Stage 27)

**Status: NOT IMPLEMENTED; disabled in UI.** There is no archive-to-domain importer and no writes to Room, SharedPreferences, app-private files, map catalog, or module stores. `BackupArchiveManager.validate()` only returns a report and must remain a read-only preflight.

The current independent storage topology has no shared generation/staging/rollback mechanism. A sequence of writes could leave modules, sidecars, file references, and Room foreign keys inconsistent after interruption. SAF and Android private storage also cannot be made one atomic transaction. Therefore neither full restore nor a promise of atomicity is appropriate.

Before implementation: define typed versioned payload adapters; validate all rows, stable IDs, media bytes, media references, and cross-module links; design collision-safe file placement and preferences/Room migration; stage every target and prove recovery from failure at every write boundary; keep originals untouched until commit; provide durable operation result/recovery reporting; then enable only after device-level fault-injection tests. No destructive fallback, silent overwrite, ID regeneration, or speculative photo matching.
