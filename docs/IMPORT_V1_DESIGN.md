# DIKORA Import V1 — нормативный технический контракт

**Статус:** проектирование, этап 10B.4. Импорт не реализован.  
**Назначение:** реализация локального offline-импорта одной новой копии записи из DIKORA Export V1.  
**Не входит:** аккаунты, сервер, сеть, обновление существующей записи, merge, восстановление исходной идентичности.

Этот контракт намеренно принимает только ограниченное подмножество архивов, которые способен создать Export V1. Архив, структурно корректный по Export V1, но превышающий ограничения Import V1, отклоняется целиком с сообщением «Архив превышает ограничения импорта». Никаких частичных записей и усечения данных.

## 1. Сверка с Export V1 и область действия

Сверены `docs/DIKORA_EXPORT_V1.md`, `DikoraExport.kt`, `LocalExportRecords.kt`, `ExportImageFormat.kt`, `LocalExportRequest.kt`, `LocalExportCoordinatorHost`, `DikoraApp.kt`, шесть экранов экспорта, модели и хранилища модулей.

Текущие UI/resolver пары:

| Экран/модуль | module/type | Экспортируемая запись |
|---|---|---|
| JOURNAL | `JOURNAL/OUTING` | Один outing |
| MAP | `MAP/PLACE` | Одно место |
| GEAR | `GEAR/KIT` | Один kit и только его items |
| PLANNER | `PLANNER/PLAN` | Один план и его checklist |
| KNOWLEDGE | `KNOWLEDGE/PERSONAL_RECORD` | Одна личная строка по article ID |
| SAFETY | `SAFETY/PLAN` | Один план безопасности |

Все шесть пар создаются текущими экранами. JOURNAL и KNOWLEDGE имеют более одной точки входа. KNOWLEDGE может экспортировать orphan personal row, а экспорт обычной статьи без сохранённой personal row может сериализовать значение по умолчанию `KnowledgePersonalRecord(articleId)`. Поэтому импорт этой строки создаёт сохранённые локальные personal data даже если источник был вычисленным default.

Экспорт записывает UTF-8 ZIP в порядке `manifest.json`, `record.json`, затем фото-вложения. Manifest перечисляет `record.json` и фото, но не самого себя. Если вложений нет, архив содержит только manifest и record. Экспорт проверяет ссылки JSON↔вложения, декодирует фото на поддерживаемом API и повторно хэширует источники при копировании.

Текущий exporter не ограничивает ZIP размер, число JOURNAL events, число GEAR items, число PLANNER checklist items, длину текстовых полей или размер JOURNAL-фото. Поэтому ограниченный subset ниже может включать отказ для архива, который был корректно создан текущим Export V1. Экспортный документ и код остаются без изменений.

Текущий `DikoraExportFormat.validateRecord` проверяет синтаксис идентификаторов module/type, а не полный allowlist пары; текущие шесть UI resolver-ов создают только перечисленные пары. Он также не является полной проверкой типов/nullable fields всех модульных payload. Импорт обязан использовать более строгую собственную схему. `LocalExportRequest` — внутренний locator экспорта, не формат импорта.

## 2. ZIP layout и manifest

### 2.1 Разрешённые entries

Только:

```text
manifest.json
record.json
photos/NNNN.ext
```

`manifest.json` и `record.json` обязательны. Фото может не быть. Дополнительные файлы, папки, directory entries, дублирующиеся entries, незаявленные локальные записи, entries без ссылок из record, абсолютные пути, `.`/`..`, пустые сегменты, обратные слеши, NUL, управляющие символы, неоднозначно нормализуемые пути и percent-decoding запрещены.

Все физические ZIP entries должны иметь уникальные точные имена. Пути из manifest и record сравниваются буквально после проверки канонической формы; нормализация не должна превращать два разных пути в один.

Фото-имя имеет вид `photos/` + положительный 1-based индекс, сериализованный как `(zeroBasedPosition + 1).toString().padStart(4, '0')` + `.` + canonical extension из раздела 9. Индекс имеет минимум четыре цифры, лишних ведущих нулей нет; значения больше 9999 не усекаются. Нумерация не обязана быть непрерывной или находиться в диапазоне 1–64: GEAR использует индекс позиции предмета, поэтому допустимы пропуски и большие номера. Максимум фото ограничивается фактическим числом записей, не номером в имени. Идентичность вложения — точный путь, указанный одновременно в manifest и payload.

Порядок физической записи, совпадающий с exporter: `manifest.json`, `record.json`, затем фото в порядке manifest `entries`. `entries` начинается descriptor-ом `record.json`, после него идут все фото в том же порядке. Требуется точное соответствие списка manifest, photo references в JSON и реальных ZIP entries. `manifest.json` не включается в собственный entries.

### 2.2 Manifest schema

Каждый ключ таблицы обязателен и должен иметь указанный тип:

| JSON path | JSON type | Условие |
|---|---|---|
| `/format` | string | Ровно `DIKORA Export` |
| `/formatVersion` | integer | Ровно `1`; дробное JSON number не допускается |
| `/module` | string | Только значение из таблицы module/type ниже |
| `/recordType` | string | Только тип, соответствующий module |
| `/recordId` | string | Непустая, максимум 256 UTF-16 code units, без `/` и `\\`; соответствует root ID в payload |
| `/exportedAt` | string | Timestamp, который парсится как ISO-8601 UTC Instant и заканчивается на `Z` |
| `/entries` | array | Первый descriptor для `record.json`, дальше фото; число entries вместе с manifest не превышает лимит |
| `/entries/*/path` | string | Точное имя разрешённого entry |
| `/entries/*/mimeType` | string | Для `record.json` ровно `application/json`; для фото — canonical MIME/extension пара из раздела 9 |

Каждый descriptor должен содержать `path` и `mimeType`. Неизвестные дополнительные JSON-поля manifest/descriptor/payload игнорируются; отсутствующие обязательные поля, неверные типы и повторяющиеся JSON member names отвергаются. Unknown module/type/enum/version не игнорируются. Повторяющиеся descriptors запрещены.

`recordId` ограничивается так же, как текущий exporter: Kotlin `String.length <= 256` (UTF-16 code units), не UUID-формат. Экспортный writer проверяет его непустоту, длину и отсутствие slash/backslash; он не доказывает, что произвольный custom payload имеет тот же root ID. Все текущие экранные resolver-ы формируют согласованную пару, но importer самостоятельно обязан сравнить payload и manifest.

### 2.3 Версия и encoding

Manifest и record — UTF-8 JSON без BOM. Некорректные UTF-8 байты отклоняются; JSON дублирующие ключи отклоняются, а не разбираются с политикой «последнее значение побеждает». Вложенные JSON числа не принимаются из строк. Неизвестная версия, включая любое значение кроме integer `1`, отклоняется как неподдерживаемая.

Все ключи, выдаваемые текущими serializer-ами V1, обязательны к присутствию в V1 record. Nullable-поле передаётся как явный JSON `null`; текущие builders не опускают его. Пустые строки и пустые массивы допустимы там, где это указано в модульной схеме. В будущем unknown fields можно игнорировать, но Import V1 не сохраняет их локально.

### 2.4 Разрешённые пары module/type и root IDs

| module | recordType | Root ID в payload |
|---|---|---|
| `JOURNAL` | `OUTING` | `/outing/id` |
| `MAP` | `PLACE` | `/id` |
| `GEAR` | `KIT` | `/id` |
| `PLANNER` | `PLAN` | `/id` |
| `KNOWLEDGE` | `PERSONAL_RECORD` | `/articleId` |
| `SAFETY` | `PLAN` | `/id` |

Иные пары отклоняются. Root ID в manifest должен точно совпадать с указанным полем до создания локальной копии.

## 3. Общие правила JSON, идентификаторов и времени

- JSON String ID — не обязательно UUID. Текущие модели используют `String`; UUID применяется как обычная генерация новых IDs, но stored values могут включать встроенные IDs и article slugs. Importer не должен требовать, чтобы source IDs разбирались как UUID.
- Каждый локальный ID, создаваемый копией, генерируется приложением как новый UUID (случайная уникальная генерация); source ID не записывается в рабочие локальные link-поля, кроме специально оговорённого KNOWLEDGE `articleId` и ExternalReference sidecar.
- `recordId` имеет лимит экспортного writer — 256 UTF-16 code units. Для вложенных IDs Import V1 устанавливает тот же 256-code-unit лимит; это импортный bounded-subset limit, а не утверждение об ограничении всех текущих моделей.
- Тimestamps payload — JSON integer, представимый Kotlin `Long`, в Unix epoch milliseconds. Не преобразовывать через локальную timezone. `exportedAt` manifest — ISO-8601 UTC `Z`.
- Валидации диапазонов ниже основаны на текущих storage validators. Там, где текущая модель/repository не задаёт business range, это прямо указано; не выдумывать верхние пределы веса, длины, дат или произвольные нормализации.
- Любые текстовые поля ограничены Import V1 лимитом 64 KiB UTF-8 на одно поле. Это новый защитный предел; strings, превышающие его, дают отказ импорта. Импорт не обрезает и не изменяет исходный текст.
- Пустые строки разрешаются или запрещаются согласно таблицам ниже. Не объявлять поле невалидным только потому, что в штатном UI обычно его заполняют, если модель/storage допускает пустое значение. Для нового MAP места действует требование repository к непустому имени; экспортированный пустой `name`, возможный в legacy stored data, не входит в принимаемое bounded subset и отклоняется без изменения источника.

## 4. Точные payload schemas

Во всех таблицах «required» означает, что JSON property обязано присутствовать. `nullable` означает явный JSON `null` допустим, но пропуск key не эквивалентен null и отклоняется. Enum values приведены как сериализуемые `.name`, не UI labels.

### 4.1 JOURNAL / OUTING

Root object имеет обязательные keys `outing`, `events`, `unassignedPhotos`, `gearSnapshot`.

#### Outing

| JSON path | JSON type | required / null | Enum / диапазон и проверка | Отсутствует |
|---|---|---|---|---|
| `/outing/id` | string | required, non-null | непустой source ID, совпадает с manifest; локально переназначается | отказ |
| `/outing/kind` | string enum | required, non-null | `FISHING`, `HUNTING`, `REST` | отказ |
| `/outing/title` | string | required, non-null | модель String; пустое значение не запрещено Room schema/repository | отказ |
| `/outing/startedAt` | integer Long | required, non-null | epoch ms; в текущем Journal storage нет дополнительного numeric range validator | отказ |
| `/outing/place` | string | required, nullable | текст может быть пустым/пустым null | отказ |
| `/outing/note` | string | required, nullable | текст | отказ |
| `/outing/status` | string enum | required, non-null | `ACTIVE`, `PAUSED`, `COMPLETED` | отказ |
| `/outing/pausedAt` | integer Long | required, nullable | epoch ms; существующий Journal validator диапазон не задаёт | отказ |
| `/outing/completedAt` | integer Long | required, nullable | epoch ms; существующий Journal validator диапазон не задаёт | отказ |
| `/outing/finalComment` | string | required, nullable | текст | отказ |
| `/outing/updatedAt` | integer Long | required, non-null | epoch ms; отдельный range validator не найден | отказ |

`openSlot` не экспортируется. При создании copy importer вычисляет его из состояния: `ACTIVE` и `PAUSED` получают `OPEN`, `COMPLETED` получает `null`. При наличии другого ACTIVE/PAUSED outing импорт целиком отклоняется до фиксации Room; существующий outing не менять и не закрывать. Source IDs `event.id` и `photo.id` не должны коллидировать после переназначения; импортёр дополнительно проверяет уникальность созданных UUID.

#### Events и photo relations

`/events` и `/unassignedPhotos` — обязательные массивы, пустые массивы допустимы. Event содержит обязательные keys:

| JSON path | JSON type | required / null | Ограничения из модели/storage | Отсутствует |
|---|---|---|---|---|
| `/events/*/id` | string | required, non-null | source ID непустой/≤256 UTF-16 units; новый local ID; уникальный Room PK | отказ |
| `/events/*/outingId` | string | required, non-null | должен равняться source `/outing/id`; в БД переписать на новый outing ID | отказ |
| `/events/*/type` | string enum | required, non-null | `NOTE`, `PHOTO`, `FISHING_RESULT`, `HUNT_OBSERVATION`, `PLACE` | отказ |
| `/events/*/title` | string | required, non-null | String; отдельный Room range/blank validator отсутствует | отказ |
| `/events/*/occurredAt` | integer Long | required, non-null | epoch ms; storage не задаёт диапазон | отказ |
| `/events/*/comment` | string | required, nullable | текст | отказ |
| `/events/*/fishSpecies` | string | required, nullable | текст | отказ |
| `/events/*/fishCount` | integer Int32 | required, nullable | в диапазоне Int32; доменный min/max validator не найден | отказ |
| `/events/*/fishWeight` | finite JSON number → Double | required, nullable | finite; отдельный min/max validator не найден | отказ |
| `/events/*/fishLength` | finite JSON number → Double | required, nullable | finite; отдельный min/max validator не найден | отказ |
| `/events/*/lure` | string | required, nullable | текст | отказ |
| `/events/*/tackle` | string | required, nullable | текст | отказ |
| `/events/*/animalSpecies` | string | required, nullable | текст | отказ |
| `/events/*/huntOutcome` | string enum | required, nullable | `OBSERVATION`, `HARVEST` либо JSON null | отказ |
| `/events/*/placeName` | string | required, nullable | snapshot-текст, не MAP link | отказ |
| `/events/*/photos` | array | required, non-null | пустой массив допустим; дескрипторы ниже | отказ |

Каждый descriptor `/events/*/photos/*` и `/unassignedPhotos/*` имеет обязательные поля: `id` string, `path` string, `mimeType` string, `addedAt` integer Long. ID переназначается как новый photo row ID. Parent array задаёт внутреннюю ссылку: event photos получают новый eventId; unassigned photos — `eventId = null`. В descriptor отсутствует поле `eventId`; не добавлять его при чтении V1. `path` обязан ссылаться на один photo entry. Поле photo ID уникально среди фото этого outing; `addedAt` — epoch ms, дополнительный диапазон в Journal storage не установлен.

Room имеет foreign keys: event→outing; photo→outing и nullable photo.eventId→event, `ON DELETE CASCADE`. Room не задаёт composite constraint, что event и photo принадлежат одному outing; импортёр сам требует, чтобы вложение было связано только с event этого outing или было в `unassignedPhotos`. `JournalPhotoEntity` содержит local filename и MIME, но локальное имя файла не импортируется из ZIP.

#### Historical gearSnapshot

`/gearSnapshot` обязателен и имеет значение JSON `null` либо объект. Объект содержит обязательные `outingId` string, `items` array и `kit` null/object. `outingId` обязан равняться source `/outing/id`, затем **переназначается на новый outing ID**: это ключ `JournalGearStorage`, а не historical item ID.

Каждый item snapshot содержит `id`, `name`, `category` strings, `brand` и `model` strings/null. `category` — сериализованный label `GearCategory`, а не enum `.name`. `kit` содержит `id`, `name`, `items`; каждый вложенный item имеет ту же схему. Снимок требует непустые `id/name/category` у items; ID уникальны в соответствующем item list. `JournalGearStorage` требует хотя бы top-level item или kit; kit может иметь пустой items array. IDs kit/items и их текст сохраняются именно как исторические значения; не переназначать их в живые GEAR IDs и не менять текущий GEAR. Snapshot пишется в отдельный sidecar по новому `outingId`.

| JSON path | JSON type | required / null | Ограничения | Отсутствует |
|---|---|---|---|---|
| `/events` | array | required, non-null | до 500; пустой допустим | отказ |
| `/unassignedPhotos` | array | required, non-null | те же photo descriptor и photo limits; пустой допустим | отказ |
| `/gearSnapshot` | object or null | required | null либо объект; не опускать key | отказ |
| `/gearSnapshot/outingId` | string | required, non-null | равен исходному outing ID; переписать на новый outing ID | отказ |
| `/gearSnapshot/items` | array | required, non-null | empty допускается только если `kit` не null; snapshot всего ≤200 items | отказ |
| `/gearSnapshot/items/*/id` | string | required, non-null | непустой; уникальный внутри этого списка; сохранять как historical ID | отказ |
| `/gearSnapshot/items/*/name` | string | required, non-null | непустой | отказ |
| `/gearSnapshot/items/*/category` | string | required, non-null | непустой label string, не enum code | отказ |
| `/gearSnapshot/items/*/brand` | string | required, nullable | text cap | отказ |
| `/gearSnapshot/items/*/model` | string | required, nullable | text cap | отказ |
| `/gearSnapshot/kit` | object or null | required | null либо snapshot kit object | отказ |
| `/gearSnapshot/kit/id` | string | required при kit object | непустой historical ID; сохранять | отказ |
| `/gearSnapshot/kit/name` | string | required при kit object | непустой snapshot name | отказ |
| `/gearSnapshot/kit/items` | array | required при kit object | empty допустим; суммарно с top-level items ≤200 | отказ |
| `/gearSnapshot/kit/items/*/id` | string | required, non-null | непустой; уникальный в kit snapshot items; сохранять | отказ |
| `/gearSnapshot/kit/items/*/name` | string | required, non-null | непустой | отказ |
| `/gearSnapshot/kit/items/*/category` | string | required, non-null | непустой label string | отказ |
| `/gearSnapshot/kit/items/*/brand` | string | required, nullable | text cap | отказ |
| `/gearSnapshot/kit/items/*/model` | string | required, nullable | text cap | отказ |

Фото descriptor schema:

| JSON path | JSON type | required / null | Ограничения | Отсутствует |
|---|---|---|---|---|
| `/events/*/photos/*/id`, `/unassignedPhotos/*/id` | string | required, non-null | source ID непустой/≤256 UTF-16 units, уникален в outing; новый local photo UUID | отказ |
| `/events/*/photos/*/path`, `/unassignedPhotos/*/path` | string | required, non-null | точное имя из manifest и ZIP | отказ |
| `/events/*/photos/*/mimeType`, `/unassignedPhotos/*/mimeType` | string | required, non-null | canonical MIME/extension match | отказ |
| `/events/*/photos/*/addedAt`, `/unassignedPhotos/*/addedAt` | integer Long | required, non-null | epoch ms; storage не задаёт диапазон | отказ |

Вложенность в `/events/*/photos` означает local eventId, вложенность в `/unassignedPhotos` означает null eventId. JSON-поле `eventId` в export отсутствует.

### 4.2 MAP / PLACE

Все keys обязательны; nullable поля передаются как явный null.

| JSON path | JSON type | required / null | Enum / диапазон и проверка | Отсутствует |
|---|---|---|---|---|
| `/id` | string | required, non-null | непустой source ID и совпадает с manifest; новая локальная копия получает UUID | отказ |
| `/name` | string | required, non-null | не пустой после trim для создания через PlaceRepository; ≤64 KiB UTF-8 | отказ |
| `/description` | string | required, non-null | соответствует persisted `PlaceEntry.note`; пустая строка допустима | отказ |
| `/category` | string enum | required, non-null | `FISHING`, `HUNTING`, `UNIVERSAL`, `CAMP`, `PARKING`, `OTHER` | отказ |
| `/latitude` | finite JSON number → Double | required, nullable | null только вместе с longitude null; −90.0…90.0 | отказ |
| `/longitude` | finite JSON number → Double | required, nullable | null только вместе с latitude null; −180.0…180.0 | отказ |
| `/createdAt` | integer Long | required, non-null | epoch ms; LocalStore не задаёт positive-range validator | отказ |
| `/isFavorite` | boolean | required, non-null | значение переносится для новой копии | отказ |
| `/isPrivate` | boolean | required, non-null | фактический LocalStore не допускает сохранённое false; imported copy всегда записывается true | отказ |
| `/photos` | array | required, non-null | пустой допустим; максимум 6 из текущего repository; элементы ниже | отказ |

Каждый `/photos/*` имеет точную схему:

| JSON path | JSON type | required / null | Ограничения | Отсутствует |
|---|---|---|---|---|
| `/photos/*/path` | string | required, non-null | unique exact path в manifest/ZIP | отказ |
| `/photos/*/mimeType` | string | required, non-null | canonical pair из раздела 9 | отказ |

MAP photo storage — private files; local filename генерируется заново. Из-за `CoordinateValidator` координаты должны быть конечными и парными. `PlaceVisitStore` и история посещений не включены и не изменяются.

### 4.3 GEAR / KIT

Root keys `id`, `name`, `isBuiltIn`, `itemIds`, `items` обязательны. Item keys также все обязательны, nullable keys передаются как null.

| JSON path | JSON type | required / null | Enum / диапазон и проверка | Отсутствует |
|---|---|---|---|---|
| `/id` | string | required, non-null | source kit ID, совпадает с manifest; новая копия получает UUID | отказ |
| `/name` | string | required, non-null | непустой; уникален среди локальных kit без учета регистра; конфликт разрешается явным именем копии до commit | отказ |
| `/isBuiltIn` | boolean | required, non-null | source value; imported copy записывается как false, потому что built-in status привязан к зарезервированному ID | отказ |
| `/itemIds` | array of strings | required, non-null | пустой допустим; без пустых/повторных IDs; порядок сохраняется | отказ |
| `/items` | array of objects | required, non-null | пустой допустим; до 200 items; ID set точно совпадает с itemIds | отказ |
| `/items/*/id` | string | required, non-null | source ID, уникален в payload; новый local UUID | отказ |
| `/items/*/name` | string | required, non-null | непустой | отказ |
| `/items/*/category` | string enum | required, non-null | `RODS`, `REELS`, `LINES`, `LURES`, `HOOKS_RIGS`, `BOATS_MOTORS`, `WEAPON_GEAR`, `OPTICS`, `CLOTHING`, `BAGS`, `TOOLS`, `CAMPING`, `ELECTRONICS`, `OTHER` | отказ |
| `/items/*/direction` | string enum | required, non-null | `FISHING`, `HUNTING`, `UNIVERSAL`; category должна быть доступна для direction | отказ |
| `/items/*/brand` | string | required, nullable | пустое значение в текущем Gear model нормализуется в null; text cap | отказ |
| `/items/*/model` | string | required, nullable | как brand | отказ |
| `/items/*/purchasedAt` | integer Long | required, nullable | epoch ms; текущий GEAR validator не задаёт диапазон | отказ |
| `/items/*/condition` | string enum | required, non-null | `NEW`, `EXCELLENT`, `GOOD`, `WORN`, `REPAIR` | отказ |
| `/items/*/cost` | finite JSON number → Double | required, nullable | если задана, finite и ≥0 | отказ |
| `/items/*/quantity` | integer Int32 | required, non-null | >0 | отказ |
| `/items/*/description` | string | required, non-null | пустая допустима | отказ |
| `/items/*/notes` | string | required, non-null | пустая допустима | отказ |
| `/items/*/createdAt` | integer Long | required, non-null | >0 | отказ |
| `/items/*/updatedAt` | integer Long | required, non-null | ≥ createdAt | отказ |
| `/items/*/photo` | object or null | required | null или descriptor с `path`, `mimeType` strings; path уникален и связан с item | отказ |

Если `/items/*/photo` — object, он содержит обязательные поля:

| JSON path | JSON type | required / null | Ограничения | Отсутствует |
|---|---|---|---|---|
| `/items/*/photo/path` | string | required внутри object | unique exact path в manifest/ZIP | отказ |
| `/items/*/photo/mimeType` | string | required внутри object | canonical pair из раздела 9 | отказ |

GEAR validates уникальность item IDs и kit IDs во всём snapshot, уникальность kit names (case-insensitive), непустые kit/item IDs/names, допустимую категорию для направления, положительное quantity, конечную неотрицательную cost, даты создания/обновления и безопасные локальные photo names. Импорт создаёт новый kit и новые items только для этого комплекта; другие локальные комплекты/items не меняются. Любая item ID mapping применяется одновременно к `itemIds` и `/items/*/id`. Для фото создаются новые локальные имена; путь ZIP не используется как local filename.

### 4.4 PLANNER / PLAN

Текущая модель содержит live local ref fields `placeId`, `gearKitIds`, `linkedOutingIds`. Их импортная замена и отдельное представление external refs описаны в разделе 5.

| JSON path | JSON type | required / null | Enum / диапазон и проверка | Отсутствует |
|---|---|---|---|---|
| `/id` | string | required, non-null | source ID совпадает с manifest; новая копия получает UUID | отказ |
| `/title` | string | required, non-null | непустой | отказ |
| `/type` | string enum | required, non-null | `FISHING`, `HUNTING`, `REST` | отказ |
| `/startsAt` | integer Long | required, non-null | epoch ms, >0 по PlannerStorage | отказ |
| `/durationMinutes` | integer Int32 | required, non-null | 1…525600 включительно | отказ |
| `/placeId` | string or null | required | null либо непустой внешний MAP place ID; в live Plan field не писать | отказ |
| `/notes` | string | required, non-null | пустая допустима; text cap | отказ |
| `/goals` | string | required, non-null | пустая допустима; text cap | отказ |
| `/status` | string enum | required, non-null | `DRAFT`, `PLANNED`, `PREPARING`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED` | отказ |
| `/gearKitIds` | array of strings | required, non-null | пустой допустим; каждый ID непустой и уникален; преобразовать во внешние GEAR references | отказ |
| `/linkedOutingIds` | array of strings | required, non-null | пустой допустим; каждый ID непустой и уникален; преобразовать во внешние JOURNAL references | отказ |
| `/createdAt` | integer Long | required, non-null | >0 | отказ |
| `/updatedAt` | integer Long | required, non-null | ≥ createdAt | отказ |
| `/checklist` | array | required, non-null | пустой допустим; максимум 500 entries суммарно | отказ |
| `/checklist/*/id` | string | required, non-null | непустой и уникальный в checklist; новая локальная копия получает UUID | отказ |
| `/checklist/*/title` | string | required, non-null | непустой | отказ |
| `/checklist/*/kind` | string enum | required, non-null | `TASK`, `REQUIRED_ITEM` | отказ |
| `/checklist/*/isCompleted` | boolean | required, non-null | true/false | отказ |

PlannerStorage проверяет уникальность plan IDs, checklist IDs в plan, отсутствие пустых/дублирующихся `gearKitIds` и `linkedOutingIds`, непустые titles, диапазон длительности и timestamp relationships. Storage не требует, чтобы live link targets существовали.

### 4.5 KNOWLEDGE / PERSONAL_RECORD

| JSON path | JSON type | required / null | Ограничения | Отсутствует |
|---|---|---|---|---|
| `/articleId` | string | required, non-null | непустой, ≤256 UTF-16 code units из root recordId; сохраняется как key, не UUID | отказ |
| `/isFavorite` | boolean | required, non-null | true/false | отказ |
| `/note` | string | required, non-null | пустая допустима; text cap | отказ |
| `/isSavedOffline` | boolean | required, non-null | true/false; не загружать материал при импорте | отказ |
| `/lastViewedAt` | integer Long | required, nullable | epoch ms, если не null — >0 | отказ |

Текущий serializer всегда пишет эти пять ключей; default personal record при отсутствующей сохранённой строке имеет `false`, пустую note, `false`, null. Orphan article ID разрешён, bundled catalog не меняется. Personal storage требует непустой articleId и уникальность articleId. Если он уже сохранён локально, импорт отказать без merge/overwrite.

Текущий `KnowledgeRepository` не предоставляет импортный метод для добавления произвольной orphan row: обычные `setFavorite`/`saveNote` идут через `updatePersonal`, которое проверяет ID по каталогу и откажет для orphan. Future implementation должна добавить узкий repository import-copy API или отдельный importer с контролируемым доступом к `KnowledgePersonalStorage.update`; он обязан сохранить orphan row и не вызывать/изменять catalog sync.

### 4.6 SAFETY / PLAN

| JSON path | JSON type | required / null | Enum / диапазон и проверка | Отсутствует |
|---|---|---|---|---|
| `/id` | string | required, non-null | source ID совпадает с manifest; новая копия получает UUID | отказ |
| `/title` | string | required, non-null | непустой | отказ |
| `/type` | string enum | required, non-null | `FISHING`, `HUNTING`, `HIKE` | отказ |
| `/place` | string | required, non-null | может быть пустой строкой | отказ |
| `/returnAt` | integer Long | required, nullable | epoch ms; если задано, >0 | отказ |
| `/participants` | string | required, non-null | может быть пустой строкой; text cap | отказ |
| `/trustedContact` | string | required, non-null | может быть пустой строкой; text cap | отказ |
| `/notes` | string | required, non-null | может быть пустой строкой; text cap | отказ |
| `/status` | string enum | required, non-null | `ACTIVE`, `RETURNED`, `CANCELLED` | отказ |
| `/createdAt` | integer Long | required, non-null | >0 | отказ |
| `/updatedAt` | integer Long | required, non-null | ≥ createdAt | отказ |

Контактные поля остаются текстом выбранного плана. Другие планы, `SafetyContact` и checklist не импортируются. Импорт не отправляет сообщения.

## 5. External references PLANNER

Текущая `PlannerPlan` имеет `placeId: String?`, `gearKitIds: List<String>` и `linkedOutingIds: List<String>`. `PlannerScreen` разрешает их через точное сравнение ID с локальными places, kits и outings; `visiblePlannerOutings` показывает локальные outing, если ID совпадает. Значит сохранить внешний ID в этих рабочих полях небезопасно.

**Решение Import V1:** все внешние ссылки сохраняются в отдельном представлении `ExternalReference`, содержащем namespace/module, исходный record ID и source record type. Для V1 namespaces/types: MAP/PLACE, GEAR/KIT и JOURNAL/OUTING. Конкретные Kotlin property names этим контрактом не назначаются.

Импортируемый локальный `PlannerPlan` получает новый ID и checklist IDs, `placeId = null`, пустые `gearKitIds` и `linkedOutingIds`. Исходные ссылки записываются отдельно как unresolved `ExternalReference`; ни одной ссылки не разрешать даже при совпадении ID. Никаких сопоставлений по имени, координатам, датам или тексту. План и checklist остаются полноценной локальной записью, отсутствие целевых объектов не влияет на загрузку/редактирование.

**Предпочтительная реализация:** sidecar-хранилище external references, keyed локальным plan ID, в том же logical Planner document/одном SharedPreferences commit, что и новый Plan и import receipt. Это не требует перегружать текущие live-link поля, но требует будущего расширения Planner storage/repository и UI. Planner UI должен показывать такие ссылки явно как внешние/неразрешённые, не вызывать существующий local resolver для них. Удаление Plan удаляет его sidecar references в том же document commit.

Позже явное ручное связывание — отдельное действие пользователя: выбрать локальный target, показать source→target и запросить подтверждение; только после этого записать локальную link field и удалить соответствующий unresolved reference. Это не часть Import V1.

## 6. SAFETY reminders без активации

`SafetyPlan` сегодня имеет `status`, `returnAt`, contact text и timestamps, но не имеет флага разрешения напоминаний. `SafetyScreen.refresh()` планирует все ACTIVE-планы с returnAt; permission flow также планирует ACTIVE-планы. `SafetyBootReceiver` после boot/package replacement планирует те же планы. Поэтому импортёр без вызова scheduler всё равно не может гарантировать отсутствие alarm.

**Решение:** будущая модель получает локальное поле разрешения напоминаний с безопасным legacy default `true`. Оно не добавляется в Export V1 payload: это состояние локального устройства, а не данные исходного плана. Все существующие записи без этого поля при чтении получают `true` и сохраняют прежнее поведение. Importer каждой копии выставляет `false` независимо от исходного ACTIVE/RETURNED/CANCELLED. Статус, дата возвращения и остальные экспортные поля сохраняются.

Пока флаг false, план доступен для просмотра и редактирования, но `SafetyScreen`, permission callback, `SafetyReminderScheduler`, receiver и `SafetyBootReceiver` не должны создавать/пересоздавать напоминания для него. Scheduler должен defensively отменять потенциальные alarms для такого plan ID. Ручное действие пользователя «Включить напоминания» меняет локальный флаг на true и явно вызывает schedule; выключение устанавливает false и cancel. Сохранение/редактирование текста не должно непреднамеренно включать флаг.

Будущая реализация меняет `SafetyPlan`, serializer/deserializer `SharedPreferencesSafetyStorage`, `SafetyScreen.refresh()`, post-save/permission paths, `SafetyReminderScheduler.schedule`, `SafetyReminderReceiver` и `SafetyBootReceiver`, добавляет UI явной активации и tests на старые preferences. `SafetyRepository.savePlan` сейчас создаёт новый план со статусом ACTIVE, а не умеет импортировать сохранённый статус как есть; потребуется отдельный импортный repository/storage путь, не подмена обычного UI save. В Import V1 контакты не создаются и сообщения автоматически не отправляются.

## 7. ID mapping и внутренние связи

Импорт всегда создаёт copy. До записи строится и durable-сохраняется полная таблица `source ID → new local ID`; генерация IDs на recovery повторно не выполняется.

| Модуль | Локальный новый ID | Внутреннее переназначение | Сохраняемые как historical/external значения |
|---|---|---|---|
| JOURNAL | outing UUID | event UUIDs; photo row UUIDs; event.outingId; photo parent relation; `gearSnapshot.outingId` | gearSnapshot kit/item IDs и данные |
| MAP | place UUID | нет; photo local names новые | MAP visit history не входит |
| GEAR | kit UUID + item UUIDs | kit.itemIds ↔ items; item.photo path → новый local filename | нет live links с прежним GEAR; source IDs не становятся local IDs |
| PLANNER | plan UUID + checklist UUIDs | ExternalReference сохраняет внешний source ID в отдельном sidecar | source MAP/GEAR/JOURNAL IDs как unresolved refs |
| KNOWLEDGE | сохраняется `articleId` как обязательный key модели | нет | orphan articleId допустим |
| SAFETY | plan UUID | нет | source plan ID не хранить в рабочих link fields |

У `MAP` фото нет отдельных IDs в export payload — только path/MIME. `GEAR` item photo также не имеет отдельного фото ID. JOURNAL photo имеет собственный ID и parent задаётся размещением descriptor в event photos или `unassignedPhotos`.

Source UUID-формат не обязателен. Внутренние mapping должны быть инъективными: один source ID одного scope указывает ровно на один новый ID; неоднозначные/повторяющиеся child IDs отклоняются. Не выполнять совпадения по сходству полей. Новые IDs проверяются на локальную уникальность до записи.

## 8. Bounded subset и лимиты

MiB/KiB двоичные: 1 MiB = 1,048,576 bytes; 1 KiB = 1,024 bytes.

| Ограничение Import V1 | Предел | Как считать |
|---|---:|---|
| Входной ZIP | 128 MiB | фактически скопированные bytes |
| Entries | 66 | центральный каталог и фактические local entries; manifest+record+до 64 фото |
| `manifest.json` | 128 KiB | фактически распакованные bytes |
| `record.json` | 8 MiB | фактически распакованные bytes |
| Одно фото | 20 MiB | фактически распакованные bytes |
| Все entries вместе после распаковки | 128 MiB | фактическая сумма, включая manifest и record |
| Фото на объект | 64 | число уникальных entries/reference, не значение NN в пути |
| Сумма фото | 120 MiB | фактическая сумма распакованных фото; общий лимит entries 128 MiB применяется дополнительно |
| Compression ratio | 100:1 | фактические uncompressed bytes / проверенные compressed data bytes каждого entry |
| Одна текстовая строка | 64 KiB UTF-8 | decoded string re-encoded UTF-8 byte count |
| JOURNAL events | 500 | число элементов `/events` |
| JOURNAL historical gear snapshot items | 200 суммарно | `/gearSnapshot/items` + `/gearSnapshot/kit/items` |
| GEAR items в kit | 200 | число `/items` |
| PLANNER checklist/task/required item | 500 суммарно | число `/checklist`, оба kind считаются вместе |
| MAP фото | 6 | текущее ограничение `PlaceRepository` |
| GEAR фото | 8 MiB на фото | текущее ограничение `GearPhotoStorage` |
| GEAR общий photo storage | 128 MiB | проверить фактический текущий объём + импортные фото |
| MAP общий photo storage | 256 MiB | проверить фактический текущий объём + импортные фото |

Все пределы применяются одновременно. Ошибка любого лимита до commit — «Архив превышает ограничения импорта» (или точная локализованная причина) и ноль изменений основных данных. Не пропускать вложения и не обрезать массивы.

Фото считываются и считаются независимо от их номера; пропуски допустимы. Число фото определяется уникальными разрешёнными paths и photo references. Фактическое payload должно ссылаться ровно на каждый фото entry и не ссылаться на отсутствующий/повторный entry.

Текущий exporter может создавать больше 500 JOURNAL events, более 200 GEAR items, более 500 PLANNER checklist entries и JOURNAL photos крупнее 20 MiB. Такие export archives намеренно не входят в bounded subset Import V1 и должны получать понятный отказ до записи.

До копирования проверить доступный объём с консервативным резервом для source ZIP, uncompressed staging, конечных photo copies и служебного запаса. Повторно проверять перед каждой фазой копирования; free-space check best-effort и не гарантирует, что место не изменится во время операции. Все фактические byte limits проверяются по потокам, не только по ZIP metadata.

## 9. Image validation

Повторно использовать текущий `ExportImageVerifier` или его проверенную общую часть. Разрешённые canonical pairs, которые exporter пишет в архив:

| Extension | Manifest MIME |
|---|---|
| `.jpg` | `image/jpeg` |
| `.png` | `image/png` |
| `.webp` | `image/webp` |
| `.bmp` | `image/bmp` |
| `.heic` | `image/heic` |
| `.heif` | `image/heif` |
| `.avif` | `image/avif` |

`.jpeg`, `.tif`, `.tiff`, `.gif` не являются canonical archive suffix V1; GIF и TIFF отвергаются verifier. Внутренние detector aliases JPEG/HEIF-family не означают, что такие aliases допустимы как manifest MIME: manifest должен соответствовать canonical pair. Допустимые на API aliases проверяются только внутри verifier.

Проверить фактический размер, расширение/MIME, signature/container structural probe и успешный полный системный decode. API 26–27: любой архив с фото отвергается, архив без фото может импортироваться. API 28+: `ImageDecoder`; AVIF — API 31+ и рабочий device decoder. Действующие пределы: source edge ≤100,000 px, source ≤100 MP, decoded edge ≤1024 px; partial image отклонять. Никакого MIME fallback и переименования содержимого.

ZIP CRC относится к распакованным bytes entry. Он не заменяет image validation. Текущий экспортный verifier, согласно экспортному контракту, не пересчитывает отдельно CRC chunks PNG; SHA-256 не является доказательством доверия.

## 10. ZIP security: нормативный parser contract

Текущий экспорт создаёт entries через `ZipOutputStream(output, UTF-8)`, не меняет entry method и не устанавливает extra fields/comment. Поэтому Import V1 принимает только узкий ZIP профиль, созданный этим writer; расширение профиля требует изменения контракта и тестов.

### 10.1 Method и flags

- Разрешён только compression method **DEFLATED (8)**. STORED не требуется текущим exporter и в Import V1 отвергается; все неизвестные методы отвергаются.
- Разрешённая general-purpose bit mask — bit 3 (data descriptor, `0x0008`) и bit 11 (EFS/UTF-8, `0x0800`), то есть ожидаемое значение flags `0x0808` для local и central headers. Любые иные flags, включая encryption, patched data, strong encryption, masked headers, deflate option flags и reserved bits, приводят к отказу.
- Для `ZipOutputStream` streaming entry ожидается data descriptor. Разрешён descriptor с signature `0x08074b50`; если signature отсутствует, V1 отвергается, потому что текущий writer формирует стандартный descriptor с signature. CRC, compressed size и uncompressed size descriptor обязаны точно совпасть с central directory.
- До фиксации parser необходимо добавить byte-level fixture test архивов, созданных текущим writer на поддерживаемых runtime. Если фактические flags/descriptor writer отличаются от указанного профиля, обновить контракт на основании fixture до написания importer, не принимать произвольные альтернативные флаги.

### 10.2 Local headers, central directory и EOCD

Importer не должен полагаться на один Android ZIP API, если API не даёт проверить полную структуру, точное количество compressed bytes, CRC и отсутствие trailing data. Рекомендуемый bounded reader:

1. Ограниченно разобрать EOCD, проверить `disk number = 0`, `central directory disk = 0`, одинаковые per-disk/total entry counts, count ≤66, directory size/offset внутри файла, comment length `0`, EOCD находится ровно в конце файла.
2. Отвергнуть multi-disk, ZIP64 EOCD/locator/extra/sentinel sizes, preamble/SFX stub, archive comment, digital signature, archive extra data и trailing bytes.
3. Разобрать ровно указанное число central-directory records. Имена ASCII и EFS flag обязательны. Отклонить extra fields, entry comments, внешние attrs, обозначающие symlink/special file, и всё вне writer profile.
4. Для каждого central record проверить method/flags, CRC/sizes/offset. `compressedSize`, `uncompressedSize`, offset и end должны помещаться в фактический файл и заданные лимиты без integer overflow.
5. Перейти к каждому local header по offset. Проверить magic, raw filename bytes, flags, method и extra-field length; raw name должен точно совпадать байт-в-байт с именем центрального каталога. Проверить отсутствие overlap local header/data/descriptor/следующего entry/central directory.
6. При bit3 local CRC и local sizes должны иметь writer-совместимое zero значение; descriptor после deflate data должен совпадать с central CRC и размерами. Никаких ZIP64 extra/data descriptors.
7. Разрешённые local entries должны идти последовательным физическим порядком, описанным в 2.1, и точно исчерпывать диапазон до центрального каталога. Нельзя оставлять незаявленные local entries.
8. Потоково распаковать каждый entry raw DEFLATE decoder-ом с жёсткой output bound; считать actual uncompressed bytes и CRC-32. Успешно дочитать до конца, проверить `Inflater.finished`, отсутствие остатка/trailing compressed bytes и точное совпадение фактического output count/CRC с descriptor и central directory.
9. Проверить exact set/order entries против manifest. После последней записи убедиться, что ZIP физически прочитан полностью до конца и не содержит скрытого suffix.

Central directory нужен для навигации, но его поля не считаются доказанными сами по себе: сверяются local header, descriptor, byte ranges и фактический распакованный поток. Compression ratio вычисляется по actual decompressed count и validated compressed data span, не по одному заявленному uncompressed size. Объём/ratio comparisons делать без overflow.

### 10.3 Paths и JSON duplicates

Raw filename bytes должны быть ASCII под EFS UTF-8 flag и декодироваться строго. Допустимы только точные имена `manifest.json`, `record.json` и canonical photo path. `\\`, абсолютный путь, `..`, `.`, пустой сегмент, case-fold collision, дубликат raw/canonical path, unexpected file и directory entry отклоняются. Никаких percent decoding или OS path concatenation с untrusted path.

Manifest entries и ZIP physical/central lists сравниваются как уникальные наборы с требуемым порядком. Дубликаты `path` или JSON keys отклоняются. Обычный `org.json.JSONObject` может скрыть повтор JSON keys; parser должен обнаружить их до построения JSONObject либо применять bounded token parser с проверкой uniqueness на каждом объекте. Нельзя полагаться на библиотечное «последнее значение побеждает».

### 10.4 Объём и parser risk

В Android-коде нет текущего importer parser. Чтобы выполнить строгую проверку local/central/descriptor, actual compressed span и CRC, потребуется собственный небольшой reader ограниченного ZIP subset поверх standard `Inflater`/CRC primitives либо библиотека, которая доказуемо предоставляет все нужные проверки и совместима с API 26. Собственный parser — security-sensitive код: ограничить его только описанным профилем, не писать универсальный ZIP extractor, добавить property/fuzz tests и независимые golden fixtures экспортера. Если стандартный API не показывает нужные byte boundaries, отдельный bounded structural scanner обязателен; одного `ZipFile`/`ZipInputStream` без доказанных гарантий недостаточно.

## 11. Durable import operation journal

### 11.1 Выбранный вариант

Рекомендуется один устойчивый import journal в Room, добавленный миграцией к существующему `JournalDatabase`, плюс компактный target-local commit receipt, который записывается **в том же модульном commit**, что и metadata записи.

Обоснование: Room уже является устойчивым хранилищем приложения и даёт транзакцию/уникальный operation ID для JOURNAL. Отдельный импорт-only database добавил бы ещё одну базу и ещё одну границу сбоя. Самого Room journal недостаточно для MAP/GEAR/PLANNER/KNOWLEDGE/SAFETY, поскольку их target commits происходят в разных SharedPreferences. Поэтому target receipt обязателен и совместно фиксируется с данными в том же module storage commit. Это saga/координируемый протокол, **не** общая транзакция Room+SharedPreferences+filesystem.

Будущая реализация должна добавить Room entity/table и non-destructive schema migration/version bump. У текущей `JournalDatabase` version 1 destructive fallback не настроен; миграция должна сохранять existing tables/data. При невозможности миграции importer fail closed.

Target receipts:

- для MAP — та же `SharedPreferences` file и один `Editor.commit` с обновлением places;
- для GEAR — один prefs commit с kit/items snapshot;
- для PLANNER — один prefs commit с plans + ExternalReference sidecar;
- для KNOWLEDGE — один prefs commit с personal rows;
- для SAFETY — один prefs commit с plans и локальным reminder opt-in состоянием;
- для JOURNAL Room rows и primary operation marker — одна Room transaction; Journal gear sidecar и receipt — один commit `SharedPreferencesJournalGearStorage`.

Центральный Room journal — источник процесса восстановления. Target-local receipt показывает, был ли именно этот operationId применён target store, если process умер между target commit и обновлением central state. Не записывать receipt и metadata разными отдельными операциями внутри одной preference file.

### 11.2 Поля operation record и states

Каждый пользовательский запуск получает новый random UUID `operationId`, сохраняемый в Room до создания staging-файлов и до первой модификации основных данных. Один operationId никогда не используется повторно для другой попытки. Новый сознательный импорт того же самого архива — новый operationId и допустимая новая копия.

Operation record хранит только recovery metadata:

- `operationId`, state/subphase, created/updated timestamps, last safe error category;
- исходные `module`, `recordType`, `recordId` после валидации;
- новый root ID и все необходимые old→new mappings;
- безопасный relative path операции в app-private staging, списки staged/final photo filenames, expected sizes/checksums;
- target receipt status/phase, включая Room и Journal gear sidecar;
- при необходимости source archive hash только как diagnostic identity текущей операции, **не** как вечный запрет повторного импорта.

Не хранить photo bytes или большие JSON payload в Bundle/Compose state. Чтобы recovery после process death не зависел от URI permission, source ZIP после bounded copy хранится в `filesDir` staging до COMPLETE/отмены. Path строится только из operationId; при чтении проверять canonical parent. ZIP plaintext может содержать личные данные, поэтому доступен только приложению и удаляется по подтверждённой очистке.

Состояния:

- `PREPARED` — operationId и recovery row устойчиво записаны; main data не тронуты.
- `STAGING` — source ZIP/attachments копируются или проверяются в operation-owned private directory; main data не тронуты.
- `DATA_COMMITTING` — все проверки и confirmation завершены; выполняется target commit.
- `ROOM_COMMITTED` — JOURNAL outing/events/photo rows и operation marker записаны одной Room transaction; Journal sidecar ещё не подтверждён.
- `DATA_COMMITTED` — все требуемые target metadata, включая sidecar, подтверждены module receipts.
- `VERIFYING` — read-back целевой записи, references, receipts и файлов.
- `COMPLETE` — post-import verification успешна; результат операции постоянен, raw/staged archive можно удалить; компактный operation receipt остаётся.
- `CANCELLED` — отмена до main-data commit; staging cleanup проверен.
- `NEEDS_RECOVERY` — результат неизвестен или есть частично зафиксированные ресурсы; автоматический повтор записи запрещён.

Каждый переход durable. Подтверждённая фаза не регрессирует; `NEEDS_RECOVERY` — hold state, сохраняющий последнюю подтверждённую фазу, и выйти из него можно только после reconciliation по receipts. Source→local ID mapping сохраняется до commit и используется при recovery; повторная генерация ID для того же operation запрещена.

### 11.3 Process-death recovery и повторный callback

На старте приложения загрузить все незавершённые операции. Не начинать молча новый импорт и не повторять модульную запись автоматически.

1. Проверить operation-owned staging path и metadata. Никогда не следовать path, полученному из ZIP.
2. Проверить target-local receipt для operationId и центральную Room запись.
3. Если подтверждены конкретные target data + receipt, продолжить только безопасные фазы read-back/sidecar/recovery, используя сохранённые mapping и operationId; не вставлять заново root запись.
4. Для JOURNAL `ROOM_COMMITTED` означает, что outing/events/photos уже записаны. Восстановить sidecar только по сохранённому source ZIP/validated snapshot, переписать его `outingId` на уже сохранённый new root ID и commit-ить sidecar вместе с receipt. После перезапуска не генерировать новый outing ID.
5. Если target commit неизвестен и receipt отсутствует/нечитаем, перевести в `NEEDS_RECOVERY`. Ничего не удалять и не повторять insert.
6. Перед удалением любого candidate file перечитать все relevant rows и доказать отсутствие ссылки. При ошибке чтения store или несогласованном receipt файл оставить и показать NEEDS_RECOVERY.
7. После `COMPLETE` результат повторного callback с тем же operationId возвращает уже сохранённый результат и никогда не создаёт вторую копию. Новый picker запуск создаёт новый operationId, поэтому пользователь вправе снова импортировать тот же архив как новую copy; SHA-256 не используется как глобальный запрет.
8. `NEEDS_RECOVERY` UI показывает модуль, время, состояние и нейтральное имя записи, не раскрывая координаты/контакты/текст. Возможные действия: «Проверить состояние»; «Продолжить безопасное завершение» только если durable receipt однозначно подтверждает уже сделанный commit; «Оставить для восстановления». Удаление допускается только для staging, когда доказано, что main data отсутствуют и файлы не используются. Нельзя предлагать слепой повтор или удаление commit-нутых данных.

Operation journal и target receipt обеспечивают восстановление после обычного process death, пока данные приложения целы. Они не обещают восстановление после clear-data, удаления базы, повреждения файловой системы, ручного удаления staging или несогласованного OS backup/restore.

## 12. JOURNAL multi-store протокол

### 12.1 Порядок подготовки и фиксации

1. Выделить operationId и new outing UUID; сгенерировать уникальные UUID для всех events и photo rows; сохранить весь mapping в durable operation row.
2. Выполнить предварительную проверку, что при source `ACTIVE`/`PAUSED` нет локального open outing. `OutingEntity.openSlot` — уникальный nullable index: `OPEN` для ACTIVE/PAUSED, `null` для COMPLETED. Обязательную повторную проверку и insert проводить в одной Room transaction, чтобы избежать race с обычным JOURNAL UI. При конфликте завершить без изменения существующего outing; не читать-изменять и не закрывать его.
3. Создать operation-owned private staging directory; фото распаковать и проверить с новыми локальными temp names, не используя archive paths как filesystem paths.
4. Проверить `gearSnapshot.outingId == source outing.id`; заменить его на new outing ID. Сохранить kit/item snapshot IDs, labels, categories, brand/model без подключения к current GEAR.
5. Перенести checked files в `journal_photos` под уникальными генерируемыми local filenames; сохранить manifest path→local filename table в operation row. Пока Room не commit-нут, файлы не считаются достигнутыми rows.
6. Одна Room transaction вставляет OutingEntity, все JournalEventEntity, JournalPhotoEntity и operation marker/phase `ROOM_COMMITTED`. Events/outings/photo row IDs внутренне согласованы; parent photos eventId строится по descriptor location; unassigned photos получают null. При исключении transaction строки откатываются вместе.
7. После подтверждения Room commit записать `JournalGearSelection` в отдельный `SharedPreferencesJournalGearStorage` по new outing ID. Sidecar и operation receipt записать одним prefs commit. Пустой/нулевой gearSnapshot означает отсутствие sidecar, но operation phase должен зафиксировать, что sidecar отсутствует намеренно.
8. Перевести operation в `DATA_COMMITTED`, выполнить read-back Room + sidecar + проверку файлов, затем `VERIFYING`→`COMPLETE`.

### 12.2 Recovery state machine для JOURNAL

| Durable phase | Что уже могло быть записано | Recovery |
|---|---|---|
| PREPARED / STAGING | только operation-owned temp; нет Room rows | Проверить, что нет Room receipt/rows для new ID. Можно продолжить staging при валидном ZIP или после явного отказа очистить только unreferenced operation-owned files. |
| DATA_COMMITTING, Room marker отсутствует | files могли быть перенесены в конечный каталог; Room outcome неизвестен | Повторно прочитать DB. Если DB доступна и outing/photo rows отсутствуют, признать Room transaction не совершённой и продолжить только по пользовательскому выбору либо безопасно убрать файлы после полного reference check. Если DB недоступна/результат двусмысленный — NEEDS_RECOVERY, файлы сохранить. |
| ROOM_COMMITTED | Room outing/events/photos и marker зафиксированы одной transaction | Не вставлять их снова. Проверить marker/root, проверить существование всех file refs; восстановить только sidecar тем же operationId/new outing ID, используя сохранённый source archive. Если sidecar/ZIP недоступен — NEEDS_RECOVERY, Room rows и фото не удалять. |
| SIDECAR receipt найден, central state отстаёт | Room commit и sidecar могли завершиться, central state не обновлён | Read-back обоих ресурсов, сверить receipt; продолжить VERIFYING, не переписывать/добавлять записи. |
| DATA_COMMITTED / VERIFYING | Все target commits подтверждены | Повторить read-back. Если все данные целы — COMPLETE; если нет — NEEDS_RECOVERY, не удалять фото и не удалять outing автоматически. |
| NEEDS_RECOVERY | Любой неопределённый исход | Только reconciliation по receipts/rows; пользователь видит объяснение. Никакой слепой rollback/reinsert. |

Эта схема позволяет транзакционно вставить **только Room строки** и обнаружить sidecar phase. Она не превращает Room, SharedPreferences и files в общую транзакцию. Сбой после помещения файла в конечный каталог, но до Room transaction может оставить orphan file; cleanup допустим только если Room и все refs достоверно проверены. Сбой после Room commit, но до sidecar может временно показать outing без gear snapshot; journal row + staging сохраняют возможность безопасно продолжить sidecar phase. Если source staging повреждён/исчез, snapshot нельзя достоверно восстановить — оставить Room данные, пометить NEEDS_RECOVERY и не выдавать ложный rollback.

## 13. Протокол записи остальных модулей и сбоев

| Модуль | Порядок и транзакционная граница | Возможное состояние при сбое | Recovery/что нельзя удалять |
|---|---|---|---|
| MAP | Сначала validated photo staging; затем файлы с новыми UUID names; один LocalStore SharedPreferences commit одновременно с новым place и target receipt; read-back. | До prefs commit возможны unreferenced files; после commit — place уже существует даже если UI не получил ответ. | Проверить target receipt и точные photo references. Если commit неизвестен — не удалять files. Без receipt не повторять insert автоматически. PlaceVisitStore не меняется. |
| GEAR | Фото в private staging; final files с новыми names; один GearStorage snapshot commit для новых items+kit+receipt; read-back. | Orphan files до commit; committed kit/items после process death; имя может конфликтовать с встроенным/пользовательским kit. | Verify item IDs/kit membership/photo refs. При uncertain commit хранить фото. Другие kits/items не менять. |
| PLANNER | Один prefs document/editor commit с plan, ExternalReference sidecar и receipt; новые plan/checklist IDs; local link fields null/empty. | Plan и sidecar co-committed; central journal может отставать. | Проверить target receipt и plan ID. Не разрешать refs через local ID lookup. Не перезаписывать существующий plan. |
| KNOWLEDGE | Один personal-storage commit с новой personal row и receipt; catalog не меняется. | Commit мог завершиться до process death; collision articleId при повторе. | Проверить receipt/articleId. При existing row без подтверждённого operation receipt — conflict, ничего не менять. Orphan ID допустим. |
| SAFETY | Один prefs commit с новым plan, remindersEnabled=false, receipt; contacts/checklists сохраняются. Scheduler не вызывается. | SharedPreferences commit мог завершиться; alarms не должны создаваться в import flow. Экран/boot могут запускаться независимо. | Проверить receipt и flag false. Scheduler/screen/receiver/boot должны исключать такие планы. Не удалять другие plans/contacts/checklists. |

Общие правила: metadata commit API модулей нужно расширить так, чтобы operation receipt записывался в том же logical commit. Для MAP/GEAR files копируются до публикации их names в metadata. Import операции работают через те же module mutation locks/serialization точки, что и пользовательские изменения; квоты, MAP count, уникальность GEAR name и конфликт JOURNAL `openSlot` перепроверяются внутри final commit critical section, а не только при preview. При prefs `commit()` false обязательно перечитать target и receipt; если результат не определён — NEEDS_RECOVERY, не удалять файлы. При exception после подтверждённого commit — не откатывать созданную копию автоматически.

## 14. Процесс SAF/UI и приватность

На уровне app root действует single-flight gate: одновременно разрешена одна активная import operation. Gate не заменяет module mutation locks, потому что пользователь может изменить данные в модуле во время ZIP preflight.

1. `ACTION_OPEN_DOCUMENT` для ZIP, получить только read access к выбранному URI.
2. Создать operationId и durable `PREPARED` row до создания operation-owned staging files.
3. Потоково скопировать ZIP с пределом 128 MiB, затем structural parse/CRC/manifest/JSON/model validation.
4. Показать privacy preview: module/type, число событий/items/photos/checklist, наличие координат/контактных строк и факт unresolved external refs. Не показывать точные координаты, телефоны или полный текст заметок по умолчанию.
5. Явное подтверждение до main-data commit. Сеть не используется. Архив и staging plaintext в private app storage, удаляются после COMPLETE или подтверждённой безопасной отмены.
6. При отмене до commit отметить CANCELLED и очистить только проверенный staging. При отмене/процессном сбое во время commit перейти к receipt-based recovery; не трактовать cancellation как доказательство rollback.
7. Никакие payload/фото/контакты/координаты не помещать в Bundle, SavedStateHandle или Compose saved state. Для восстановления используется durable journal и app-private staging, не состояние экрана.
8. Поскольку `ACTION_OPEN_DOCUMENT` URI может стать недоступен после завершения процесса, после полного копирования recovery использует только operation-owned архив. Если staging ещё не завершён и URI утратил доступ, операция не повторяется автоматически; пользователь получает запрос выбрать ZIP снова или безопасно отменить неподтверждённую операцию.

## 15. Ошибки

| Условие | Действие |
|---|---|
| Picker/confirmation отменён до commit | `CANCELLED`; очистить только operation-owned staging; основной store без изменений |
| ZIP/entry/record/photo/quantity/text лимит превышен | «Архив превышает ограничения импорта»; прекратить поток; не менять основные данные |
| Неверный version/module/type, schema, missing field или wrong null/type | Отказ всего объекта; сохранить source только пока нужен UI/diagnostics, затем безопасно очистить |
| CRC, header/descriptor/central mismatch, trailing bytes, duplicate/path/security violation | Отказ до target importer; не распаковывать неизвестные пути |
| Image decode/MIME/extension mismatch или API unsupported | Отказ всего объекта с фото; не пропускать вложения молча |
| Local store corrupt/unreadable или space quota не соблюдена | Отказ до commit, staging cleanup после проверки |
| Planner external refs | Сохранить в sidecar как unresolved; не является ошибкой |
| KNOWLEDGE `articleId` уже существует без этого operation receipt | Conflict отказ, без overwrite/merge |
| GEAR duplicate local kit name | Попросить явное имя новой copy до commit; отмена/неуникальное имя — отказ |
| JOURNAL openSlot занят | Отказ до DB transaction, текущий outing не менять |
| Module write/receipt ambiguous | `NEEDS_RECOVERY`, read-back; не повторять insert и не удалять потенциально referenced files |
| Staging cleanup error | Оставить запись операции для recovery и сообщить о остаточных temp data без внутренних абсолютных путей |

## 16. Архитектурные компоненты

Компоненты независимы и получают typed models/handles, не сырые пути из ZIP:

1. SAF input reader.
2. Durable operation journal + transition coordinator.
3. Bounded ZIP structural parser/stream reader.
4. Manifest validator.
5. Strict duplicate-aware JSON tokenizer/validator.
6. Module JSON/model validator.
7. Image verifier.
8. Private staging manager.
9. ID mapper и ExternalReference mapper.
10. Module resolver.
11. Module-specific importer/repository API с target receipt.
12. Post-import verifier.
13. Recovery coordinator и cleanup/result UI.

ZIP parser не обращается к Room/SharedPreferences и не принимает решение о записи. Module importer не распаковывает ZIP и не использует untrusted path. UI передаёт только operation state/summary, payload не пересылает через saved state.

## 17. Будущая реализация: этапы и критерии готовности

### Этап 1 — Durable journal и recovery

**Работы:** Room operation table, schema migration без потери данных; operationId/state/mapping/staging metadata; target-local receipts; восстановление state machine; retention COMPLETE receipts.

**Готово, когда:** forced process death на каждом переходе не приводит к blind reinsert; receipt точно показывает, было ли target commit; тот же operationId не создаёт копию второй раз; новый operationId допускает намеренный повторный импорт.

**Тесты:** kill process после PREPARED, посреди staging, до/после каждой prefs commit, до/после Room transaction, до/после sidecar commit, при недоступном store/файле; восстановить и убедиться, что потенциально используемые файлы не удалены.

### Этап 2 — PLANNER ExternalReference

**Работы:** отдельная typed external-reference модель/sidecar и repository; import Plan live fields null/empty; display unresolved; explicit manual bind confirmation.

**Готово, когда:** локальный объект с тем же source ID не отображается как связанный; отсутствие/удаление target не ломает plan; удаление plan очищает только его sidecar; ручная связь требует явного выбора и подтверждения.

**Тесты:** совпавшие MAP/GEAR/JOURNAL IDs, отсутствующие targets, дубликаты external refs, process death между plan/sidecar/receipt commit.

### Этап 3 — SAFETY reminder opt-in

**Работы:** `SafetyPlan` local bool с default true для старых JSON; imported copy false; update storage serializer; screen/scheduler/receiver/boot checks; отдельная кнопка включения/отмены.

**Готово, когда:** старые plans сохраняют прежнее расписание; импортированный ACTIVE plan доступен, но ни screen refresh, ни permission callback, ни receiver, ни boot не планируют его до user opt-in.

**Тесты:** старое JSON без поля, импорт ACTIVE с returnAt, refresh, разрешение notifications, boot/package replaced, explicit opt-in/opt-out, scheduler cancellation.

### Этап 4 — ZIP parser/security

**Работы:** ограниченный DEFLATED reader, flags `0x0808`, local/central/descriptor/EOCD validation, UTF-8 paths, actual bytes, ratio, CRC.

**Готово, когда:** parser принимает golden архивы реального exporter, отвергает все malformed/security fixtures до model importer, memory/disk use ограничены заданными caps.

**Тесты:** flags, encryption, ZIP64, multi-disk, duplicate paths/keys, traversal/backslash, local-central mismatch, bad/missing descriptor signature, CRC mismatch, truncated DEFLATE, trailing bytes, hidden local entries, central count mismatch, ratio/size bombs, malformed UTF-8, fuzz/property corpus.

### Этап 5 — Manifest/JSON/model validation

**Работы:** exact schemas этого документа, required/null handling, enums, ranges, IDs, bounds, reference topology.

**Готово, когда:** fixtures сериализованные текущими шести export builders проходят; missing required key/null/invalid enum/extra entry/identity mismatch отвергаются; unknown extension fields игнорируются без сохранения.

**Тесты:** каждое nullable field как null, пустые array/string где разрешено, integer overflows, finite doubles, duplicate keys/IDs, orphan KNOWLEDGE, historical gear snapshot remap, every module/type.

### Этап 6 — Private image staging

**Работы:** image validation, canonical MIME/path mapping, quota/free-space checks, generated local names, operation-owned file manifest.

**Готово, когда:** фото не может выйти из staging/target directories по заданному пути; API 26–27 отказ фото; все файлы проходят signature/decode/CRC/size и имеют проверяемую связь с metadata.

**Тесты:** повреждённые/усечённые файлы всех форматов, MIME/extension mismatch, API-specific decoding, 20 MiB individual, aggregate cap, missing file, interruption/copy failure/cleanup failure.

### Этап 7 — Module importers

Порядок: KNOWLEDGE → PLANNER → SAFETY → MAP → GEAR → JOURNAL. Первые три не имеют фото; MAP/GEAR тренируют files+prefs; JOURNAL последним из-за Room+photo+sidecar saga.

**Готово для каждого модуля, когда:** запись создаётся с новыми IDs согласно mapping; receipt co-committed; post-read verifier подтверждает все fields/refs/files; повтор одного operationId идемпотентен; существующие данные не изменяются.

**Тесты:** conflicts, prefs false/exception/read-back, sidecar partial commit, openSlot conflict, name conflict, capacity, existing identical source IDs, cleanup and recovery states.

### Этап 8 — SAF/UI и полный acceptance

**Работы:** OpenDocument, privacy preview, confirmation, cancel, progress, NEEDS_RECOVERY UI, explicit same-archive-as-new-copy semantics.

**Готово, когда:** сеть отсутствует; personal data не сохраняются в Bundle; отмена до commit не меняет stores; неопределённый commit не предлагает blind retry; результат и recoverability проверяются.

**Тесты:** picker cancel, permission lost/process recreation, user cancellation at each state, same operation callback, intentional new operation for same archive, all modules, audit of no network and no saved payload.

## 18. Открытые технические оговорки перед реализацией

1. `JournalDatabase` schema migration для import journal должна быть проверена против экспортируемой Room schema и существующих незакоммиченных изменений этапов 9–10A.4; destructive fallback запрещён.
2. Target receipt APIs потребуют будущих изменений storage APIs каждого модуля. Сейчас их нет; нельзя реализовать описанную idempotency только внутри UI coordinator.
3. Смена Planner UI/model/storage для unresolved references обязательна, иначе существующий точный ID lookup нарушит контракт.
4. Добавление reminder opt-in требует изменений `SafetyPlan`, serialization и всех путей расписания; одного изменения `SafetyRepository` недостаточно.
5. Стандартный ZIP API и собственный bounded structural parser нужно сопоставить на golden bytes реального writer до утверждения точных bit flags/descriptor. Если byte fixture расходится с профилем `0x0808`, остановить parser implementation и скорректировать контракт на основании fixture.
6. Некоторые текущие модели/хранилища JOURNAL не задают бизнес-диапазон fishCount/weight/length или timestamps; этот документ ограничивает их представимость Kotlin типами и JSON finite numbers, но не изобретает доменные границы. Новые domain caps потребуют отдельного согласования.
7. Импортированные MAP с пустым name отклоняются как вне bounded subset, так как штатный `PlaceRepository.savePlace` требует непустое имя, хотя LocalStore может прочесть legacy payload с пустым именем.
8. Реальные archives с допустимым Export V1 payload могут превышать Import V1 caps; UI обязан сообщать именно об ограничении импорта, а не о повреждении или потере части записи.

## 19. Acceptance checklist

- Exact current six payloads match schema tables, including explicit nullable values and empty collections.
- No source external ID is written into a PLANNER local relationship field.
- No imported Safety reminder is scheduled until explicit local opt-in; existing records default to old behavior.
- JOURNAL mapping updates `gearSnapshot.outingId`; historical kit/item IDs stay snapshots; sidecar/Room phases are durable and recoverable.
- Every operation has durable unique operationId and durable state before any main-data mutation.
- Same operationId is not reapplied; a fresh user-initiated operation may intentionally import same archive again.
- ZIP acceptance matches actual exporter bytes and bounded-subset limits; no untrusted filesystem paths.
- Per-target receipt and metadata share the corresponding commit boundary; no claim of global atomicity.
- Recovery never deletes files while a store could reference them and never blindly retries an uncertain insert.
- All work remains local, with no user payload in Bundle/SavedState or network requests.
