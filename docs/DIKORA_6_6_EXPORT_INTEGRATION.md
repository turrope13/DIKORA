# DIKORA 6.6 — Stage 31: Экспортная интеграция компонентов

Дата аудита: 2026-12-05 (UTC).
Статус ветки: `arena/2eba2d1b-dikora`.
Анализ выполнен строго на основе статического исследования исходных текстов без запуска компилятора, тестов или сборки.

---

## 1. Сквозной путь данных экспорта

Экспорт данных DIKORA представляет собой согласованный 8-этапный конвейер:
```
[Реальные хранилища (Room + SharedPreferences + Files)]
               │
               ▼
[BackupArchiveManager.prepare()] ──> валидация читаемости + проверка стабильности
               │
               ▼
[Snapshot-адаптеры (PortableModuleAdapters)] ──> нормализация в PortableRecord
               │
               ▼
[Relationship Validator] ──> проверка целостности рёбер без silent drop
               │
               ▼
[Media Pipeline] ──> связывание с владельцем, валидация сигнатуры и SHA-256
               │
               ▼
[Manifest v2 Generator] ──> строгая сверка счётчиков и ограничений
               │
               ▼
[Streaming ZIP Writer] ──> потоковая запись в OutputStream без буферизации в heap
               │
               ▼
[Storage Access Framework (SAF)] ──> сохранение в выбранный URI
               │
               ▼
[Backup Center UI] ──> отображение честного статуса (PARTIAL), размера и предупреждений
```

---

## 2. Модульный аудит интеграции (9 модулей)

Ниже представлена детальная трассировка каждого из девяти модулей DIKORA от физического источника до включения в архив.

### 1. JOURNAL
- **Класс создания снимка:** `BackupArchiveManager.prepare()` (блок выгрузки Room и sidecars).
- **Реальное хранилище:**
  - База данных Room `dikora_journal.db` (таблицы `journal_outings`, `journal_events`, `journal_photos`).
  - SharedPreferences `dikora_journal_gear` (ключ `outing_gear_v1`).
  - SharedPreferences `dikora_journal_preferences` (ключ `favorite_outing_ids_v1`).
  - SharedPreferences `dikora_local` (ключ `journal_entries` — устаревшие записи).
- **Вызов адаптера:** `PortableModuleAdapters.forModule("JOURNAL")` -> `JournalPortableAdapter.export()`.
- **Попадание в архив:** `data/journal.json`, в манифест как сущности `JOURNAL_OUTING`, `JOURNAL_EVENT`, `JOURNAL_PHOTO`, `JOURNAL_GEAR_SELECTION`, `JOURNAL_FAVORITE`. Фотографии попадают в `media/photos/journal/{outingId}/{photoId}.{ext}`.
- **Риски потери ошибок:** Проверяется `events.all { it.outingId in liveOutingIds }` и соответствие `eventId`. Отсутствующее фото выбрасывает исключение и останавливает экспорт.
- **Согласованность счётчиков:** Счётчик исходных записей суммирует выезды, события, фото, записи снаряжения, избранное и legacy. В манифесте v2 `stableIds` и `portableRecordCount` точно соответствуют выгруженным записям.

### 2. MAP
- **Класс создания снимка:** `BackupArchiveManager.prepare()`.
- **Реальное хранилище:**
  - SharedPreferences `dikora_local` (ключ `saved_places`).
  - SharedPreferences `dikora_map_viewport_v1` (настройки области карты).
  - Каталог `filesDir/offline-map-catalog/` и бинарные файлы карт `.map`.
- **Вызов адаптера:** `MapPortableAdapter.export()`.
- **Попадание в архив:** `data/map.json`, сущности `MAP_PLACE` и `MAP_OFFLINE_MAP`. Фото мест — в `media/photos/map/{placeId}/...`. Бинарные карты — в `media/offline-maps/{id}.map`.
- **Риски потери ошибок:** Невалидные координаты и небезопасные имена файлов вызывают отказ. Офлайн-карты проверяются по SHA-256 и размеру.
- **Согласованность счётчиков:** Количество мест + количество зарегистрированных офлайн-карт.

### 3. GEAR
- **Класс создания снимка:** `BackupArchiveManager.prepare()`.
- **Реальное хранилище:**
  - SharedPreferences `dikora_gear` (ключи `snapshot_v1`, `favorite_item_ids_v1`).
  - SharedPreferences `dikora_gear_maintenance` (ключ `events_v1`).
  - Файловый каталог `filesDir/gear_photos/`.
- **Вызов адаптера:** `GearPortableAdapter.export()`.
- **Попадание в архив:** `data/gear.json`, сущности `GEAR_ITEM`, `GEAR_KIT`, `GEAR_MAINTENANCE_EVENT`, `GEAR_FAVORITE`. Фото предметов — в `media/photos/gear/{itemId}/...`.
- **Риски потери ошибок:** Проверяется уникальность ID предметов; осиротевшие фото отслеживаются через `warnAboutUnreferencedMedia`.
- **Согласованность счётчиков:** Число предметов + комплектов + событий ТО + избранное.

### 4. PLANNER
- **Класс создания снимка:** `BackupArchiveManager.prepare()`.
- **Реальное хранилище:**
  - SharedPreferences `dikora_planner` (ключ `plans_v1`).
  - SharedPreferences `dikora_planner_favorites` (ключ `favorite_plan_ids_v1`).
  - SharedPreferences `dikora_planner_gear_prep` (ключ `item_states_v1`).
  - SharedPreferences `dikora_planner_trip_links` (ключ `trip_links_v1`).
- **Вызов адаптера:** `PlannerPortableAdapter.export()`.
- **Попадание в архив:** `data/planner.json`, сущности `PLANNER_PLAN`, `PLANNER_CHECKLIST_ITEM`, `PLANNER_FAVORITE`, `PLANNER_GEAR_PREPARATION`. Связи с выездами и местами попадают в манифест связей.
- **Риски потери ошибок:** Пункты чек-листа нормализуются с составным ID `(planId:itemId)`. При отсутствии ID запись не отбрасывается молча, а заносится в `limitations`.
- **Согласованность счётчиков:** Число планов + все вложенные пункты чек-листов + избранное + строки подготовки.

### 5. KNOWLEDGE
- **Класс создания снимка:** `BackupArchiveManager.prepare()`.
- **Реальное хранилище:**
  - SharedPreferences `dikora_knowledge_personal` (`personal_v1`).
  - SharedPreferences `dikora_knowledge_collections` (`collections_v1`).
  - SharedPreferences `dikora_knowledge_search` (`queries_v1`).
  - SharedPreferences `dikora_knowledge_catalog` (`catalog_v1` — локальный кэш).
  - SharedPreferences `dikora_knowledge_preferences` (`reader_text_scale_percent`).
- **Вызов адаптера:** `KnowledgePortableAdapter.export()`.
- **Попадание в архив:** `data/knowledge.json`, сущности `KNOWLEDGE_PERSONAL`, `KNOWLEDGE_COLLECTION`, `KNOWLEDGE_CATALOG`, `KNOWLEDGE_ARTICLE`, `KNOWLEDGE_SEARCH_HISTORY`, `KNOWLEDGE_PREFERENCES`.
- **Риски потери ошибок:** Системные ассеты не упаковываются в архив (остаются ссылками). Поисковые запросы сохраняются массивом без потери порядка.
- **Согласованность счётчиков:** Персональные записи + коллекции + поисковый датасет + статьи локального кэша + заголовок каталога + настройки ридера.

### 6. WEATHER
- **Класс создания снимка:** `BackupArchiveManager.prepare()`.
- **Реальное хранилище:**
  - SharedPreferences `dikora_weather` (`weather_v1`).
  - Каталог `filesDir/weather/photos/`.
- **Вызов адаптера:** `WeatherPortableAdapter.export()`.
- **Попадание в архив:** `data/weather.json`, сущности `WEATHER_LOCATION`, `WEATHER_FORECAST`, `WEATHER_OBSERVATION`. Фото наблюдений — в `media/photos/weather/{observationId}/...`.
- **Риски потери ошибок:** Наблюдения связываются с местами (`mapPlaceId`) и выездами (`outingId`). Любое повреждённое фото прерывает экспорт.
- **Согласованность счётчиков:** Локации + фактические наблюдения + сохранённые прогнозы.

### 7. SAFETY
- **Класс создания снимка:** `BackupArchiveManager.prepare()`.
- **Реальное хранилище:**
  - SharedPreferences `dikora_safety` (`safety_v1`).
- **Вызов адаптера:** `SafetyPortableAdapter.export()`.
- **Попадание в архив:** `data/safety.json`, сущности `SAFETY_PLAN`, `SAFETY_CONTACT`, `SAFETY_CHECKLIST_GROUP`, `SAFETY_CHECKLIST_ITEM`.
- **Риски потери ошибок:** Системные будильники ОС и напоминания не экспортируются, о чём формируется запись в `limitations`.
- **Согласованность счётчиков:** Планы + контакты + группы чек-листов + пункты чек-листов.

### 8. COMMUNITY
- **Класс создания снимка:** `BackupArchiveManager.prepare()`.
- **Реальное хранилище:**
  - SharedPreferences `dikora_community` (`community_v1`).
  - Каталог `filesDir/community_media/`.
- **Вызов адаптера:** `CommunityPortableAdapter.export()`.
- **Попадание в архив:** `data/community.json`, сущности `COMMUNITY_PROFILE`, `COMMUNITY_DRAFT`, `COMMUNITY_SETTINGS`. Аватар и фото черновиков — в `media/photos/community/{id}/...`.
- **Риски потери ошибок:** Локальные имена файлов вычищаются из переносимого DTO; фото привязываются по стабильным ID черновика и позиции.
- **Согласованность счётчиков:** Черновики + профиль (если есть) + настройки (если есть).

### 9. INTELLIGENCE
- **Класс создания снимка:** `BackupArchiveManager.prepare()`.
- **Реальное хранилище:**
  - SharedPreferences `dikora_ai` (`ai_snapshot_v1`).
- **Вызов адаптера:** `IntelligencePortableAdapter.export()`.
- **Попадание в архив:** `data/intelligence.json`, сущности `INTELLIGENCE_CONVERSATION`, `INTELLIGENCE_MESSAGE`, `INTELLIGENCE_PREFERENCES`.
- **Риски потери ошибок:** Ссылки на источники в сообщениях сохраняют исходный модуль и ID; тип целевой сущности помечается `UNRESOLVED_ENTITY_TYPE` без домысливания.
- **Согласованность счётчиков:** Диалоги + все вложенные сообщения + настройки.

---

## 3. Итог проверки интеграции

Все 9 модулей полностью интегрированы в экспортный конвейер. Ни один адаптер не оставлен изолированным или невызываемым. Данные последовательно собираются, нормализуются в переносимый контракт, валидируются на уровне связей и упаковываются в потоковый ZIP с манифестом v2.
