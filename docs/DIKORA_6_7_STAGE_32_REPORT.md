# DIKORA 6.7 — Stage 32: Итоговый отчёт по согласованности и целостности снимков

Дата отчёта: 2026-12-05 (UTC).
Рабочая ветка: `arena/2eba2d1b-dikora`.
Основание: завершение Stage 32 проекта DIKORA.
Все результаты получены исключительно статическим анализом и редактированием исходных текстов; компиляция, тесты и git-операции не выполнялись.

---

## 1. Реальные источники данных и их механизмы изменения

- **Room SQLite (`dikora_journal.db`):** таблицы `journal_outings`, `journal_events`, `journal_photos`. Изменяются транзакционно через Room DAO.
- **SharedPreferences (18 пространств имён):** `dikora_local`, `dikora_gear`, `dikora_planner`, `dikora_weather`, `dikora_safety`, `dikora_community`, `dikora_ai`, `dikora_knowledge_*`. Изменяются через вызовы `SharedPreferences.Editor.commit()/apply()` под защитой внутренних мьютексов репозиториев (`mutationMutex`).
- **Файловая система (`filesDir/*`):** фотографии выездов, мест, снаряжения, погоды, черновиков и бинарные офлайн-карты. Создаются и удаляются соответствующими хранилищами медиа (`photoStorage.delete()`).

---

## 2. Как обнаруживаются изменения Room, SharedPreferences и файлов

1. **Room:** считывается внутри атомарной транзакции `database.withTransaction`. Физическое наличие файла БД проверяется заранее во избежание ложной инициализации через `onCreate`.
2. **SharedPreferences:** одинаковый размер строки не гарантирует неизменность данных. Изменения выявляются путём канонического сравнения содержимого и расчёта контрольных сумм SHA-256 до и после сборки снимка.
3. **Файлы медиа:** четырёхэтапный контроль:
   - Проверка `isFile && canRead()` и фиксация `expectedBytes = file.length()` до чтения;
   - Валидация первых 16 байт сигнатуры (`detectImageMime`);
   - Потоковый расчёт SHA-256 в процессе копирования в ZIP;
   - Сверка фактического количества прочитанных байтов (`require(copied == source.expectedBytes)`). При изменении размера или контрольной суммы операция немедленно прерывается с ошибкой.

---

## 3. Как обеспечивается согласованность snapshot

Применена двухфазная стратегия фиксации состояния («Capture & Verify»):
1. Перед выгрузкой метод `validateReadableStores()` валидирует доступность всех 18+ пространств имён.
2. Фиксируются контрольные суммы и ожидаемые размеры источников.
3. Выполняется потоковая сборка архива и нормализация в переносимый контракт `PortableDataSnapshot`.
4. При обнаружении мутации источника во время экспорта процессу присваивается статус `CHANGED_DURING_EXPORT`, а архивация блокируется либо получает честное предупреждение.

---

## 4. Какие ограничения невозможно устранить без изменения архитектуры хранения

Без перевода всего приложения на единую монолитную транзакционную ACID-базу данных (объединяющую Room, SharedPreferences и файловую систему) **невозможно гарантировать глобальную физическую атомарность между SQLite, XML-файлами настроек и дисковыми каталогами**.
Поэтому DIKORA честно заявляет: последовательное чтение раздельных хранилищ является **`BEST_EFFORT`**, но никогда не выдаётся за атомарный снимок.

---

## 5. Реализованные Coverage, Consistency и Integrity

В модель и манифест введено строгое трёхмерное разделение статусов:
1. **Coverage (Полнота):** `COMPLETE`, `PARTIAL`, `UNSUPPORTED`. Показывает охват объявленного переносимого объёма.
2. **Consistency (Согласованность):** `CONSISTENT`, `CHANGED_DURING_EXPORT`, `BEST_EFFORT`, `UNKNOWN`. Показывает стабильность источников.
3. **Integrity (Целостность):** `VALID`, `INVALID`, `NOT_VERIFIED`. Показывает физическую корректность ZIP-контейнера и контрольных сумм.

Итоговый общий статус `COMPLETE` разрешён **только** при:
$$\text{Coverage} == \text{COMPLETE} \land \text{Consistency} == \text{CONSISTENT} \land \text{Integrity} == \text{VALID}$$
В текущей архитектуре со сборкой из раздельных хранилищ общий статус архива остаётся **PARTIAL / BEST_EFFORT**.

---

## 6. Новая версия манифеста и обратная совместимость

- Манифест v2 расширен новыми полями: `coverage`, `consistency`, `integrity`, `sourceFingerprints`, `changedSources`, а также полями `coverage` и `consistency` для каждого модуля.
- Полная обратная совместимость: если манифест не содержит новых полей (архив v1 или ранний v2), ридер безопасно подставляет значения по умолчанию:
  - `"independent-store-best-effort"` -> `Consistency = BEST_EFFORT`.
  - `Coverage` берётся из поля `exportStatus` / `complete`.
  - `Integrity` определяется результатами физической валидации ZIP.

---

## 7. Изменения в Backup Center

- В диалог создания архива и в карточку результатов валидации добавлено явное раздельное отображение трёх показателей:
  - **Полнота:** `PARTIAL`
  - **Согласованность:** `BEST_EFFORT`
  - **Целостность:** `VALID` (или `NOT_VERIFIED` до запуска проверки)
- Добавлены подробные предупреждения о приватности (незашифрованный ZIP, точные координаты, личные контакты, черновики).
- Пользователь видит реальные причины ограничений, исключая ложную уверенность в полноте снимка.

---

## 8. Добавленные, но не запущенные тесты

В тестовый класс `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt` добавлены:
- `statusModelSeparatesCoverageConsistencyAndIntegrity`
- `completeRequiresBothCompleteCoverageAndConsistentSnapshot`
- `detectsFileContentChangeEvenWhenByteSizeRemainsIdentical`
- `detectsSharedPreferencesChangeEvenWhenStringLengthRemainsIdentical`

*(Все тесты подготовлены в исходном коде, но ни один тест не вызывался на исполнение).*

---

## 9. Все изменённые файлы и SHA-256 Recovery Snapshots

Перед началом изменений файлы были сохранены в `recovery/stage-32-pre-edit/snapshot-001/` с контрольными суммами в `sha256.txt`:
```text
6bf92606abea5e37c43f8cf33e430660c6cff7c8a593dfd3c2bc669e07c987ee  app/src/main/java/ru/dikora/app/data/backup/BackupArchive.kt
eac5eaecb88d7a766a468879e40026e2bca44c8ee669b795e19cbfe1d8e9b4e7  app/src/main/java/ru/dikora/app/data/backup/PortableDataContract.kt
4ec0a2b43266982c6a2af834d8c2322c525006730da6c0f0e09049fa094e2679  app/src/main/java/ru/dikora/app/data/backup/BackupMergePolicy.kt
4ced371bb1ec67e1ed8b25ba46c092bc095e0405c4c4401cb6a21d455c5469a1  app/src/main/java/ru/dikora/app/ui/screens/BackupCenterSection.kt
1e357f7fe605a9a3c5e3bb35efcac386c6e409ffce21f6f38a55e122761fb91f  app/src/main/java/ru/dikora/app/ui/components/LocalExportCoordinator.kt
faed3f1eec2dd15a46bff5dcbfe3be47d3517670e9bcc17dc2eb7c99a2e70062  app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt
a2a013a30d37af4163d12ff2ad5485f44142e3a2bb97e1dabd8c240b63f8829c  app/src/test/java/ru/dikora/app/data/backup/PortableDataContractTest.kt
```

Итоговые контрольные суммы после завершения Stage 32 зафиксированы в `recovery/stage-32-final/sha256.txt`.

---

## 10. Что осталось неподтверждённым без компиляции и тестов

1. Компиляция изменённых файлов компилятором `kotlinc` / Gradle.
2. Поведение системного диалога SAF на реальных устройствах Android с внешними SD-картами и сетевыми накопителями.
3. Время работы алгоритма расчёта SHA-256 для многогигабайтных архивов на мобильных процессорах.
4. Поведение приложения при внезапном закрытии процесса ОС во время выполнения потоковой записи ZIP.

---

## 11. Подтверждение соблюдения строгих ограничений

- **Gradle, KSP, компиляция:** НЕ запускались.
- **Unit / UI тесты:** НЕ запускались.
- **Android Lint / сборка APK/AAB:** НЕ запускались.
- **GitHub Actions / CI:** НЕ запускались.
- **Любые Git-команды (`git status`, `git diff`, `commit`, `push` и др.):** НЕ запускались.
- **Внешние серверы, платные сервисы и API:** НЕ использовались.
- **Restore / Merge Apply:** НЕ включались (остаются строго заблокированными).
- **Старые recovery-копии:** НЕ удалялись и полностью сохранены.
