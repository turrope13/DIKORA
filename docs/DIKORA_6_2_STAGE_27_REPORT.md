# DIKORA 6.2 — Stage 27 Full Backup & Restore report

**Branch:** `arena/2eba2d1b-dikora` (Arena-provided; no Git commands run). **Arena-provided base HEAD:** `265aefe3bad5165764720b707031685969b83fc1`. **Scope result: INCOMPLETE / NOT RELEASE-READY.** This report intentionally does not claim a working full restore or merge.

## Outcome by capability

| Capability | Status | Evidence / limitation |
|---|---|---|
| SAF ZIP export | Draft implemented | `BackupArchiveManager.prepare/writeTo`; best-effort independent store reads. Not compiled or run. Partial SAF output may remain on failure. |
| Versioned manifest | Draft implemented | format v1, schema/module summaries, file sizes/SHA-256, compatibility markers, warnings, `complete=false`. |
| ZIP validation | Draft implemented | Streamed byte/path/hash/JSON/selected media checks. Semantic coverage is incomplete and unaudited by execution. |
| Module coverage | Partial allowlist snapshots | Current sources and omissions in `DIKORA_6_2_EXPORT_MAP.md`; wrappers are not all normalized domain adapters. Local filenames in some photo references are not made portable. |
| Full restore | NOT IMPLEMENTED | UI disabled; no mutation/import path or proven recovery/staging. |
| Merge apply | NOT IMPLEMENTED | UI disabled; pure `BackupMergePolicy` planner only. |
| Operation history | Session/UI only | Not durable across app restarts. |
| Atomicity | NOT PROVIDED | JOURNAL rows share one Room transaction; no all-store or Room/files/preferences atomic snapshot. |

## Source and media coverage

The audit inventory covers JOURNAL, MAP, GEAR, PLANNER, KNOWLEDGE, WEATHER, SAFETY, COMMUNITY, INTELLIGENCE, relationship sidecars, local settings, owned photos and catalogued offline maps. Built-in KNOWLEDGE content, forecast cache, secrets, arbitrary files and unreferenced media are excluded by intended allowlists. Stores with a reader adapter are checked for read failure before collection. Journaling rows are read in a transaction only if the database already exists; backup avoids triggering `JournalDatabase` creation because its callback imports legacy preference data.

Important gaps: not every field, relationship, or owner/media reference has a model-aware semantic validator; several modules wrap raw preference values; some photo references remain local filenames; offline map parser validation and a global snapshot are absent. Inventory does not equal complete portable restore coverage.

## Changes in this branch

- `app/src/main/java/ru/dikora/app/data/backup/BackupArchive.kt` — export-plan, writer, validator draft.
- `app/src/main/java/ru/dikora/app/data/backup/BackupMergePolicy.kt` — non-mutating ID/payload planner.
- `app/src/main/java/ru/dikora/app/ui/screens/BackupCenterSection.kt` and `PersonalControlCenterScreen.kt` — SAF export/validation UI; restore/merge disabled.
- `app/src/main/java/ru/dikora/app/data/journal/JournalDatabase.kt` — backup-only bulk queries.
- `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt` — unexecuted behavioral test source.
- `docs/DIKORA_6_2_EXPORT_MAP.md` and the six accompanying Stage 27 documents.
- Recovery/snapshot material: `recovery/stage-27-pre-edit/` (retained; see directory inventory). Existing `README.md` and untracked user content were to be preserved.

## Verification record (truthful status)

- **Static review:** partial manual inspection of edited archive, DAO and test source; several API/result-type references were cross-checked. Not a complete repository-wide interface review.
- **Diff/review:** no Git diff/status permitted or run. Non-Git comparison was generated for the only two edited files with saved pre-edit source snapshots (`JournalDatabase.kt`, `PersonalControlCenterScreen.kt`), at `recovery/stage-27-post-edit/snapshot-diff-review.txt`. No complete baseline diff exists for files without pre-edit snapshots.
- **Imports/references/contracts:** partial only; unresolved compile/API risks remain.
- **Compile/KSP/tests/Lint/build/APK/AAB/CI:** NOT RUN, explicitly prohibited by task constraints.
- **Device/SAF/provider verification:** NOT RUN.
- **Restore/merge behavior:** NOT implemented or tested.

## Snapshots and hashes

Pre-edit recovery snapshots and selected baseline digests are stored under `recovery/stage-27-pre-edit/`; `JournalDatabase.kt` pre-edit SHA-256 was recorded as `03fa1f437f5e54100b722a8a77ef945692a9c09023367ee8172e479f1a93342b`. Post-edit SHA-256 inventory for the edited implementation, test, and documentation files is recorded at `recovery/stage-27-post-edit/post-edit-sha256.txt`; source snapshots for the two files with pre-edit copies and their limited diff are in the same recovery directory. Files without baseline snapshots have hashes but not a before/after diff. Do not treat this report as release sign-off; complete static contract review and any later permitted verification first.

## Release recommendation

Keep Restore and Merge disabled. Do not distribute the current ZIP as a complete recoverable backup. Next: complete read-only API/schema/link audit, fix portability/semantic gaps, produce the complete non-Git diff and post-edit SHA-256 manifest, then obtain explicit authorization for test/build execution before claiming compilation or behavioral verification.
