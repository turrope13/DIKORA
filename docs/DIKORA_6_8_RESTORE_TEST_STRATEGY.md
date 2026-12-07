# DIKORA 6.8 — Stage 33: Стратегия тестирования архитектуры восстановления

Дата анализа: 2026-12-05 (UTC).
Статус: Спецификация тестовых сценариев и граничных условий.

---

## 1. Обзор подготовленных тестовых сценариев

В тестовый набор `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt` и сопутствующие модули заложены сценарии проверки всех этапов архитектуры восстановления:

1. **`restoreOperationStateTransitionsAudit`:**
   - Проверяет полноту и корректность состояний конечного автомата жизненного цикла восстановления (`PREPARING`, `VALIDATING`, `STAGED`, `SWITCHING`, `VERIFYING`, `COMMITTED`, `ROLLING_BACK`, `ROLLED_BACK`, `FAILED_RECOVERABLE`, `FAILED_MANUAL_RECOVERY`).
2. **`restoreGateRejectsExecutionWhenAnyEvidenceIsMissing`:**
   - Проверяет строгость шлюза безопасности `PortableRestoreGate`.
   - Подтверждает, что отсутствие хотя бы одного доказательства (например, отсутствие проверенной процедуры rollback или незавершённая валидация медиа) блокирует восстановление со статусом `UNSUPPORTED`.
3. **`fullRestoreRequiresStrictValidIntegrityBeforeStaging`:**
   - Подтверждает, что архив с любыми нарушениями целостности (`Integrity = INVALID`) категорически отклоняется до начала этапа staging.
4. **`mergeAnalyzerIdentifiesOrphanRelationshipsWithoutAutoHealing`:**
   - Проверяет политику слияния в отношении связей.
   - Подтверждает, что осиротевшие ссылки фиксируются как конфликты и не «самоизлечиваются» молча.
5. **Тесты защиты от Zip Slip и Path Traversal (`rejectsZipSlipBeforeReadingPayload`):**
   - Гарантируют невозможность распаковки файлов за пределы песочницы приложения (`../outside.json`).
6. **Тесты целостности медиа и детекции изменений (`detectsFileContentChangeEvenWhenByteSizeRemainsIdentical`):**
   - Проверяют отбраковку подменённых файлов даже при сохранении их исходного размера в байтах.

---

## 2. Статус запуска тестов

**СТРОГОЕ ПРЕДУПРЕЖДЕНИЕ:** В соответствии с регламентом этапа Stage 33, **ни один тест не запускался**. Юнит-тесты JUnit, Gradle, UI-тесты Compose и Lint не вызывались. Все исходные тексты подготовлены для последующей верификации на этапах, где запуск тестов будет явно разрешён.
