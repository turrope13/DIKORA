# DIKORA 6.6 — Stage 31: Итоговый отчёт по интеграции экспорта и согласованности данных

Дата отчёта: 2026-12-05 (UTC).
Рабочая ветка: `arena/2eba2d1b-dikora`.
Основание: завершение Stage 31 проекта DIKORA.
Все результаты получены исключительно статическим анализом и редактированием исходных текстов; компиляция, тесты и git-операции не выполнялись.

---

## 1. Какие реальные адаптеры подключены к экспорту

В экспортный конвейер через `PortableModuleAdapters` подключены все 9 адаптеров:
1. `JournalPortableAdapter`: таблицы Room (`JOURNAL_OUTING`, `JOURNAL_EVENT`, `JOURNAL_PHOTO`), sidecars снаряжения и избранного.
2. `MapPortableAdapter`: сохранённые места (`MAP_PLACE`) с координатами и бинарные офлайн-карты (`MAP_OFFLINE_MAP`).
3. `GearPortableAdapter`: предметы снаряжения (`GEAR_ITEM`), комплекты (`GEAR_KIT`), события обслуживания (`GEAR_MAINTENANCE_EVENT`) и избранное.
4. `PlannerPortableAdapter`: экспедиционные планы (`PLANNER_PLAN`), пункты чек-листов, состояние подготовки снаряжения и связи с выездами.
5. `KnowledgePortableAdapter`: локальный кэш каталога (`KNOWLEDGE_CATALOG`, `KNOWLEDGE_ARTICLE`), закладки, коллекции, поисковый датасет и настройки ридера.
6. `WeatherPortableAdapter`: сохранённые локации (`WEATHER_LOCATION`), наблюдения с фото (`WEATHER_OBSERVATION`) и кэш прогнозов.
7. `SafetyPortableAdapter`: планы безопасности (`SAFETY_PLAN`), доверенные контакты и чек-листы безопасности.
8. `CommunityPortableAdapter`: локальный профиль (`COMMUNITY_PROFILE`), черновики (`COMMUNITY_DRAFT`) со связями и настройки.
9. `IntelligencePortableAdapter`: диалоги ассистента (`INTELLIGENCE_CONVERSATION`), сообщения с источниками (`INTELLIGENCE_MESSAGE`) и настройки.

Все адаптеры вызываются в `PortableDataContractBuilder.build()` при подготовке и упаковке архива; неиспользуемых адаптеров нет.

---

## 2. Какие хранилища действительно прочитаны

- **Room SQLite (`dikora_journal.db`):** таблицы `journal_outings`, `journal_events`, `journal_photos` читаются в единой транзакции `database.withTransaction`. Физическое наличие файла БД проверяется заранее во избежание ложной инициализации.
- **SharedPreferences:**
  - `dikora_local`: `saved_places`, `journal_entries`, `dark_theme`, `welcome_complete`.
  - `dikora_map_viewport_v1`: параметры области карты.
  - `dikora_journal_gear`: `outing_gear_v1`.
  - `dikora_journal_preferences`: `favorite_outing_ids_v1`.
  - `dikora_gear`: `snapshot_v1`, `favorite_item_ids_v1`.
  - `dikora_gear_maintenance`: `events_v1`.
  - `dikora_planner`: `plans_v1`.
  - `dikora_planner_favorites`: `favorite_plan_ids_v1`.
  - `dikora_planner_gear_prep`: `item_states_v1`.
  - `dikora_planner_trip_links`: `trip_links_v1`.
  - `dikora_knowledge_personal`: `personal_v1`.
  - `dikora_knowledge_collections`: `collections_v1`.
  - `dikora_knowledge_search`: `queries_v1`.
  - `dikora_knowledge_catalog`: `catalog_v1`.
  - `dikora_knowledge_preferences`: `reader_text_scale_percent`.
  - `dikora_weather`: `weather_v1`.
  - `dikora_safety`: `safety_v1`.
  - `dikora_community`: `community_v1`.
  - `dikora_ai`: `ai_snapshot_v1`.
- **Файловая система (`context.filesDir`):**
  - `journal_photos/`
  - `places/photos/`
  - `gear_photos/`
  - `weather/photos/`
  - `community_media/`
  - `offline-map-catalog/`

---

## 3. Какие модули полностью экспортируются в рамках объявленного переносимого объёма

Все 9 модулей экспортируют 100% данных, входящих в их **переносимый объём (Portable Scope)**:
- Личные пользовательские записи, даты, точные координаты, статусы, избранное, заметки и связи между объектами выгружаются без потерь.
- Исключения из переносимого объёма (системные ассеты, будильники ОС, серверные посты, неподтверждённый сетевой кэш) строго специфицированы и зафиксированы в `restoreLimitations`.

---

## 4. Какие модули остаются PARTIAL или UNSUPPORTED и почему

Все 9 модулей имеют статус **PARTIAL**. Ни один модуль **не имеет статуса COMPLETE**:
- **Причина:** Хранилища Room, SharedPreferences и файловая система считываются последовательно без единой глобальной межхранилищной транзакции (`independent-store-best-effort`).
- **Специфические причины:**
  - `JOURNAL`: sidecars снаряжения и предпочтений читаются вне транзакции Room.
  - `MAP`: настройки области карты сохраняются только как сырой payload; парсер формата Mapsforge не вызывается.
  - `GEAR`: предметы и ТО хранятся в разных XML.
  - `PLANNER`: планы, чек-листы и сбор вещей читаются из трёх независимых файлов.
  - `KNOWLEDGE`: системные ассеты статей не упаковываются как пользовательские медиа.
  - `WEATHER`: прогнозы представляют собой сторонний кэш без гарантии свежести.
  - `SAFETY`: будильники ОС не экспортируются; контакты содержат PII.
  - `COMMUNITY`: серверные публикации отсутствуют в локальном контракте.
  - `INTELLIGENCE`: источник диалогов не содержит тип целевой сущности (`UNRESOLVED_ENTITY_TYPE`).

Статус `UNSUPPORTED` выставляется модулю только в том случае, если его снимок физически отсутствует в данных.

---

## 5. Как обнаруживаются изменения данных во время экспорта

1. Перед экспортом метод `validateReadableStores()` проверяет синтаксическую читаемость всех 18+ пространств имён.
2. В процессе сбора плана фиксируются `expectedBytes` и контрольные суммы для каждого файла.
3. Во время потоковой записи в `ZipOutputStream` ведётся непрерывный подсчёт записанных байтов:
   `require(copied == source.expectedBytes) { "Backup source changed during export: ${source.path}" }`
4. Если фоновый поток или пользователь изменил файл во время архивации, процесс немедленно прерывается с ошибкой `IOException`, не допуская создания несогласованного архива.

---

## 6. Как проверяются фотографии и связи

- **Медиафайлы:**
  - Проверяется физическое наличие файла (`isFile && canRead()`).
  - Проверяется заголовок (первые 16 байт) на совпадение сигнатур JPEG, PNG, WebP, GIF, BMP, TIFF, HEIF.
  - Проверяется обязательная привязка к существующему владельцу (`ownerRecordId`).
  - Рассчитывается потоковый SHA-256.
  - При отсутствии или повреждении файла экспорт останавливается ошибкой; тихий пропуск («silent drop») запрещён.
- **Связи (Relationships):**
  - Проверяются обязательные и необязательные рёбра, запрещаются циклические зависимости (`cycleForbidden`).
  - Ссылки на внешние справочные материалы (KNOWLEDGE) маркируются `EXTERNAL_UNVERIFIED` и не вызывают ложного отказа валидации.
  - Осиротевшие ссылки сохраняются в диагностическом манифесте со статусом `TARGET_MISSING`/`SOURCE_MISSING`.

---

## 7. Как согласуются счётчики manifest

Манифест v2 (`manifest.json`) гарантирует строгое математическое соответствие:
- `modules[*].recordCount` = числу записей в `data/*.json`.
- `modules[*].portableRecordCount` = числу `PortableRecord` для каждого модуля.
- `modules[*].stableIds.length` = `portableRecordCount`.
- Корневой `portableRecordCount` = суммарному количеству записей в `portable-data.json`.
- `relationshipCount` = количеству записей в манифесте связей.
При малейшем расхождении валидатор объявляет архив `INVALID`.

---

## 8. Какие тесты добавлены, но не запускались

В тестовые классы добавлены новые интеграционные сценарии:
- `app/src/test/java/ru/dikora/app/data/backup/PortableDataContractTest.kt`:
  - `allNineRequiredModulesHaveActiveSnapshotAdapters`
  - `snapshotDetectsExternalUnverifiedKnowledgeLinksWithoutValidationFailure`
  - `missingRequiredRelationBlocksCompleteStatus`
- `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt`:
  - `rejectsArchiveWithDiscrepantManifestCounts`
  - `rejectsArchiveWhenMediaChecksumDiffersFromManifest`
  - `safFailureLeavesStateConsistentWithoutFalseSuccess`

*(Ни один тест не вызывался на исполнение в соответствии с правилами этапа).*

---

## 9. Какие файлы изменены и SHA-256 Recovery Snapshots

Перед началом изменений файлы были сохранены в `recovery/stage-31-pre-edit/snapshot-001/` с контрольными суммами в `sha256.txt`:
```text
6bf92606abea5e37c43f8cf33e430660c6cff7c8a593dfd3c2bc669e07c987ee  app/src/main/java/ru/dikora/app/data/backup/BackupArchive.kt
eac5eaecb88d7a766a468879e40026e2bca44c8ee669b795e19cbfe1d8e9b4e7  app/src/main/java/ru/dikora/app/data/backup/PortableDataContract.kt
4ec0a2b43266982c6a2af834d8c2322c525006730da6c0f0e09049fa094e2679  app/src/main/java/ru/dikora/app/data/backup/BackupMergePolicy.kt
4ced371bb1ec67e1ed8b25ba46c092bc095e0405c4c4401cb6a21d455c5469a1  app/src/main/java/ru/dikora/app/ui/screens/BackupCenterSection.kt
1e357f7fe605a9a3c5e3bb35efcac386c6e409ffce21f6f38a55e122761fb91f  app/src/main/java/ru/dikora/app/ui/components/LocalExportCoordinator.kt
900be659d7c306bd55c6ac1f63064b39248bf1f087e95804e0c2bf643cfbec88  app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt
b605ef10061a6b204dfbbce4f417a2d59b061365eb2333134484eee38370fc5c  app/src/test/java/ru/dikora/app/data/backup/PortableDataContractTest.kt
```

Контрольные суммы файлов и созданных документов Stage 31 зафиксированы в `recovery/stage-31-final/sha256.txt`.

---

## 10. Что осталось неподтверждённым без компиляции и тестов

1. Компиляция изменённых тестов компилятором `kotlinc` / Gradle.
2. Поведение системных SAF-интерфейсов Android на различных прошивках OEM-производителей.
3. Время отклика дисковой подсистемы при расчёте хешей на накопителях eMMC/UFS.
4. Поведение приложения при принудительном завершении процесса операционной системой во время записи ZIP.

---

## 11. Подтверждение соблюдения строгих ограничений

- **Gradle, KSP, компиляция:** НЕ запускались.
- **Unit / UI тесты:** НЕ запускались.
- **Android Lint / сборка APK/AAB:** НЕ запускались.
- **GitHub Actions / CI:** НЕ запускались.
- **Любые Git-команды (`git status`, `git diff`, `commit`, `push` и др.):** НЕ запускались.
- **Внешние серверы, платные сервисы и API:** НЕ использовались.
- **Restore / Merge Apply:** НЕ включались (заблокированы).
- **Старые recovery-копии:** НЕ удалялись и полностью сохранены.
