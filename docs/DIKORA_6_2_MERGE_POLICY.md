# DIKORA 6.2 — Merge policy (Stage 27)

**Status: apply path NOT IMPLEMENTED; disabled in UI.** `BackupMergePolicy` is only a pure planner for supplied `(module, stableId, payload)` records. It does not read application stores, validate an archive, resolve references, write data, or provide durable merge results.

Planner outcomes: `ADD` when absent, `ALREADY_EXISTS` when canonical JSON matches, `CONFLICT` for the same module/ID with different payload, `SKIPPED` for malformed/unsupported records. Never overwrite a differing local record automatically. Keep local data; expose incoming/local comparison and require an explicit future conflict decision. Duplicate incoming stable IDs are conflicts, not last-write-wins.

A safe apply operation still requires typed model-specific stable-ID extraction (not generic JSON guesses), dependency ordering, link/media validation, collision-free media naming, transactional/staged persistence and interruption recovery. Existing local records and files must not be deleted. Cross-store atomicity is not claimed. Until those requirements and tests are met, planner output must not be described as an applied merge.
