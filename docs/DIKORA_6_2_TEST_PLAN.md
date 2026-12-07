# DIKORA 6.2 — Backup test plan (Stage 27)

**Execution prohibited for this task.** Tests listed/added are not run; do not infer compile or runtime success. Respect the Stage 27 ban on Gradle/KSP/compile/tests/Lint/build/CI.

## Test source currently present

`app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt` contains behavioral test cases for format/module manifest, checksum mismatch, newer format, ZIP-slip, duplicate source path, missing referenced media, photo signature/MIME mismatch, image detection, required module payload, and pure merge planner outcomes. These are test source only; case validity and compilation remain unverified. No restore tests exist because restore is disabled.

## Required follow-up coverage (not yet established)

1. Valid round-trip fixtures for each source adapter and exact allowlist; unknown preferences, secrets, cache, built-in catalog, forecast cache and orphan photos excluded.
2. Read failures, corrupt schemas, malformed/duplicate stable IDs, every cross-module relationship, missing/mismatched media owner, duplicate photo path, symlink/canonical path escape.
3. ZIP duplicate entries, duplicate manifest paths, malformed manifest, invalid SHA formats, entry/total/JSON limits, zip bomb and cancellation at each streaming phase.
4. Offline map missing/changed bytes, wrong catalog hash, catalog mutation, invalid map content and active-map state.
5. Writer failures and SAF partial-document/cancellation behavior; repeatable export under concurrent writes.
6. Planner properties (no mutation, deterministic ordering, idempotency, local-wins conflicts, duplicates); future restore/merge fault injection across every persistence boundary.
7. Instrumented Android SAF/provider tests and device tests on supported API/storage configurations. Verify user-facing reports and privacy warnings.

## Permitted evidence now

Only manual/static inspection and source-level consistency review are allowed under current constraints. Record them separately from test execution, compilation, lint, and device verification in the Stage Report.
