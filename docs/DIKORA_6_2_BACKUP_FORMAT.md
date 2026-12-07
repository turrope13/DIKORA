# DIKORA 6.2 — Backup archive format (Stage 27)

**Status:** implemented writer/validator draft, statically reviewed only; format v1 is provisional and no importer consumes it. The archive is not currently a complete restorable backup.

## Container and compatibility

- One ZIP, UTF-8 entry names; `manifest.json` is an entry (writer places it last).
- `format = DIKORA_BACKUP`, `formatVersion = 1`, `minimumReaderVersion = 1`, `appVersion`, `backupId`, ISO-8601 `createdAt`.
- `consistency = independent-store-best-effort`; `complete = false` deliberately. `warnings` carries the limitations captured at collection time.
- `modules[]`: `{ id, schemaVersion, recordCount }` for JOURNAL, MAP, GEAR, PLANNER, KNOWLEDGE, WEATHER, SAFETY, COMMUNITY, INTELLIGENCE, RELATIONSHIPS and SETTINGS.
- `files[]`: `{ path, module, size, sha256, mimeType?, ownerRecordId?, mediaId?, mediaKind? }`. The manifest does not hash itself. SHA-256 is over the uncompressed entry bytes.
- Required JSON payloads are `data/{journal,map,gear,planner,knowledge,weather,safety,community,intelligence,relationships,settings}.json`; each top-level object currently declares `schemaVersion: 1`.
- Media paths use `media/photos/{module-lowercase}/{stable-owner-segment}/{stable-media-segment}.{ext}`; offline map payloads use `media/offline-maps/{uuid}.map`. Every media path is allowlisted and must have matching manifest metadata.

## Payload representation

Preference values are encoded as typed objects `{ type, value }` to distinguish string, boolean, int, long, float, string-set and null. Allowlisted preference names and layouts are enumerated in `DIKORA_6_2_EXPORT_MAP.md` and `DIKORA_6_2_EXPORT_IMPLEMENTATION.md`. JOURNAL rows are explicit model-field JSON; other modules largely wrap source preference snapshots. Relationships are recorded separately. The archive preserves source IDs; it does not redefine app storage schemas.

## Limits and validation behavior

Current constants: manifest ≤1 MiB; each JSON entry ≤32 MiB; cumulative JSON ≤256 MiB; any entry ≤2 GiB; total uncompressed payload ≤8 GiB; ZIP entries ≤100,000; offline map catalog rows ≤100,000. These are implementation ceilings, not recommended archive sizes. Validator streams entries, limits decompressed bytes, rejects directory/unsafe/duplicate paths, checks exact payload set, metadata, SHA-256, JSON syntax/schema, module counts and selected media owner/MIME relationships. Newer format/reader/module schemas are reported unsupported. Format v1 is not cryptographically signed and SHA-256 is integrity detection, not authenticity.

## Compatibility policy

Never silently reinterpret an unknown format or newer schema. Invalid archives are rejected before any mutation (there is no mutation path). Future incompatible changes require a format or module schema bump, explicit migration, updated golden fixtures, and compatibility tests. Do not rely on ZIP entry ordering. Restore remains disabled until a validated importer and recovery strategy exist.
