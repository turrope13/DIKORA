# DIKORA 7.0 — Security Hardening Test Strategy & Specifications

## 1. Стратегия тестирования и правила безопасности среды

В соответствии со строгими инструкциями по безопасности для этапа **DIKORA 7.0 — STAGE 35**:
- **ЗАПРЕЩЕНО:** Выполнять команды Gradle, компиляцию, JUnit/Robolectric тесты, Lint, сборку APK/AAB, запуск CI и Git-команд.
- **ОБЯЗАТЕЛЬНО:** Подготовить полные, синтаксически корректные спецификации модульных тестов в `BackupArchiveTest.kt`, покрывающие все критические векторы атак и сценарии повреждений.
- Тесты подготовлены для автономного запуска на будущих фазах верификации без участия текущей рабочей сессии.

---

## 2. Спецификация подготовленных тестов

В `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt` подготовлены 17 специализированных сценариев безопасности:

### 2.1. Структура ZIP и целостность контейнера

1. **`rejectsCorruptedCentralDirectory`**
   - **Цель:** Проверить обнаружение повреждений сигнатуры или заголовка Central Directory (`0x02014b50`).
   - **Реализация:** Генерация валидного архива, поиск сигнатуры Central Directory и обнуление первых байт.
   - **Ожидаемый результат:** `BackupValidationStatus.INVALID`, `archiveStructure == BackupVerificationStatus.INVALID`, `restoreReadiness == BLOCKED`.

2. **`rejectsCrcMismatch`**
   - **Цель:** Проверить обнаружение несовпадения CRC-32 данных записи с заголовком.
   - **Реализация:** Модификация одного байта в теле записи `data/journal.json` без пересчёта CRC в заголовках.
   - **Ожидаемый результат:** `BackupValidationStatus.INVALID`, `restoreReadiness == BLOCKED`.

3. **`rejectsLocalHeaderVsCentralDirectoryMismatch`**
   - **Цель:** Обнаружение расхождения между локальным заголовком и Central Directory (защита от ZIP Masking).
   - **Реализация:** Изменение поля несжатого размера в записи Central Directory при сохранении локального заголовка.
   - **Ожидаемый результат:** `BackupValidationStatus.INVALID`, `archiveStructure == BackupVerificationStatus.INVALID`, `restoreReadiness == BLOCKED`.

4. **`handlesZip64ArchiveSafely`**
   - **Цель:** Проверить безопасную обработку структур расширения ZIP64 (EOCD64 record, EOCD64 locator).
   - **Реализация:** Подача потока с сигнатурами `0x06064b50` и `0x07064b50`.
   - **Ожидаемый результат:** Безопасный парсинг без аварийного падения приложения, корректный отказ при нарушении контракта.

5. **`handlesDataDescriptorCorrectly`**
   - **Цель:** Проверить корректность обработки записей с флагом `bit 3` (Data Descriptor).
   - **Реализация:** Запись через стандартный `ZipOutputStream` (выставляющий Data Descriptor по умолчанию) и проверка через `ZipSecurityAuditor`.
   - **Ожидаемый результат:** `BackupValidationStatus.VALID_WITH_WARNINGS`, `archiveStructure == BackupVerificationStatus.VALID`, `crcIntegrity == BackupVerificationStatus.VALID`.

6. **`rejectsDuplicateEntriesInArchive`**
   - **Цель:** Блокировка архивов с одинаковыми путями файлов.
   - **Реализация:** Запись двух элементов с одинаковым путём `data/map.json`.
   - **Ожидаемый результат:** `BackupValidationStatus.INVALID`, `archiveStructure == BackupVerificationStatus.INVALID`.

7. **`rejectsZipSlipPathTraversal`**
   - **Цель:** Защита от выхода за пределы каталога распаковки через `../`.
   - **Реализация:** Запись пути `../etc/passwd`.
   - **Ожидаемый результат:** `BackupValidationStatus.INVALID`, `archiveStructure == BackupVerificationStatus.INVALID`.

8. **`rejectsZipBombCompressionRatio`**
   - **Цель:** Защита от декомпрессионных бомб (аномальный коэффициент сжатия).
   - **Реализация:** Запись 12 МБ повторяющихся данных с экстремальным коэффициентом сжатия.
   - **Ожидаемый результат:** `BackupValidationStatus.INVALID`, `restoreReadiness == BLOCKED`.

9. **`rejectsSizeIntegerOverflow`**
   - **Цель:** Проверка устойчивости к переполнению целых чисел в полях размера.
   - **Реализация:** Инъекция значения `0x7FFFFFFF` в поле сжатого размера локального заголовка.
   - **Ожидаемый результат:** `BackupValidationStatus.INVALID`, `restoreReadiness == BLOCKED`.

10. **`rejectsExcessiveFileCount`**
    - **Цель:** Защита от перегрузки таблицы файлов (превышение лимита `MAX_ENTRIES`).
    - **Реализация:** Формирование архива со 101 записью в сценарии низкого лимита.
    - **Ожидаемый результат:** `BackupValidationStatus.INVALID`.

11. **`rejectsExcessivelyLongPathOrDepth`**
    - **Цель:** Блокировка архивов со сверхдлинными путями или глубокой вложенностью.
    - **Реализация:** Путь с глубиной вложенности более 15 уровней (`data/a/a/.../journal.json`).
    - **Ожидаемый результат:** `BackupValidationStatus.INVALID`, `archiveStructure == BackupVerificationStatus.INVALID`.

12. **`rejectsEncryptedArchive`**
    - **Цель:** Отклонение зашифрованных архивов (шифрование не поддерживается форматом DIKORA).
    - **Реализация:** Установка бита 0 (традиционное шифрование) в флагах локального заголовка.
    - **Ожидаемый результат:** `BackupValidationStatus.INVALID`, `archiveStructure == BackupVerificationStatus.INVALID`.

### 2.2. Безопасность медиа и изображений

13. **`rejectsCorruptedImageFile`**
    - **Цель:** Блокировка фотографий с повреждёнными или усечёнными заголовками.
    - **Реализация:** Запись фото с усечённым JPEG-заголовком (4 байта вместо валидного SOI/SOF).
    - **Ожидаемый результат:** Исключение при подготовке либо `INVALID` при валидации.

14. **`rejectsImageWithExcessiveDimensionsPixelFlood`**
    - **Цель:** Защита от атак через сверхвысокое разрешение (Pixel Flood / RAM exhaustion).
    - **Реализация:** Формирование бинарного заголовка PNG с объявленными размерами $20\,000 \times 20\,000$ пикселей (400 МП).
    - **Ожидаемый результат:** `inspection.status == BackupVerificationStatus.INVALID`, сообщение об ошибке содержит `pixel flood`.

### 2.3. Целостность контракта и криптографии

15. **`rejectsMalformedManifest`**
    - **Цель:** Блокировка архивов с некорректным или неполным `manifest.json`.
    - **Реализация:** Подмена `manifest.json` на JSON с неизвестным полем формата `format = "UNKNOWN"`.
    - **Ожидаемый результат:** `BackupValidationStatus.INVALID`, `dataContract == BackupVerificationStatus.INVALID`.

16. **`rejectsUnknownVersionInManifest`**
    - **Цель:** Проверка поведения при обнаружении неизвестной старшей версии формата.
    - **Реализация:** Запись `formatVersion = 999` в `manifest.json`.
    - **Ожидаемый результат:** `BackupValidationStatus.UNSUPPORTED_VERSION`, `restoreReadiness == BackupRestoreReadiness.UNSUPPORTED`.

17. **`rejectsSha256MismatchAgainstManifest`**
    - **Цель:** Проверка криптографического контроля целостности содержимого.
    - **Реализация:** Изменение полезной нагрузки `data/weather.json` после формирования манифеста.
    - **Ожидаемый результат:** `BackupValidationStatus.INVALID`, `sha256Integrity == BackupVerificationStatus.INVALID`.
