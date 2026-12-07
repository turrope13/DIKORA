# DIKORA 6.1 — Backup, Restore & Merge

**Status:** current capability audit and gated target specification. This file does not announce a working full backup or restore feature.

## 1. Capability today

`app/src/main/java/ru/dikora/app/data/export/DikoraExport.kt` writes one explicitly selected record plus described image attachments to a ZIP stream selected through SAF. `LocalExportRecords.kt` contains record adapters for MAP PLACE, GEAR KIT, JOURNAL OUTING, KNOWLEDGE PERSONAL_RECORD, PLANNER PLAN and SAFETY PLAN; `DikoraApp.kt` routes those six module identifiers. It is not an export of every record in every module. It has no matching full archive reader/importer, no restore UI, no cross-module consistency gate, and no merge/tombstone protocol identified in the inspected source.

Existing export preflight validates record fields, paths, photo references/MIME and image content/hash before opening SAF output; writes ZIP directly to the chosen stream and checks copied photo data. This per-record export behavior must not be generalized into a claim that all stores/photos/settings/links can be backed up or restored.

Not included in a verified complete export contract: all JOURNAL outings at once and all orphan/unattached files; every GEAR item independently of a kit; favorites and sidecar data; Planner/Weather/Knowledge/AI/Community snapshots; places↔outings and other edges as a complete graph; offline `.map` files; app preferences; all photo stores; or tombstones. Exact inclusion requires adapters and tests.

## 2. Data safety invariants

- Do not mutate active user data while parsing or validating an import.
- A corrupt/unknown store is a visible failure, not empty defaults. Do not use import as a way to overwrite a corrupt local source.
- Keep existing stable IDs and preserve legacy records and formats. Never silently regenerate IDs when preserving source identity is possible.
- For every photo/media deletion, enumerate **all** owners across every relevant store and confirm that the candidate is unreferenced. If any owner store cannot be read, keep the bytes and report unresolved cleanup.
- Full restore has replace semantics and must display that distinction. Merge never interprets absence in an archive as a delete.
- Do not claim Room+preferences+filesystem atomicity. Candidate generation and active-pointer switching are a target design, not present implementation.
- External SAF destinations are user-selected and may be cloud-backed; do not imply the data remains only on-device after user selection.

## 3. Proposed archive contract

Archive format requires an independently versioned manifest and per-module schema versions. The manifest should include archive ID, creation time, app/format compatibility range, module presence and counts, media paths/MIME/byte lengths/SHA-256, and required/optional feature flags. Paths must be normalized relative paths with no traversal, absolute paths, duplicate names, symlinks, or unbounded entry sizes. Import must enforce limits against **actual streamed bytes**, not only ZIP metadata, and verify entry checksum/hash and required graph references before candidate data is admitted.

Canonical serialization and version compatibility matrix are not yet implemented or approved. Unknown required modules/features and unsupported newer schema must fail closed; unknown optional content may only be skipped with an explicit preview and cannot be treated as complete restore. Older schemas need explicit, deterministic, tested migrators.

Archive contents must distinguish user-created records, user settings, derived/cache data, bundled app assets, link records, and photo payloads. Do not embed bundled Knowledge content as if it were user data. Decide individually whether search history, AI history, local COMMUNITY drafts, viewport, forecasts, offline maps and reminder configuration are selected for privacy and size reasons.

## 4. Restore protocol (target)

1. Open with SAF `ACTION_OPEN_DOCUMENT`; cancel/revoked access makes no changes. Treat all input as untrusted and stream with strict count/size/time bounds.
2. Copy only as needed into private staging; do not unpack user paths. Validate envelope, manifest and all archive entries. Preview module counts, photos, compatibility, data replacement scope and unresolved/ignored content.
3. Estimate available bytes for input staging, decoded records/media, candidate DB and indexes/WAL, rollback, crypto/quarantine and safety margin. Stop before switching if not enough space. Do not delete active data or prior valid backups to make room.
4. Construct a new isolated candidate generation with current Room schema, preferences snapshots and media under fresh safe filenames. Preserve stable logical IDs and rewrite only internal filenames/edges as explicitly required. Validate the complete graph: Room FK checks, unique open outing, sidecar edges, media hashes and every owner reference.
5. Seal candidate; retain the old generation. Close connections and use an exclusive maintenance gate. Write a durable operation journal, switch a single active-generation descriptor to the already sealed generation, reopen and health-check before allowing writes/UI access.
6. If any health check fails, revert to the known-good old descriptor. Startup recovery resolves an interrupted journal before repositories/UI are exposed. If resolution is ambiguous, keep data and enter read-only/recovery flow; never auto-delete either generation.
7. Cleanup is outside commit and best-effort. It may remove only positively identified unreferenced staging files after owners/active descriptor have been checked.

This protocol is a design, not an implemented feature. A single descriptor replacement is not proof of ACID across SQLite, SharedPreferences and media or power-loss durability.

## 5. Merge protocol (blocked until tombstones)

A safe merge requires stable IDs, canonical payload comparison, durable deletion tombstones for every mergeable store, idempotency/import ledger, graph validator and a staged generation. Existing stores largely have stable IDs but no complete deletion ledger or common revision history. Some stores are lists with independent files and links; the current model cannot infer whether an absent record was deleted or never present.

Target rules:

- Existing ID + same canonical data: no-op.
- New ID + valid parents/media: stage insertion.
- Same ID + changed data: conflict preview, keep current by default; user chooses. No timestamp-only last-write-wins.
- Target tombstone + imported live entity: deletion wins by default; explicit user restore is required and clears the tombstone in the new generation.
- Missing entity in archive: no action.
- Repeated completed archive ID: idempotent no-op; incomplete merge preserves a resumable conflict report and is not marked complete.
- More than one open JOURNAL outing: require explicit resolution; do not silently mark one complete.
- External reference whose target is missing: report; no fabricated target record.

Until all relevant stores record tombstones and have tested conflict behavior, do not expose merge as safe. A naïve union of current JSON arrays risks duplicate/conflicting IDs, dangling references, and resurrection of deleted data.

## 6. Encryption and privacy boundaries

No portable encrypted full-backup capability is claimed. Existing per-record export must not be presented as encrypted unless the selected SAF provider independently guarantees encryption (which the app cannot assume). Future portable encryption needs a versioned authenticated envelope, reviewed KDF parameters, wrong-password/tamper tests and plaintext-staging prevention. Never persist passphrases or derived keys in preferences/logs. A device-bound Android Keystore key and portable password encryption solve different problems; neither is implemented as a backup system here.

Preview and confirmation must state that exports may include private text, photos and precise coordinates. No background upload, cloud sync, account service or silent sharing is part of this Stage 26 scope. SAF destination choice belongs to the user. No broad storage permission is necessary for SAF flows.

## 7. Rollback, retention and automatic copy

No full backup scheduler, local backup retention policy, restore journal, generation manager or tested rollback implementation was identified. Do not claim recovery from uninstall/device loss. If a future local rotation is added, create/verify the new copy before pruning old valid copies; failed write, low storage or unavailable key retains earlier copies. Automatic work must remain best-effort, local/offline, user-visible and unable to preempt a manual restore.

The detailed 6.0 `docs/BACKUP_DESIGN.md` remains a proposal source. Its architecture, KDF, retention numbers and work breakdown are not evidence that those features exist or have been device validated. Any new implementation must reconcile that proposal with this Stage 26 inventory and actual source before claiming coverage.

## 8. Required acceptance tests before release

- Round-trip all included module records, stable IDs, sidecars, cross-module links and each photo/media type; compare counts and canonical payloads.
- Reject malformed/truncated/tampered archive, duplicate IDs/paths, traversal, invalid hashes/MIME, oversized entry/count/ratio, unresolved required module and unsupported schema without changing active data.
- Inject failure/kill at every staging, database/media write, seal, pointer switch, reopen, rollback and cleanup phase; after restart data is wholly old or wholly new.
- Verify current generation remains unchanged on cancel, permission revocation, corrupt store, insufficient space, ENOSPC and photo owner ambiguity.
- Merge matrix covers identical records, differing same IDs, tombstone/live conflict, explicit restore, idempotent re-import, dangling links and two open outings.
- Validate on API 26+ device/provider implementations including non-seekable/partial SAF providers and real low-space behavior; retain logs of task results, not user data.

Until then, the only verified recovery path is not established by these documents. Users should not be told that per-record exports are full device backups.
