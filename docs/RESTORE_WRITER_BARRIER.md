# Restore writer admission — cycle 056

The non-blocking in-process primitive provides ordinary writer leases and a mutually exclusive lease. Two normal writers may coexist; exclusive admission succeeds only when no writer is admitted. Every lease is idempotently released even on exceptions. Lock order: acquire admission before store lock; no waiting for exclusive while holding a store lock.

Pilot coverage: only the SharedPreferences plan and gear document update methods. This does not cover repository-level photo copy/deletion, journal Room transactions, other preferences, alarms, model files, other processes or all reads. Exclusive acquisition is used only in tests. No production restore path is authorized. Do not mark RestoreOperationGuard active until the complete write inventory is covered and process-death recovery is proven.

Next: inventory mutation entry points, move leases outward to entire logical mutations, cover media and background work, distinguish normal writers from the exclusive restore owner, and exercise concurrent cancellation and process restart. The public restore gate remains blocked.

## Cycles 057–058

Repository-level leases cover journal, place and gear mutations, including their associated media operations. Document-level admission now also covers Weather, Safety, Community, AI, Knowledge catalog, personal records and collections. AI legacy-key cleanup takes a nonblocking writer lease even when initiated by a read. Ordinary reads are not globally isolated. Direct storage and file writers, visit/route/link stores, separate preferences, scheduled jobs and notification side effects still need auditing. No production exclusive acquisition or restore authorization.

## Cycle 059

Added admission at LocalStore place updates, all PlaceVisitStore edge mutations, RouteStore save/delete/link/import, PlannerTripLinksStore, PlannerGearPreparationStore and three favorite stores. Existing read paths remain available; blocked writes preserve their result contracts. Nested leases keep outer journal or route operations admitted until their inner changes finish. Legacy trips/theme/welcome setters, other settings, independent media and alarms remain outside coverage. No public restore activation.

## Cycle 060

Guarded direct photo copy and deletion in MAP, GEAR, JOURNAL, WEATHER and COMMUNITY; journal temporary-file cleanup also participates, including initialization cleanup. Journal and gear directories are created on admitted copy instead of on construction. Workspace shortcut settings and gear maintenance entries are guarded. This is operation-level admission only: independent multi-step UI edits, repository-level Weather/Community photo+metadata sequences, other preferences, model downloads, offline maps, alarms, direct DAO and file access, and cross-process/restart isolation remain to be audited. No public restore enabled.
