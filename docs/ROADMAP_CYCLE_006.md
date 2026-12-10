# Roadmap Cycle 006 — Quality, Lifecycle & Reliability

Status: engineering validation passed, device checks outstanding
Issue: [#8](https://github.com/turrope13/DIKORA/issues/8)
Base branch: `roadmap/005-stabilization`
Starting branch: `roadmap/006-quality-lifecycle`
Validated baseline: `54ed99bc4e34b11d32301321ded8988f39b038e4`
Baseline CI: [#307 — success](https://github.com/turrope13/DIKORA/actions/runs/48546165510)

## Baseline evidence

- Unit tests: 621 total, 620 passed, 0 failed, 1 skipped.
- Android Lint: 69 issues, 0 errors/fatal, 51 warnings.
- Packaging guard: zero APK/AAB files created.
- Diagnostics artifact: `dikora-ai-validation-reports`.

## Work plan

1. Retrieve and inspect the CI diagnostics; identify the skipped test and all Lint warnings.
2. Classify Lint findings by correctness, security, compatibility, performance and style. Fix only actionable findings; avoid blanket suppressions.
3. Review planner/journal state restoration, lifecycle transitions, persistence and offline-first guarantees.
4. Add regression tests for any reproducible defects. Add emulator checks only if an emulator is configured and the run can provide actual evidence.
5. Run the existing no-packaging validation workflow on the final source revision.
6. Record evidence, remaining warnings and device-only limitations in `docs/FINAL_ROADMAP_CYCLE_006.md`.

## Acceptance criteria

- Every behavior change is covered by a regression test.
- `:app:testDebugUnitTest` and `:app:lintDebug` pass on the final revision.
- CI confirms no APK/AAB packaging.
- The skipped test is explained; remaining Lint warnings are enumerated or explicitly deferred with rationale.
- No claim of real-device or process-death verification without actual device/emulator evidence.

## Explicit carry-over

The separate cycle 004 validation gap remains outstanding. Cycle 006 does not resolve or reclassify it without separate evidence.

## Инвентаризация исходной ревизии

`53ef2f2` добавляет к проверенной базе только три документа. Gradle включает один
модуль `:app`. AGP 8.7.3, Gradle 8.9, JDK 17, SDK 35. Compose и Room
подключены через `gradle/libs.versions.toml`. Kotlin/JVM-тесты включают Robolectric
и Room. CI проверки отдельно от workflow сборки; исходный push-фильтр
`ai-validation.yml` не включает Cycle 006.

| Зона | Точка входа и локальное состояние |
|---|---|
| Оболочка | MainActivity → DikoraApp, Compose с сохранённой вкладкой и ID переходов |
| Planner | PlannerScreen, снимок SharedPreferences, отдельные избранное, подготовка и связи |
| Journal | JournalScreen, Room v1 с внешними ключами событий и фото, локальные фото и состояние связи с местом |
| Gear и Safety | Собственные снимки SharedPreferences и репозитории |
| Knowledge | Каталог из assets, личное состояние и коллекции отдельно |
| Map | Места и связи посещений, файлы офлайн-карт и маршрутов, локальный viewport |
| Фоновые операции | Room и Dispatchers.IO, экранные coroutine scopes, загрузка карты и модели, резервное копирование |
| Интеграции Planner | ID выезда, места, комплектов, Safety-плана и статьи; отдельное хранение ссылок |
| Регрессии до цикла | PlannerRepositoryTest, JournalRepositoryTest, PlannerTripLinksStoreTest, тесты Gear, Safety и Knowledge |
| Ограничения | Нет устройства в проверочном контуре; разные хранилища не образуют одной транзакции |

[Итоговый отчёт цикла 006](FINAL_ROADMAP_CYCLE_006.md)
