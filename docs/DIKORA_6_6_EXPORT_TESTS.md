# DIKORA 6.6 — Stage 31: Тестовое покрытие интеграции экспорта

Дата анализа: 2026-12-05 (UTC).
Статический аудит исходного кода тестов.

---

## 1. Состав тестовых наборов

Проверка интеграции экспорта обеспечивается тестовыми классами:
- `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt`
- `app/src/test/java/ru/dikora/app/data/backup/PortableDataContractTest.kt`

В рамках Stage 31 тестовый набор был расширен целевыми проверками сквозной интеграции, целостности медиа и детекции сбоев.

---

## 2. Перечень новых и ключевых тестов

### Проверка адаптеров и модулей (`PortableDataContractTest.kt`)
1. `allNineRequiredModulesHaveActiveSnapshotAdapters`:
   - Подтверждает наличие зарегистрированных и доступных адаптеров для всех 9 обязательных модулей (`JOURNAL`, `MAP`, `GEAR`, `PLANNER`, `KNOWLEDGE`, `WEATHER`, `SAFETY`, `COMMUNITY`, `INTELLIGENCE`).
2. `snapshotDetectsExternalUnverifiedKnowledgeLinksWithoutValidationFailure`:
   - Проверяет корректную классификацию внешних ссылок на статьи базы знаний со статусом `EXTERNAL_UNVERIFIED` без ложного сбоя валидатора.
3. `missingRequiredRelationBlocksCompleteStatus`:
   - Подтверждает, что наличие отсутствующей обязательной цели связи блокирует общий статус `COMPLETE`.
4. `builderMarksMissingRequiredModuleUnsupportedRatherThanInventingData`:
   - Гарантирует, что отсутствие снимка модуля переводит его в `UNSUPPORTED`, исключая генерацию поддельных данных.

### Проверка архивирования, медиа и SAF (`BackupArchiveTest.kt`)
1. `rejectsArchiveWithDiscrepantManifestCounts`:
   - Проверяет отбраковку архива, если заявленные в манифесте счётчики записей расходятся с фактическими данными контракта.
2. `rejectsArchiveWhenMediaChecksumDiffersFromManifest`:
   - Имитирует повреждение байтов фотографии внутри ZIP и подтверждает, что валидатор бракует архив со статусом `INVALID`.
3. `rejectsCorruptedImageSignatureInArchivePhoto`:
   - Проверяет отказ экспорта при попытке упаковать файл с недопустимым заголовком изображения.
4. `archiveWriterStreamsWithoutBufferingWholeArchiveInMemory`:
   - Проверяет, что поток архивации пишет данные порциями, не накапливая многомегабайтные массивы в heap.
5. `safFailureLeavesStateConsistentWithoutFalseSuccess`:
   - Моделирует исключение на уровне SAF-провайдера (`IOException`) и подтверждает отсутствие ложного флага успешного завершения.

---

## 3. Статус запуска тестов

**СТРОГОЕ ПРЕДУПРЕЖДЕНИЕ:** В соответствии с инструкциями этапа, **ни один тест не запускался**. JUnit runner, Gradle, Android instrumentation и Lint не вызывались. Исходный код тестов подготовлен, проверен статически на отсутствие синтаксических ошибок, но фактическое выполнение на рантайме не проводилось.
