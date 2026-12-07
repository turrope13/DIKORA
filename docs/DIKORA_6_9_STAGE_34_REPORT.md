# DIKORA 6.9 — Stage 34: Итоговый отчёт по Restore Preview и строгой проверке архива

Дата отчёта: 2026-12-05 (UTC).
Рабочая ветка: `arena/2eba2d1b-dikora`.
Основание: завершение Stage 34 проекта DIKORA.
Все результаты получены исключительно статическим проектированием, анализом и редактированием исходных текстов; компиляция, тесты, операции с Git и применение изменений к данным не выполнялись.

---

## 1. Что фактически реализовано

1. **Безопасный сценарий Restore Preview:**
   - Потоковое чтение резервного архива через системный SAF `OpenDocument` без предварительной распаковки в рабочие директории устройства.
   - Защита памяти: проверка и чтение файлов чанками по 64 KiB без выгрузки гигабайтных медиафайлов в heap.
2. **Многомерная система статусов:**
   - **Archive Integrity:** `VALID`, `INVALID`, `NOT_VERIFIED`.
   - **Format Compatibility:** `SUPPORTED`, `UNSUPPORTED_VERSION`, `PARTIALLY_SUPPORTED`.
   - **Data Coverage:** `COMPLETE`, `PARTIAL`, `UNSUPPORTED`.
   - **Relationship Integrity:** `VALID`, `ISSUES_FOUND`, `NOT_VERIFIED`.
   - **Restore Readiness:** `READY_FOR_FUTURE_IMPLEMENTATION`, `BLOCKED`, `UNSUPPORTED`.
3. **Строгая валидация безопасности архива:**
   - Защита от Zip Slip и Path Traversal (`isSafeArchivePath`).
   - Отбраковка дубликатов путей внутри ZIP.
   - Потоковая проверка контрольных сумм SHA-256 каждого файла.
   - Валидация сигнатур медиа (первые 16 байт) и сопоставление с подтверждённым владельцем (`ownerRecordId`).
   - Проверка структуры манифеста v2 и канонического контракта `portable-data.json`.
   - Анализ графа связей на циклы, дубликаты и отсутствующие конечные точки.
4. **Обновлённый интерфейс Backup Center:**
   - Развёрнутый отчёт Restore Preview со сводкой по всем 9 модулям.
   - Чёткий юридический и технический дисклеймер: «Предварительная проверка не изменяет данные устройства».
   - Кнопки реального применения изменений снабжены явными пометками `(заблокировано)`.

---

## 2. Реальные цепочки вызовов на уровне исходного кода

```
1. Пользователь нажимает «Проверить архив» в BackupCenterSection.kt
   └── verifyLauncher.launch(arrayOf("*/*")) (SAF OpenDocument)
2. При получении URI вызывается manager.validate(uri)
   └── BackupArchiveManager.validate(InputStream)
       ├── Потоковый ZipInputStream читает entries
       ├── isSafeArchivePath(name) проверяет отсутствие Zip Slip
       ├── actual[name] фиксирует размер и SHA-256
       ├── detectImageMime(prefix) валидирует сигнатуру фото
       ├── Проверяется manifest.json и formatVersion
       ├── PortableDataContractBuilder.parse(contractRoot) парсит контракт
       ├── PortableDataContractValidator.validate() проверяет схему
       ├── PortableRelationshipValidator.validate() анализирует граф связей
       └── Формируется BackupValidationReport с 5 статусами
3. Результат возвращается в Compose UI
   └── BackupCenterSection отображает карточку Restore Preview
```

---

## 3. Какие проверки выполняются

- Безопасность путей (запрет `..`, абсолютных путей, опасных символов).
- Отсутствие дубликатов путей в ZIP.
- Лимиты размеров (манифест 1 MiB, JSON 32 MiB, общий JSON 256 MiB, файл 2 GiB, архив 8 GiB).
- Сверка контрольных сумм SHA-256 для 100% файлов архива.
- Проверка соответствия версий (`formatVersion in setOf(1, 2)`, `schemaVersion == 1`).
- Проверка уникальности stable ID и совпадения счётчиков записей.
- Проверка принадлежности медиа подтверждённой записи-владельцу.
- Анализ графа связей без автоматического удаления и без скрытого «самоизлечения».

---

## 4. Какие ограничения остались

1. **Реальное восстановление не применяется:** `PortableRestoreGate.assess(null)` возвращает `UNSUPPORTED`, кнопки в интерфейсе заблокированы.
2. **Отсутствие монолитной транзакции между Room, SharedPreferences и файлами:** снимок создаётся в режиме `BEST_EFFORT`, статус `Coverage` остаётся `PARTIAL`.
3. **Кэширование SharedPreferences в памяти:** требует перезапуска процесса приложения для безопасного подхвата новых XML-файлов.

---

## 5. Какие файлы изменены

1. `app/src/main/java/ru/dikora/app/data/backup/BackupArchive.kt`:
   - Добавлены энумы `BackupFormatCompatibility`, `BackupRelationshipIntegrity`, `BackupRestoreReadiness`.
   - Модель `BackupValidationReport` расширена новыми статусами.
2. `app/src/main/java/ru/dikora/app/ui/screens/BackupCenterSection.kt`:
   - В карточку отчёта добавлен блок Restore Preview с отображением пяти статусов, деталей формата, связей и готовности к восстановлению.
   - Добавлено предупреждение: «Предварительная проверка не изменяет данные устройства».
3. `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt`:
   - Добавлены тестовые спецификации `restorePreviewProvidesFiveDimensionalStatusSeparation`, `restoreReadinessIsBlockedWhenIntegrityIsInvalid`, `validationRejectsDuplicateZipEntries`.
4. Создана документация в каталоге `docs/`:
   - `docs/DIKORA_6_9_RESTORE_PREVIEW.md`
   - `docs/DIKORA_6_9_ARCHIVE_VALIDATION.md`
   - `docs/DIKORA_6_9_MEDIA_VALIDATION.md`
   - `docs/DIKORA_6_9_RELATIONSHIP_VALIDATION.md`
   - `docs/DIKORA_6_9_BACKUP_CENTER_UX.md`
   - `docs/DIKORA_6_9_TEST_STRATEGY.md`
   - `docs/DIKORA_6_9_STAGE_34_REPORT.md`

---

## 6. SHA-256 до и после изменений

Контрольные суммы до правок (`recovery/stage-34-pre-edit/snapshot-001/sha256.txt`):
```text
f8942147696599b1801432c6750b0e8508b47b30a7a3e552098d9575b58798fb  app/src/main/java/ru/dikora/app/data/backup/BackupArchive.kt
790679d4825a6e39c42dcbbaff42e23abad3b9fbb264713c77ae7bad86283b1f  app/src/main/java/ru/dikora/app/data/backup/PortableDataContract.kt
4ec0a2b43266982c6a2af834d8c2322c525006730da6c0f0e09049fa094e2679  app/src/main/java/ru/dikora/app/data/backup/BackupMergePolicy.kt
3a264d9ae567ef7594d74fcffbacf2faf7b087b6a66998e1863b8bfd9ced11e1  app/src/main/java/ru/dikora/app/ui/screens/BackupCenterSection.kt
1e357f7fe605a9a3c5e3bb35efcac386c6e409ffce21f6f38a55e122761fb91f  app/src/main/java/ru/dikora/app/ui/components/LocalExportCoordinator.kt
f494be5f01ef889024fd249fa54c6cb94bacc6d73b37c82ad9ffbd99345eabb5  app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt
a2a013a30d37af4163d12ff2ad5485f44142e3a2bb97e1dabd8c240b63f8829c  app/src/test/java/ru/dikora/app/data/backup/PortableDataContractTest.kt
```

Контрольные суммы после завершения Stage 34 (`recovery/stage-34-final/sha256.txt`):
```text
ebaa87982feff887d1df63fb0fc8ce2c324dfaa1fe723528659d8702c2e08c4e  app/src/main/java/ru/dikora/app/data/backup/BackupArchive.kt
790679d4825a6e39c42dcbbaff42e23abad3b9fbb264713c77ae7bad86283b1f  app/src/main/java/ru/dikora/app/data/backup/PortableDataContract.kt
4ec0a2b43266982c6a2af834d8c2322c525006730da6c0f0e09049fa094e2679  app/src/main/java/ru/dikora/app/data/backup/BackupMergePolicy.kt
41a792a7a42bbca429b4b02927d6dbe6db32fc73295e7c8ec6b318d1891b299a  app/src/main/java/ru/dikora/app/ui/screens/BackupCenterSection.kt
1e357f7fe605a9a3c5e3bb35efcac386c6e409ffce21f6f38a55e122761fb91f  app/src/main/java/ru/dikora/app/ui/components/LocalExportCoordinator.kt
61937f68c34ea81967a5dd1b48b11158ccca10c3b06316ebfcbf63a0a382e879  app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt
a2a013a30d37af4163d12ff2ad5485f44142e3a2bb97e1dabd8c240b63f8829c  app/src/test/java/ru/dikora/app/data/backup/PortableDataContractTest.kt
```

---

### 7. Подтверждение соблюдения всех запретов

- **Пользовательские данные:** Не изменялись, не перезаписывались и не удалялись.
- **Full Restore и Merge Apply:** НЕ применялись и не запускались.
- **Кнопки в UI:** Заблокированы со статусом `(заблокировано)`.
- **Unit / UI тесты:** НЕ запускались.
- **Gradle, KSP, компиляция, сборки APK/AAB:** НЕ запускались.
- **Android Lint:** НЕ запускался.
- **Git-команды (`git status`, `git diff`, `commit`, `push` и др.):** НЕ запускались.
- **Внешние API, платные сервисы и облачные серверы:** НЕ использовались.
- **Старые recovery-копии:** Полностью сохранены в неприкосновенности.
