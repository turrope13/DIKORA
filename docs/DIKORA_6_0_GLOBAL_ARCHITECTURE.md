# DIKORA 6.0 — глобальная архитектура и границы модулей

**Состояние:** описание фактической архитектуры исходников и безопасного направления развития; это не утверждение о готовности 6.0 или Release Candidate.
**Снимок:** ветка `arena/2eba2d1b-dikora`, HEAD `265aefe3bad5165764720b707031685969b83fc1`, 5 декабря 2026.

## 1. Фактическая основа

DIKORA сейчас — один Android application module `:app`, Kotlin, Jetpack Compose, Material 3, compile/target SDK 35 и minSdk 26. Корневая навигация находится в `DikoraApp.kt`; нижние четыре раздела — HOME, DIARY, PLACES и PROFILE. JOURNAL, MAP, GEAR, PLANNER, KNOWLEDGE, WEATHER, SAFETY, COMMUNITY, локальный INTELLIGENCE, FIELD MODE, GLOBAL SEARCH, OFFLINE CENTER и PERSONAL CONTROL CENTER открываются через существующие экраны/оверлеи и callback-контекст. Новых Android feature modules и отдельного навигационного фреймворка нет.

Исходные границы проходят по пакетам `data/<domain>`, `data/journal`, `data/search`, `data/export`, `ui/screens`, `ui/components`, `ui/map` и `ui/theme`. `DikoraApp` создаёт долгоживущие repository/store instances и передаёт их экранам. Это composition root, но он велик и объединяет много навигационных состояний; его нельзя массово переписывать ради «чистой архитектуры».

## 2. Карта модулей и владельцы данных

| Модуль | Реальная модель/владелец | Текущее хранилище | Реальные связи и границы |
|---|---|---|---|
| HOME | `HomeScreen` в `Screens.kt`; read-only сводка repositories. | Отдельного HOME storage нет. | Загружает JOURNAL, MAP, GEAR, PLANNER, SAFETY, KNOWLEDGE, WEATHER, COMMUNITY и local insights. Действия маршрутизируют в существующие сущности. Ошибки большинства snapshot-чтений отделяются; HOME JOURNAL Flow в этом цикле получил loading/error state и запрет ложного «нет выезда» на чтении Failure, но правка статическая и требует UI-тестов. |
| JOURNAL | `JournalRepository`, `JournalDatabase`, Room entities: outing/event/photo; Room schema v1. | `dikora_journal.db`; фото в private `files/journal_photos`; старый `journal_entries` JSON остаётся как legacy source. | Единственный активный выезд ограничен уникальным `openSlot`. MAP связь — через `PlaceVisitStore`; GEAR фактическое использование — отдельный outing-keyed snapshot. План не заменяет фактический выезд. |
| MAP | `PlaceRepository`/`LocalStore`, `OfflineMapCatalog`, map renderer seam. | `saved_places` в SharedPreferences `dikora_local`; фото в app-private storage; каталог карт — отдельная app-private папка и index; viewport — новая map-only preferences file. | Stable place IDs связываются с выездами через `PlaceVisitStore`; WEATHER сохраняет собственные ссылки. Mapsforge `.map` отдельно от MBTiles/PMTiles. Нет маршрутизатора или сохранённой route model. |
| GEAR | `GearRepository`, item/kit models; sidecar stores для избранного, обслуживания. | Основной JSON snapshot в `dikora_gear`; отдельные preference namespaces для sidecars; фотографии в private files. | Набор-комплект и наличие предмета не доказывают фактическое использование. JOURNAL хранит собственный исторический снимок использованного GEAR; PLANNER — подготовку. |
| PLANNER | `PlannerRepository`, `PlannerPlan`, checklist и связь по ID. | JSON `plans_v1` в `dikora_planner`; отдельные stores подготовки, избранного и trip links. | Связи на JOURNAL/MAP/GEAR/SAFETY/KNOWLEDGE — по stable ID. План и выезд — разные сущности; удаление плана не должно удалять историю. |
| KNOWLEDGE V1 | `KnowledgeRepository`, статьи из asset catalog и личные records. | Встроенный `app/src/main/assets/knowledge/catalog-v1.json`; пользовательские данные — preference storage. | На дату аудита в catalog 23 статьи, каждая `NEEDS_VERIFICATION`; статусы автоматически не повышать. |
| KNOWLEDGE V2 | `data/knowledge/v2`: модели, bounded parser/validator, contract tests. | Пакетная/доменная основа; production-интеграция с V1 не подтверждена. | Не подключать как миграцию без совместимости, импортных preview и сохранности V1. Валидатор не равен редакционному fact-check. |
| WEATHER | `WeatherRepository`, observation/forecast models. | Локальный snapshot `weather_v1` в `dikora_weather`; фото в private files. | Provider интерфейс есть; default `NotConfiguredWeatherProvider`. Пользовательские наблюдения — отдельно от прогноза; кэш имеет время получения/срок действия. |
| SAFETY | `SafetyRepository`, планы, контакты, чек-листы; `SafetyReminderScheduler`. | JSON snapshot `safety_v1` в `dikora_safety`; `AlarmManager`/receivers по имеющемуся коду. | Напоминания best-effort, не гарантированная доставка; нет автоматических звонков/SMS/координатного оповещения. |
| COMMUNITY | `CommunityRepository`, локальный профиль и draft lifecycle. | JSON `community_v1` в `dikora_community`; private photo files. | `PUBLISHED` требует server post ID, но серверного backend нет. Локально подготовленный материал не является опубликованным. |
| INTELLIGENCE | `AiRepository`, `AiContextGateway`, `AiLocalEngine`. | Локальная history/preferences в `dikora_ai`. | Детерминированный поиск/правила/метрики, не генеративная модель. Контекст доступен только при настройках разрешений; реальные внешние модели отсутствуют. |
| FIELD MODE | Составная read-first экранная проекция. | Нового Trip/FieldMode storage нет. | Передаёт stable IDs в существующие JOURNAL/MAP/GEAR/PLANNER/WEATHER/SAFETY/KNOWLEDGE; не дублирует фактические записи. |
| GLOBAL SEARCH | `GlobalSearchCoordinator`, read-only fan-out. | Временные in-memory snapshots на время поиска; постоянного индекса нет. | Результат открывает владельца по ID. Не должен индексировать контакты/фото и не должен маскировать ошибки источников. |
| OFFLINE CENTER | Read-only сводка локального состояния. | Своего хранилища нет. | Читает модульные repositories и catalog. Реальные состояния, а не постоянный мониторинг. В Stage 6.0 map status теперь читает актуальный каталог и сообщает, что header-open не доказывает render/coverage. |
| PERSONAL CONTROL CENTER | Профиль/настройки/сводка хранения. | Использует существующие настройки/репозитории. | Не обещает облако или backup; разрешения и privacy должны быть привязаны к реальным функциям. |
| Export | `DikoraExport` и module-specific resolver. | ZIP через SAF для отдельно выбранной записи; это не полный backup. | Preflight записей/медиа; нет полного поколения, импорта/merge или cross-store rollback. |

## 3. Общие правила интеграции

1. Модуль владеет моделью, хранилищем и валидацией. UI не пишет напрямую в чужое хранилище.
2. Межмодульные ссылки — stable IDs, не совпадения по названию/дате. Отсутствующая/неоднозначная запись остаётся ошибкой/предупреждением, не заменяется «похожей».
3. Планы, подготовка, фактическое использование, наблюдения и прогнозы — разные типы данных. Связь не меняет смысл исходной сущности.
4. Ошибка чтения не равна пустому результату. Для изменяющих операций сначала требуется успешное чтение и проверка исходного snapshot.
5. Фото имеют отдельный private-file lifecycle. Удалять файл только после подтверждения отсутствия других ссылок; rollback/cleanup учитывать отдельно от Room или JSON commit.
6. GPS — foreground action по запросу пользователя. Координаты приватны, default publication отсутствует, удалённой передачи нет.
7. Внешние сервисы, аккаунты, аналитика, платежи, облачный AI и публичные карты не должны быть обозначены доступными без реального backend/provider и privacy/licensing review.
8. Общие UI состояния и дизайн должны переиспользовать `DikoraTokens`, экранные components и реальные `LoadResult`-типы. Не добавлять вторую дизайн-систему/навигационный root.

## 4. Навигация и lifecycle

Четыре нижние вкладки заданы `AppTab` в `DikoraApp.kt`. Остальные маршруты — состояние root composition и существующие callbacks; FIELD MODE хранит return context для происхождения из PLANNER/JOURNAL/PLACES. Любое развитие навигации сначала картирует входы, Back, deeplink/context ID и повторное открытие; не вводить параллельный NavHost, пока нет измеримой проблемы.

Загрузки screen scope должны обрабатывать cancellation отдельно от ошибок. Длительные чтения/парсинг/копирование — не на Main. UI не должен считать `emptyList()` как «ничего нет», пока source ещё загружается или завершился ошибкой. HOME JOURNAL Flow теперь обёрнут в `catch` и сохраняет экранный error state; для остальных Room/Flow источников требуется отдельный audit. Правка не скомпилирована и не UI-проверена.

## 5. Архитектурные блокеры

- Несколько локальных JSON snapshots в SharedPreferences удобны, но не образуют общей транзакции между модулями/фото/Room.
- `JournalDatabase` имеет schema v1 и legacy import callback; factory для будущей staging DB не может безопасно повторно импортировать live legacy preferences. Миграции/backup generation отложены до доступного schema baseline и явной миграции.
- Полный backup/restore не реализован; `allowBackup=false` оставляет приложение без Android device backup. Export отдельной записи не покрывает переносимость данных.
- Прямые routes отсутствуют, нет geospatial route model, редактора геометрии и проверенного routing engine.
- Многомодульная Gradle архитектура не обоснована как немедленное изменение; сначала нужны границы тестируемых use cases и CI/build baseline (запуск сборки в этом цикле запрещён).

## 6. Эволюция без массового рефакторинга

Сначала закрыть data-safety и compile/runtime baseline отдельным разрешённым циклом. Затем выделять сервисы только вокруг реальных контрактов (backup coordinator, bounded import parser, source health). Не менять Room, stable IDs, существующие preference keys или JSON wire formats без recovery copy, version/migration планов, тестовых фикстур и rollback-процедуры. Любой новый модуль сначала должен иметь владелец данных, error contract, privacy boundary, real UI state, test strategy и понятную offline story.
