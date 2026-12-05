# DIKORA — проект системы локального резервного копирования

**Статус:** проектное решение; функциональность не реализована.<br>
**Дата актуализации:** 2026-12-05<br>
**Рабочая ветка:** `arena/2eba2d1b-dikora`<br>
**Исследованная ревизия:** `33a664742e851b0f74aaabde564973c7d1f09326`<br>
**Гарантии этого документа:** это архитектурное предложение, не доказательство crash-safety. Для заявлений об атомарности обязательны прототип, тесты с прерыванием процесса и испытания на API 26+.

## Цель и принципы

Спроектировать ручное и автоматическое резервирование/восстановление, которое:

- работает офлайн и без аккаунта, сервера или платного API;
- покрывает JOURNAL, события, фотографии, места, будущие GEAR/PLANNER и выбранные настройки;
- переносит архив через Android Storage Access Framework (SAF), а автоматические копии хранит приватно на том же устройстве;
- не изменяет активные данные до полной проверки входного архива и подготовки нового поколения;
- при повторном merge не дублирует импортированные записи и не воскрешает известные удалённые записи;
- не скрывает несовместимые данные, повреждения, нехватку места и ограничения Android;
- по желанию пользователя шифрует переносимый архив паролем. Потерянный пароль без сохранённого внешнего ключа восстановить нельзя.

**Локальная автоматическая копия не является переносимой резервной копией.** Файлы в app-private storage исчезают при очистке данных/uninstall и могут быть недоступны после потери/поломки устройства. Для переноса или защиты от потери устройства нужна ручная копия в выбранное пользователем место. SAF provider может оказаться облачным; DIKORA не отправляет туда данные автоматически, но выбранный provider может синхронизировать созданный пользователем файл.

## 1. Текущая архитектура хранения

| Данные | Подтверждённое текущее хранение | Идентификаторы/связи | Следствие |
|---|---|---|---|
| Выезды JOURNAL | Room/SQLite `dikora_journal.db`, schema v1, `OutingEntity`. | UUID `id`; `updatedAt`; `openSlot` с уникальным индексом для одного незавершённого выезда. | Экспортировать логические DTO, не копировать живую SQLite DB без checkpoint/close. |
| События | Таблица `journal_events`. | UUID; FK `outingId` с cascade delete; собственного `updatedAt` нет. | Проверять parent и тип события; не делать автоматический last-write-wins. |
| Фото | Двоичный файл в `files/journal_photos`; строка `journal_photos` в Room. | UUID photo ID, outing ID, nullable event ID, локальное имя, MIME type. | Архивировать байты и связь ID; не переносить абсолютный путь устройства. |
| Места | JSON-массив `saved_places` в SharedPreferences `dikora_local`. | UUID, название, заметка, дата; координат сейчас нет. | Данные пока не в Room. Их экспортировать отдельным adapter; для надёжного merge требуется транзакционный store/tombstone. |
| Настройки | SharedPreferences `dark_theme`, `welcome_complete`. | Набор boolean. | Экспортировать только утверждённый whitelist; не включать произвольные prefs/tokens/cache. |
| Legacy JOURNAL | `journal_entries` JSON в тех же SharedPreferences. `JournalDatabase` импортирует их в Room при создании базы; исходный JSON не удаляется. В `Screens.kt` остаётся старый `DiaryScreen`, но текущий MainShell его не открывает. | Старые UUID используются при импорте, записи становятся завершёнными outing. | После успешного импорта Room — канонический JOURNAL. Не сериализовать Room и весь legacy-массив как два самостоятельных набора. Staging и restore никогда не должны запускать этот импорт автоматически. |
| GEAR / PLANNER | В текущем коде не реализованы. | Нет действующих моделей/ID. | Не создавать фиктивные сущности; будущий adapter добавляется вместе с моделью, схемой и тестами. |

### Текущие архитектурные ограничения

- `JournalDatabase.get()` использует фиксированное имя `dikora_journal.db`, а `InternalJournalPhotoStore` — фиксированный каталог `files/journal_photos`.
- `LocalStore` изменяет places и настройки напрямую через SharedPreferences; общего writer lock нет.
- Room-транзакция охватывает только Room. Она не делает атомарными БД, фото, preferences и указатель активного поколения.
- В `JournalDatabase.create()` подключён `onCreate`, читающий legacy `journal_entries`; повторное использование этой фабрики для staging может примешать текущие legacy-данные к архиву.
- Room schema export включён через KSP, но в исследованной копии `app/schemas` нет baseline JSON; явных migrations нет, версия БД — 1.
- В manifest `android:allowBackup="false"`; Android backup/device transfer исключены. Карточка «Резервное копирование — Скоро» — не функция.

До безопасного merge необходимо сделать все изменяемые пользовательские данные и tombstones доступными через согласованный storage coordinator. Как минимум Places потребуется перенести из JSON prefs в транзакционное хранилище либо обеспечить отдельный durable journal для операций изменения/удаления. Settings могут остаться в preferences только если их snapshot и замена включены в generation protocol.

## 2. Storage Generation

### 2.1. Сущность поколения и расположение

`generationId` — случайный UUID, идентифицирующий **снимок всего локального набора данных**, а не пользователя и не отдельную запись. На устройстве есть маленький durable descriptor `active-generation`, указывающий на ровно одно запечатанное поколение.

Предлагаемая структура закрытого app-private storage:

```text
noBackupFilesDir/dikora/
  active-generation                 # AtomicFile descriptor
  restore-journal                   # durable operation state, если restore идёт
  generations/<generation-id>/
    generation.json                 # generationId, parent, sealed, schema metadata
    places.json                      # только на переходном этапе; цель — Room
    settings.json                    # whitelist пользовательских настроек
    photos/<safe-local-name>         # generation-specific media
  automatic/<backup-id>.dikora      # auto archives; вне generations

databases/
  dikora_journal_<generation-id>.db # Room DB данного поколения
```

Пути — проектная схема, не текущие пути кода. Нужно прототипом проверить, как Room `databaseBuilder` безопасно принимает имя поколения в `databases/`, как закрываются WAL/SHM и как работает `AtomicFile` на minSdk/API 26+. Нельзя ставить symlink или использовать путь из архива.

`generation.json` содержит как минимум:

- `generationId`, `parentGenerationId`, время создания;
- источник (`initial-migration`, `full-restore`, `merge`), `sourceBackupId` при наличии;
- версии схем всех поддерживаемых модулей;
- статус `STAGING` или `SEALED` и counts/проверочный digest данных.

`active-generation` — короткий descriptor с ID поколения, номером операции/монотонным локальным sequence и контрольной суммой. Он записывается только через безопасный атомарный file-replacement API, например `AtomicFile`, с проверкой что цель существует и имеет статус SEALED. Один descriptor не делает файлы атомарными: безопасность достигается тем, что поколение полностью записано и закрыто **до** переключения указателя, а старое поколение сохраняется.

### 2.2. Поколения и записи, созданные после restore

- Полное восстановление создаёт новый UUID `generationId`; старое активное поколение остаётся неизменным и становится rollback predecessor.
- Merge также применяет результат в новое поколение, построенное из текущего snapshot плюс выбранные записи архива. Исходное поколение остаётся доступным для rollback до health check.
- Стабильные entity IDs из архива сохраняются. Не заменять UUID записей только из-за смены generation: иначе нарушатся ссылки/идемпотентность.
- `generationId` сам по себе не показывает, когда создана отдельная запись. В целевой модели для каждой пользовательской сущности нужна служебная lineage metadata: `originGenerationId`, `lastChangedGenerationId` и `lastChangeId`/revision. Новая запись получает origin текущего активного поколения; восстановленная запись сохраняет origin из архива; редактирование обновляет last-changed metadata. Для старых v1 данных при первом импорте origin задаётся как legacy generation и это отмечается в миграции.
- Эти поля нужны для происхождения/диагностики, но **не** являются автоматическими часами конфликтов. `updatedAt`/системные часы не дают надёжного порядка изменений между офлайн-устройствами.
- Snapshot поколения имеет собственный `generationId`, а отдельная запись — собственный стабильный ID. Эти понятия нельзя смешивать.

### 2.3. Начальный переход с текущих путей

До включения restore нужно один раз преобразовать legacy storage в `generation 0`:

1. Запретить параллельные записи, закрыть открытые writers и сохранить текущую Room DB, её WAL/SHM по поддерживаемому SQLite protocol, `files/journal_photos`, `saved_places` и whitelist настроек в staging generation.
2. Исходную БД, каталог фото и preferences не удалять и не переименовывать до успешной проверки generation 0 и active descriptor.
3. В legacy import перенести `journal_entries` только при первичном bootstrap, с сохранением ID. Хранить `legacy_import_v1` marker и source hash в той же БД/транзакции, что и импортированные строки. `INSERT OR IGNORE` плюс marker делают повторный bootstrap идемпотентным.
4. Если процесс завершился до pointer switch, исходные пути остаются источником истины; незапечатанный generation можно удалить и построить заново. После pointer switch app читает только generation store.
5. Удаление/очистка исходных файлов — отдельная операция после успешного старта generation 0 и создания/проверки резервной копии; она не часть cutover.

Невозможно сделать переход атомарным при продолжающих работать прямых `SharedPreferences` writers. Поэтому сначала все writes должны подчиняться migration/maintenance coordinator.

## 3. Legacy import и staging базы

Legacy JOURNAL import разрешён только в контролируемом первичном bootstrap текущих данных. Он **запрещён** при создании staging DB для backup/restore/merge.

### Фактическое состояние текущего кода после первого этапа подготовки

- `JournalDatabase.get()` открывает фиксированную `dikora_journal.db` через `create(context, databaseName)`. Эта фабрика по-прежнему безусловно добавляет `RoomDatabase.Callback.onCreate`, который читает live `dikora_local/journal_entries`. Любая новая DB, открытая этой фабрикой под новым именем, также получит импорт; повторное открытие уже созданного файла — нет. Поэтому текущую фабрику нельзя использовать для staging.
- `LegacyJournalDecoder` — отдельный подготовительный decoder, чистый относительно Android Context, SharedPreferences и Room. Он возвращает `Decoded(records, diagnostics)` либо явный `Failure`; он не пишет данные, не создаёт файлы и не читает часы/случайные значения. Его пока не подключали к importer; старый importer намеренно не изменён.
- В декодере непустые legacy IDs сохраняются буквально. Для отсутствующих/пустых IDs создаётся `legacy-v1-<sha256>` из namespace, канонического JSON всей исходной записи и ordinal полностью идентичных без-ID записей. Объектные ключи канонизируются сортировкой, порядок JSON-массивов сохраняется; зарезервированные explicit IDs и уже выданные generated IDs исключаются повторным SHA-256 с collision ordinal. Приведение нестроковых `id`/`title`/`kind` к legacy string-значению сохраняет старое `optString`-поведение и отдельно диагностируется. Старый Room importer пока не использует этот алгоритм.
- Разные payload-записи с одинаковыми title/date получают разные IDs, если различается любое каноническое поле. Полностью одинаковые без-ID объекты не объединяются: получают отдельные ordinal IDs и диагностический код. Ограничение: у полностью одинаковых исходных объектов нет собственной идентичности; изменение их количества может изменить ordinal-распределение. Редактирование без-ID объекта меняет content-derived ID. SHA-256 collision практически невероятен, но collision handling предусмотрен.
- Непустой ID с пробелами по краям не нормализуется; whitespace-only ID считается пустым. ID-значения не-строк декодер приводит к строке для совместимости с прежним `optString`. Это legacy compatibility policy, не рекомендуемый формат будущих архивов. В фактическом старом importer отсутствующий/пустой ID пока получает случайный UUID.
- Пустой raw payload, повреждённый JSON и JSON root не-массив возвращают разные `Failure` reasons. Элемент, который не является JSON object, не попадает в результат и получает diagnostic. Дубли explicit ID остаются в decoded result в исходном порядке и отмечаются с индексом первого элемента; decoder не объединяет и не отбрасывает их. В фактическом старом importer `INSERT OR IGNORE` оставляет первое вставленное значение данного primary key.
- Пустой title по прежней политике становится `Выезд`; `HUNTING` остаётся охотой, `FISHING` — рыбалкой, отсутствующий/неизвестный kind отображается как FISHING с диагностикой. Отсутствующий или неразбираемый `createdAt` остаётся `null` в чистом результате; старый importer независимо от decoder использует fallback времени для отсутствующего/неразбираемого значения. Неизвестные поля и их имена диагностируются декодером, но не входят в его record.
- Diagnostics существуют только в возвращаемом значении подготовительного decoder и не выведены в пользовательский UI или логи текущего importer. Текущий importer по-прежнему молча пропускает повреждённый JSON и элементы не-объекты; при этом partial loss не представлен пользователю. Это ограничение должно быть решено до будущего пользовательского импорта.
- `OutingEntity`, `JournalEventEntity` и `JournalPhotoEntity` по-прежнему создают UUID по умолчанию. Repository при редактировании сохраняет ID. `LocalStore` хранит созданные UUID trips/places в JSON. При переносе фото можно заново назначить безопасное локальное имя файла, но entity ID и связи должны сохраняться.
- Decoder tests покрывают valid payload, missing/blank ID, повторный decode, разные и полностью идентичные без-ID объекты, повреждённый/пустой payload, non-object elements, duplicate IDs, missing date и unknown fields. Это unit tests decoder, не Room migration tests; они не запускались в рамках подготовки.
- Marker/source hash всё ещё не реализованы. `INSERT OR IGNORE` предотвращает перезапись одинакового primary key внутри одной DB, но не ограничивает создание новых DB или повторный импорт в staging. Текущая фабрика остаётся непригодной для staging.

### Безопасный schema gate перед изменением Room

Текущая `JournalDatabase` имеет schema version 1 и `exportSchema = true`, но проверенный Room JSON baseline отсутствует, а список migrations пуст. Не менять `@Entity`, поля/индексы/foreign keys, SQL или version и не добавлять Room marker table до получения настоящего v1 schema JSON из KSP. Marker table меняет схему и потребует корректного перехода от baseline v1; её нельзя просто добавить в уже существующую version 1. Полученный JSON нельзя составлять вручную.

Требования к будущему API:

- Разделить `createInitialGeneration(...)` и `createStagingDatabase(...)`; staging factory не подключает `JournalDatabase.Callback.onCreate` с чтением live preferences.
- Предпочтительно убрать legacy import из произвольного `RoomDatabase.Callback` и запускать `LegacyJournalImporter` явно из coordinator с аргументом source/operation ID.
- Маркер импорта хранить транзакционно в Room (`migration_state`/equivalent). Импорт данных и отметка `legacy_import_v1=complete` фиксируются одной SQLite-транзакцией. Не полагаться только на SharedPreferences marker, который может разойтись с Room при crash.
- Исходные preferences не удалять до завершения/проверки; после ошибки запускать идемпотентный повтор только для начального поколения.
- Restore из архива не читает `journal_entries`, `saved_places` или settings из live prefs. Нужные значения приходят только из проверенного архива.
- Если archive/staging создаёт новый Room-файл, передавать его generation-specific имя и настройки схемы; проверять его до указания на него active pointer.

## 4. Формат, данные и версии архива

### 4.1. Контейнер и manifest

Без шифрования — ZIP; имя `.dikora-backup`, MIME `application/vnd.dikora.backup` с допустимым fallback для SAF. Все имена entries — относительные из allowlist. Зашифрованная копия — отдельный versioned envelope, описан в разделе 8.

```text
manifest.json
payload/
  journal/outings.json
  journal/events.json
  journal/photos.json
  places/places.json
  settings/preferences.json
  tombstones/records.json
  gear/items.json             # будущий adapter
  gear/kits.json              # будущий adapter
  planner/plans.json          # будущий adapter
  media/photos/<photo-id>.<ext>
  modules/<module-id>/...     # только известные module adapters
```

Manifest должен содержать `formatId`, `formatVersion` (major/minor), `minReaderVersion`, `backupId`, `lineageId`, `sourceGenerationId`, UTC creation time, appVersion, module list (`id`, schemaVersion, required, record counts), entry allowlist/path/actual size/SHA-256/MIME, tombstone count и параметры privacy/encryption без секретов. Per-entry hashes включают все payload entries, кроме самого manifest; ZIP CRC дополнительно проверяется. Checksums обнаруживают повреждение, но plaintext SHA-256 не аутентифицирует владельца архива — злоумышленник может пересчитать manifest. AEAD tag защищает ciphertext при шифровании.

Пример layout/manifest в предыдущем варианте документа является иллюстративным, не утверждённым wire protocol. Перед реализацией зафиксировать JSON schema и golden test fixtures. Даты и IDs сериализовать канонически; весь массив/объект не должен требовать неограниченной аллокации в RAM.

### 4.2. Состав данных

- **JOURNAL:** все текущие outings, events, фото metadata и tombstones; фото включаются как blobs. Никакие записи не исключаются молча.
- **Places:** все пользовательские места из текущего `saved_places` до миграции; после миграции — canonical Room records и tombstones.
- **Settings:** только whitelist (сейчас `dark_theme`, `welcome_complete`; последняя может быть продуктово исключена, если это только onboarding state). Не включать секреты, permission grants, временное UI состояние.
- **GEAR:** будущие items и kits, связи kit↔items и пользовательские поля.
- **PLANNER:** планы, задачи/чек-листы, связи с outing/place/gear и их вложения, если такие поля будут добавлены.
- Для будущей MAP включать пользовательские координаты/маршруты/GPX после появления модели. Базовые map tiles/cache не включать по умолчанию: они большие, регенерируемые/лицензионные; решение отдельное.
- Остальные будущие модули регистрируются только после реализации модели, export/import adapter и tests. Отсутствующий module в архиве означает «нет данных этого модуля», а не команду удалить локальные данные при merge.

### 4.3. Поведение версий

| Архив | Режим обработки |
|---|---|
| Поддерживаемая текущая major/minor и все module schemas известны | Полная предварительная проверка, preview; доступны full restore и merge. |
| Более старая поддерживаемая версия | Разрешить только при наличии явных migrator-ов для формата **и каждого модуля**. Миграция идёт в отдельный staging DTO/generation; оригинал не меняется. Без migrator — отказ до изменений. |
| Более новая minor той же major | Разрешить только если описанный compatibility contract гарантирует additive optional fields, `minReaderVersion <= current` и все required module schemas известны. Неизвестные fields игнорировать только если schema явно допускает это. |
| Более новая major, `minReaderVersion` выше текущей или неизвестный required module/schema | Жёсткий отказ до активного хранилища. Предложить открыть архив более новой версией DIKORA; downgrade/full restore не пытаться. |
| Неизвестный optional module/schema с данными | Для full restore по умолчанию отказ: иначе теряются данные незнакомого модуля. Разрешить только отдельный явно названный «частичный импорт» с перечнем сохраняемых/пропускаемых модулей и подтверждением. Для merge разрешить пропуск только по явному выбору пользователя; записать результат как partial, не помечать архив полностью обработанным. |
| Повреждённый/неполный manifest, неизвестный formatId, duplicate/unsafe path, отсутствующий payload, hash/CRC mismatch | Отказ; никакого best-effort restore, частичного изменения текущих данных или автоматической «починки» live store. Ошибка и entry path показываются безопасно, без вывода личных значений/координат. |

Не трактовать простое число `formatVersion` как достаточную политику совместимости. Утвердить major/minor schema или эквивалентный однозначный контракт до создания первого production backup.

## 5. Компоненты

Проектируемые интерфейсы, не существующий код:

```text
BackupOperationCoordinator
├── StorageGenerationStore          # generation descriptor, seal, switch, recover
├── DataMaintenanceGate             # exclusive restore / consistent export snapshot
├── BackupDataSource + module adapters
│   ├── JournalBackupAdapter        # Room outings/events/photos/tombstones
│   ├── PlacesBackupAdapter         # SharedPreferences during transition, then Room
│   ├── SettingsBackupAdapter       # allowlisted values
│   ├── GearBackupAdapter           # future real module only
│   └── PlannerBackupAdapter        # future real module only
├── BackupArchiveWriter / Reader    # bounded streaming codecs
├── BackupValidator                 # versions, bytes, IDs, relations, hashes, schema
├── BackupCrypto                    # optional envelope; no secret persistence
├── RestorePlanner                  # preview, modes, conflicts, tombstones
├── BackupScheduler                 # WorkManager local periodic job
└── BackupUi                        # SAF, progress, confirmations, result
```

Важные границы:

- Все пользовательские writes проходят через `DataMaintenanceGate`; direct preference writes, callback imports и независимые feature databases обходят атомарность.
- Adapters отвечают за canonical DTO, module schema и связи; writer не должен знать поля каждого feature.
- Reader сначала работает с недоверенным bounded input; ни один его путь не открывается вне quarantine/staging.
- Validator не изменяет active generation. Он выдаёт fatal errors, warnings, unsupported modules, conflicts и фактически проверенные counts.
- Scheduler — только локальная работа; не инициирует сеть, SAF UI или интерактивный password prompt.

## 6. Создание backup

### 6.1. Ручной SAF export

1. Пользователь запускает создание; получает preview состава/приблизительного размера и предупреждение, что копия содержит личные записи/фотографии/в будущем координаты.
2. Только после этого открывается `ACTION_CREATE_DOCUMENT`/`CreateDocument`. Широкие storage/photo permissions не запрашиваются. Пользователь сам выбирает provider/location; provider может быть облачным.
3. `BackupOperationCoordinator` сериализует работу с авто-backup; ручная операция имеет приоритет. Если auto worker уже пишет временную копию, ручная операция может дождаться/попросить worker завершить только безопасную фазу; ручной процесс никогда не отменяется auto worker-ом. Restore получает exclusive lock; auto export отложен.
4. Взять согласованный snapshot через gate. Все Room writers и file/places/settings changes приостановлены либо snapshot делает generation-local immutable copy. Не держать SQLite transaction на время медленной записи SAF, если вместо этого можно запечатать snapshot.
5. Записать archive под новым уникальным именем; не перезаписывать единственную предыдущую копию. Проверить завершение output stream; если возможно — перечитать URI и сверить размер/hash. SAF provider может не поддерживать надёжное random access или read-back, это показывать как ограничение.
6. Отмена/permission revoke/provider failure не меняют исходные пользовательские данные. Ошибка может оставить неполный документ у provider; не сообщать успех и предложить создать новый файл. Удалять/перезаписывать другие user files автоматически запрещено.

Для unencrypted archive разрешён ограниченный private staging ZIP. Для encrypted export plaintext ZIP на диске запрещён — алгоритм в разделе 8.

### 6.2. Автоматическая локальная копия

- Хранить в `noBackupFilesDir/dikora/automatic/`; это приватно для приложения и не попадёт в системную Android backup копию. Папка пропадает при очистке данных/uninstall.
- Snapshot делается через тот же data gate/adapter и валидируется тем же Validator, что и ручной файл.
- Новая копия пишется под уникальным `backupId` в `.partial` staging. Закрыть stream, проверить envelope/archive, записать durable completion marker/переименовать как готовую копию. Только completed и проверенные файлы участвуют в retention.
- Хранить максимум пять последних **валидных** auto copies. Сначала полностью создать и проверить новую; затем удалить старейшую. Если недостаточно места для временной шестой, сохранить прежние пять и сообщить/зафиксировать ошибку; не удалять старую ради попытки.
- WorkManager `PeriodicWorkRequest` с интервалом 24 часа, unique work и `NetworkType.NOT_REQUIRED`; `StorageNotLow` и, если продуктово принято, `BatteryNotLow`. Это best-effort, не точное расписание; Doze, force-stop, reboot и OEM ограничения могут отложить запуск. Exact alarm не нужен.
- У WorkManager сейчас нет зависимости/использования в проекте; её надо добавить отдельной реализацией с проверкой merged manifest/API 26+. Периодическая работа не требует интернет permission.
- Авто worker не может просить пользовательский пароль. Если автоархивы шифруются, отдельный Keystore key даёт только device-bound копию; при недоступности ключа не удалять предыдущие валидные копии. Модель auto encryption должна быть выбрана до UI.

## 7. Полное восстановление и crash recovery

### 7.1. Preflight и staging

1. Пользователь выбирает файл через `ACTION_OPEN_DOCUMENT`; отмена закрывает сценарий без изменений. URI читается через `ContentResolver`; не предполагать seekability.
2. Проверить magic/envelope/format bounds. Если encrypted — запросить passphrase. Скопировать ciphertext в ограниченный private staging, либо читать ограниченным stream-ом; не запускать код из архива.
3. Сначала проверить manifest/версии/лимиты, затем все entries/hashes/ID/связи. Для зашифрованного архива нельзя считать payload достоверным до успешной проверки GCM tag; распаковывать можно только в закрытую quarantine generation, которую приложение не открывает и не показывает.
4. До изменений показать preview: дата/источник, counts, фото, settings, неизвестные компоненты, лимиты и предупреждения. Показать замену текущего набора и предложение сохранить текущую копию через SAF.
5. Оценить свободное место на целевом app-private filesystem по разделу 9. Если места недостаточно — прервать до переключения. Не удалять active generation, rollback generation или предыдущие пять авто-копий ради освобождения места.
6. Построить новую generation из DTO архива в Room текущей поддерживаемой схемы, скопировать/проверить фотографии с новыми безопасными локальными именами, settings/places и tombstones. Staging database создаётся только factory без legacy callback.
7. Проверить Room open/reopen, `PRAGMA foreign_key_check`, уникальный open outing, counts, photo hashes/MIME/paths и все module constraints. Generation запечатать как SEALED. Если любой шаг не успешен — удалить только staging; active pointer не меняется.

### 7.2. Rollback и переключение

1. Пользовательское внешнее backup до restore — рекомендуемое предложение, но может быть отклонено. **Внутренний rollback нельзя пропустить:** при уже внедрённой generation архитектуре активная старая generation остаётся immutable и не удаляется. На первичном переходе со старых путей создать/проверить baseline generation, сохраняя исходные файлы до завершения миграции.
2. Установить exclusive maintenance gate, остановить/отложить auto/manual workers и UI writes; закрыть все активные Room connections и дождаться checkpoint/закрытия WAL. Не запускать UI на частично переключённых данных.
3. Записать durable `restore-journal` (`operationId`, old/new generation IDs, phase). Новая SEALED generation уже полностью существует; старую generation не перезаписывать.
4. Переключить один `active-generation` descriptor атомарной заменой файла (`AtomicFile` или проверенный эквивалент). Pointer указывает только на уже существующую SEALED generation. Все репозитории и photo/settings adapters обязаны разрешать путь по одному descriptor.
5. До возврата управления UI открыть новое Room поколение, выполнить health check/queries, пересчитать FK/counts и проверить доступность фото. До успешного health check запретить любые новые пользовательские writes.
6. Если health check неуспешен, переключить pointer назад на старую generation и открыть её. Если процесс завершился, recovery запускается до `JournalDatabase.get()`/`JournalRepository`/UI и сверяет journal, descriptor и маркеры SEALED. Старую generation не удалять.
7. При успехе отметить operation `VERIFIED`, разблокировать UI и сообщить результат. Старое поколение остаётся rollback до последующей политики очистки; cleanup не является частью критического commit.
8. Если recovery не может однозначно определить состояние, приложение входит в recovery-only mode: не открывает записи на изменение и не удаляет ничего; предлагает повторить проверку/восстановить указатель на заведомо проверенное поколение.

### 7.3. Сценарии прерывания

| Момент сбоя | Восстановление при следующем запуске |
|---|---|
| До записи staging / во время чтения архива | Активно старое поколение; убрать только незавершённый временный файл после проверки что он не указан active pointer. |
| Во время сборки новой Room/фото generation | Старое поколение активно; staging помечен STAGING и может быть удалён/пересоздан. |
| После проверки SEALED, до pointer switch | Старое поколение активно; новая generation — orphan candidate, не показывать пользователю как активную. |
| Во время замены pointer | Проверить AtomicFile backup/descriptor CRC и restore journal; выбрать только generation, существование и SEALED/health которой подтверждены. При неоднозначности не писать и не удалять данные автоматически. |
| После pointer switch, до health check | Writes ещё запрещены; попытаться проверить new generation; если проверка не проходит — вернуть old pointer. |
| После health check, до cleanup старых поколений | Новая generation активна, старые сохранены; завершить/повторить cleanup позже. |
| ENOSPC/permission/DB/photo error на любом этапе до commit | Отменить staging, оставить active pointer и старые поколения; не убирать прежние пять авто-копий. |

Это проект протокола для **сбоев приложения при исправном носителе**. `AtomicFile` заменяет только один descriptor; он не превращает Room и файлы в общую ACID транзакцию. Durability pointer, fsync, directory rename, Room WAL и recovery после питания/повреждения ФС должны быть доказаны прототипом.

## 8. Tombstones и безопасное объединение

### 8.1. Какие удаления фиксировать

Tombstone нужен для каждой пользовательской сущности со стабильным ID, которую можно удалить и которая может появиться в старом архиве:

- текущие `OutingEntity`, `JournalEventEntity`, `JournalPhotoEntity`;
- Places после переноса их в согласованный store;
- будущие GEAR items/kits и PLANNER plans/tasks;
- будущие user-created MAP routes/points, если будут экспортироваться.

Настройки — singleton values: отдельные tombstones не нужны; при merge текущие значения сохраняются, archive settings применяются только по явному выбору. Кэш и регенерируемые данные не tombstone-ятся.

### 8.2. Хранение и каскады

- Предлагаемая `backup_tombstones` таблица/ledger: `entityType`, `entityId`, `deletedAt`, `deletionId`, `deletedInGenerationId`, `parentEntityId` (если нужен), минимальные schema/lineage поля. Не хранить удалённые пользовательские поля/фото в tombstone.
- Tombstone создаётся **в одной транзакции** с hard delete, насколько сущность в той же Room DB. Для entities в отдельных stores нужен durable delete journal/координатор; пока это не сделано, merge такого типа не объявляется безопасным.
- Удаление outing создаёт tombstone outing; импортёр не восстанавливает его events/photos по ссылкам. Для независимого удаления event/photo создаются tombstones соответствующих IDs. Модуль описывает правила каскадов, чтобы kit deletion не удаляло shared gear item без явного решения.
- Tombstones экспортируются в каждый новый backup. При merge объединяются по `(entityType, entityId)`; повторная копия того же tombstone no-op. Для ID, у которого есть tombstone в целевой истории, tombstone выигрывает у архивной живой записи по умолчанию — она не воскресает.
- Разрешённое пользователем восстановление удалённой записи — отдельный явный выбор в preview; операция очищает соответствующий tombstone в новой generation и создаёт запись с исходным ID, сохраняя связи. Повторный импорт этой записи после явного восстановления становится no-op/conflict по ID.
- Tombstones хранятся **без автоматического истечения**: старый внешний архив может быть сколь угодно старым, поэтому возраст не доказывает, что его больше нет. Они малы по сравнению с фото. Очистка возможна только через явную операцию «забыть историю удалений/начать новую lineage» с предупреждением и удалением локальных архивов; старые внешние копии после этого могут восстановить удалённые записи. Не обещать защиту после потери всех tombstones.
- Full restore сознательно заменяет tombstone ledger архивной версией. Если архив сделан до удаления, full restore может вернуть тогдашнее состояние — это ожидаемое явное действие «полная замена», с предупреждением и rollback старого поколения.

### 8.3. Merge алгоритм

Merge строится в новой generation, не поверх открытой live DB:

1. Загрузить/валидировать текущий snapshot и backup. Установить общий exclusive maintenance lock.
2. Проверить import ledger по `backupId`. Полностью применённый архив при повторной попытке — no-op. Если прошлый merge оставался с нерешёнными конфликтами, показать тот же report; не отмечать его completed.
3. Объединить tombstones. Для каждого архивного record проверить tombstone **до** вставки. Наличие tombstone блокирует автоматическое воскрешение; пользователь может явно выбрать restore.
4. Нет target ID и нет tombstone → вставить после проверки parent/dependencies. Сохранять stable ID и `originGenerationId` архива.
5. Есть тот же ID и canonical payload/hash совпадают → no-op. Есть тот же ID, данные различаются → показать обе версии. По умолчанию оставить текущую; не использовать last-write-wins (у event/place нет надёжного revision history). Выбранная версия записывается явно в merge plan.
6. Если tombstone и живая запись встречаются с обеих сторон, tombstone блокирует запись по умолчанию. Изменение на другом устройстве не может автоматически доказать, что оно «новее» удалённого состояния без vector clock/синхронизационного протокола; вынести в пользовательский конфликт.
7. Проверить открытый outing: unique `openSlot` допускает только один. При двух разных ACTIVE/PAUSED выездах требовать явный выбор; не переводить в COMPLETED автоматически.
8. Settings current-wins, пока пользователь не согласился применить backup settings. Отсутствие entity в архиве никогда не означает delete в merge.
9. Проверить всю candidate generation: FK, tombstone relations, module graph, media hashes, limits. Переключить pointer только целиком после health check. Ошибка оставляет старую generation активной.

**Ограничение:** текущий код физически удаляет записи и не имеет tombstone/revision metadata; LocalStore Places не является транзакционным. Пока эти механизмы не реализованы и не протестированы, merge нельзя предлагать как безопасный для удалённых/изменённых пользовательских данных. Stable UUID предотвращает часть дублей, но не решает удаления и конфликты.

## 9. Оценка места и поведение при нехватке

Предложенные в прежнем варианте числа 1 GiB archive / 2 GiB expanded / 20 000 entries / 100 MiB/file — только тестовые стартовые значения, не утверждённый безопасный предел. Их необходимо согласовать и измерить на API 26+ / устройстве с малым свободным местом.

### 9.1. Что учитывать

Пусть:

- `A` — временная копия входного архива в private staging, если SAF provider не seekable;
- `U` — фактический uncompressed payload (JSON + все blobs);
- `D` — новая staged Room DB, индексы, временный WAL/SHM и SQLite overhead;
- `P` — восстановленные фото (включены в `U`, но считать отдельной категорией для limits/validation);
- `E` — зашифрованный envelope/ciphertext staging;
- `Q` — quarantine/decryption/parser временные данные, если реализация использует отдельное представление;
- `R` — legacy rollback copy только при первом переходе, если старые данные ещё не представлены immutable generation;
- `G_old` — уже занимаемое активное/rollback поколение; оно не дополнительный free-space расход, но не удаляется ради восстановления.

Для restore preflight оценивать верхнюю границу:

`requiredFree >= A + U + D + E + Q + R + safetyMargin`

Не суммировать одну и ту же информацию дважды, если прототип доказал streaming без отдельной копии, но не рассчитывать `A/U/E/Q` как ноль без доказательства. Для создания unencrypted архива staging требует места под результирующий ZIP; для encrypted export на диске допускается только ciphertext, см. раздел 10. Auto rotation может временно держать шестую копию, пока она не проверена.

### 9.2. Проверки и fail-safe

- До записи оценить `StatFs.availableBytes` на том filesystem, где фактически будет staging, плюс заявленные размеры manifest. Размеры архива недоверенные; лимитировать по фактически прочитанным/распакованным bytes и count.
- Учитывать резерв для Room WAL/index и пиковые промежуточные данные; при неизвестном размере делать bounded streaming и проверять free space периодически.
- Свободное место может измениться после preflight. Обрабатывать ENOSPC на каждом write/flush/close. На ENOSPC отменить candidate generation, оставить active pointer/rollback и все предыдущие пять архивов; удалить только незапечатанный staging после startup recovery.
- Если при создании нового auto backup не хватает места, оставить пять предыдущих валидных копий, поставить status failed/deferred и повторить позже по WorkManager. Не удалять старейшую «чтобы освободить место для новой» до её проверки.
- Если невозможно сохранить rollback generation без копирования (первый cutover), full restore запрещён до успешного перехода либо освобождения места пользователем; не удалять current DB/photos автоматически.
- Показать понятный размер и недостающий объём с оговоркой, что это оценка. Жёсткие лимиты должны прерывать чтение раньше исчерпания памяти/диска.

## 10. Шифрование и временные файлы

### 10.1. Переносимый архив

Предложение для оценки на API 26+: AES-GCM AEAD и password-based key derivation стандартным Android/JCA provider. Параметры алгоритма, nonce/salt, KDF ID/version и iteration count входят в versioned envelope. Заголовок envelope аутентифицируется как AAD. KDF параметр проверяется по минимальным/максимальным границам **до** дорогой операции. Точные параметры и нормализация пароля не утверждены до interoperability/performance tests.

- Пароль вводится для каждой portable backup/restore операции; его и derived key не сохранять в SharedPreferences, логах, crash reports или рядом с архивом.
- Утерянный passphrase означает, что portable archive не восстановить. Не заявлять password reset/recovery без отдельного второго ключа, который также надо безопасно вынести отдельно от архива.
- Безопасный encrypted export: взять immutable logical snapshot и общий lock; выполнить bounded pre-pass для размеров/hash; затем писать ZIP-entries напрямую через encryption stream в ciphertext staging/SAF. Не создавать plaintext `.zip` во временном каталоге. Если для manifest нужен второй проход, повторно читать тот же immutable snapshot; ограниченный JSON сериализуется потоково. При несовпадении pass/hash прервать экспорт.
- После завершения GCM закрыть/finalize tag и проверить сформированный ciphertext. До успешной проверки наружу не публиковать файл. Перечитать через тот же provider, если он поддерживает чтение; иначе сообщить, что проверена локальная ciphertext generation, но не удалённый provider copy.
- Restore не сохраняет отдельный расшифрованный ZIP. Дешифрованный bounded stream подаётся в закрытый quarantine parser/staging generation; до успешной проверки финального tag новое поколение нельзя активировать/открывать UI. При неверном пароле/tag уничтожить ссылку на quarantine и удалить staging в cleanup.

### 10.2. Автоматические копии и Keystore

Фоновый worker не может попросить passphrase. Если авто-копии шифруются, допустим отдельный Android Keystore key для device-bound ciphertext. Это другая схема, не portable; потеря ключа делает копию нечитаемой, а app-private auto files обычно теряются при uninstall/очистке данных. Не экспортировать этот ключ в архив. При недоступном/invalidated Keystore worker не удаляет старые копии и сообщает ошибку.

Открытые продуктовые варианты: авто-копии остаются plaintext в app-private sandbox; либо Keystore encrypted. В обоих случаях отсутствие автоматической передачи на сервер обязательно. Решение принять до включения настройки.

### 10.3. Прерывание и flash storage

Cleanup в `finally` дополняется startup recovery, которое удаляет только временные файлы с известным operation ID и никогда не удаляет активную/rollback generation или завершённые auto archives. Если процесс завершился между записью и marker, файл трактуется как `.partial` и повторно валидируется или удаляется безопасно.

**Не заявлять гарантированное физическое стирание plaintext на flash.** Android filesystem/flash translation layer, wear leveling, snapshots и storage provider могут сохранять блоки после удаления/перезаписи. Приложение может минимизировать время жизни, писать данные в private staging, не плодить plaintext copies, закрыть streams и удалить ссылки/файлы best-effort; это не доказательство secure erase. Для защиты portable backup от чтения нужен encryption до записи на SAF, а не надежда на последующее стирание.

## 11. SAF, приватность и Android API 26+

- SAF `ACTION_CREATE_DOCUMENT`/`ACTION_OPEN_DOCUMENT` и `ContentResolver` доступны для выбранного URI без broad external-storage permission; на API 26+ использовать системный picker. URI permission может быть отозван/недоступен; обрабатывать как recoverable error.
- Provider stream может быть non-seekable, медленным, частично записанным или управляемым облачным сервисом пользователя. Не обещать его атомарность. Записывать уникальный файл, закрывать stream, проверять по возможности и не удалять предыдущие документы.
- Офлайн режим сохраняется: не добавлять `INTERNET`, network constraint, cloud endpoint или telemetry для backup. WorkManager job — `NetworkType.NOT_REQUIRED`.
- Ручной экспорт может включать чувствительные выезды, фото, места и будущие координаты. Перед выбором места показывать состав данных; не логировать записи/координаты, пути, пароль или ключ.
- Android Keystore/API 26 providers и криптографическая совместимость нужно подтвердить на реальных API 26+ устройствах. Этот документ не является cryptographic certification.

## 12. Тестовая стратегия

Тесты нужны до признания backup безопасным; в рамках проектирования ничего не запускалось.

### Codec/validator/version tests

- Canonical JSON round-trip, version fixtures для текущей/старой версии, module schema migrators, major/minor decision table.
- Новый major, minReader выше, unknown required, unknown optional с данными, malformed/missing/duplicate manifest field; все отказы без active-state mutations.
- ZIP CRC/hash mismatch, truncated archive, duplicate/unsafe paths, `..`, absolute path, NUL, integer overflow, excessive count/bytes/ratio, ZIP bomb и фактический stream размер выше header.
- Relationship fixtures: dangling event, dangling photo/outing, photo без файла, неверный MIME/hash, kit/plan broken refs, duplicate IDs.

### Generation, database, tombstone tests

- Migration старых фиксированных `dikora_journal.db`/photo dir/prefs в generation 0; сравнить source и целевой snapshot; повторный запуск не повторяет legacy import и не теряет запись.
- Подтвердить, что staged Room factory не вызывает callback и не видит live `journal_entries`.
- Room schema baseline/version migration; `PRAGMA foreign_key_check`, `openSlot` invariant, reopen generation.
- Tombstone transaction test для удаления outing/event/photo/place и cascades; импорт старого архива не воскрешает объекты; одинаковый tombstone no-op; явный user restore удалённого entity проходит явно.
- Merge: одинаковый ID/same payload, same ID/changed payload, tombstone vs changed archive record, два open outings, повтор `backupId`, unresolved conflict, merge на втором устройстве с несопоставимыми revision metadata.
- Failpoint после copy, database build, photo stage, SEALED, pointer write, reopen/health check, rollback и cleanup; process kill/restart должен выбрать целое поколение.

### Storage pressure, SAF, encryption, WorkManager

- Свободное место ниже и выше estimate на каждой фазе; ENOSPC during output/close; прежние five auto copies/active generation сохраняются.
- SAF отмена, revoke URI, non-seekable provider, write failure, partial file и read-back mismatch.
- Encrypted portable round-trip между разными API 26+ devices; wrong password, altered AAD, tag, header, KDF min/max; убедиться что на диске не создаётся plaintext backup archive.
- Процесс kill во время encryption/decryption; cleanup удаляет только uncommitted staging; проверить ограничения «best-effort erase», не считать их secure wipe.
- WorkManager daily unique work, force-stop/Doze/reboot/OEM delay, manual operation priority, retention 5, невозможность sixth/temp из-за места, encryption key unavailable.

## 13. План реализации и будущие GitHub Issues

Список ниже — **предложения, не созданные Issues**. Оценка сложности: S/M/L/XL относительно текущего проекта, сроки не предполагаются.

### Issue 1 — ADR: storage generation и граница гарантии (P0, M)
**Зависимости:** нет.<br>
**Критерии готовности:** утверждены directory/DB naming, pointer protocol, generation descriptor, startup recovery до Room/UI, legacy cutover, rollback retention, lock ownership; записано, какие классы отказа покрываются и какие (hardware corruption/power loss) не гарантируются.

### Issue 2 — Room baseline и staging factory без legacy callback (P0, M)
**Зависимости:** Issue 1.<br>
**Критерии готовности:** schema v1 export хранится в Git; первичная legacy migration запускается только явным coordinator; staging DB никогда не вызывает SharedPreferences importer; импорт+marker атомарны в Room; crash/retry migration идемпотентен.

### Issue 3 — Tombstone model и delete semantics для текущих данных (P0, L)
**Зависимости:** Issues 1–2; перенос Places в транзакционное хранилище.<br>
**Критерии готовности:** tombstones транзакционны с delete; outing cascade suppresses descendants; ledger входит в archive; merge старой копии не воскрешает удалённые записи; очистка tombstones не выполняется автоматически; UI/preview для явного восстановления определён.

### Issue 4 — Storage generation migration для DB/photos/places/settings (P0, XL)
**Зависимости:** Issues 1–3.<br>
**Критерии готовности:** все writers/readers разрешают active generation; initial migration сохраняет старые файлы до verified switch; lineage metadata отличает origin/last-change generations; failpoint tests первого cutover не оставляют смешанное состояние.

### Issue 5 — Versioned archive schema и newer/older policy (P1, M)
**Зависимости:** Issues 1–3.<br>
**Критерии готовности:** зафиксирован manifest JSON schema; major/minor/minReader/module version matrix; old import требует migrator; unknown/new incompatible архивы fail closed; optional unknown data не пропускается в full restore незаметно.

### Issue 6 — Canonical export adapters и snapshot consistency gate (P1, L)
**Зависимости:** Issues 2–4.<br>
**Критерии готовности:** adapters покрывают Room, places, settings, legacy marker и tombstones; все direct writers подчиняются gate; snapshot согласован между DB/photos/settings; в архиве нет двойного legacy/JOURNAL набора.

### Issue 7 — Bounded archive codec, validator и disk preflight (P1, L)
**Зависимости:** Issue 5–6.<br>
**Критерии готовности:** валидируются entries/hash/CRC/links; limits централизованы; preflight учитывает archive/unpacked/DB/photos/rollback/crypto/temp; ENOSPC оставляет active data и старые backups неизменными.

### Issue 8 — Manual SAF export с privacy preview (P1, M)
**Зависимости:** Issues 5–7.<br>
**Критерии готовности:** SAF picker без широких permission; уникальный destination; cancel/provider failure/read-back failure не объявляются успехом; user видит типы данных/приблизительный размер и выбранное место; сеть не требуется.

### Issue 9 — Full restore generation switch и crash recovery (P1, XL)
**Зависимости:** Issues 1–8.<br>
**Критерии готовности:** archive полностью validated; staging DB без legacy callback; фото/settings/tombstones проверены; old generation удерживается; pointer switch делается только к sealed generation; health check, rollback и recovery проходят kill/restart failpoints; данные не открываются до восстановления согласованного состояния.

### Issue 10 — Idempotent merge/conflicts/deletion preview (P1, XL)
**Зависимости:** Issues 3, 5–7, 9.<br>
**Критерии готовности:** stable ID + canonical payload сравнение; tombstone выигрывает default; повторно импортированный `backupId` no-op; изменённые IDs требуют user choice; удалённые не воскрешаются без явного выбора; два open outings не обходят unique index; конфликтные частичные импорты не помечаются complete.

### Issue 11 — Portable password encryption (P2, L)
**Зависимости:** Issues 5, 7–9.<br>
**Критерии готовности:** versioned AEAD envelope/AAD/KDF parameters утверждены; encrypted export пишет только ciphertext на диск, portable round-trip между устройствами API 26+ проходит; wrong password/tag fail closed; plaintext архив не сохраняется; forgotten password warning есть.

### Issue 12 — WorkManager automatic copies и пять валидных архивов (P2, M/L)
**Зависимости:** Issues 6–7, 9; Issue 11 только если выбран авто-encryption.<br>
**Критерии готовности:** unique daily periodic work без сети/exact alarm; auto откладывается перед manual/restore; файл становится valid только после полного close+validation; retention удаляет старейшую лишь после нового успеха; ENOSPC/key error сохраняет прежние пять; UI описывает best-effort и потерю при uninstall.

### Issue 13 — Module adapters для будущих GEAR/PLANNER/MAP (P3, M на модуль)
**Зависимости:** соответствующие feature models/schema реализованы.<br>
**Критерии готовности:** модуль имеет IDs/schemaVersion, полный relationship/file contract, migrator и tests; нет фиктивных payloads; older backups импортируются по политике совместимости.

## 14. Ограничения и неподтверждённые гарантии

- Storage generation — предложение, отсутствующее в текущем коде. Без реального generation-aware Room/photo/settings store и общего writer gate нельзя обещать атомарный full restore.
- Один `AtomicFile` pointer не создаёт общую транзакцию SQLite + media. Нужно проверить close/checkpoint WAL/SHM, `fsync`, pointer replacement, directory durability и восстановление при process kill. Даже тогда нельзя обещать защиту от физической порчи flash, отказа filesystem/provider или потери устройства.
- Android/JCA AES-GCM, KDF providers, password normalization, производительность, memory use и совместимость API 26+ требуют прототипа. Параметры криптографии в этом документе не считаются окончательно утверждёнными.
- WorkManager даёт приблизительное ежедневное исполнение, не точное. Force-stop, Doze, OEM battery controls, выключенное устройство и заполненное storage могут задержать/пропустить запуск.
- SAF provider не обязан предоставлять seekable/transactional storage. После сбоя provider может оставить частичный документ; приложению доступна только best-effort проверка/сообщение.
- `StatFs` — оценка; свободное место может измениться. Только bounded writes + ENOSPC rollback защищают активное состояние, но не гарантируют успешный backup при заполненном диске.
- У текущих записей нет tombstones/revision history; новые правила merge нельзя считать работающими до переноса Places и реализации удаления в одной согласованной транзакционной модели.
- Tombstones предотвращают воскрешение только пока ledger доступен. Если все копии tombstones потеряны, старый внешний архив может вернуть ранее удалённые данные. Без сервера/общего clock/vector clock нельзя автоматически разрешить все офлайн-конфликты между независимыми устройствами.
- Удаление временного файла не является гарантированным secure erase на flash. Защита переносимого архива — шифровать до записи; очистка plaintext staging только сокращает риск.
- Пять auto archives хранятся только на том же устройстве; они не защищают от uninstall/clear-data/device loss. Необходимый пик свободного места и лимиты нужно подтвердить на целевых устройствах.

## Итог

До начала implementation требуется принять storage-generation protocol, legacy importer isolation, tombstone model и version policy. После этого можно безопасно строить bounded archive writer/validator, затем manual SAF export, generation-based full restore, merge и только потом WorkManager/шифрование. До внедрения и failpoint/instrumentation tests этот проект не следует трактовать как гарантию отсутствия потери данных.
