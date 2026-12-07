# DIKORA 6.1 — Known Risks & Open Decisions

Status reflects source inspection on 2026-12-05 UTC. Items below are not claimed fixed unless expressly marked as a current guardrail.

## P0 — Data-loss / consistency blockers

1. **No full backup/restore.** Existing `DikoraExport` is single-record ZIP/SAF export. No archive importer, generation restore, rollback journal or complete restore exists in inspected source. Users must not be promised whole-app recovery.
2. **No safe merge semantics.** Existing entities/stores have no cross-store deletion tombstone/revision ledger. Union or last-write-wins could revive deleted data, overwrite changed records or create dangling links. Keep merge unavailable until tombstones and conflict tests exist.
3. **No global snapshot gate.** Room, preferences and photo stores have independent writers. A backup could capture different moments, omit a just-written record/photo or hold a dangling filename. No shared consistency boundary is implemented.
4. **Room schema baseline absent.** Source says Room v1 and `exportSchema=true`, but `app/schemas` has no JSON and migration array is empty. Git history cannot recover an earlier baseline. Do not bump schema or invent an export.
5. **Legacy importer is implicit on database creation.** `JournalDatabase.create(context, databaseName)` adds an `onCreate` importer for `dikora_local/journal_entries` irrespective of name. A future staging DB could import legacy rows unexpectedly. There is no separate verified import marker; corrupt/partial legacy data may be skipped without source deletion. Keep source intact and isolate a tested staging factory before restore work.
6. **Cross-store media deletion cannot be proven globally.** Photos have multiple module-specific owner stores and no central reference index. If any owner store is corrupt/unreadable, deletion must be withheld. Best-effort local orphan checks are not proof across all stores.
7. **MAP/JOURNAL relationship spans two stores.** `PlaceVisitStore` uses pending state and exact Room timestamp compensation, but preferences and Room do not share ACID commit. Recovery path is beneficial yet not a proof of power-loss atomicity.

## P1 — Missing integration and migration coverage

8. Planner, Weather, Community and other module sidecars are separately persisted; IDs crossing stores are not database foreign keys. Dangling associations can be present even when each JSON document validates.
9. `dikora_local` combines legacy trips and Places. Rewriting it during migration risks changing existing keys; changes must preserve unknown keys and stable formats.
10. Per-record export dispatch covers six modules, not all storage namespaces/media. Weather, Community, AI, favorites, maintenance history, knowledge collections/search, offline maps and settings need explicit inclusion/exclusion decisions.
11. JOURNAL metadata and photo bytes, GEAR inventory and favorites/photos, Places and photos, COMMUNITY drafts and media, and other sidecars have independent lifecycle. A single-store success does not imply cross-store success.
12. Legacy storage compatibility across deployed versions is not established by the one-commit Git history. Runtime records or external fixtures were not available for compatibility testing.

## P2 — Privacy, space and service-boundary decisions

13. AI history, COMMUNITY drafts, coordinates, personal notes and photos may be sensitive. Archive previews and user-controlled SAF destination are mandatory. No cloud service, auto-upload or implicit publication is supported/claimed.
14. Portable encryption/KDF choices, plaintext staging behavior and cross-device compatibility are unimplemented and untested. Never imply SAF exports are encrypted by DIKORA.
15. Offline `.map` files can be large (2 GiB import limit); copying them during restore needs substantial free-space preflight and full-file integrity rules. Current renderer verification reads the header but is not a complete map checksum verification.
16. A private app-files backup would not protect against uninstall/clear-data/device loss. No local automatic-backup scheduler or retention policy was identified.
17. SAF provider may be non-seekable, partial, remote/cloud-backed or revoke access. Per-record export directly writes to selected stream; provider write completion is not an app-controlled atomic transaction.

## P3 — Build and quality evidence

18. Java, Gradle, wrapper and Android SDK tooling are absent in this workspace; build/test/lint cannot currently be executed. Stage 6.0 source edits also remain uncompiled/unverified.
19. Existing JVM/device test files are present, but there are no Stage 26 test results. 208 annotation grep count is not an executed test count.
20. No Android device/emulator verification was performed; behavior under process death, low storage, provider faults and Room migration is unknown.

## Guardrails already visible in current source (not end-to-end proof)

- Many SharedPreferences JSON stores return explicit failure on parse/validation errors instead of replacing corrupt data with defaults.
- Place save/delete checks the updated place snapshot for remaining references before local file cleanup; MAP photo store has name/size constraints.
- Gear/Weather/Community media stores have private directories and bounded size policies; these are not shared across modules.
- `PlaceVisitStore` models a pending edge and reconcile/finish/rollback operations.
- Single-record export validates photo references and image bytes before SAF output.

Guardrails in an individual component do not close the P0 cross-store backup/restore/merge risks.
