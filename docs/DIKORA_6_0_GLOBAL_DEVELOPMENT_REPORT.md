# DIKORA 6.0 — глобальный отчёт цикла разработки

**Дата:** 5 декабря 2026 (Arena task date).
**Ветка:** `arena/2eba2d1b-dikora` (active).
**HEAD до и после цикла:** `265aefe3bad5165764720b707031685969b83fc1`.
**Статус результата:** безопасный глобальный baseline плюс две локальные исходные правки; это не завершённая DIKORA 6.0 и не Release Candidate.

## 1. Исходное состояние и инвентаризация

До изменений проверены текущий branch/HEAD/Git status, структура app/build/docs/recovery, ключевые архитектурные, data safety, backup, navigation, HOME, map, store, export, manifest и Gradle файлы, список test sources и V1 knowledge catalog.

Наблюдаемый workspace: один модуль Gradle `:app`; 87 Kotlin source файлов в `app/src/main/java`, 20 unit-test source файлов, 1 `androidTest` source. Main bottom navigation — четыре вкладки HOME/DIARY/PLACES/PROFILE; многие остальные возможности — экранные flows/overlays из одного composition root. Room JOURNAL schema v1, разные доменные JSON/SharedPreferences stores и private photo directories. Документ `BACKUP_DESIGN.md` — проект, не реализация full restore. Отдельный SAF export охватывает выбранную запись, не все stores.

В asset `app/src/main/assets/knowledge/catalog-v1.json` обнаружено 23 V1 статьи; все 23 имеют `NEEDS_VERIFICATION`. V2 models/parser/validator/tests существуют, но интеграция V2 в V1 не подтверждена. Weather provider по умолчанию `NotConfiguredWeatherProvider`; COMMUNITY локальный; INTELLIGENCE детерминированный, не LLM.

Recovery inventory показывает наборы этапов 17–25 и pre-restoration reconstructed snapshots. Текущие байты выбранных `Screens.kt`, `PlannerScreen.kt`, `DikoraApp.kt` отличаются от отдельных старых snapshots. Это не повод автоматически восстанавливать более старый файл: source, date/role/hash конкретного snapshot нужно анализировать до каждой будущей правки. Исторические recovery файлы не удалялись/перезаписывались.

На момент первого status-check `README.md` уже был modified; проектные директории/исходники/docs/recovery в Git показывались как untracked. Эти состояния не создавались текущими изменениями и не были staged/committed.

## 2. Реальные исходные изменения этого цикла

### `app/src/main/java/ru/dikora/app/ui/screens/Screens.kt`

Локально усилен HOME/JOURNAL error handling:

- Outings Flow теперь имеет отдельное loading/error состояние; `catch` не даёт исключению потока напрямую покинуть HOME composition.
- Ошибка/начальная загрузка больше не отображается как «активного выезда нет»; HOME показывает состояние чтения и предлагает открыть JOURNAL.
- Пока существующий outing не прочитан успешно, быстрый action не инициирует новый start flow.
- Recent outings и статистика не показывают нулевые показатели при ошибке чтения.
- MAP/Home не показывает «места не сохранены», если места существуют, но не попали в избранные или связанные recent links; выводится реальное количество сохранённых мест.
- Ошибка чтения PlaceVisitStore/недоступность JOURNAL отмечается при расчёте recent MAP места.

Существующая модель, Flow source, Room, IDs, навигационные вкладки и persistence не изменены. Flow retry привязан к существующему `refreshKey`; процессное/Compose UI поведение требует тестов.

### `app/src/main/java/ru/dikora/app/ui/screens/OfflineCenterScreen.kt`

- Исправлено устаревшее сообщение, что MAP basemap provider не подключён.
- Offline Center теперь читает реальный `OfflineMapCatalog` snapshot и отображает количество/объём импортированных файлов и имя активного файла при наличии.
- Состояние остаётся `PARTIAL`, поскольку каталог/reader metadata не доказывают render или coverage. UI явно говорит, что header open не гарантирует полный рендер.
- `loadOfflineCenterData` помечена `suspend`: функция уже вызывала suspend чтения (`captureOfflineSuspend`), а caller запускает её в coroutine context. Это локальная source-level исправительная правка; compilation не запускалась.

Новые кода/модель/permission/dependency/schema не добавлялись. Эти два экрана остаются в существующих boundaries.

## 3. Глобальные статусы продукта

| Область | Фактический статус этого цикла |
|---|---|
| HOME | Усилен source-level JOURNAL Flow failure state; UI/runtime не проверены. |
| JOURNAL | Исходные Room/repository сценарии сохранены; новая схема/миграция не делалась. Полный backup отсутствует. |
| MAP | Сохранены Stage 25.2 Mapsforge candidate path и ограничения; OFFLINE CENTER теперь читает catalog. Map artifact/render/data rights не проверены. |
| GEAR / PLANNER | Аудированы существующие stores, sidecars и stable-ID связи; в этом цикле код не менялся. |
| KNOWLEDGE | V1 23 статей остаются `NEEDS_VERIFICATION`; V2 не подключался. |
| WEATHER | Локальные observations/forecasts остаются отдельными; provider source не подключался. |
| SAFETY | Existing scheduler/manifest рассмотрены; гарантированная доставка не заявлена. |
| COMMUNITY | Локальные profile/drafts не выдаются за опубликованный server feed. |
| INTELLIGENCE | Остаётся deterministic local rules/search; внешняя модель/photo recognition не добавлены. |
| FIELD MODE / GLOBAL SEARCH | Существующие read-first/ID-based контракты сохранены; интеграционные тесты не запускались. |
| Backup/restore | Критический gap: нет полного поколения данных, importer, merge, rollback и process-death recovery. `BACKUP_DESIGN.md` остаётся проектом. |
| Routes / commerce | Нет настоящего route model/engine, billing или monetization; фиктивные элементы не добавлялись. |

## 4. Новая документация этого цикла

1. `docs/DIKORA_6_0_GLOBAL_ARCHITECTURE.md` — реальные owners/storage/navigation и границы, а не целевая фиктивная multi-module схема.
2. `docs/DIKORA_6_0_PRODUCT_STATUS.md` — матрица «source vs static vs tests vs runtime».
3. `docs/DIKORA_6_0_DATA_SAFETY.md` — stores, private media, cross-store risks, recovery history и честный backup gate.
4. `docs/DIKORA_6_0_RELEASE_READINESS.md` — observed app identity, permissions, licensing, signing and RC checklist.
5. `docs/DIKORA_6_0_TEST_STRATEGY.md` — существующие test sources, prioritized test matrix и cross-module acceptance plan.
6. `docs/DIKORA_6_0_KNOWN_LIMITATIONS.md` — непроверенные/неподдержанные claims и продуктовые ограничения.
7. `docs/DIKORA_6_0_GLOBAL_DEVELOPMENT_REPORT.md` — этот copyable report.

Новых Kotlin data files в этом цикле нет. Все новые документы самостоятельные; кода/gradle dependency они не требуют.

## 5. Recovery copies и SHA-256

Перед редактированием каждого изменённого existing Kotlin file созданы точные копии в `recovery/stage-6-0-pre-edit/`. Backup hashes проверены с файлами-копиями; post hashes записаны в `SHA256SUMS-post-edit.txt`.

```text
Pre-edit SHA-256 — source → backup
5c44e8d89ec67933b51c7a4834ebdd0755b9468bc009b0c537728665b1c17aae
  app/src/main/java/ru/dikora/app/ui/screens/OfflineCenterScreen.kt
  → recovery/stage-6-0-pre-edit/app/src/main/java/ru/dikora/app/ui/screens/OfflineCenterScreen.kt.pre-edit

df83df6230d17345bd6520d3a156003b0b3ee92bc907eb7698d1e420914f7998
  app/src/main/java/ru/dikora/app/ui/screens/Screens.kt
  → recovery/stage-6-0-pre-edit/app/src/main/java/ru/dikora/app/ui/screens/Screens.kt.pre-edit
```

```text
Post-edit SHA-256
58b9c64db4e45d307d002fb2f0adc684064f596a4fc5c57c553ac4ca0ec9c6af  app/src/main/java/ru/dikora/app/ui/screens/OfflineCenterScreen.kt
653002f0939f26171c504f435c99bb1fb159a9e316befa3bc618397bf5e02d31  app/src/main/java/ru/dikora/app/ui/screens/Screens.kt
```

SHA manifest: `recovery/stage-6-0-pre-edit/SHA256SUMS-post-edit.txt`. Предыдущие `recovery/stage-*` каталоги сохранены.

## 6. Статические проверки

- Branch/HEAD проверены до/после; HEAD не изменился.
- Pre-edit copy bytes сравнены с исходниками; обе хеш-суммы совпали.
- Diff текущих двух файлов с текущими recovery copies просмотрен: изменения локализованы; крупные файлы не переписывались.
- `git diff --check` вернул без whitespace ошибок для tracked diff; отдельный trailing-whitespace scan изменённых Kotlin files, семи новых документов и recovery manifests чистый.
- Проверены manifest source permissions: coarse/fine location, POST_NOTIFICATIONS, RECEIVE_BOOT_COMPLETED; source manifest не содержит INTERNET. Это не заменяет merged-manifest/runtime network audit.
- Проверен V1 asset count/status: 23 статьи, все `NEEDS_VERIFICATION`.
- Recovery source/snapshot hashes для крупных файлов сравнены; mismatches описаны как snapshots разных этапов, не использовались для замены текущих исходников.

Эти пункты — статические. Ни один не доказывает корректность сборки или поведение на устройстве.

## 7. Тесты

- Обнаружено 20 Kotlin source файлов в `app/src/test` (включая `KnowledgeV2Fixtures`, который является test support, а не тестовым классом) и 1 `androidTest` source.
- Подготовлена карта unit/repository/Room/UI/cross-module/offline/privacy/backup tests в `DIKORA_6_0_TEST_STRATEGY.md`.
- В этом цикле новых тестовых исходников не добавлялось.
- Gradle, KSP, compile, test, lint, assemble/APK, CI и GitHub Actions не запускались по строгому запрету пользователя. Тесты не заявляются прошедшими.

## 8. Сохранённые пользовательские данные и форматы

Этот цикл не менял `JournalDatabase` entities/version/IDs, SharedPreferences keys/snapshot formats, existing JSON/export version, `PlaceVisitStore` semantics, photo paths, map catalog format, network permissions, navigation tabs или release version. Не удалены и не переименованы никакие файлы. Никакой route/AI/backend/map/weather service или API key не добавлен.

## 9. Git и действия

На финальном status check: ветка `arena/2eba2d1b-dikora`, HEAD `265aefe3bad5165764720b707031685969b83fc1`, 257 status entries. `README.md` остаётся pre-existing modified; множество project/source/docs/recovery paths отображаются как untracked в этом workspace. Git status не равен списоку diff относительно HEAD для этих untracked файлов; не делалось staging/commit/push/checkout/switch/reset/clean/rebase/merge/PR. Никакие untracked files не удалялись.

## 10. Риски и следующий план

### P0 — сохранность и базовая доказуемость

1. В отдельном разрешённом build cycle получить Gradle/KSP baseline; не менять Room schema до сохранения реальной schema v1 и explicit migration plan.
2. Спроектировать, затем реализовать full backup archive/import с проверкой до изменения active data, storage generation, rollback и failure-injection tests. Пока не обещать device recovery.
3. Проверить все межхранилищные photo/link cleanup paths на repeated refs, failed readback и process interruption.
4. Выполнить HOME/Offline Center Compose error-isolation tests; добавить status/retry tests для новых JOURNAL Flow states.

### P1 — реальные возможности и интеграции

5. Проверить Mapsforge dependency/API compile и права/coverage реальной выбранной карты на устройстве в offline режиме; не включать карту в приложение без разрешения.
6. Проверить PLANNER↔JOURNAL↔GEAR historical isolation, FIELD MODE return context, GLOBAL SEARCH large-history memory limits и WEATHER stale-source UX.
7. Составить KNOWLEDGE редакционную проверку/источники, но оставить исходные 23 статуса без фактической ревизии.
8. Доработать release privacy/data map, merged permissions, dependency license/SBOM и legal review. Не делать юридическое заключение самостоятельно.

### P2 — только после стабилизации

9. Рассмотреть route geometry/import только при наличии корректной модели, licensed map inputs и настоящей map-render path.
10. Оценивать multi-module split, font/adaptive icon/accessibility work, performance paging и monetization только по подтверждённым проблемам/продуктовому решению.

**Отдельного разрешения потребуют:** все запрещённые в этом цикле Gradle/KSP/build/test/lint/APK/CI/GitHub Actions действия; любые Git history/staging/push/PR операции; создание платных сервисов/API, release signing/upload, Google Play публикация, облачный AI, карта/погодный provider, schema migration или полный restore implementation, который меняет/переносит пользовательские stores.
