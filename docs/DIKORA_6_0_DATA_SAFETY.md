# DIKORA 6.0 — сохранность данных, приватность и восстановление

**Срез исходников:** `arena/2eba2d1b-dikora`, HEAD `265aefe3bad5165764720b707031685969b83fc1`, 5 декабря 2026. Это инженерная оценка, не юридическое заключение по 152-ФЗ или иным нормам.

## Приоритет безопасности данных

1. Не заменять unreadable/corrupt user snapshot пустыми defaults.
2. Не подтверждать запись, пока write не завершён/не перечитан; неопределённый результат показывать отдельно и не просить пользователя вслепую повторять неидемпотентную операцию.
3. Не удалять файлы или cross-module links до успешного сохранения их владельца и проверки оставшихся ссылок.
4. Не использовать title/date/text matching для восстановления ссылок; сохранять stable IDs.
5. Перед schema migration, full restore, merge или контрактным изменением создать подтверждённую исходную копию и иметь rollback test.
6. Ошибка частичного чтения не превращается в «0 записей»; часть интерфейса может продолжить работу, но повреждённый source остаётся видимым.
7. Координаты/контакты/фото личные по умолчанию. Никакого автоматического online transfer или расшаривания.

## Инвентарь источников истины

| Домен | Фактический store/namespace | Потенциальная потеря/связность | Обязательная защита |
|---|---|---|---|
| JOURNAL outing/events/photos | Room `dikora_journal.db` schema 1; `files/journal_photos`; legacy `dikora_local/journal_entries`. | Room transaction не включает фото directory, SharedPreferences PlaceVisitStore или gear snapshots. Legacy callback может заполнить новую DB из live prefs. | Staging factory без legacy callback; Room transaction, FK checks, photo staging/reference check и link journal protocol. Не менять version/entity без schema export + migration. |
| MAP places | `dikora_local` / `saved_places` JSON; private photo files. | Данные не в Room; повреждённый JSON возвращает Failure и блокирует update (защитное поведение). Photo file storage — отдельная операция. | Не пустить повреждённый JSON в замену; путь/ID photo allowlist; write-confirmation; будущее поколение включить places, фото и tombstones. |
| PlaceVisit links | отдельный `PlaceVisitStore` namespace/pending-change semantics. | Внешняя связь между Room outings и MAP places не одна транзакция. | Сохранять оригинальные pending/rollback/reconcile semantics; при повреждении не трактовать ошибку как успешное отсутствие связей. |
| GEAR | snapshot `dikora_gear`; отдельные favorite/maintenance/preparation/history stores; private media. | Связи item↔kit и sidecars можно рассинхронизировать; preparation не является фактом. | Архивировать каждую sidecar модель и фото; зависимость по ID; shared-photo reference check; понимать неоднозначный commit. |
| PLANNER | `dikora_planner` / `plans_v1`, favorite/gear preparation/trip links в отдельных stores. | Несколько атомарно несвязанных prefs; cross-reference на MAP/JOURNAL/GEAR/SAFETY/KNOWLEDGE. | В backup включать все sidecars; проверять relation IDs. Удаление плана не удаляет JOURNAL/GEAR. |
| KNOWLEDGE | встроенный asset catalog плюс личные flags/notes/search history/collections в отдельных pref namespaces. | V1 asset и пользовательские данные имеют разную природу; V2 integration не реализована. | Backup только пользовательские данные; asset catalog version/hash — метаданные приложения, не экспортировать повторно без лицензии. Не менять 23 source status values. |
| WEATHER | `dikora_weather` / `weather_v1`; private observation photos. | Store snapshots observations+locations+forecast; photo bytes separate. Forecast may be stale or provider unavailable. | В backup include actual observation/media and provider metadata; не маркировать stale cache как live. Не включать координаты вне согласованного archive preview. |
| SAFETY | `dikora_safety` / `safety_v1`, отдельные reminder schedule side effects. | Контактные данные особенно чувствительны; JSON не атомарен с `AlarmManager` state. | Backup preview контактов/планов, не логировать содержимое; schedule только после restore health check, без обещания доставляемости. |
| COMMUNITY | `dikora_community` / `community_v1`; profile/drafts/settings and images in private files. | Published rows требуют server id, но сервера нет; draft и photo bytes разделены. | Экспортировать локальный draft distinct from publication; явная privacy/coordinate consent; attachments/hash/refs; no fake server metadata. |
| INTELLIGENCE | `dikora_ai` / `ai_snapshot_v1`; local conversations, permissions, citations. | History may contain personal prompts and snippets from enabled modules. | Archive opt-in/preview; redact/log no prompts; user can clear history; permissions remain explicit. No cloud models by default. |
| MAP catalog | app-private `offline-map-catalog` and properties index; imported `.map` files; new map viewport preference namespace. | Imported map may have unclear rights, malformed blocks or large size; header open is narrow check. | User-selected SAF only, explicit activation, per-entry metadata; never include source maps in archive automatically; record rights separately. |
| Theme/onboarding | `dikora_local` keys `dark_theme`, `welcome_complete`. | App preferences not backed by Android Auto Backup (allowBackup false). | Export approved allowlist only; do not serialize all preferences or permission state. |

## Наблюдаемое защитное поведение

`LocalStore.updatePlaces` сначала загружает/валидирует текущий JSON; при parse error mutation rejects; сериализация подтверждается `commit()` и наблюдаемым readback. GEAR, PLANNER, SAFETY, WEATHER, COMMUNITY и AI сторы используют структурный parse/validation, isolated preference namespaces и обычно не принимают update при source Failure. Это хорошие локальные safeguards, но не обеспечивают общий crash-atomic transaction для всех файлов/модулей.

JOURNAL хранит события/фото-реляции в Room; repository staged photo files и при невозможности доказать rollback предпочитает оставить файл, чем удалить его и повредить ссылку. Межмодульные links имеют собственные stores. Текущие tests покрывают отдельные repository/model истории, но отсутствуют cross-store power-loss proof, полноценная backup/restore suite и device tests.

`DikoraExport` — экспорт одного явно выбранного record через SAF, с preflight attachment paths/types и проверкой source bytes. Он не равен системному полному архиву: в нём нет единой generation всех stores/sidecars/settings, import/merge, tombstones, rollback и crash-recovery protocol.

## Recovery snapshots: как читать

Существующие `recovery/stage-17-*` … `stage-25-*` каталоги — сохранённые исторические артефакты. У части есть SHA manifests; reconstructed/pre-restoration текстовые файлы прямо обозначены как reconstructed и не являются точными первичными исходниками. Сравнение hash текущих `Screens.kt`, `PlannerScreen.kt`, `DikoraApp.kt` с выбранными snapshots показало, что байты не совпадают. Это само по себе не доказывает неправильность текущего файла: снимки относятся к разным этапам/источникам. Не заменять текущие файлы самым старым snapshot. Перед будущей правкой создавать актуальную точную копию current source, сверять соответствующий этапный manifest и обозревать весь recovery diff вручную.

## Полный backup/restore: критический блокер

- `docs/BACKUP_DESIGN.md` — проектный документ, не реализованная функция.
- `android:allowBackup="false"`; system backup/device transfer не дают подтверждённого восстановления.
- Продуктовый Export — индивидуальная запись/вложения через SAF, не full archive.
- Нет staging/active generation, полной per-module adapter coverage, archive import, verified merge, tombstones, previous-state rollback, recovery journal, WAL-safe staging DB, orphan reconciliation или failure-injection evidence.
- В `JournalDatabase.create()` callback может импортировать live `journal_entries` при создании любого нового файла с новым database name. Не использовать эту фабрику для staging restore.
- Схема Room v1, migrations пусты; перед расширением схемы сначала получить/export проверить реальную v1 schema JSON. Не повышать version и не добавлять marker table без миграции.

## Безопасный будущий протокол

1. Зафиксировать versioned archive schema, canonical limits, required/optional modules, photo allowlist and MIME/hash requirements.
2. При import — stream/bounds/zip bomb/path/duplicate-entry/manifest/hash/version/foreign-key checks до доступа к active stores. Unknown required data = reject; no silent partial import.
3. Сделать preview точного набора/координат/contacts/photos и версии; пользователю явно выбрать full restore или merge.
4. Построить полностью отдельное staging поколение; при failure удалить только staging и сохранить live stores.
5. Создать и проверить rollback predecessor; держать maintenance gate, останавливать side effects/workers.
6. Atomic descriptor switch только на уже sealed generation; health-check Room, all module adapters and photo references before разрешать writes.
7. Crash recovery до создания repositories/UI; ambiguous state = read-only recovery mode; никакого destructive fallback.
8. Очистка старого поколения — отдельное подтверждённое retention действие после успешного использования и при достаточном месте.

## Приватность / рынок России

В текущем manifest есть COARSE/FINE location, POST_NOTIFICATIONS и RECEIVE_BOOT_COMPLETED; INTERNET permission не объявлен. Сетевой обмен личными данными/координатами в обозреваемом приложении не заявлен. Это статическое наблюдение, не полное merged-manifest/device network audit.

Нельзя считать этот документ юридической оценкой 152-ФЗ, privacy policy, согласия, локализации/передачи персональных данных или требований Google Play. До коммерческого выпуска нужны профильная legal/privacy review, data map, retention/deletion policy, privacy disclosures, source licenses и проверка конкретного distribution scenario. По умолчанию не делать public maps/photos/contacts/outing content.
