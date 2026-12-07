# Архитектура DIKORA: план расширения

## Текущая основа

Сейчас приложение — один Android-модуль `:app`, разбитый по слоям `data`, `data/journal`, `ui/screens` и `ui/theme`. `DikoraApp` владеет корневой навигацией и состоянием темы. JOURNAL работает через `JournalRepository` и Room/SQLite (`JournalDatabase`, schema version 1); UI не вызывает DAO напрямую. Room schema export включён через KSP, destructive migration fallback не настроен. При следующем изменении схемы нужно повысить версию БД, добавить и проверить explicit `Migration`, сохранить новый JSON schema export в `app/schemas`.

На первом открытии новой базы записи старого журнала из `SharedPreferences` импортируются как завершённые выезды и не удаляются из исходных preferences. Настройки темы и раздел мест пока используют `LocalStore`. Фото события копируются в закрытый каталог приложения; Room хранит их имя и связь с выездом/событием. Сетевых запросов и разрешения INTERNET нет.

WorkManager для этого этапа не нужен: фоновая работа отсутствует. Сложные модули и облачная синхронизация не имитируются.

### DIKORA 3.0 Stage 16.1: explicit module associations

The in-app root navigation may coordinate real module repositories, while module records stay owned by their existing repositories. PLANNER ↔ SAFETY and PLANNER ↔ KNOWLEDGE associations are explicit, stable-ID-only records in the separate `PlannerTripLinksStore` (`dikora_planner_trip_links`, key `trip_links_v1`). That store does not copy linked fields or mutate the target module. A failed/corrupt association read remains an error; UI does not turn it into an empty successful read or overwrite it. SAFETY creation from Planner is a user-confirmed existing Safety form flow, followed by a link write only after a successful save. Knowledge display reads existing catalog entries and personal saved/favorite flags, but does not elevate catalog verification state.

Contextual local AI entry passes a module and optional stable record ID into the existing privacy-gated AI gateway. It pre-fills a question only; the user still sends it. No network model or new service is introduced. HOME shortcuts derive from currently loaded GEAR kits and existing screen navigation. The full scope and unverified behavior are recorded in [`DIKORA_3_0_STAGE_16_1_REPORT.md`](DIKORA_3_0_STAGE_16_1_REPORT.md).

### DIKORA 3.0 Stage 17.0: dashboard and shared interaction affordances

The HOME screen composes read-only snapshots from existing JOURNAL, MAP, GEAR, PLANNER, SAFETY, KNOWLEDGE, and WEATHER repositories. It does not introduce another persistence layer. Active outings, plan/preparation status, counts, active Safety plan/deadline, saved observations, and stored forecasts are derived only from successful repository results; failures remain distinguishable from zero records. Forecast fetching remains governed by the existing configured provider.

Home quick actions route into the existing JOURNAL, PLANNER, MAP, GEAR, WEATHER, and AI flows. MAP/GEAR use transient request state to open their existing create dialogs after successful loads; no records are written until the user saves. The four-tab bottom navigation remains in `DikoraApp`, and module overlays continue to use the shared `DikoraModuleHeader`. `DikoraClickableCard` now applies the existing `DikoraTokens.touchTarget` minimum. No Room, SharedPreferences, ID, export, or theme format changes are part of this UX increment. Scope and limitations: [`DIKORA_3_0_STAGE_17_0_REPORT.md`](DIKORA_3_0_STAGE_17_0_REPORT.md).

### DIKORA 3.0 Stage 18.0: FIELD MODE composition

`FieldModeScreen` is a read-first composition over the existing repositories/stores and JOURNAL flow; it introduces no `Trip` entity or duplicated records. Entry context uses existing stable IDs, and each source retains its own load result so an unavailable repository is not represented as an empty successful source. `PlannerWorkspace.kt` was audited: it contains preparation/progress and filtering helpers rather than a reusable Composable workspace. FIELD MODE reuses the existing preparation progress helper (guarding the no-work case so it is not displayed as 100%) and the existing PLANNER, JOURNAL, MAP, GEAR, SAFETY, KNOWLEDGE, and WEATHER contracts.

Existing association boundaries are preserved:

- PLANNER ↔ JOURNAL: `PlannerPlan.linkedOutingIds` stores JOURNAL IDs and allows multiple factual outings per plan. The plan remains separate and is not deleted or converted when a JOURNAL outing changes.
- PLANNER ↔ SAFETY/KNOWLEDGE: only explicit stable-ID edges in `PlannerTripLinksStore` are used; the screen does not match by title or copy target records.
- PLANNER preparation ↔ GEAR: `PlannerGearPreparationStore` remains keyed by `(planId, gearItemId)`. It does not change GEAR inventory state. JOURNAL actual-use gear continues to come from the separate historical snapshot keyed by `outingId`.
- MAP ↔ JOURNAL: `PlaceVisitStore` resolves existing place/outing IDs and its pending `updatedAt` marker; ambiguous or failed links are not guessed. Free-text JOURNAL place values are not treated as a saved MAP place.
- WEATHER: observations are linked only by existing `outingId`/`mapPlaceId`; a cached forecast is associated through the existing WEATHER location's `mapPlaceId`. FIELD MODE does not fetch a forecast or convert observations into forecasts.
- SAFETY: the phone number is not read into the workspace. The existing global SAFETY checklists are identified as global, not represented as per-trip state. No new SafetyPlan is created.
- KNOWLEDGE: existing active entries are surfaced by trip-direction category and explicit plan article links; source status, seasonal/regional notes, favorite/offline flags remain unchanged. No verification status is upgraded.

Coordinate values are revealed only following an explicit user action; copy and `geo:` external-map launch are separate user actions. Shell navigation remains the four existing tabs. Opening a module from FIELD MODE hides the workspace temporarily and restores it on the existing return path; return contexts for entry from PLANNER, JOURNAL, and MAP are kept by the app root. Full scope and unverified behavior: [`DIKORA_3_0_STAGE_18_0_REPORT.md`](DIKORA_3_0_STAGE_18_0_REPORT.md).

### DIKORA 3.0 Stage 19.0: GLOBAL SEARCH composition

`GlobalSearchCoordinator` is a read-only fan-out over existing local repositories/stores, not a duplicate repository or persistent index. It reads source metadata on `Dispatchers.IO`, builds/filter/ranks results off the UI thread, isolates source failures, and caches module snapshots only in memory while the search flow is open. A changed query cancels the prior Compose job; debounce prevents repeated reads while typing. Explicit retry refreshes all source snapshots; closing Search invalidates the in-memory snapshot. Result lists are capped at 40 per module (up to 320 total); users are told when a module was capped. Photos and photo bytes are never loaded. Current DAO/list APIs still materialize existing JOURNAL metadata rows before result limiting, so extremely large local histories may need a future paged/query-specific API.

Searchable source fields and routes are deliberately constrained:

- JOURNAL outing title/kind/note/final comment/text place and stable-ID-linked MAP name; event title/type/comment/species/lure/tackle/animal/place fields. An event hit opens its owning JOURNAL outing by outing ID; no event/photo media is loaded.
- MAP name/description/category/favourite and stored coordinate text for matching only. Exact coordinate values are never shown in result titles/snippets.
- GEAR item title/brand/model/category/description and kit name/member names. Costs and photos are omitted. A unique stable plan/kit relationship may offer FIELD MODE.
- PLANNER title/type/status/goals/notes and only a saved MAP name resolved through a unique `placeId`; date uses the saved planned start. Existing plan details are opened by ID.
- KNOWLEDGE active, non-archived/non-withdrawn article title/summary/body/category/source/region/season/source status and personal note when readable. `NEEDS_VERIFICATION` and other source statuses are preserved. Initial search navigation does not update last-viewed metadata.
- WEATHER user observations only: location name, comment, stored date, actual observation kind, and currently resolvable outing/place names. No forecasts are represented as observations and no provider is called.
- SAFETY title/type/place/notes/status/date only; `trustedContact` and `participants` are neither indexed nor rendered. Phone-like text and coordinate pairs are redacted in display/search metadata.
- COMMUNITY locally stored non-published drafts and a non-default local profile only. Text/title/tags/type/region are searched; photos, server IDs, server activity, and synthetic empty guest profiles are excluded.

Matching is case-folded literal substring: exact title, title prefix, then any indexed field; ties use newest saved relevant date then title. There is no fuzzy matching. Filters use real module, saved favourite, timestamp, and available category/type values. Recent means seven days; period presets are 30 days and current year. No query history is written: the existing KNOWLEDGE-only history format is not reused, avoiding sensitive global queries and coordinates in persistent history.

Navigation uses the existing stable-ID entry points. JOURNAL and MAP tab-detail results return to global Search on Back; overlay modules sit above the still-open Search route, and linked records may offer an explicit FIELD MODE action. Deleted/missing IDs are surfaced by the owning module and never substituted. Query text is held only in app UI state; no server, INTERNET permission, search AI call, Room schema/version change, SharedPreferences key/format change, ID change, or automatic record write is added. Existing `KnowledgeRepository.load()` retains its normal bundled-catalog synchronization behavior. See [`DIKORA_3_0_STAGE_19_0_REPORT.md`](DIKORA_3_0_STAGE_19_0_REPORT.md) for source-only verification and limitations.

### DIKORA 3.0 Stage 20.0: COMMUNITY local publishing studio

COMMUNITY reuses `CommunityRepository` and the isolated `SharedPreferencesCommunityStorage` snapshot (`dikora_community` / `community_v1`, schema version 1), plus `CommunityPhotoStore` in private app files. The snapshot format, status enums, stable IDs, photo naming, limits, and the JOURNAL/MAP/GEAR/KNOWLEDGE/WEATHER link fields remain unchanged. No `plannerPlanId` exists in `CommunityDraft`; PLANNER cannot be safely persisted as a new direct link without changing that storage contract. Existing linked outing IDs are preserved when present; new JOURNAL picker selections are limited to outings whose stored status is COMPLETED, while pre-existing active/paused links remain visible and removable. The `CommunityReference.canSelect` flag is transient UI eligibility only. Selection is by stable ID, never title matching.

The screen is an overview/workspace over real local data, not a feed. Its publication section only includes rows already marked PUBLISHED with a nonblank server post ID; no local UI operation creates that state. “Prepared” is still local-only. The editor retains seven existing content types and local profile/avatar support. Text/link edits are debounced through the existing repository `saveDraft` method; this writes the same stable draft ID and repository validation remains authoritative. Dirty editor state offers explicit save/discard. Since `saveDraft` resets READY state and privacy confirmations to DRAFT when content changes, editing a prepared record requires review again. Auto-save can only recover after a successful existing-store write; abrupt process death before the debounce or storage errors remain possible loss windows for uncommitted edits.

A dedicated overview derives counts/latest timestamps/incomplete fields/profile completeness from the loaded snapshot. Draft workspace filters use real type/status/update time and saved photo/link IDs. The existing Global Search is extended with status/type and COMMUNITY-only saved-photo/saved-link filters; it reads no image bytes. Personal materials are the existing profile image and draft content/photos, not a new store.

Before local preparation, a separate privacy review displays exact selected link labels and every selected COMMUNITY photo, explains that non-MAP source links show only titles in preview and do not copy originals, hides MAP place name/coordinates in the preview unless a user-entered general region is selected, requires manual text/link review and photo consent, and asks explicit acknowledgement for detected coordinates. Common phone-like strings in draft text and visible linked labels block preparation until removed; this is a heuristic and does not inspect image pixels/EXIF or catch every address/contact/coordinate form. Selected photographs are copied only after explicit picker selection into the existing private COMMUNITY media directory; EXIF is retained. Existing size limits are 6 MiB per image, 40 MiB total, five per draft. On a failed avatar save, the newly selected file is retained rather than deleted; it may remain unreferenced and continue to consume the local media quota.

No server, accounts, publication endpoints, new storage keys/formats, database schema changes, or social counters are introduced. COMMUNITY source errors remain visible; unavailable references retain their stable IDs and are not replaced with similar records. For exact scope and source-only caveats, see [`DIKORA_3_0_STAGE_20_0_REPORT.md`](DIKORA_3_0_STAGE_20_0_REPORT.md).

## Целевые продуктовые области

Предлагаемые независимые модули, когда появится реальная функциональность:

- `feature:journal` — дневник выездов.
- `feature:map` — карты и координаты (с отдельным проектированием офлайн-режима).
- `feature:gear` — снаряжение.
- `feature:planner` — планировщик.
- `feature:knowledge` — справочные материалы.
- `feature:weather` — погода (требует отдельного решения о данных и сети).
- `feature:safety` — безопасность.
- `feature:community` — сообщество (требует backend и приватности).
- `feature:ai` — реализованный в текущем `:app` локальный DIKORA AI 1.0: детерминированные правила/поиск и read-only контекст репозиториев; это не языковая модель. Внешние AI/API не подключены. Архитектура и ограничения: [`DIKORA_AI_1_0.md`](DIKORA_AI_1_0.md).
- `feature:backup` — резервное копирование (в интерфейсе обозначено «Скоро»).

Также можно выделить `core:designsystem`, `core:model`, `core:data` и `core:database`. Эти модули намеренно не созданы до появления соответствующих контрактов и реальных сценариев: пустые фиктивные экраны и заглушки бизнес-логики не добавляются.
