# DIKORA 6.5 — Stage 30: Покрытие и статус тестов экспорта

Дата анализа: 2026-12-05 (UTC). Статический аудит исходного кода тестов.

## 1. Обзор тестовых наборов

Тестовая спецификация экспортного слоя сосредоточена в двух основных файлах:
- `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt`
- `app/src/test/java/ru/dikora/app/data/backup/PortableDataContractTest.kt`

Дополнительные тесты точечного экспорта записей находятся в `app/src/test/java/ru/dikora/app/data/export/DikoraExportFormatTest.kt` и `LocalExportCoordinatorTest.kt`.

## 2. Перечень подготовленных сценариев

### Слой архивирования (`BackupArchiveTest.kt`)
1. `createsAndValidatesV2ArchiveWithPortableContract`: проверка полного цикла сборки архива v2, наличия `manifest.json` и `portable-data.json`, подсчёта записей и статуса `PARTIAL`.
2. `rejectsManifestV2StableIdSummaryThatDisagreesWithPortableContract`: отклонение манифеста при рассинхронизации списка stable IDs с телом контракта.
3. `readsLegacyManifestV1AsPartialWithoutPortableContract`: совместимость с архивами версии v1 при чтении.
4. `rejectsChangedPayloadWhenSha256DoesNotMatchManifest`: выявление модификации байтов payload по контрольной сумме SHA-256.
5. `reportsNewerArchiveVersionAsUnsupportedBeforeRestore`: возврат статуса `UNSUPPORTED_VERSION` при встрече неизвестной будущей версии формата.
6. `rejectsZipSlipBeforeReadingPayload`: защита от Path Traversal / Zip Slip (`../outside.json` и абсолютные пути).
7. `rejectsDuplicateSourcePathsInsteadOfProducingAnArchive`: запрет дубликатов путей в архиве.
8. `rejectsArchiveWhenManifestReferencesMissingPhotoEntry`: отказ при отсутствии заявленного файла медиа.
9. `rejectsCorruptedImageSignatureInArchivePhoto`: проверка отбраковки файлов с битой сигнатурой (магическими байтами).
10. `archiveWriterStreamsWithoutBufferingWholeArchiveInMemory`: проверка потоковой записи в выходной поток.

### Слой контракта данных и связей (`PortableDataContractTest.kt`)
1. `exportsMapPlacesWithCoordinatesCategoryAndPositionsMediaReferences`: проверка сохранения точных координат, категории `OTHER`, сохранения stable IDs и детерминированной позиции `position` у медиа.
2. `relationshipValidatorReportsMissingTargetsAndOrphanSourcesWithoutDeletingEdges`: фиксация статусов `TARGET_MISSING` и `SOURCE_MISSING` для осиротевших связей без их удаления.
3. `reportsDuplicateEdgesAndForbiddenCycles`: детекция дубликатов рёбер и обнаружение запрещённых циклов в графе связей.
4. `contractRoundTripRetainsModuleStatusesMediaAndRelationshipIds`: проверка JSON сериализации и десериализации контракта без потерь.
5. `mergePlannerReportsIdenticalAndConflictingRecordsWithoutMutation`: анализ переносимых записей на совпадение и конфликт строго в режиме read-only без применения изменений.
6. `mergePreviewOrderIsStableAcrossInputOrdering`: детерминированность порядка записей в анализе слияния.
7. `mergePlannerRecognizesSamePhotoBytesAcrossDifferentLocalPaths`: сопоставление одинаковых фотографий по SHA-256 независимо от локального имени файла.
8. `restoreGateRemainsDisabledWithoutTransactionAndRollbackEvidence`: блокировка операции восстановления (`PortableRestoreGate.assess(null) == UNSUPPORTED`).
9. `builderMarksMissingRequiredModuleUnsupportedRatherThanInventingData`: перевод отсутствующего обязательного модуля в `UNSUPPORTED` вместо генерации фиктивных данных.
10. `plannerArraySnapshotExportsNestedChecklistAndPreparationWithCompositeStableIds`: проверка составных стабильных ID для вложенных пунктов плана и подготовки.
11. `journalSidecarFavoritesAndPlaceLinksBecomeDiagnosedRelationships`: диагностика связей sidecar-хранилищ журнала с местами и избранным.
12. `communityDraftRetainsExplicitReferencesAndCleansLocalPhotoNames`: очистка локальных имён фото из DTO черновиков и замена их на ссылки mediaId.
13. `intelligenceAdapterSeparatesMessagesAndRetainsSourcesAndRating`: сохранение оценок, обоснований и источников сообщений ИИ.
14. `duplicateContentWithDifferentLocalNamesUsesSameContentIdentity`: объединение файлов с одинаковым SHA-256 под единым `mediaId`.
15. `validatorFlagsMediaWithUnknownOwnerRecord`: выявление медиафайлов без подтверждённого владельца (`missing owner record`).
16. `validatorRequiresDeterministicPositionForOrderedMedia`: проверка валидатором корректности и неотрицательности позиций упорядоченных фото.

## 3. Статус выполнения тестов

**ВНИМАНИЕ:** В полном соответствии с правилами и инструкциями Stage 30, **ни один тест не запускался**. Компилятор JUnit, Gradle runner, Android instrumentation и Lint не вызывались. Все приведённые тестовые исходники являются валидными с точки зрения статического анализа синтаксиса и сигнатур Kotlin, но фактическое подтверждение их прохождения на рантайме в рамках данной сессии отсутствует.
