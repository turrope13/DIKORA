# Restore writer admission — cycle 056

The non-blocking in-process primitive provides ordinary writer leases and a mutually exclusive lease. Two normal writers may coexist; exclusive admission succeeds only when no writer is admitted. Every lease is idempotently released even on exceptions. Lock order: acquire admission before store lock; no waiting for exclusive while holding a store lock.

Pilot coverage: only the SharedPreferences plan and gear document update methods. This does not cover repository-level photo copy/deletion, journal Room transactions, other preferences, alarms, model files, other processes or all reads. Exclusive acquisition is used only in tests. No production restore path is authorized. Do not mark RestoreOperationGuard active until the complete write inventory is covered and process-death recovery is proven.

Next: inventory mutation entry points, move leases outward to entire logical mutations, cover media and background work, distinguish normal writers from the exclusive restore owner, and exercise concurrent cancellation and process restart. The public restore gate remains blocked.
