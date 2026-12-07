# DIKORA 6.5 — Stage 30: Итоговый отчёт по реализации переносимого экспорта

Дата отчёта: 2026-12-05 (UTC).
Статус ветки: `arena/2eba2d1b-dikora`.
Основание: завершение Stage 30 в рамках проекта DIKORA.
Все результаты получены исключительно статическим анализом и редактированием исходного кода; компиляция, тесты и git-операции не выполнялись.

---

## 1. Изменённые файлы и цели правок

1. `app/src/main/java/ru/dikora/app/ui/screens/BackupCenterSection.kt`:
   - В интерфейс проверки архива и предварительного просмотра добавлена детализированная разбивка модулей по статусам (`COMPLETE`, `PARTIAL`, `UNSUPPORTED`, `INVALID`).
   - Усилены предупреждения о конфиденциальности перед экспортом: явное указание на незашифрованный характер архива, включение точных координат, персональных контактов и черновиков.
   - Обеспечено сохранение информации о причинах статуса `PARTIAL` и ограничениях контракта в UI отчёта.
2. `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt`:
   - Добавлены тестовые спецификации на отбраковку повреждённых сигнатур изображений (`rejectsCorruptedImageSignatureInArchivePhoto`) и проверку потоковой передачи данных без буферизации всего архива в heap (`archiveWriterStreamsWithoutBufferingWholeArchiveInMemory`).
3. `app/src/test/java/ru/dikora/app/data/backup/PortableDataContractTest.kt`:
   - Добавлены тестовые спецификации валидации медиафайлов: выявление осиротевших файлов без записи-владельца (`validatorFlagsMediaWithUnknownOwnerRecord`) и требование однозначного детерминированного порядка позиций фото (`validatorRequiresDeterministicPositionForOrderedMedia`).
4. Документация в `docs/`:
   - `docs/DIKORA_6_5_EXPORT_IMPLEMENTATION.md`: системное описание архитектуры экспорта.
   - `docs/DIKORA_6_5_MODULE_SNAPSHOT_STATUS.md`: детальный статус адаптеров 9 модулей с перечнем ограничений.
   - `docs/DIKORA_6_5_MEDIA_PIPELINE.md`: контракт медиа, проверка сигнатур, потоковая запись.
   - `docs/DIKORA_6_5_RELATIONSHIP_VALIDATION.md`: граф связей, проверка целостности, запрет silent drop.
   - `docs/DIKORA_6_5_EXPORT_TEST_COVERAGE.md`: каталог тестовых сценариев и фиксация статуса их незапуска.
   - `docs/DIKORA_6_5_STAGE_30_REPORT.md`: настоящий итоговый сводный отчёт.

---

## 2. Реализованные snapshot-адаптеры

В составе `PortableModuleAdapters` функционируют адаптеры для всех 9 модулей:
1. `JournalPortableAdapter`: преобразует сущности Room (`JOURNAL_OUTING`, `JOURNAL_EVENT`, `JOURNAL_PHOTO`) и sidecars снаряжения/избранного.
2. `MapPortableAdapter`: нормализует сохранённые места (`MAP_PLACE`) с координатами и офлайн-карты (`MAP_OFFLINE_MAP`).
3. `GearPortableAdapter`: формирует записи снаряжения (`GEAR_ITEM`), комплектов (`GEAR_KIT`), обслуживания (`GEAR_MAINTENANCE_EVENT`) и избранного.
4. `PlannerPortableAdapter`: преобразует планы (`PLANNER_PLAN`), пункты чек-листов, подготовку снаряжения и явные связи с выездами/местами.
5. `KnowledgePortableAdapter`: экспортирует локальный снимок каталога (`KNOWLEDGE_CATALOG`, `KNOWLEDGE_ARTICLE`), закладки, коллекции, историю поиска и масштаб чтения.
6. `WeatherPortableAdapter`: сохраняет локации (`WEATHER_LOCATION`), наблюдения с фото (`WEATHER_OBSERVATION`) и кэш прогнозов.
7. `SafetyPortableAdapter`: экспортирует планы безопасности (`SAFETY_PLAN`), контакты и чек-листы безопасности.
8. `CommunityPortableAdapter`: выгружает профиль (`COMMUNITY_PROFILE`), настройки и черновики (`COMMUNITY_DRAFT`) со связями.
9. `IntelligencePortableAdapter`: сохраняет диалоги (`INTELLIGENCE_CONVERSATION`), сообщения с источниками (`INTELLIGENCE_MESSAGE`) и настройки.

---

## 3. Статус каждого из девяти модулей и причины ограничений

Ни один модуль **не имеет статуса COMPLETE**. Для всех модулей установлен честный статус **PARTIAL**:
- **JOURNAL (PARTIAL):** Таблицы Room читаются в транзакции, но sidecars снаряжения и предпочтений читаются отдельно; legacy-записи не нормализованы; связи с местами хранятся в изолированном файле.
- **MAP (PARTIAL):** Viewport сохраняется только как сырой payload; парсер формата офлайн-карт верификатором не вызывается.
- **GEAR (PARTIAL):** Хранилища предметов, комплектов и техобслуживания разделены; встроенные комплекты требуют специального разрешения при слиянии.
- **PLANNER (PARTIAL):** Чек-листы, планы и подготовка снаряжения читаются из трёх независимых SharedPreferences; межатомарность с Room не гарантирована.
- **KNOWLEDGE (PARTIAL):** Системные ассеты статей не вкладываются в архив (остаются ссылками); каталог экспортируется только при наличии локального кэша; поисковые запросы не имеют stable IDs.
- **WEATHER (PARTIAL):** Прогнозы являются кэшем внешнего API без гарантии свежести; архив отражает лишь локально сохранённые данные.
- **SAFETY (PARTIAL):** Системные будильники/напоминания и пермишены уведомлений ОС не подлежат экспорту; контакты содержат PII.
- **COMMUNITY (PARTIAL):** Сетевые серверные посты и серверные медиа отсутствуют в контракте; переносятся только локальные черновики и профиль.
- **INTELLIGENCE (PARTIAL):** Модель источника не сохраняет тип целевой сущности (`UNRESOLVED_ENTITY_TYPE`); история диалогов требует соблюдения локальной политики конфиденциальности.

---

## 4. Экспортируемые типы записей и медиа

- **Типы записей (Records):** всего 26 типов сущностей (`JOURNAL_OUTING`, `JOURNAL_EVENT`, `JOURNAL_PHOTO`, `JOURNAL_GEAR_SELECTION`, `JOURNAL_FAVORITE`, `MAP_PLACE`, `MAP_OFFLINE_MAP`, `GEAR_ITEM`, `GEAR_KIT`, `GEAR_MAINTENANCE_EVENT`, `GEAR_FAVORITE`, `PLANNER_PLAN`, `PLANNER_CHECKLIST_ITEM`, `PLANNER_FAVORITE`, `PLANNER_GEAR_PREPARATION`, `KNOWLEDGE_PERSONAL`, `KNOWLEDGE_COLLECTION`, `KNOWLEDGE_CATALOG`, `KNOWLEDGE_ARTICLE`, `KNOWLEDGE_SEARCH_HISTORY`, `KNOWLEDGE_PREFERENCES`, `WEATHER_LOCATION`, `WEATHER_FORECAST`, `WEATHER_OBSERVATION`, `SAFETY_PLAN`, `SAFETY_CONTACT`, `SAFETY_CHECKLIST_GROUP`, `SAFETY_CHECKLIST_ITEM`, `COMMUNITY_PROFILE`, `COMMUNITY_DRAFT`, `COMMUNITY_SETTINGS`, `INTELLIGENCE_CONVERSATION`, `INTELLIGENCE_MESSAGE`, `INTELLIGENCE_PREFERENCES`).
- **Медиафайлы:** фотографии выездов, мест, снаряжения, наблюдений погоды, аватара и черновиков сообщества, а также бинарные файлы офлайн-карт.
- Каждое медиа получает стабильный `mediaId`, SHA-256, распознанный MIME-тип и порядковый номер `position` в записи-владельце. Локальные имена файлов из переносимых DTO удаляются.

---

## 5. Проверяемые связи

Проверяются более 20 типов направленных рёбер графа связей:
- Иерархические: события и фото выезда (`EVENT_OF_OUTING`, `PHOTO_OF_OUTING`), пункты чек-листов планов и групп безопасности, сообщения диалогов ИИ.
- Межмодульные: привязка мест к планам (`PLAN_USES_PLACE`), выездам (`OUTING_VISITED_PLACE`), наблюдениям погоды (`OBSERVATION_AT_PLACE`, `OBSERVATION_DURING_OUTING`) и черновикам.
- Связи со снаряжением: комплекты в планах (`PLAN_USES_GEAR_KIT`), сбор вещей (`PREPARATION_FOR_ITEM`), предметы в выездах (`SELECTED_GEAR_ITEM`).
- Ссылки на справочник: статьи в планах, черновиках и источниках ИИ (`externalTargetAllowed=true`).
- **Политика:** осиротевшие связи не удаляются, а получают статус `TARGET_MISSING`/`SOURCE_MISSING`; циклические зависимости в запрещённых графах блокируются со статусом `CYCLE`.

---

## 6. Обработка отсутствующих и повреждённых файлов

- Если файл объявлен в записи, но физически отсутствует на накопителе или не читается, экспорт прерывается ошибкой (`IOException`). Создание частичного архива под видом успешного заблокировано.
- Если заголовок файла не совпадает с поддерживаемыми сигнатурами (JPEG, PNG, GIF, WebP, BMP, TIFF, HEIF), файл отбраковывается.
- При валидации архива потоковый `ZipInputStream` пересчитывает SHA-256 и сверяет с манифестом. Любое расхождение переводит статус архива в `INVALID`.
- Файлы без подтверждённого владельца помечаются валидатором как ошибка `missing owner record`.

---

## 7. Реализация в SAF и Backup Center

- **Storage Access Framework:** системный пикер `ActivityResultContracts.CreateDocument` для сохранения и `OpenDocument` для валидации.
- **Потоковость:** запись и валидация выполняются потоково блоками по 64 KiB с непрерывным вычислением контрольных сумм без загрузки файла в оперативную память.
- **Очистка:** в координаторе локального экспорта при ошибке или отмене вызывается удаление неполного документа через `DocumentsContract.deleteDocument`.
- **Backup Center UI:** отображает точный статус архива, детальное количество модулей по статусам (`COMPLETE`, `PARTIAL`, `UNSUPPORTED`, `INVALID`), число файлов, объём в байтах, список ограничений контракта и предупреждения.
- **Предупреждения:** пользователь обязательно предупреждается о наличии в архиве точных координат, персональных контактов и конфиденциальных заметок до начала создания файла.
- **Безопасность:** кнопки `Restore` и `Merge Apply` отключены; `PortableRestoreGate` возвращает `UNSUPPORTED`.

---

## 8. Добавленные тесты (не запускались)

В тестовые классы добавлены новые сценарии:
- `rejectsCorruptedImageSignatureInArchivePhoto`: отбраковка некорректных сигнатур файлов изображений.
- `archiveWriterStreamsWithoutBufferingWholeArchiveInMemory`: валидация потоковой записи архива.
- `validatorFlagsMediaWithUnknownOwnerRecord`: выявление медиафайлов без подтверждённого владельца.
- `validatorRequiresDeterministicPositionForOrderedMedia`: требование детерминированности позиций упорядоченных вложений.
*(Все тесты подготовлены в исходном коде, но ни один тест не вызывался на исполнение).*

---

## 9. Расположение и SHA-256 Recovery Snapshots

Перед внесением правок все модифицируемые файлы были сохранены в каталог recovery:
- Расположение: `recovery/stage-30-pre-edit/snapshot-001/`
- Файл контрольных сумм: `recovery/stage-30-pre-edit/snapshot-001/sha256.txt`

Контрольные суммы до правок:
```text
6bf92606abea5e37c43f8cf33e430660c6cff7c8a593dfd3c2bc669e07c987ee  app/src/main/java/ru/dikora/app/data/backup/BackupArchive.kt
eac5eaecb88d7a766a468879e40026e2bca44c8ee669b795e19cbfe1d8e9b4e7  app/src/main/java/ru/dikora/app/data/backup/PortableDataContract.kt
4ec0a2b43266982c6a2af834d8c2322c525006730da6c0f0e09049fa094e2679  app/src/main/java/ru/dikora/app/data/backup/BackupMergePolicy.kt
8839ae6d862d3950bc12b05dcbe886bc76987087cadcee1f3ce077831e71f007  app/src/main/java/ru/dikora/app/ui/screens/BackupCenterSection.kt
1e357f7fe605a9a3c5e3bb35efcac386c6e409ffce21f6f38a55e122761fb91f  app/src/main/java/ru/dikora/app/ui/components/LocalExportCoordinator.kt
967e9e4b1c0b40939b2c8e32623a7cce008e6f16d31cec54b208a262a1b2242b  app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt
2a49bbe9ed10bf0820b361e8af81efaa95e976304b1bf6184be043ac6fb73e6c  app/src/test/java/ru/dikora/app/data/backup/PortableDataContractTest.kt
```

Старые recovery-копии всех предыдущих этапов (`snapshot-001..005`, `stage-27..29`) сохранены в неизменном виде.

---

## 10. Что осталось неподтверждённым без компиляции и тестов

1. Фактическая компилируемость изменённых файлов Kotlin компилятором `kotlinc` / Gradle.
2. Реальное поведение системного диалога SAF на физических устройствах Android различных версий API (включая работу с внешними SD-картами и облачными провайдерами Google Drive/Nextcloud).
3. Пиковое потребление памяти (heap memory) при выгрузке архивов объёмом в несколько гигабайт.
4. Поведение приложения при внезапной смерти процесса ОС (Low Memory Killer) во время записи потока ZIP.
5. Корректность отрисовки Jetpack Compose компонентов на различных плотностях экранов и шрифтов.

---

## 11. Подтверждение соблюдения ограничений

- **Gradle, KSP, компиляция:** НЕ запускались.
- **Unit / UI тесты:** НЕ запускались.
- **Android Lint / сборка APK/AAB:** НЕ запускались.
- **GitHub Actions / CI:** НЕ запускались.
- **Git-команды (`git status`, `git diff`, `commit`, `push` и любые другие):** НЕ запускались.
- **Внешние API / платные сервисы:** НЕ использовались.
- **Restore / Merge Apply:** НЕ включались (остаются заблокированными).
- **Старые recovery-копии:** НЕ удалялись и сохранены полностью.
