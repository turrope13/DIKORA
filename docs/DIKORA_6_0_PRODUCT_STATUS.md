# DIKORA 6.0 — продуктовый статус по возможностям

**Дата среза:** 5 декабря 2026. **Ветка:** `arena/2eba2d1b-dikora`, HEAD `265aefe3bad5165764720b707031685969b83fc1`.

Этот документ отделяет наличие кода от статической проверки, выполнения тестов, сборки и устройства. **В Stage 6.0 эти исходники не компилировались и тесты не запускались.** «Есть реализация» ниже означает только, что соответствующие модели/классы/UI найдены в текущем workspace.

## Статусы

- **В исходниках** — код/экран/контракт найден.
- **Статически просмотрено** — прочитан конкретный участок/сопоставлен с соседними моделями; это не подтверждение компиляции.
- **Тесты есть** — test source присутствует; их запуск в этом цикле запрещён.
- **Скомпилировано / тесты пройдены / устройство** — нет такого подтверждения для текущего снимка.
- **Заблокировано** — реальный внешний источник/сервис/проверка отсутствует; не изображать как доступное.

## Матрица продукта

| Область | Что реально существует | Статический статус | Существенные ограничения / следующий gate |
|---|---|---|---|
| HOME | Персональная read-only панель в `Screens.kt`: текущий выезд, планы, подготовка, места/избранное, погода, safety, knowledge, community и локальные insights; быстрые действия и поиск. | В этом цикле HOME JOURNAL Flow получил `catch`, loading/error state и защиту от ложного zero-state; existing sidecar statuses не все одинаково видны. Изменение статическое, UI tests отсутствуют. | Не заявлять home error isolation полной до UI-проверки error isolation по каждому source и подтверждения поведения после refresh/process recreation. |
| JOURNAL | Room outing/event/photo models, repository, ручные start/pause/resume/complete, события и прикреплённые фото; один активный/paused slot; избранное и links. | Основные классы есть; schema v1. Имеются repository/export/history tests source. | Не проверены crash recovery, DB migration, multi-store photo rollback на устройстве. История факта отдельно от плана. |
| MAP | Приватная библиотека мест, координаты/категории/favorite/photos; SAF catalog Mapsforge, header check, activation/removal; `MapsforgeMapProvider`; one-shot GPS и сохранение viewport. | MAP/Offline Center wiring статически рассмотрен; Stage 25.2 были подготовлены мап-acceptance tests. | Ни одной карты/лицензии/настоящего render/device проверки нет. Нет route geometry, импортируемых маршрутов или навигационного движка. Header check не доказывает tile render. |
| GEAR | Локальный инвентарь, комплекты, избранное, обслуживание, фото; репозиторий и отдельные sidecars. | Models/store/repository и `GearRepositoryTest` source найдены. | Нет проверки полного цикла history/analytics на устройстве; planned preparation не считать actual gear use. |
| PLANNER | Локальные планы, статусы/даты, checklist, gear kit references, favorites, explicit link stores к модулям; несколько выездов могут быть связаны с планом. | Repository, UI `PlannerScreen`/`PlannerWorkspace`, tests source; интеграции отражены в FIELD MODE/AI/Search. | Нет независимого календарного notification/remote sync. Полный edit/delete/reopen сценарий не выполнен вручную. |
| KNOWLEDGE V1 | 23 встроенные статьи, личные записи/favorites/saved offline, коллекции/поиск. | JSON asset фактически содержит 23 статьи; все 23 имеют `NEEDS_VERIFICATION`. Repository/collection tests source есть. | Нет редакционной/юридической проверки фактов и лицензий. Не повышать статусы. |
| KNOWLEDGE V2 | Типизированный package с parser, bounded validator, model contracts, tests. | Код и 4 V2 test files/audit tests в source tree. | Не подключать к V1 автоматически; тесты и реальные curated data sources не подтверждены. Валидация схемы не является проверкой биологических/правовых утверждений. |
| WEATHER | Локальные наблюдения, фото, сохранённые forecast snapshots и provider interface. | Repository/store/read-write guards просмотрены; tests source отсутствуют в текущем списке. | Default provider `NotConfiguredWeatherProvider`; внешний актуальный forecast не подтверждён. Кэш только до `validUntil`; не обещать живую погоду. |
| SAFETY | Планы возвращения, доверенные контакты, checklists и локальные напоминания/receivers. | Storage, scheduler, manifest permissions и repository test source просмотрены. | Delivery не гарантируется. Нет авто-SMS/call/координатного share. Нужны сценарии reboot/API 26–35 и notification denial на устройстве. |
| COMMUNITY | Локальный профиль, черновики и photo store, ссылки stable ID; lifecycle приватной подготовки. | `CommunityStorage` и экран существуют; отдельного unit test в списке нет. | Нет аккаунтов, backend, публикации/moderation/социальных счётчиков. Локальный READY draft не равен опубликованному. Проверка EXIF — ручное подтверждение, не удаление геометок. |
| INTELLIGENCE | Локальный `AiLocalEngine`, data context, history/preferences, deterministic insights. | Код явно маркирует локальный rules/search engine; AI storage присутствует. | Нет генеративной модели, image recognition или серверной AI. Ответы ограничены разрешённым и прочитанным контекстом. |
| FIELD MODE | Read-first композиция реальных module snapshots и return context. | Root navigation/экран/ID передач статически изучены в исторических docs и current sources. | Не отдельное offline cache и не новое событие; lifecycle/navigation consistency не прогнаны UI tests. |
| GLOBAL SEARCH | Read-only multi-source coordinator с фильтрами, cancellation/debounce/limited metadata, ID routes. | Coordinator, UI, module readers и stage reports есть. | Крупные источники всё ещё могут загружаться целиком до ограничений результата; нет persisted index. Нужен нагрузочный тест и пер-пейджинг. |
| OFFLINE CENTER | Read-only состояние модулей, локальные записи/фото и ошибки. | В текущем цикле устраняется stale MAP статус: экран читает реальный MAP catalog. | Проверка моментальна при открытии, не мониторинг. Catalog header state не подтверждает render/coverage. |
| PERSONAL CONTROL | Тема, версия, данные, privacy notices, statuses и доступ к модулям. | Экран/данные root wiring присутствуют. | Privacy/legal claims не являются юридической проверкой; отдельного consent center/log нет. |
| BACKUP/RESTORE | Есть `DikoraExport`: ZIP через SAF для отдельных records/media; есть подробный `BACKUP_DESIGN.md`. | Archive writer и текущая проектная модель описаны. | **Полного backup/restore/merge нет.** Нет staging generations, archive importer, rollback coordinator, tombstone protocol и полной coverage sidecars. `allowBackup=false`. |
| ROUTES | Stage 25 route architecture note; географическая точка/карта/прямое расстояние. | Только архитектурная заметка, не route feature. | Нет ordered route point model, geometry editor/import/history/routing. Не называть прямую линию маршрутом. |
| FREEMIUM / COMMERCE | Нет платежных SDK. | Это соответствует ограничениям. | Нет entitlements, pricing, Billing или paywall. Не добавлять без отдельного решения и реального продукта/платежной модели. |

## Общие продуктовые переходы

В исходниках существуют связи `MAP↔JOURNAL`, `PLANNER↔JOURNAL/MAP/GEAR/SAFETY/KNOWLEDGE`, `WEATHER↔MAP/JOURNAL`, `GEAR↔PLANNER/JOURNAL`, а также ссылка на модули в COMMUNITY и AI context. Они должны оставаться stable-ID relations, а не синхронизацией копий. Их статическое наличие не доказывает, что все multi-step writes атомарны между JSON, Room и файлами.

## Release Candidate gate — не выполнен

Не утверждать RC/коммерческую готовность, пока нет успешного разрешённого build/test цикла, реальных Android device/airplane-mode проверок, полного backup plan/implementation, rights/notice review, privacy disclosures, release signing configuration, accessibility/UI review и прозрачной inventory всех third-party artifacts. Настоящий GitHub/Google Play release и платёжные действия в текущем задании запрещены.
