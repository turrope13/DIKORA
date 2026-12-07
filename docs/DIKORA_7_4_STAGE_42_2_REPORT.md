# DIKORA 7.4 — STAGE 42.2: ОТЧЁТ О ФИНАЛЬНОМ УСИЛЕНИИ ХРАНИЛИЩА ФОТОГРАФИЙ (JOURNAL PHOTO STORAGE FINAL HARDENING)

**Дата:** 2026-12-05  
**Статус:** Выполнено  
**Ветка:** `arena/2eba2d1b-dikora`  
**Модуль:** `JOURNAL` (`ru.dikora.app.data.journal`)

---

## 1. Устранённые дефекты (по результатам аудита STAGE 42.1)

1. **Дефект 1 (P2) — Рассинхронизация MIME и расширения:**
   - Ранее формат определялся до декодирования по `resolver.getType(uri)`, что приводило к сохранению PNG/WebP как JPEG с расширением `.jpg` при отсутствии метаданных источника.
   - **Исправление:** Формат и расширение теперь определяются **после** прохода `BitmapFactory.Options(inJustDecodeBounds = true)` по полю `options.outMimeType`. Введён строгий whitelist поддерживаемых типов (`image/jpeg`, `image/png`, `image/webp`, `image/gif`, `image/heic`, `image/heif`). Несоответствующие или неподдерживаемые форматы отклоняются с исключением. В базу данных Room и в имя файла попадают строго согласованные данные.

2. **Дефект 2 (P2) — Накопление аварийных `.tmp` файлов:**
   - При `SIGKILL` операционной системы временные файлы `.tmp` оставались в каталоге `journal_photos/`.
   - **Исправление:** Реализован метод `cleanupStaleTempFiles(maxAgeMs = 30 минут)`. Метод безопасно запускается при инициализации хранилища (`init {}`), проверяет формат имени по строгому регулярному выражению UUID (`TEMP_FILE_REGEX`), удаляет только файлы старше 30 минут и никогда не затрагивает активную запись или пользовательские фотографии.

3. **Дефект 3 (P3) — Уязвимости в проверке имён файлов `isSafeFileName`:**
   - **Исправление:** Метод `isSafeFileName` усилен: запрещены пустые имена, символы `/`, `\`, `..`, расширения `.tmp` и `.finalizing`. Разрешены только расширения из белого списка (`jpg`, `jpeg`, `png`, `webp`, `gif`, `heic`, `heif`). Добавлена проверка канонического пути `canonicalFile.parentFile == directory.canonicalFile`. Методы `file()` и `delete()` изолированы от служебных файлов.

4. **Дефект 4 (P3) — Небезопасный fallback при отказе `renameTo()` и риск перезаписи:**
   - **Исправление:** 
     - Добавлена превентивная проверка коллизии: если `targetFile.exists()`, выбрасывается исключение, и существующая фотография гарантированно не перезаписывается.
     - Fallback-копирование ведётся в промежуточный изолированный файл `${targetFile.name}.finalizing` с непрерывным контролем дискового пространства (`MIN_FREE_SPACE_BYTES`).
     - При любых ошибках промежуточный `.finalizing` файл немедленно удаляется, исключая появление видимых «битых» или частичных файлов.

---

## 2. Архитектура безопасной финализации

```
[Поток ContentResolver]
       │
       ▼ (контроль 20 МБ + 50 МБ резерва диска)
[${UUID}.tmp] ──(fsync)──► [BitmapFactory.inJustDecodeBounds]
                                   │
                         (MIME Whitelist check)
                                   │
                                   ▼
                       [Проверка коллизии targetFile]
                                   │
                 ┌─────────────────┴─────────────────┐
                 │                                   │
           (temp.renameTo)                   (fallback failed)
                 │                                   │
                 ▼                                   ▼
           [targetFile]                  [${UUID}.finalizing]
                 │                                   │
             (Успех)                        (проверка места + fsync)
                 │                                   │
                 ▼                                   ▼
         [StoredJournalPhoto]             (rename to targetFile)
```

---

## 3. Разработанные модульные тесты

В файле `app/src/test/java/ru/dikora/app/data/journal/InternalJournalPhotoStoreTest.kt` реализовано 16 сценариев (включая 10 новых целевых):

1. `successfulCopyOfValidImage_createsFileInPrivateStorageAndCleansTemp`
2. `copyExceeding20Megabytes_isRejectedDuringStream_andCleansUp`
3. `emptyFile_isRejected_andCleansUp`
4. `invalidNonImageContent_isRejectedByImageDecoder_andCleansUp`
5. `fileAccess_blocksPathTraversalAttacks`
6. `delete_onlyDeletesWithinPrivateDirectoryAndIgnoresTraversal`
7. `pngWithMissingMimeAtSource_resolvesCorrectFormatAndMime`
8. `webpFormat_resolvesCorrectMimeAndExtension`
9. `exact20Megabytes_isAccepted`
10. `twentyMegabytesPlusOneByte_isRejected`
11. `fileMethod_rejectsTmpExtension`
12. `deleteMethod_ignoresTmpFiles`
13. `cleanupStaleTempFiles_deletesOrphanedTempFilesOlderThanThreshold`
14. `cleanupStaleTempFiles_doesNotTouchActiveTempFilesOrNormalPhotos`
15. `collision_doesNotOverwriteExistingPhoto`
16. `fallbackFailure_doesNotLeavePartialTargetFile`

---

## 4. Гарантии сохранности данных

- **Существующие фотографии:** Никакие операции очистки или финализации не затрагивают файлы с расширениями `.jpg`, `.png`, `.webp` и т.д.
- **UUID и база Room:** Схема БД, миграции и идентификаторы не изменялись.
- **Ограничения этапа:** Сборки, коммиты, PR, запуск тестов и Lint не производились согласно правилам STAGE 42.2.
