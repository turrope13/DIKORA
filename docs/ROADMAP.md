# DIKORA — дорожная карта

Дорожная карта описывает направления, а не обещанные даты. Приоритеты и состав релиза утверждает владелец продукта. Не реализованные пункты не следует изображать в приложении как готовые функции.

## Этапы

### 0. Основа Android-проекта — завершён
- Kotlin, Jetpack Compose, Material 3, фирменная тема DIKORA.
- Гостевой вход, нижняя навигация, светлая/тёмная темы.
- Бесплатная сборка debug APK в GitHub Actions.

### 1. JOURNAL — базовая реализация завершена
- Локальные выезды на рыбалку и охоту, один открытый выезд, состояния активен/пауза/завершён.
- События, итоги, редактирование и подтверждаемое удаление.
- Room/SQLite, восстановление активной записи, фото в приватном каталоге приложения.
- Дальнейшая работа: проверить системный Photo Picker и фото на реальных устройствах; проверить UX подтверждения удаления; сохранять экспортированные Room schema в Git при каждом изменении схемы; расширить миграционные тесты.

### 2. Надёжность и доступность
- UI/instrumentation-тесты ключевых сценариев и разных размеров экрана.
- Проверки TalkBack, контрастности и доступности.
- Обработка нехватки места, некорректных/недоступных файлов фото и восстановления после завершения процесса.
- Отдельно решить политику экспорта, резервного копирования и защиты локальных данных.

### 3. MAP и сохранённые места
- Сначала определить модель координат, импорт/экспорт и ожидаемый офлайн-режим.
- Запрашивать геолокацию только после явного действия пользователя и отдельного продуктового согласования.
- Не подключать карту или геоданные от поставщика, пока не проверены лицензия, цена, доступность для РФ и требования к сети.

### 4. GEAR и PLANNER
- Каталог личного снаряжения и планирование выезда — после пользовательского исследования и уточнения модели связей с JOURNAL.
- Уведомления добавлять только при наличии реального сценария и прозрачных настроек.

### 5. KNOWLEDGE и SAFETY
- Локально доступные справочные материалы и практические сценарии безопасности.
- Проверка фактической точности и юридических/региональных ограничений до публикации.

### 6. WEATHER
- Определить, нужен ли прогноз при отсутствии обязательной сети.
- До подключения источника данных проверить условия использования, стоимость, географическое покрытие и приватность.

### 7. COMMUNITY и AI
- COMMUNITY: локальная основа не означает, что сетевое сообщество или публикации реализованы; серверные сценарии остаются отложенными.
- DIKORA AI 1.0: локальный детерминированный поиск/аналитика по явно разрешённым данным реализованы в `:app`; это не LLM и не облачный сервис. Архитектура, ограничения и отложенные функции описаны в [`DIKORA_AI_1_0.md`](DIKORA_AI_1_0.md).
- Внешняя модель, распознавание изображений и любые серверные AI-функции не реализованы и требуют отдельного решения владельца о данных, согласии, безопасности, стоимости и backend. Фиктивные заглушки запрещены.

### 8. Подготовка коммерческого релиза
- Политика конфиденциальности, локализация, поддерживаемые устройства и версия Android.
- Проверка лицензий зависимостей, угроз и восстановления/удаления данных.
- Отдельное решение о подписи release APK/AAB и канале распространения. Play Console, платежи и публикация не включены в текущую автоматизацию.

### DIKORA 3.0 — Stage 16.1: safe ecosystem integration (source implementation; runtime unverified)
- PLANNER details can explicitly link/open an existing SAFETY plan or open the existing SAFETY create form with minimal title/type/place prefill; a plan link is written only after the user saves the Safety plan.
- PLANNER details show existing category-relevant KNOWLEDGE catalog entries and preserve verification state; associations remain stable-ID-only in the isolated `PlannerTripLinksStore`.
- Contextual entry to local DIKORA AI uses existing permission gating and a user-reviewed question; no automatic submission or network model.
- HOME gains shortcuts based on real SAFETY navigation and saved GEAR kits. Planner details retain explicit JOURNAL launch and separate preparation marks from actual JOURNAL gear usage.
- No forecast provider, schema migration, data-format change, or verification-status upgrade is included. See [`DIKORA_3_0_STAGE_16_1_REPORT.md`](DIKORA_3_0_STAGE_16_1_REPORT.md) for limits and static-only verification.

### DIKORA 3.0 — Stage 17.0: unified UX pass (partial source implementation; runtime unverified)
- HOME now places a six-action grid near the top, offers direct profile access, and derives the active outing, nearest plan/preparation, ecosystem counts, active SAFETY plan, and weather panel from local repository results.
- HOME weather uses a saved observation or a real cached forecast with its age/source; when neither exists, it says that the provider is not connected. No sample weather is generated.
- MAP and GEAR support explicit Home shortcuts into their existing create forms. Opening either form is not a write; saving remains a user action. JOURNAL active-outing controls use larger shared touch targets.
- The shared clickable-card helper enforces the existing 48 dp minimum target. Existing light/dark palettes, four-item bottom navigation, module headers, and repository/storage contracts are retained.
- This is a targeted UX increment, not a claim that every screen has been runtime-accessibility audited. See [`DIKORA_3_0_STAGE_17_0_REPORT.md`](DIKORA_3_0_STAGE_17_0_REPORT.md).

### DIKORA 3.0 — Stage 18.0: FIELD MODE 1.0 (source implementation; runtime unverified)
- FIELD MODE is a trip workspace over existing repositories, not a new trip record or storage format. It can be opened from HOME, a PLANNER plan detail, a JOURNAL outing detail, or a MAP place's stable-ID visit history.
- It presents existing plan/checklist and sidecar GEAR preparation states, explicit PLANNER↔JOURNAL links, MAP place/visit history, explicitly linked SAFETY/KNOWLEDGE IDs, locally saved WEATHER observations and cached forecasts, plus JOURNAL events/photos and historical actual-gear snapshots.
- Preparation flags remain scoped to `(planId, gearItemId)`; JOURNAL actual gear remains a separate outing-ID snapshot. A plan is not converted into an outing automatically; beginning a planned trip routes through the existing user-confirmed PLANNER→JOURNAL flow.
- Exact coordinates are hidden until a user action; copy and external-map launch are explicit. No GPS tracking or network transfer is added. SAFETY contact numbers remain in SAFETY only.
- Availability limitations are shown per section. The screen does not invent tasks, safety-plan associations, weather, forecasts, or knowledge verification. Safety checklists remain the existing shared SAFETY checklists, not per-trip checklists.
- Scope and known gaps are detailed in [`DIKORA_3_0_STAGE_18_0_REPORT.md`](DIKORA_3_0_STAGE_18_0_REPORT.md).

### DIKORA 3.0 — Stage 19.0: GLOBAL SEARCH & DISCOVERY 1.0 (source implementation; runtime unverified)
- HOME now has a local query field, and the feature catalog has a direct search entry. The screen searches existing JOURNAL outings/events, MAP places, GEAR items/kits, PLANNER plans, active KNOWLEDGE articles, WEATHER observations, SAFETY plans, and local COMMUNITY profile/drafts.
- Search uses existing module repositories/stores, runs I/O off the UI thread, debounces changing queries, cancels stale screen jobs, reports per-source errors, and caps displayed matches at 40 per module. Search reads do not open photos or add an index/store/history.
- Filters are based on source fields: module, known favourites, 7-day recent items, 30-day/current-year periods, and categories/types present in matching results. Matching is literal (exact title, title prefix, then substring); no fuzzy claims.
- Results navigate by stable source IDs into existing modules; linked stable IDs can offer FIELD MODE. Coordinates and SAFETY contact fields are excluded/redacted in result text. No network search or AI submission is added.
- Limits, covered fields, return behavior, privacy handling, and source-only verification are in [`DIKORA_3_0_STAGE_19_0_REPORT.md`](DIKORA_3_0_STAGE_19_0_REPORT.md).

### DIKORA 3.0 — Stage 20.0: COMMUNITY 2.0 — LOCAL PUBLISHING STUDIO & PRIVACY (source implementation; runtime unverified)
- COMMUNITY now opens on a local workspace overview with real draft/prepared counts, latest saved changes, unfinished drafts, and local-profile field completeness. It keeps distinct sections for server-confirmed publications, drafts, locally prepared items, personal materials, profile, and theme categories; it invents no social activity.
- Existing draft editor fields, stable links, explicitly selected photos, preview, deletion confirmation, and local-only profile are retained. Changed editor fields are debounced into the existing draft repository and report an on-device save state; closing dirty changes asks whether to save or discard.
- A separate per-draft privacy review lists selected source links and photos, keeps MAP names/coordinates out of the preview by default, flags common coordinate/phone-like text patterns, requires manual acknowledgement, and states that EXIF is not stripped and checks may miss sensitive data. No actual publication action exists.
- Existing Global Search remains the sole search system; COMMUNITY results now expose actual type/status and saved photo/link-presence flags for filters. No network, new COMMUNITY persistence fields, schema migration, or Room change is added. Existing local photo limits remain in force.
- The storage contract, detailed limits, source-only checks, recovery hashes, and known unsupported PLANNER-link case are documented in [`DIKORA_3_0_STAGE_20_0_REPORT.md`](DIKORA_3_0_STAGE_20_0_REPORT.md).

## Правило изменения roadmap

Новая функция начинается с issue: проблема, пользовательский сценарий, критерии приёмки, offline/privacy и проверяемый результат. Этапы и приоритеты меняются только после решения владельца DIKORA.