# DIKORA 6.2 — Реальная карта экспорта (Stage 27)

**Аудит источников:** исходники `app/src/main/java/ru/dikora/app/data/**`, composition root `DikoraApp.kt`, `DikoraExport.kt` и текущие модели/storage. Таблица описывает фактические хранилища; столбец статуса отражает базовое состояние перед Stage 27. Текущий draft Stage 27 — частичный best-effort экспорт, без importer; см. статус ниже.

| Модуль | Источник данных (фактические namespace/форматы) | Фотографии / файлы | Связанные сущности и sidecars | Статус поддержки до Stage 27 |
|---|---|---|---|---|
| JOURNAL | Room `dikora_journal.db`, version 1: `journal_outings`, `journal_events`, `journal_photos`; legacy `dikora_local/journal_entries`; `dikora_journal_gear/outing_gear_v1`; `dikora_journal_preferences/favorite_outing_ids_v1` | `filesDir/journal_photos`; metadata rows include photo ID, outing ID, nullable event ID, local filename and MIME | event→outing FK/cascade; photo→outing/event FK/cascade; gear snapshot by outing ID; favorites IDs; MAP visit links separately | Existing per-record export can export one OUTING incl events/photos/gear snapshot. Full backup unsupported. |
| MAP | `dikora_local/saved_places` JSON stable place IDs; `dikora_place_visits` key family `link_v1:*`; viewport namespace `dikora_map_viewport_v1` | `filesDir/places/photos`, referenced by `photoFileNames`; offline map binaries under `filesDir/offline-map-catalog/*.map` and index `catalog.properties` | PlaceVisit edges point place ID↔outing ID; Weather locations/observations may refer MAP place IDs; Planner/Community also retain IDs | Per-record PLACE ZIP export exists; full places/relations/photos unsupported. Offline maps are separate and large; no backup importer. |
| GEAR | `dikora_gear`: `snapshot_v1` items+kits and `favorite_item_ids_v1`; `dikora_gear_maintenance/events_v1` | `filesDir/gear_photos`; item `photoFileName` | Kits→item IDs; maintenance events→gear item IDs; JOURNAL has independent gear snapshots; PLANNER preparation references gear item IDs | Per-record KIT export exists (and member item photos). Full inventory, sidecars and all photos unsupported. |
| PLANNER | `dikora_planner/plans_v1`; `dikora_planner_favorites/favorite_plan_ids_v1`; `dikora_planner_gear_prep/item_states_v1`; `dikora_planner_trip_links/trip_links_v1` | No direct photo store in current Planner models | Plan place ID, gear kit IDs, linked outing IDs; sidecar prep plan+gear IDs; explicit links to SAFETY plan / KNOWLEDGE article | Per-record PLAN export exists; full plans/sidecars unsupported. |
| KNOWLEDGE | `dikora_knowledge_personal/personal_v1`; `dikora_knowledge_collections/collections_v1`; `dikora_knowledge_search/queries_v1`; `dikora_knowledge_preferences/reader_text_scale_percent`; optional local catalog cache `dikora_knowledge_catalog/catalog_v1`; bundled catalog asset | Bundled article images are app assets, not user photos | Personal records and collections/search records refer to article IDs in bundled/local catalog | Existing per-record personal record export; built-in catalog is static and should not be archived. Full personal stores unsupported. |
| WEATHER | `dikora_weather/weather_v1` includes locations, observations, forecasts | `filesDir/weather/photos`, referenced by observation `photoFileName` | location/observation IDs; optional `mapPlaceId`, `outingId`; forecast cache links to location ID | No per-record backup adapter; full user-data export unsupported. Forecast values are cache and should be excluded. |
| SAFETY | `dikora_safety/safety_v1`: plans, contacts, checklists | None in current models | PLANNER explicit links may target SAFETY plan IDs | Per-record plan export exists; contacts/checklists/full snapshot unsupported. |
| COMMUNITY | `dikora_community/community_v1`: local profile, drafts, settings | `filesDir/community_media`: profile avatar and draft `photoFileNames` | Draft references JOURNAL outing, MAP place, GEAR item/kit, KNOWLEDGE article, WEATHER observation IDs; publication server ID may be null | No full backup adapter; export would include sensitive personal drafts/media. |
| INTELLIGENCE (AI) | `dikora_ai/ai_snapshot_v1`: preferences, conversations/messages, source references | None in current models | Conversation context and message sources reference other module+record IDs | Local text history; no full backup adapter; sensitive text. |
| APP / local preferences | `dikora_local`: `dark_theme`, `welcome_complete` plus legacy JOURNAL and MAP keys; map viewport namespace above | None | `journal_entries` is legacy import input; `saved_places` is MAP record source | No full backup path. Only explicitly allowlisted user preferences should be included. |

## Audit conclusions

1. `DikoraApp.kt` composes all nine listed feature repositories/stores locally. The current `DikoraExport` dispatcher has six single-record module adapters only: JOURNAL, MAP, GEAR, PLANNER, KNOWLEDGE, SAFETY.
2. No shared data snapshot gate or tombstone ledger was found. Preferences, Room and media are independent writes. This Stage 27 implementation must not claim atomic full restore/merge without generation isolation and verified rollback.
3. All exact namespace names and fields above were cross-checked against current source declarations; filenames alone are not treated as ownership proof. File inclusion requires enumerating metadata owner references and verifying readable bytes.
4. Current Stage 27 draft adds a SAF archive collector/writer/validator, but serialized payloads are not yet a complete portable restore contract. Restore and merge apply remain unavailable.

## Stage 27 draft coverage (2026-12-05; not compiled/tested)

| Module | Current draft capture | Media / relationships checked | Important caveat |
|---|---|---|---|
| JOURNAL | Room outings/events/photos when DB exists; legacy preference; gear/favorite sidecars | Room outing/event/photo owner IDs checked; file existence/readability | No common generation with preferences/media; no DB creation to avoid legacy import side effect |
| MAP | saved places, viewport, offline map catalogue | Place photo filenames enumerated; maps checked against catalogue digest | Photo JSON still keeps local filenames; map binary parser not invoked |
| GEAR | inventory, kits, favorites, maintenance | Item photo filenames enumerated | Cross-module references not exhaustively validated |
| PLANNER | plans and three sidecars | IDs retained | Full link graph not semantically checked |
| KNOWLEDGE | personal, collections, search, reader scale | Catalog storage read-checked but content excluded | Built-in/local catalog content excluded; identifiers are not migrated |
| WEATHER | locations and observations; forecast cache omitted | Observation photos enumerated | Coordinates are sensitive; not globally snapshot-consistent |
| SAFETY | safety snapshot | Reader failure checked | Contact/link semantics not comprehensively audited |
| COMMUNITY | profile, drafts | Avatar/draft photo filenames enumerated | Draft cross-links not proven |
| INTELLIGENCE | AI snapshot | Conversation/message counts | Sensitive text and source-reference graph not comprehensively validated |
| RELATIONSHIPS / SETTINGS | visit links, planner trip links, allowlisted local preferences | Selected IDs retained | Existence of every related record is not established |

**Overall:** 11 JSON payload modules are required in the archive format, but that is not equivalent to full feature-data coverage. Readability preflight checks additional stores but does not export every possible key or guarantee a store remains unchanged while read. Restore and merge are disabled.
