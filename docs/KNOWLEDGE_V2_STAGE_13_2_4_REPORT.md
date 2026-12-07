# Отчёт — KNOWLEDGE V2, этап 13.2.4

**Дата:** 2026-12-05 (UTC)  
**Ветка:** `arena/2eba2d1b-dikora`  
**Базовый HEAD, проверенный перед изменениями:** `265aefe3bad5165764720b707031685969b83fc1`  
**Статус реализации:** изменения внесены; выполнен только статический обзор. Компиляция и runtime-проверки намеренно не запускались.

## 1. Результат

Реализованы изменения V2 parser/models/validator для ограниченного JSON-разбора, устойчивого расчёта VERIFIED evidence, persisted editorial evidence и безопасных представлений каталога. Контракт дополнен разделом 15; этот отчёт фиксирует объём, статические проверки и ограничения.

Этап остаётся read-only и изолированным от V1. Не реализовывались V2 Writer, миграции, синхронизация, интеграция с пользовательским UI или изменения Room.

## 2. Изменения реализации

### Parser (`KnowledgeV2Parser.kt`)

- Введён итеративный scanner JSON-значений/границ Article без рекурсивного обхода, с пределом вложенности 128.
- До материализации Article измеряется размер исходного UTF-8 фрагмента. Article больше 1 MiB заменяется на `null` в Reader-представлении, пропускается с диагностикой `json.article_size`, а допустимые соседние записи декодируются независимо.
- Сравнение ключей `articles`/`id` избегает создания полной строки для обычных непроэкранированных ключей.
- Ограничены массивы с учётом пути; пропуск избыточных необязательных media имеет общий предел. Добавлено декодирование persisted no-end-date, safety и unknown-country evidence.
- Исходный JSON не чинится и не сериализуется обратно. Общий входной `String` и допустимые записи всё ещё находятся в памяти; это ограничение описано в контракте.

### Models (`KnowledgeV2Models.kt`)

- Добавлены структурированные типы `CompetentSafetyReviewEvidence` и `UnknownCountryEditorialEvidence`; расширен `EditorialScopeReview`.
- Успешный parse result явно различает `decodedCatalog` и безопасный `safeCatalog`; compatibility alias `catalog` указывает на безопасное представление.
- Добавлены usable views для статей, источников, сущностей, тегов, синонимов, медиа и related links. Невалидные/неоднозначные synonym keys, media и связи на недоступные статьи не входят в safe view, но исходные декодированные данные не переписываются.
- Документировано, что `decodedCatalog` не сохраняет unknown fields, форматирование и пропущенные/недекодированные записи и потому не является lossless round-trip источником.

### Validator (`KnowledgeV2Validator.kt`)

- VERIFIED coverage переписан на BitSet-маски по block × region с объединением сезонного покрытия и кэшированием проверки географии/периода источника.
- Добавлен лимит 1 000 000 операций coverage/source-scope. При превышении статья fail-closed и не получает VERIFIED.
- `NO_END_DATE_STATED` принимается только при persisted evidence для точной пары source/region, связанном с текущим verification note и подтверждённом тем же пригодным Source: `CONTENT_REVIEWED`, checkedAt, географическое и временное соответствие плюс SourceLink `SUPPORTS` для блока/региона. Evidence другого источника не переносится.
- Пустые региональные/сезонные области требуют persisted editorial confirmations с reviewer, допустимой датой и SHA-256 точного verificationNote.
- Неизвестная страна требует persisted evidence для конкретной RegionScope, текущей revision и verificationNote. Внешние callbacks могут veto-ить, но не создавать evidence.
- Safety статья требует persisted competent review, связанный с текущей revision, verificationNote и точным набором content block IDs; одного callback недостаточно.
- Ограничены scope-массивы SourceLink и обход соответствующих evidence. При fatal catalog error эффективные статусы принудительно становятся UNVERIFIED, usable статьи и synonym index закрываются; related-ссылки диагностируются как неразрешимые при сохранении исходных IDs.

## 3. Регрессионные тесты добавлены/изменены

- `KnowledgeV2ParserTest`: граница глубины, крайне глубокий ввод, oversized Article между допустимыми соседями, декодирование persisted editorial evidence.
- `KnowledgeV2ValidatorTest`: callback без persisted safety review не повышает статус; соответствующая сохранённая запись позволяет пройти эту проверку.
- `KnowledgeV2AuditRegressionTest`:
  - no-end evidence от другого Source не подтверждает Source, который поддерживает отдельный claim;
  - safety evidence привязан к revision и verificationNote, callback не заменяет его;
  - unknown-country callback не заменяет persisted RegionScope evidence;
  - safe views исключают недопустимый media, unresolved/ambiguous synonyms и related links, сохраняя исходные ID в decoded data;
  - fatal catalog закрывает related links и effective statuses;
  - крупный synthetic coverage input ограничивается work budget.

Тесты только добавлены/обновлены. Они **не выполнялись**.

## 4. Документация

В `docs/KNOWLEDGE_V2_CONTRACT.md` добавлен раздел 15, фиксирующий лимиты и поведение parser, сохранённые evidence для VERIFIED, разницу decoded/safe views, невозможность lossless round-trip и границы этапа.

## 5. Проверки и ограничения

Выполнен статический обзор затронутых файлов и call sites, поиск остаточных ссылок на `rawCatalog`/удалённые helper names, просмотр критических участков parser/validator и проверка текстовых файлов на UTF-8/final newline. Для нового раздела контракта проверено отсутствие trailing whitespace; `git diff --check` выполнен.

По прямому ограничению пользователя не запускались Gradle, KSP, компиляция, unit tests, Android Lint, CI или APK build. Поэтому компиляционная и runtime-корректность не подтверждена и не заявляется.

## 6. Сохранность и Git

- До первого изменения проверены branch/HEAD и safety snapshot: ref `refs/safety/local-snapshot-2026-12-05` совпадал по tree с safety commit `ec5a440a8e3bc0887669068590a463ca9eb70e0b` (`3cdc9ea5cd0dcfcd74397e25055d03b5a7a6116b`).
- До правок существовали локальные незакоммиченные изменения: `README.md` был изменён, также имелось 102 untracked files. Эти наработки не сбрасывались и не заменялись намеренно.
- На конец этапа ветка остаётся `arena/2eba2d1b-dikora`; `git status` показывает исходный modified `README.md` и локальные untracked пути/директории. Целевые V2-файлы и этот отчёт находятся среди workspace untracked content.
- Не выполнялись `reset`, `clean`, `restore`, смена ветки, merge/rebase/cherry-pick, Git sync, stage, commit или push.

## 7. За пределами этапа

Не изменялись намеренно модели/repository V1, `app/src/main/assets/knowledge/catalog-v1.json`, personal/collections V1, UI, `DikoraApp`, Room schema и пользовательские данные. Миграции и V2 Writer отсутствуют. Внешние/платные сервисы не добавлялись.

**Итог:** реализация этапа и текстовая документация подготовлены; обязательные runtime/build проверки пропущены по указанию пользователя. На этом работа остановлена до отдельного разрешения на следующий этап.
