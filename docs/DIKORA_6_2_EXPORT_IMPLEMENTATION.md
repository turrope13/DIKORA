# DIKORA 6.2 — Export implementation (Stage 27)

**Status:** source implementation exists, not compiled or executed. Export is best-effort, not a coherent point-in-time snapshot; ZIP can be left partially written if SAF/provider/output fails.

## Implemented path

`BackupArchiveManager.prepare()` runs on IO, checks cancellation, validates readability of the currently enumerated storage adapters, captures allowlisted values, reads JOURNAL Room tables within one Room transaction when the database already exists, enumerates owned media and offline-map catalog rows, and returns a preview plan. It does not create a missing Room database: `JournalDatabase.get()` has an onCreate legacy importer, and invoking it for a backup could mutate state. The legacy JOURNAL preference is still included as an explicit source and syntax-checked.

`writeTo(uri, plan)` writes via Android SAF; JSON is captured in memory and large files stream in bounded buffers. Writer checks expected file sizes, photo signatures/MIME and catalog map SHA-256 before closing the archive. User UI warns that this contains private personal data and that restore/merge are unavailable. Session-only operation history is not durable history across app restarts.

## Source coverage actually attempted

See `DIKORA_6_2_EXPORT_MAP.md` for source inventory. Current collection includes allowlisted JOURNAL Room rows + legacy preference + gear/favorite sidecars; MAP saved places, viewport and offline-map catalogue + map files; GEAR inventory/favorites/maintenance + item photos; PLANNER plans/favorites/preparation/trip-link sidecars; KNOWLEDGE personal records/collections/search/preference; WEATHER locations/observations excluding forecasts + observation photos; SAFETY; COMMUNITY profile/drafts/media; INTELLIGENCE conversations; place-visit relationships and two app preferences. Built-in KNOWLEDGE content and WEATHER forecast cache are excluded. Unknown preference keys and unreferenced files are not copied.

## Known gaps — archive cannot claim full coverage

- Collection validation does not establish a globally consistent generation. Only JOURNAL database rows share a transaction; the other stores and files may change during or between reads.
- The data shapes are not uniformly normalized. Several modules wrap selected SharedPreferences values rather than reconstructing/validating every domain entity and every cross-module edge.
- MAP/GEAR/WEATHER/COMMUNITY photo references in wrapped source payloads retain local filenames; stable owner/media metadata is in the manifest, but not every adapter has a proven portable reference-rewrite/import contract. A future restore must add that contract before enabling restore.
- Offline map bytes are catalog-hash checked, but no Mapsforge parser/content validator runs. Catalog and binary do not share an atomic snapshot.
- Some sidecar/result APIs and all resulting source references have not been compiled against the full project. See Stage Report.

Export failure is surfaced; do not label a SAF output complete if write fails. There is no guaranteed deletion/rollback of a partial document created by a SAF provider. Cancellation is propagated; provider behavior still determines whether a partial document remains.
