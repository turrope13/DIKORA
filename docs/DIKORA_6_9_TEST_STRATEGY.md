# DIKORA 6.9 — Stage 34: Стратегия тестирования Restore Preview

Дата анализа: 2026-12-05 (UTC).
Статический аудит тестовых наборов.

---

## 1. Подготовленные сценарии валидации

В тестовом файле `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt` подготовлен полный спектр проверок Restore Preview и верификатора:

1. **`restorePreviewProvidesFiveDimensionalStatusSeparation`:**
   - Проверяет корректное формирование пяти независимых статусов:
     - `Archive Integrity = VALID`
     - `Format Compatibility = SUPPORTED`
     - `Data Coverage = PARTIAL`
     - `Relationship Integrity = VALID`
     - `Restore Readiness = READY_FOR_FUTURE_IMPLEMENTATION`
2. **`restoreReadinessIsBlockedWhenIntegrityIsInvalid`:**
   - Подтверждает, что нарушение целостности архива немедленно блокирует готовность (`Restore Readiness = BLOCKED`).
3. **`validationRejectsDuplicateZipEntries`:**
   - Проверяет отбраковку архива, содержащего дублирующиеся имена записей ZIP.
4. **`rejectsZipSlipBeforeReadingPayload`:**
   - Проверяет защиту от атак Path Traversal (`../outside.json`) до чтения тела записи.
5. **`rejectsChangedPayloadWhenSha256DoesNotMatchManifest`:**
   - Подтверждает выявление модификации данных по контрольной сумме SHA-256.
6. **`rejectsCorruptedImageSignatureInArchivePhoto`:**
   - Проверяет отказ при наличии недопустимой сигнатуры изображения.
7. **`rejectsArchiveWithDiscrepantManifestCounts`:**
   - Проверяет выявление расхождения счётчиков манифеста и контракта.
8. **`safFailureLeavesStateConsistentWithoutFalseSuccess`:**
   - Проверяет корректную обработку отказа провайдера SAF без ложного успеха.

---

## 2. Статус выполнения тестов

**ПРЕДУПРЕЖДЕНИЕ:** В строгом соответствии с требованиями Stage 34, **ни один тест не запускался**. Юнит-тесты JUnit, сборка Gradle, Lint и Android instrumentation не выполнялись. Все тестовые исходники подготовлены в виде чистого, синтаксически выверенного кода Kotlin.
