# DIKORA 6.1 — Storage Inventory

**Method:** static source inspection of `app/src/main/java/ru/dikora/app/data`, related screens/build config and current `app/src/main/assets`. No installed-device sandbox or user records were read. Paths/names below reflect source constructors/constants as inspected on 2026-12-05 UTC.

## 1. Persistent stores

| Store / namespace | Keys or files | Payload / owners | Identified concerns |
|---|---|---|---|
| SharedPreferences `dikora_local` | `dark_theme`, `welcome_complete`, `journal_entries`, `saved_places` | Theme/welcome flags; legacy trip JSON; MAP place JSON | Mixed concerns; `journal_entries` is read by Room create callback; Places list owns MAP photo filenames and precise optional coordinates. |
| Room `dikora_journal.db` | DB tables `journal_outings`, `journal_events`, `journal_photos` | JOURNAL events and photo metadata; outing→event/photo graph | Version 1; no exported schema JSON checked in; migration array empty. Legacy importer runs in `onCreate`. |
| SharedPreferences `dikora_place_visits` | `link_v1:<outingId>:active`, `:pendingAt`, `:pendingPlace` | MAP place↔JOURNAL outing edges and in-flight marker | Reads fail on malformed keys/values. No atomic transaction with Room. |
| SharedPreferences `dikora_journal_gear` | `outing_gear_v1` | Per-outing gear/kit snapshots | Sidecar to Room; no FK. |
| SharedPreferences `dikora_journal_preferences` | `favorite_outing_ids_v1` | JOURNAL favorite IDs | Can outlive target outing. |
| SharedPreferences `dikora_gear` | `snapshot_v1`, `favorite_item_ids_v1` | Gear items, kits, photo references, favorites | Snapshot and favorites are separate keys/operations; photos separate. |
| SharedPreferences `dikora_gear_maintenance` | `events_v1` | User maintenance events linked by gear item ID | No transactional FK to inventory; deletion semantics not represented. |
| SharedPreferences `dikora_planner` | `plans_v1` | Plans, checklist data and references | Main plan snapshot only; sidecars stored separately. |
| SharedPreferences `dikora_planner_favorites` | `favorite_plan_ids_v1` | Favorite plan IDs | May contain orphan IDs. |
| SharedPreferences `dikora_planner_gear_prep` | `item_states_v1` | Per-plan/per-GEAR-item preparation flags | Foreign-store IDs without DB FK. |
| SharedPreferences `dikora_planner_trip_links` | `trip_links_v1` | Explicit links to SAFETY plans / KNOWLEDGE articles | Versioned; structural checks, but no target-store transaction. |
| SharedPreferences `dikora_safety` | `safety_v1` | Safety plan JSON | Planner cross-link is separate; reminder scheduling is OS side effect. |
| SharedPreferences `dikora_weather` | `weather_v1` | Weather locations, observations, forecasts | IDs can reference MAP/JOURNAL; reference validity crosses stores. Forecasts may be cache. |
| SharedPreferences `dikora_knowledge_catalog` | `catalog_v1` | Versioned local catalog snapshot | Also bundled asset catalog exists; distinguish product content from user records. |
| SharedPreferences `dikora_knowledge_personal` | `personal_v1` | Article favorites, notes, offline flags, last viewed | Article IDs refer to a separate catalog. |
| SharedPreferences `dikora_knowledge_collections` | `collections_v1` | Versioned collections and article IDs | Separate from personal store/catalog. |
| SharedPreferences `dikora_knowledge_search` | `queries_v1` | Search history | Privacy/retention decision required for archive scope. |
| SharedPreferences `dikora_knowledge_preferences` | `reader_text_scale_percent` | Reader display scale | User preference, separate from content. |
| SharedPreferences `dikora_ai` | `ai_snapshot_v1` | Local AI preferences, conversations/messages/source refs | Potentially sensitive text; local data only. No remote inference implied. |
| SharedPreferences `dikora_community` | `community_v1` | Local guest profile, drafts, privacy settings, references | Local snapshots; published status requires server ID, but this audit does not infer active network service. |
| SharedPreferences `dikora_map_viewport_v1` | `viewport.<mapId>.lat/lon/zoom/rotation` | Per-map viewport | Display state; separate from catalog and places. |
| App-private `filesDir/places/photos/` | MAP photo files | Place JSON references filenames | Up to 20 MiB each and 256 MiB aggregate on copy. |
| App-private `filesDir/journal_photos/` | JOURNAL photo files | Room photo rows reference filenames | Private bytes; metadata/file deletion are separate. |
| App-private `filesDir/gear_photos/` | GEAR photo files | Gear item `photoFileName` | Up to 8 MiB each and 128 MiB aggregate on copy. |
| App-private `filesDir/weather/photos/` | WEATHER JPEGs | Observation `photoFileName` | Re-encoded to JPEG; 5 MiB each / 30 MiB aggregate. |
| App-private `filesDir/community_media/` | COMMUNITY `.img` files | Profile/draft filenames | Original bytes and EXIF retained; 6 MiB each / 40 MiB aggregate. |
| App-private `filesDir/offline-map-catalog/` | `.map`, `catalog.properties` | User-imported offline maps and catalog metadata | Up to 2 GiB import limit; not part of per-record export; renderer-open checks header only. |
| App assets `assets/knowledge/` | `catalog-v1.json` and bundled article assets | Product knowledge content | Read-only app package content, not independent user data. |

`SharedPreferences` may store XML on Android, but the inventory describes logical namespaces only; physical XML filenames are not assumed as a stable public format. The project also has generated/build/package storage outside these user-data contracts.

## 2. Photo ownership map and cleanup conditions

| File subtree | Metadata owner(s) | Policy before delete |
|---|---|---|
| `places/photos` | Every `PlaceEntry.photoFileNames` in `dikora_local/saved_places` | Inspect full valid places snapshot, not just edited/deleted place. If unreadable or owner inventory incomplete, retain file. |
| `journal_photos` | `JournalPhotoEntity.localFileName` rows, grouped under outings/events | Check all Room rows and references; account for deletion/cascade outcome and uncertain DB write before removing bytes. |
| `gear_photos` | Every `GearItem.photoFileName` in `dikora_gear/snapshot_v1` | Check all gear items; kit references items, not file ownership. If snapshot fails, do not clean. |
| `weather/photos` | `WeatherObservation.photoFileName` in `dikora_weather/weather_v1` | Check all observations; malformed store prevents safe cleanup. |
| `community_media` | Local profile avatar and every COMMUNITY draft `photoFileNames` | Check profile plus all drafts; publishing flags do not grant automatic public access or deletion authority. |

These stores do not provide a central owner index. Current repository deletion code has local owner checks in some flows, but those checks cannot serve as a global audit when unrelated preference namespaces or records are unreadable. No Stage 26 cleanup has been run.

## 3. Existing export coverage, distinct from backup coverage

Per-record adapters found: MAP PLACE, GEAR KIT, JOURNAL OUTING, KNOWLEDGE PERSONAL_RECORD, PLANNER PLAN, SAFETY PLAN. The JOURNAL adapter includes outing/event data, related photos and gear snapshot. The `DikoraApp` resolver routes the same six types. No full inventory exporter/importer for every namespace above was found. In particular, no complete WEATHER, COMMUNITY, AI, preferences, catalog, offline-map or all-photos backup adapter was verified.

## 4. Room and migration baseline

- Source declares `JournalDatabase` version `1`, `exportSchema = true`, and `MIGRATIONS = emptyArray<Migration>()`.
- KSP is configured to write to `app/schemas`, but no schema file exists in the inspected current workspace.
- There is no verified schema JSON, migration fixture or Stage 10A/10B/Room-preparation record in the available tracked history/recovery search. The Git history is a single initial commit.
- `JournalDatabase.create(context, databaseName)` installs `onCreate { importLegacyTrips(...) }` for every database name. A future temporary/staging database created through it could read `dikora_local/journal_entries` inadvertently; staging factory isolation must be designed and tested before use.
- Do not alter Room version/entities/indexes or fabricate schema JSON. Obtain a real generated baseline and define migration tests first.

## 5. Inventory caveats

This is a source inventory, not proof that every runtime/legacy key on every installed version was discovered. The historical base has only one initial commit; untracked files are part of the user's working tree and were preserved. Resolve historical additions, legacy formats and app-version coverage before any data migration or destructive cleanup.
