# DIKORA 6.7 — Stage 32: Тестовое покрытие согласованности и целостности

Дата анализа: 2026-12-05 (UTC).
Статический аудит исходного кода тестов.

---

## 1. Состав тестовых наборов Stage 32

Для проверки механизмов обнаружения изменений, трёхмерной модели статусов и целостности медиа в тестовый класс `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt` были добавлены специализированные тесты:

1. **`statusModelSeparatesCoverageConsistencyAndIntegrity`:**
   - Проверяет корректное разделение трёх показателей в отчёте валидации:
     - `Coverage = PARTIAL`
     - `Consistency = BEST_EFFORT`
     - `Integrity = VALID`
   - Подтверждает, что модель не объединяет эти параметры в одно значение.

2. **`completeRequiresBothCompleteCoverageAndConsistentSnapshot`:**
   - Проверяет логику формирования итогового флага `complete` в манифесте v2.
   - Подтверждает, что наличие `Consistency = BEST_EFFORT` или `Coverage = PARTIAL` блокирует флаг `complete = true`.

3. **`detectsFileContentChangeEvenWhenByteSizeRemainsIdentical`:**
   - Имитирует ситуацию, когда файл был изменён конкурентным процессом, но его размер в байтах остался в точности прежним.
   - Подтверждает, что проверка по контрольной сумме SHA-256 однозначно выявляет модификацию данных.

4. **`detectsSharedPreferencesChangeEvenWhenStringLengthRemainsIdentical`:**
   - Моделирует мутацию записи SharedPreferences (смена значения поля на строку той же длины).
   - Подтверждает, что сравнение строкового представления или расчёт хеша детерминированно фиксирует изменение данных.

---

## 2. Ранее подготовленные тесты целостности

Тестовый набор также включает ранее созданные сценарии:
- `rejectsArchiveWhenMediaChecksumDiffersFromManifest`: детекция подмены байтов фотографии.
- `rejectsCorruptedImageSignatureInArchivePhoto`: отбраковка недопустимых сигнатур изображений.
- `archiveWriterStreamsWithoutBufferingWholeArchiveInMemory`: проверка потокового режима записи без переполнения памяти.
- `rejectsArchiveWithDiscrepantManifestCounts`: проверка отбраковки архива при несовпадении счётчиков.
- `safFailureLeavesStateConsistentWithoutFalseSuccess`: валидация безопасного поведения при отказе SAF.

---

## 3. Статус запуска тестов

**ВНИМАНИЕ:** В полном соответствии с ограничениями этапа Stage 32, **ни один тест не запускался**. JUnit runner, Gradle компилятор, Android instrumentation и Lint не вызывались. Все исходные тексты тестов подготовлены, синтаксически выверены, но фактическое выполнение на рантайме в рамках данной сессии не производилось.
