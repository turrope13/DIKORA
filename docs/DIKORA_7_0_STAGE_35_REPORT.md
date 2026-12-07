# DIKORA 7.0 — STAGE 35: ARCHIVE SECURITY HARDENING — REPORT

## 1. Общие сведения
- **Проект:** DIKORA (Android 14, API 34, Jetpack Compose, Room, SharedPreferences)
- **Этап:** STAGE 35 — ARCHIVE SECURITY HARDENING (DIKORA 7.0)
- **Дата:** 2026-12-05
- **Рабочая ветка:** `arena/2eba2d1b-dikora`
- **Базовый коммит:** `265aefe3bad5165764720b707031685969b83fc1`
- **Статус выполнения:** ПОЛНОСТЬЮ ЗАВЕРШЁН

---

## 2. Реальные архитектурные изменения

В Stage 35 устранены критические ограничения потокового парсера `ZipInputStream` из Stage 34 и реализован полноценный автономный аудит безопасности ZIP-контейнера:

1. **Создан собственный считыватель потока `ZipStreamReader`:**
   - Точный учёт абсолютной позиции потока (`position: Long`).
   - Pushback-буфер 128 КиБ для возврата неиспользованных байтов из декомпрессора `Inflater`.
   - Неразрушающий просмотр сигнатуры `peekU32()`.
   - Безопасные методы чтения бинарных структур малоэндианного формата (`readU16`, `readU32`, `readU64`).

2. **Реализован криптографический и структурный аудитор `ZipSecurityAuditor`:**
   - Последовательный разбор Local File Headers с потоковой декомпрессией `Inflater(true)`.
   - Вычисление аппаратного CRC-32 и криптографического хеша SHA-256 для каждой записи.
   - Корректная обработка структуры Data Descriptor (флаг `bit 3`).
   - Полноценный разбор Central Directory (`0x02014b50`).
   - Анализ POSIX-атрибутов: обнаружение и блокировка символических ссылок (`0120000`), каналов FIFO (`0010000`), файлов устройств (`0020000`, `0060000`).
   - Блокировка PKWARE/AES шифрования (`bit 0`, `bit 6`, метод 99).
   - Поддержка структур ZIP64 (`0x06064b50`, `0x07064b50`).
   - Разбор записи End of Central Directory (`0x06054b50`).
   - Обнаружение и блокировка посторонних данных после архива (Trailing Garbage).
   - 1-в-1 кросс-верификация локальных заголовков с Central Directory: совпадение имён, CRC, сжатых и несжатых размеров, смещений `localHeaderOffset`.
   - Проверка непересечения диапазонов записей (Non-overlapping ranges).

3. **Укреплена защита от ZIP-бомб и переполнений (Resource Limits):**
   - Установлены жесткие лимиты: `MAX_TOTAL_BYTES` = 8 ГиБ, `MAX_ENTRY_BYTES` = 2 ГиБ, `MAX_JSON_BYTES` = 32 МиБ, `MAX_ENTRIES` = 100 000, `MAX_PATH_LENGTH` = 255, `MAX_PATH_DEPTH` = 10.
   - Динамический контроль коэффициента сжатия (предел 100.0 : 1 для записей > 10 МиБ).
   - Безопасная арифметика с `Math.addExact` против Integer Overflow.
   - Рекурсивный контроль вложенности JSON (`MAX_JSON_DEPTH = 32`) и длины строк (`MAX_STRING_LENGTH = 10 MiB`).

4. **Полная безопасность медиа (`inspectImage`):**
   - Формат определяется только по magic bytes, расширение не является доказательством.
   - Извлечение габаритов без выделения растровой памяти (pure binary header dimension extraction) для PNG, GIF, BMP, JPEG, WEBP.
   - Блокировка пиксельных бомб (Pixel Flood / Decompression Bombs): предел 16 384 px по ширине/высоте и 67 МП суммарно.
   - Честный статус `NOT_VERIFIED` для форматов HEIC/AVIF без доступного аппаратного декодера.

5. **Введена 8-мерная модель верификации `BackupValidationReport`:**
   - Независимые показатели `BackupVerificationStatus` (VALID, INVALID, NOT_VERIFIED, PARTIAL):
     1. `archiveStructure`
     2. `crcIntegrity`
     3. `sha256Integrity`
     4. `mediaValidation`
     5. `dataContract`
     6. `relationshipValidation`
     7. `resourceLimits`
     8. `overallVerification`
   - Инвариант: любая критическая ошибка переводит `overallVerification` в `INVALID`, а `restoreReadiness` в `BLOCKED`.

6. **Обновлён пользовательский интерфейс Backup Center (`BackupCenterSection.kt`):**
   - Отображение всех 8 измерений безопасности в карточке Restore Preview.
   - Понятная классификация причин отказа без технических stack trace:
     * «Повреждённая структура ZIP»
     * «Превышение лимитов ресурсов»
     * «Неподдерживаемое шифрование»
     * «Неподдерживаемая версия»
     * «Повреждённый медиафайл»
     * «Неизвестная структура данных»
     * «Непроверенная целостность»
   - Кнопки «Восстановить (заблокировано)» и «Merge: анализ (заблокировано)» остаются строго заблокированными.
   - Дисклеймер: «Предварительная проверка не изменяет данные устройства».

---

## 3. Изменённые файлы и контрольные суммы SHA-256

### 3.1. Исходные копии (Pre-edit)
Сохранены в `recovery/stage-35-pre-edit/snapshot-001/`:
- `BackupArchive.kt`: `89c50d5dd18c74d4280957357ff31706df7d6b894295d64d4b1eeca0fe22ee28`
- `BackupCenterSection.kt`: `c9ae1c61d9649eb6561a9689d4681d279c28f26e8cbf131596e6f15cef12aebc`
- `BackupArchiveTest.kt`: `029ed1bed14de86f2c8945029441a617aa99d5a22891564aa3148c0031dee773`

### 3.2. Финальные контрольные суммы (Post-edit)
- `app/src/main/java/ru/dikora/app/data/backup/BackupArchive.kt`: `6cea529760fbb6f087f376ff4f7b7ca268cc107a6d7eff98eb523a232fe66ce1`
- `app/src/main/java/ru/dikora/app/ui/screens/BackupCenterSection.kt`: `fb170e3a555a6af2fd48453b131600de4f425ef6c9f61050ef9d974dcc055e65`
- `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt`: `e084f02fc196eb0aa27d0aac1effd7e02fe59be00c62131d609059ad76bd702d`

---

## 4. Подготовленные тесты в `BackupArchiveTest.kt`
Подготовлены 17 специализированных спецификаций:
1. `rejectsCorruptedCentralDirectory`
2. `rejectsCrcMismatch`
3. `rejectsLocalHeaderVsCentralDirectoryMismatch`
4. `handlesZip64ArchiveSafely`
5. `handlesDataDescriptorCorrectly`
6. `rejectsDuplicateEntriesInArchive`
7. `rejectsZipSlipPathTraversal`
8. `rejectsZipBombCompressionRatio`
9. `rejectsSizeIntegerOverflow`
10. `rejectsExcessiveFileCount`
11. `rejectsExcessivelyLongPathOrDepth`
12. `rejectsEncryptedArchive`
13. `rejectsCorruptedImageFile`
14. `rejectsImageWithExcessiveDimensionsPixelFlood`
15. `rejectsMalformedManifest`
16. `rejectsUnknownVersionInManifest`
17. `rejectsSha256MismatchAgainstManifest`

---

## 5. Документация в `docs/`
1. `docs/DIKORA_7_0_ZIP_SECURITY.md`
2. `docs/DIKORA_7_0_RESOURCE_LIMITS.md`
3. `docs/DIKORA_7_0_MEDIA_SECURITY.md`
4. `docs/DIKORA_7_0_VERIFICATION_MODEL.md`
5. `docs/DIKORA_7_0_TEST_STRATEGY.md`
6. `docs/DIKORA_7_0_STAGE_35_REPORT.md`

---

## 6. Декларация соблюдения ограничений
1. Gradle, KSP, компиляция, сборки, APK/AAB и Lint **НЕ ЗАПУСКАЛИСЬ**.
2. Тесты JUnit / Robolectric **НЕ ЗАПУСКАЛИСЬ**.
3. Git-команды, GitHub Actions и CI **НЕ ЗАПУСКАЛИСЬ**.
4. Пользовательские данные **НЕ ИЗМЕНЯЛИСЬ, НЕ ПЕРЕЗАПИСЫВАЛИСЬ И НЕ УДАЛЯЛИСЬ**.
5. Поколения хранилищ **НЕ ПЕРЕКЛЮЧАЛИСЬ**.
6. Реальное восстановление (Full Restore) и слияние (Merge) **НЕ ПРИМЕНЯЛИСЬ**.
7. Все recovery-копии сохранены в каталоге `recovery/`.
