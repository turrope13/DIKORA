# DIKORA 6.7 — Stage 32: Аудит источников и версионирование данных

Дата анализа: 2026-12-05 (UTC).
Статус: Завершён статический аудит исходного кода хранилищ DIKORA.

---

## 1. Сводная таблица источников данных

| Модуль | Тип хранилища | Способ чтения при экспорте | Способ изменения в приложении | Механизм версионирования / маркер изменений | Параллельная запись | Способ обнаружения изменений во время экспорта |
|---|---|---|---|---|---|---|
| **JOURNAL** (Outings, Events, Photos) | SQLite Room Database (`dikora_journal.db`) | `database.withTransaction { dao.getAll...() }` | Room DAO транзакции (`insert`, `update`, `delete`) с блокировкой БД SQLite | SQLite транзакция гарантирует снимок Room-таблиц; поле `updatedAt` у выездов | Возможна через фоновые корутины/UI | Сверка `updatedAt` и фиксация снимка до и после экспорта |
| **JOURNAL** (Sidecars: Gear, Favorites, Legacy) | SharedPreferences (`dikora_journal_gear`, `dikora_journal_preferences`, `dikora_local`) | `context.getSharedPreferences().all` | `SharedPreferences.Editor.putString().commit()/apply()` | Внутреннее поле `"version": 1` в JSON-объекте `outing_gear_v1` | Возможна из экрана снаряжения выезда | Хеш канонического представления содержимого SharedPreferences |
| **MAP** (Places, Viewport) | SharedPreferences (`dikora_local`, `dikora_map_viewport_v1`) | `getSharedPreferences().all["saved_places"]` | `PlaceRepository` через `LocalStore.updatePlaces()` с Kotlin Mutex | `PlaceEntry` содержит `createdAt`; глобального счётчика версий нет | Защищена `mutationMutex` в репозитории | Сравнение SHA-256 сериализованного JSON мест до и после сборки |
| **MAP** (Offline Maps) | Локальные файлы каталога `filesDir/offline-map-catalog/` и `.map` | Чтение свойств `catalog.properties` и файлов карт потоком | Скачивание/удаление через `OfflineMapManager` | Каталог содержит SHA-256 и размер каждой карты | Возможна при фоновой загрузке | Проверка размера и SHA-256 файла перед и во время записи |
| **GEAR** (Items, Kits, Maintenance, Favorites) | SharedPreferences (`dikora_gear`, `dikora_gear_maintenance`) | `getSharedPreferences().all["snapshot_v1"]`, `["events_v1"]` | `GearRepository` через `SharedPreferencesGearStorage.update()` с `mutationMutex` | `updatedAt` у предметов; `performedAt` у событий ТО | Защищена `mutationMutex` в репозитории | Сравнение канонического хеша JSON снимка |
| **PLANNER** (Plans, Favorites, Prep, Trip links) | SharedPreferences (`dikora_planner`, `dikora_planner_favorites`, `dikora_planner_gear_prep`, `dikora_planner_trip_links`) | Чтение списков `plans_v1`, `item_states_v1`, `trip_links_v1` | `PlannerRepository.mutatePlan()` с `Mutex` | `updatedAt` у планов; `schemaVersion=1` у trip links | Защищена `mutex` в репозитории | Сверка дайджеста SharedPreferences до и после сборки плана |
| **KNOWLEDGE** (Personal, Collections, Search, Catalog, Reader) | SharedPreferences (`dikora_knowledge_*`) | Чтение ключей `personal_v1`, `collections_v1`, `queries_v1`, `catalog_v1`, `reader_text_scale_percent` | Репозитории знаний через `synchronized` и атомарные записи | `catalog.revision`, `updatedAt` у коллекций; шкала чтения фиксирована Int | Возможна при чтении статей пользователем | Сравнение канонических хешей пяти пространств имён |
| **WEATHER** (Locations, Observations, Forecasts) | SharedPreferences (`dikora_weather`) | Чтение структуры `weather_v1` | `WeatherRepository` с `update()` | `schemaVersion=1`, `updatedAt` у наблюдений, `fetchedAt` у прогнозов | Возможна при автообновлении погоды | Хеширование содержимого SharedPreferences `weather_v1` |
| **SAFETY** (Plans, Contacts, Checklists) | SharedPreferences (`dikora_safety`) | Чтение объекта `safety_v1` | `SafetyRepository.mutate()` с `update()` | `updatedAt` у планов безопасности | Возможна из экрана безопасности | Хеширование JSON-строки `safety_v1` |
| **COMMUNITY** (Profile, Drafts, Settings) | SharedPreferences (`dikora_community`) | Чтение `community_v1` | `CommunityRepository` с `storage.update()` | `updatedAt` у черновиков | Возможна при редактировании черновика | Хеширование JSON-строки `community_v1` |
| **INTELLIGENCE** (Conversations, Messages, Prefs) | SharedPreferences (`dikora_ai`) | Чтение `ai_snapshot_v1` | `SharedPreferencesAiStorage` | `schemaVersion=1`, `updatedAt` у диалогов | Возможна при ответе локального ассистента | Сравнение хеша снимка диалогов до и после подготовки |
| **ФОТОГРАФИИ** (Все модули) | Файлы на накопителе (`filesDir/**`) | Потоковое чтение `FileInputStream` | Создание и удаление через соответствующие Store/Repository (`delete`) | Размер файла, дата изменения файловой системы (`lastModified`) | Удаление при редактировании записи | Потоковый расчёт SHA-256 + сверка размера до и после чтения |

---

## 2. Ключевые выводы аудита

1. **Отсутствие монолитного маркера версий:** в SharedPreferences нет глобального монотонного счетчика поколений (Generation ID) для всего приложения. Каждое пространство имён версионируется изолированно.
2. **Иллюзия размера:** изменение данных (например, смена имени места с «Озеро 1» на «Озеро 2» или перестановка флага `isFavorite`) сохраняет длину JSON неизменной. Проверка `length()` недостаточна для детекции изменений.
3. **Безопасное решение:** фиксация отпечатков (SHA-256 канонического строкового представления SharedPreferences и потоковый хеш файлов) до и после сборки снимка.
