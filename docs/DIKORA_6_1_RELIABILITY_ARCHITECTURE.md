# DIKORA 6.1 — Reliability Architecture (Stage 26)

**Статус документа:** фактический аудит текущего дерева исходников + целевые решения; не утверждение о реализованном backup/restore.

## 1. Граница гарантий

Текущая архитектура — набор локальных хранилищ, а не единый transaction store. JOURNAL использует Room; MAP и большинство модулей — отдельные SharedPreferences JSON snapshots; связи, избранное и checklist состояния разнесены по sidecar preferences; фото живут в разных app-private каталогах; offline map files имеют отдельный индекс. Поэтому общий согласованный snapshot, межмодульная транзакция и атомарный full restore сейчас отсутствуют.

Реализованные хранилища в основном стараются fail closed: повреждённый JSON возвращает Failure и блокирует update вместо перезаписи пустыми defaults. Это полезная защита конкретной записи, но не резервная копия, не средство восстановления и не гарантия согласованности между хранилищами.

## 2. Фактическая карта модулей

| Область | Текущая реализация | Формат / интеграция | Надёжностная граница |
|---|---|---|---|
| JOURNAL outings/events/photos metadata | Room `dikora_journal.db`, `JournalDatabase`, schema version 1 | 3 entity; FK events→outings и photos→outings/events; unique index для `openSlot` | Нет Room migration entries; schema export включён, но schema JSON отсутствует в checkout. Фотобайты отдельно. |
| Legacy JOURNAL | `dikora_local/journal_entries` импортируется в `JournalDatabase.onCreate` | `INSERT OR IGNORE`, источник не удаляется | Нет отдельного durable import marker. Некорректный массив/строки могут пропускаться; callback привязан к созданию DB. |
| JOURNAL photos | `filesDir/journal_photos` | Имя файла ссылается из Room `JournalPhotoEntity` | Копирование без явного лимита в видимом store; metadata и bytes изменяются не в одной транзакции. |
| JOURNAL gear snapshots | `dikora_journal_gear/outing_gear_v1` | JSON по стабильному outing ID, копирует labels/kit snapshot | Не в той же Room транзакции; связь с live outing проверяется не на уровне DB. |
| JOURNAL favorites | `dikora_journal_preferences/favorite_outing_ids_v1` | JSON/list IDs | Отдельное хранилище, может содержать устаревшие IDs. |
| MAP places | `dikora_local/saved_places` | JSON list; координаты, приватность, фотоимена, избранное, стабильный ID | Один preferences document; нет транзакции с фото/visit edge. Сохранение мест использует `commit` и read-back. |
| MAP photos | `filesDir/places/photos` | Локальные имена из places JSON | До 20 MiB/photo, 256 MiB суммарно при добавлении; ручное удаление проверяет только владельцев в текущем places snapshot. |
| MAP↔JOURNAL visits | `dikora_place_visits`, `link_v1:*` keys | Active/pending edge и `updatedAt` commit marker | Явно согласует Room version и edge с recovery на чтении; всё же две независимые stores, не общая ACID транзакция. |
| MAP offline maps | `filesDir/offline-map-catalog/*.map` + `catalog.properties` | Индекс с IDs, bytes, SHA-256, state/metadata; SAF import | Большие пользовательские карты отдельны от record export; восстановление карты не реализовано. Header-open не означает полную целостность карты. |
| MAP viewport | `dikora_map_viewport_v1` | Несколько typed preference keys на map ID | Настройки представления, не пользовательский каталог; пишутся `apply()`. |
| GEAR inventory/kits | `dikora_gear/snapshot_v1` | JSON `items` + `kits`; unique IDs и referential checks | Изолирован snapshot; photos и favorite IDs — отдельно. |
| GEAR favorites | `dikora_gear/favorite_item_ids_v1` | Множество IDs | Отдельный sidecar; dangling IDs возможны. |
| GEAR maintenance | `dikora_gear_maintenance/events_v1` | JSON события с gearItemId | Sidecar; append-like API, но нет FK/tombstone; запись может остаться после удаления предмета. |
| GEAR photos | `filesDir/gear_photos` | `photoFileName` в item JSON | Лимиты 8 MiB/file, 128 MiB total; lifecycle отдельно от item snapshot. |
| PLANNER plans | `dikora_planner/plans_v1` | JSON versioned local plans, embedded checklist/IDs | Snapshot отдельно от favorites, preparation state, trip links. |
| PLANNER favorites | `dikora_planner_favorites/favorite_plan_ids_v1` | IDs | Sidecar без транзакционного FK. |
| PLANNER gear preparation | `dikora_planner_gear_prep/item_states_v1` | plan ID + gear ID flags | Отдельно от plan/gear stores, возможны устаревшие IDs. |
| PLANNER links | `dikora_planner_trip_links/trip_links_v1` | Versioned JSON; link to SAFETY or KNOWLEDGE IDs | Проверяет структуру и уникальность safety link, но межмодульные живые цели не являются FK. |
| SAFETY | `dikora_safety/safety_v1` | Versioned JSON plans | Локальная база; planner links хранятся отдельно. `SafetyReminderScheduler` side effects не являются экспортируемой записью. |
| WEATHER | `dikora_weather/weather_v1` | Versioned JSON locations, observations, forecast cache | `mapPlaceId`/`outingId` — external references без меж-store FK; forecast cache может быть регенерируемым. |
| WEATHER photos | `filesDir/weather/photos` | `photoFileName` в weather observations | JPEG recompression; лимиты 5 MiB/file, 30 MiB total; separate metadata lifecycle. |
| KNOWLEDGE catalog | `dikora_knowledge_catalog/catalog_v1` и bundled `assets/knowledge/catalog-v1.json` | Revisioned catalog; источник в app assets; проверки статуса источника | Content/catalog partly app-bundled, не следует смешивать с персональными данными. |
| KNOWLEDGE personal | `dikora_knowledge_personal/personal_v1` | favorites/notes/offline flags/recent timestamp | Отдельно от collections/search/preferences. |
| KNOWLEDGE collections | `dikora_knowledge_collections/collections_v1` | `schemaVersion`, collection IDs и article IDs | Validated document; links на catalog records без FK. |
| KNOWLEDGE search/read prefs | `dikora_knowledge_search/queries_v1`; `dikora_knowledge_preferences/reader_text_scale_percent` | Search history and reader scale | Отдельные privacy/retention choice; backup inclusion не определена. |
| COMMUNITY | `dikora_community/community_v1` | local profile, drafts, settings, link IDs, publication metadata | Local-only snapshots; schema forbids pretending drafts published without server confirmation. No server integration inferred. |
| COMMUNITY media | `filesDir/community_media` | UUID `.img` references in local profile/drafts | Preserve EXIF; photos are private locally. 6 MiB/file, 40 MiB total; files separate from JSON. |
| AI local history | `dikora_ai/ai_snapshot_v1` | Version 1 conversations/preferences; source refs | Local-only engine/storage; user preferences control use of personal data. No remote AI implied. |
| App preferences | `dikora_local/dark_theme`, `welcome_complete` | Typed values | Small app settings. `journal_entries` is legacy input; `saved_places` MAP data. |
| Packaged knowledge | `app/src/main/assets/knowledge/catalog-v1.json` and image assets | APK-bundled static catalog/media | Reproducible from app package, not user-generated backup scope. |

The names above were read from current source constants and file path constructors; runtime contents, installed-device state and actual user records were not inspected.

## 3. Cross-module integration and export boundary

`DikoraExport` is a **single-record ZIP/SAF export**, not a full app backup. The inspected source builds record adapters for MAP place, GEAR kit, JOURNAL outing, KNOWLEDGE personal record, PLANNER plan and SAFETY plan; `DikoraApp` dispatch has those six modules. JOURNAL export captures outing/events, photos and gear snapshot; other relevant photo attachments are module-dependent. No full archive importer, restore coordinator, merge engine, deletion ledger or generation switch was found.

Current `PlaceVisitStore` is a more robust cross-store edge: pending edge is written against an exact Room `updatedAt`; effective reads match that marker and reconciliation/rollback APIs exist. This is a compensating protocol, not a transaction that covers Room + preferences + image files. Planner links and Weather links are IDs-only and validated structurally; dangling target IDs remain possible.

A single global maintenance gate cannot currently pause every writer because each feature exposes its own write APIs and stores. No cross-store snapshot freeze is implemented. Read-back confirmation after SharedPreferences `commit()` detects some uncertain outcomes but does not give cross-component atomicity.

## 4. Target reliability contract (not implemented)

1. Keep stable entity IDs and existing preference keys / JSON formats as read-compatible inputs. Version each new archive representation independently; never reinterpret unknown store schemas as empty.
2. Snapshot adapters must enumerate all selected user data and related binary media, validate IDs/relationships and capture one consistent revision. Settings/cache inclusion must be explicitly classified.
3. Full restore builds an isolated candidate generation, retains the active generation, validates DB/media/edges, then switches one durable active descriptor only after a tested health check. Never overwrite active data in place.
4. Merge is not safe until delete tombstones and conflict history exist for every mergeable store. Same-ID, changed payload and deleted-vs-live conflicts require deterministic, user-visible choices; current data wins absent an explicit selection. No last-write-wins by timestamp alone.
5. Cleanup is owner-aware and deferred. A media file may be deleted only after a complete cross-store owner inventory proves no live owner remains; uncertain or unreadable owners mean retain the file.
6. A Room schema change requires checked-in schema baseline generated from the real current schema, explicit migration and migration tests; no destructive fallback and no fabricated schema export.

## 5. Verified status

- **Written:** this factual architecture/inventory document and the Stage 26 design artifacts in this document set.
- **Implemented by this Stage 26 change:** no source behavior changed; no new backup/restore capability is claimed.
- **Compiled/tested/device-verified:** see `DIKORA_6_1_TEST_RESULTS.md` and `DIKORA_6_1_STAGE_26_REPORT.md`.
