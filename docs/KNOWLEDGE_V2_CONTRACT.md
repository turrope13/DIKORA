# DIKORA KNOWLEDGE 2.0 — Этап 13.1.2
## Финальная техническая проверка контракта данных перед реализацией

**Статус:** проектная спецификация перед реализацией. Уточнения этапа 13.1.2 внесены; модель в приложении не внедрялась, миграция данных не выполнялась.  
**Основание аудита:** `app/src/main/assets/knowledge/catalog-v1.json`, модели/хранилища KNOWLEDGE и рабочие файлы подборок, просмотренные в текущем checkout.  
**Достоверность:** JSON и исходники изучены локально. Внешние URL, лицензии и фактическая точность текстов не проверялись. `VERIFIED` существующим материалам не присваивается.

## 1. Зафиксированные решения и границы

1. Основная категория одна; статья не дублируется ради нескольких разделов.
2. Личная библиотека и подборки — пользовательские данные, не редакционная категория каталога.
3. `contentBlocks` — единственное хранилище текста статьи, включая практические рекомендации и предупреждения. Отдельных массивов рекомендаций и предупреждений нет.
4. `sources[]` — единственный реестр источников. В статье хранится только связь со Source и область содержания, к которой эта связь относится.
5. `synonyms[]` — единственный словарь синонимов. В Entity нет `aliases`/`aliasIds`.
6. Entity не хранит обратный список статей. Статья ссылается на Entity через `canonicalEntityId`; обратный список при необходимости вычисляется.
7. Регион, сезон, архивность и достоверность — независимые понятия.
8. Текущие article ID, `personal_v1`, `collections_v1` и экспорт `PERSONAL_RECORD` не переименовываются и не мигрируются на этом этапе.
9. Формат рассчитан на локальный JSON и Kotlin JSON parser: без сервера и без обязательного Room.

## 2. Единые ID редакционной таксономии

Формат ID направления: `direction:<stable-kebab-id>`. ID подкатегории: `subcategory:<direction-kebab-id>.<subcategory-kebab-id>`. ID стабильны и не зависят от русской подписи. Направления и подкатегории ниже — утверждаемый словарь; пользовательская библиотека в него не входит.

| ID направления | Отображаемое название | Подкатегории (стабильные ID → подпись) | Правило принадлежности | Допустимые типы материалов |
|---|---|---|---|---|
| `direction:fish` | Энциклопедия рыб | `subcategory:fish.freshwater` Пресноводные; `subcategory:fish.coastal` Морские и прибрежные; `subcategory:fish.identification` Определение; `subcategory:fish.habitat` Среда обитания | Основной предмет — рыба/профиль вида. Практика лова и нормы относятся к другим направлениям и связываются с профилем. | `SPECIES_PROFILE`, `IDENTIFICATION_GUIDE`, `COMPARISON` |
| `direction:fauna` | Энциклопедия животных и птиц | `subcategory:fauna.birds` Птицы; `subcategory:fauna.mammals` Млекопитающие; `subcategory:fauna.other-groups` Другие группы; `subcategory:fauna.identification` Определение; `subcategory:fauna.behaviour` Поведение и наблюдение | Основной предмет — животный вид и его проверенное описание. Практические и безопасностные темы не копируют профиль вида. | `SPECIES_PROFILE`, `IDENTIFICATION_GUIDE`, `COMPARISON` |
| `direction:flora` | Растения и природная среда | `subcategory:flora.trees` Деревья; `subcategory:flora.herbs` Травянистые растения; `subcategory:flora.berries` Ягоды и плоды; `subcategory:flora.habitats` Местообитания; `subcategory:flora.identification` Определение | Основной предмет — растение/среда. Общая осторожность не становится профилем конкретного вида; съедобность и опасность требуют отдельной проверки. | `SPECIES_PROFILE`, `IDENTIFICATION_GUIDE`, `COMPARISON` |
| `direction:tracks` | Следы и признаки присутствия животных | `subcategory:tracks.footprints` Отпечатки; `subcategory:tracks.trails` Дорожки; `subcategory:tracks.other-signs` Другие признаки; `subcategory:tracks.comparison` Сравнение похожих признаков | Основной предмет — след/признак, а не профиль животного. Связь с видом ставится только при обосновании. | `IDENTIFICATION_GUIDE`, `COMPARISON` |
| `direction:fishing-practice` | Практическая рыбалка | `subcategory:fishing-practice.preparation` Подготовка; `subcategory:fishing-practice.methods` Методы; `subcategory:fishing-practice.catch-handling` Обращение с уловом; `subcategory:fishing-practice.conditions` Условия | Основной предмет — практика рыбалки. Юридические ограничения остаются в `direction:regulations`. | `PRACTICAL_GUIDE`, `CHECKLIST` |
| `direction:hunting-practice` | Практическая охота | `subcategory:hunting-practice.preparation` Подготовка; `subcategory:hunting-practice.methods` Методы; `subcategory:hunting-practice.observation` Наблюдение; `subcategory:hunting-practice.safe-practice` Безопасная практика | Основной предмет — практика охоты. Закон и региональные разрешения не дублируются; рискованные инструкции требуют отдельного редакционного допуска. | `PRACTICAL_GUIDE`, `CHECKLIST` |
| `direction:gear` | Снаряжение и экипировка | `subcategory:gear.clothing` Одежда; `subcategory:gear.packs` Рюкзаки и комплекты; `subcategory:gear.navigation-communication` Навигация и связь; `subcategory:gear.use-care` Применение и уход | Основной предмет — снаряжение, система или чек-лист; пользовательский инвентарь остаётся в отдельном модуле. | `GEAR_GUIDE`, `CHECKLIST`, `COMPARISON` |
| `direction:methods` | Техника, методы и руководства | `subcategory:methods.route-planning` Маршрут и план возврата; `subcategory:methods.nature-observation` Наблюдение природы; `subcategory:methods.field-methods` Полевые методы; `subcategory:methods.checklists` Чек-листы | Общая методика или руководство, не принадлежащее преимущественно к виду, безопасности или праву. | `PRACTICAL_GUIDE`, `IDENTIFICATION_GUIDE`, `CHECKLIST` |
| `direction:safety` | Безопасность и первая помощь | `subcategory:safety.prevention` Профилактика; `subcategory:safety.water-cold` Вода и холод; `subcategory:safety.emergency-communication` Экстренная связь; `subcategory:safety.first-aid` Первая помощь | Основной предмет — снижение риска/экстренная помощь. Медицинские и спасательные инструкции публикуются только после отдельной проверки. | `SAFETY_GUIDE`, `CHECKLIST` |
| `direction:regulations` | Законодательство и официальные ограничения | `subcategory:regulations.fishing` Рыбалка; `subcategory:regulations.hunting` Охота; `subcategory:regulations.permits-access` Разрешения и доступ; `subcategory:regulations.protected-areas` Охраняемые территории | Основной предмет — официальное правило и его применимость. Обязательны территория, период действия и первичный источник; без них не показывать как актуальную норму. | `REGULATORY_GUIDE`, `CHECKLIST` |
| `direction:seasonal` | Сезонный календарь | `subcategory:seasonal.phenology` Фенология; `subcategory:seasonal.environmental-conditions` Условия среды; `subcategory:seasonal.regional-calendar` Региональные наблюдения | Основной предмет — сезонные природные наблюдения/условия. Разрешённые сроки не выводятся из фенологии и относятся к Regulations. | `SEASONAL_OVERVIEW`, `CHECKLIST` |

`direction:personal-library` намеренно **не существует**: «Личные подборки и библиотека» — пользовательский раздел, не значение `primaryCategoryId`.

### Проектная классификация текущих 23 статей

Текущие категории приведены из JSON. Предлагаемые теги здесь — редакционные подписи-кандидаты, а не уже заведённые `tagId`; перед импортом их нужно сопоставить со словарём тегов. Сущности `taxon:*` и `sign:*` ниже — предварительные локальные проектные ID для связи статей, не подтверждённые научные, таксономические или внешние идентификаторы. Slug — внутреннее имя проекта. Научные имена и внешние ID не назначаются без фактической проверки источника.

| Article ID | Текущее название | Текущая категория | Основной ID направления | Предлагаемый ID подкатегории | Теги-кандидаты | Каноническая сущность | Проблема/неоднозначность |
|---|---|---|---|---|---|---|---|
| `fish-perch-eu` | Окунь речной | `FISH` | `direction:fish` | `subcategory:fish.freshwater` | пресноводный, определение, внешние признаки, обращение | `taxon:perch-river` (предварительно) | Суффикс `eu` не определяет регион. Описание смешано с обращением/отпусканием; источник требует проверки. |
| `fish-pike` | Щука | `FISH` | `direction:fish` | `subcategory:fish.freshwater` | пресноводный, определение, безопасное обращение, отпускание | `taxon:pike` (предварительно) | Профиль вида включает рекомендации по обращению; нормы намеренно не приведены. |
| `fish-zander` | Судак | `FISH` | `direction:fish` | `subcategory:fish.freshwater` | пресноводный, определение, внешние признаки, обращение | `taxon:zander` (предварительно) | Регион/сезон только свободным текстом; утверждения не проверялись. |
| `bird-mallard` | Кряква | `BIRDS` | `direction:fauna` | `subcategory:fauna.birds` | птицы, водоплавающие, определение, оперение, наблюдение | `taxon:mallard` (предварительно) | Сезонное оперение в прозе; текст оговаривает, что это не руководство для определения добычи. |
| `bird-capercaillie` | Глухарь | `BIRDS` | `direction:fauna` | `subcategory:fauna.birds` | птицы, лес, определение, наблюдение, сезонность | `taxon:capercaillie` (предварительно) | Уусимаа не является формальной областью; наблюдение не превращать в охотничью инструкцию. |
| `bird-whooper-swan` | Лебедь-кликун | `BIRDS` | `direction:fauna` | `subcategory:fauna.birds` | птицы, водоплавающие, определение, дистанция, гнездование | `taxon:whooper-swan` (предварительно) | Текст отдельно запрещает выводить безопасность льда из сезонного присутствия птиц. |
| `mammal-moose` | Лось | `MAMMALS` | `direction:fauna` | `subcategory:fauna.mammals` | млекопитающие, дистанция, дорога, следы | `taxon:moose` (предварительно) | Профиль включает безопасность встречи и следы; самостоятельные материалы должны связываться, не дублировать профиль. |
| `mammal-red-fox` | Лисица обыкновенная | `MAMMALS` | `direction:fauna` | `subcategory:fauna.mammals` | млекопитающие, хищники, определение, следы, признаки присутствия | `taxon:red-fox` (предварительно) | Текст упоминает следы/помёт; отдельная статья оправдана только как самостоятельный материал. |
| `mammal-brown-bear` | Бурый медведь: наблюдение с дистанции | `MAMMALS` | `direction:fauna` | `subcategory:fauna.mammals` | млекопитающие, наблюдение, дистанция, безопасность | `taxon:brown-bear` (предварительно) | По заголовку профиль вида, по содержанию акцент на снижении риска; нужна отдельная проверка безопасности. |
| `plant-berries-caution` | Ягоды: безопасное определение прежде сбора | `PLANTS` | `direction:flora` | `subcategory:flora.berries` | растения, ягоды, определение, безопасность | null | Общая статья, не профиль конкретного растения; из неё нельзя выводить перечень съедобных/ядовитых видов. |
| `plant-conifers` | Сосна и ель: первые признаки для наблюдения | `PLANTS` | `direction:flora` | `subcategory:flora.trees` | растения, деревья, хвойные, сравнение, определение | null | Сравниваются два объекта; нет одного canonical subject. Не делить автоматически на дублирующие копии. |
| `tracks-hoofprints` | Копытные следы: что можно и нельзя заключить | `TRACKS` | `direction:tracks` | `subcategory:tracks.footprints` | следы, копытные, определение, неопределённость | `sign:hoofprint` (предварительно) | Несколько видов; не привязывать к одному. Возможна связь с профилем лося, но это не идентичность. |
| `tracks-fox` | Следы лисицы | `TRACKS` | `direction:tracks` | `subcategory:tracks.footprints` | следы, лисица, определение, похожие виды | `taxon:red-fox` (предварительно) | Использует ту же сущность, что профиль лисицы; это отдельная тема, а не второй профиль. |
| `tracks-hare` | Заячья дорожка на снегу | `TRACKS` | `direction:tracks` | `subcategory:tracks.trails` | следы, дорожка, снег, зайцеобразные, определение | `sign:lagomorph-track` (предварительно) | В тексте не определён конкретный вид зайцеобразного; не назначать его без данных. |
| `gear-layering` | Одежда слоями для переменчивой погоды | `GEAR` | `direction:gear` | `subcategory:gear.clothing` | снаряжение, одежда, слои, погода | null | Практическая рекомендация; региональная фраза свободная, не формальный климатический профиль. |
| `gear-day-pack` | Проверка дневного рюкзака | `GEAR` | `direction:gear` | `subcategory:gear.packs` | снаряжение, рюкзак, чек-лист, связь, навигация | null | Состав зависит от маршрута и условий; это не универсальная гарантия безопасности. |
| `guide-first-outing` | Первый выход: маршрут и план возврата | `GUIDES` | `direction:methods` | `subcategory:methods.route-planning` | маршрут, планирование, возврат, погода, доступ | null | Есть регионально зависимые правила доступа и безопасность; правовые выводы не универсальны. |
| `guide-leave-no-trace` | Бережное наблюдение за природой | `GUIDES` | `direction:methods` | `subcategory:methods.nature-observation` | наблюдение, местообитание, уязвимые виды, доступ | null | Ограничения зависят от территории; нужны ссылки на условия её управляющей организации. |
| `season-finland-overview` | Сезоны природы в южной Финляндии | `SEASONAL` | `direction:seasonal` | `subcategory:seasonal.phenology` | сезонность, фенология, погода, лёд | null | Смешивает сезонные наблюдения, погоду и предупреждение о льде; не календарь разрешений. «Южная Финляндия» не формализована. |
| `safety-emergency-plan` | Связь и действия при чрезвычайной ситуации | `SAFETY` | `direction:safety` | `subcategory:safety.emergency-communication` | безопасность, экстренная связь, маршрут, план возврата | null | Указание 112 и URL в v1 не подтверждает проверку всего текста. |
| `safety-cold-water` | Холодная вода и риск переохлаждения | `SAFETY` | `direction:safety` | `subcategory:safety.water-cold` | безопасность, вода, холод, спасение, медицинская проверка | null | Высокорисковая тема; исходный текст не считает себя медицинской/спасательной инструкцией. Нужны эксперты и первичные источники. |
| `rules-fishing-official-check` | Рыбалка в Финляндии: сначала проверь действующие правила | `REGULATIONS` | `direction:regulations` | `subcategory:regulations.fishing` | рыбалка, правила, регион, срок действия, официальный источник | null | Это инструкция проверять нормы, не свод правил. В v1 один URL при упоминании нескольких источников. |
| `rules-hunting-official-check` | Охота в Финляндии: сверка источников и региона | `REGULATIONS` | `direction:regulations` | `subcategory:regulations.hunting` | охота, правила, регион, срок действия, официальный источник | null | Даты/нормы намеренно не заданы; в v1 один URL при нескольких упомянутых организациях. |

### Допустимые типы материалов

Единственный enum `ArticleType`: `SPECIES_PROFILE`, `IDENTIFICATION_GUIDE`, `PRACTICAL_GUIDE`, `GEAR_GUIDE`, `CHECKLIST`, `SAFETY_GUIDE`, `REGULATORY_GUIDE`, `SEASONAL_OVERVIEW`, `COMPARISON`. Допустимость типа проверяется по таблице таксономии; тип сам по себе не определяет достоверность.

### Словарь тегов

`tagIds` ссылаются на записи верхнего уровня `tags`. ID формата `tag:<stable-kebab-id>`, подписи локализуемы. Примеры ниже используют только эти ID:

| tagId | Отображаемая подпись |
|---|---|
| `tag:freshwater` | Пресноводный |
| `tag:identification` | Определение |
| `tag:handling` | Обращение |
| `tag:release` | Отпускание |
| `tag:safety` | Безопасность |
| `tag:emergency-contact` | Экстренная связь |
| `tag:route-plan` | План маршрута |

Другие предложенные метки в реестре статей выше — редакционные кандидаты: их tagId нужно завести в словарь до включения в JSON. Невалидный tag ID не должен подменяться произвольной строкой.

## 3. Единый контракт JSON

### Корень каталога

```json
{
  "schemaVersion": 2,
  "revision": 1,
  "taxonomy": [],
  "tags": [],
  "entities": [],
  "synonyms": [],
  "sources": [],
  "articles": []
}
```

`schemaVersion` — версия структуры; `revision` — версия содержимого каталога. Они не взаимозаменяемы. Каталог — обычный локальный JSON. Для чтения не нужны сервер, универсальная CMS или Room. Можно держать каталог как один packaged asset и разбирать `org.json`/Kotlin-моделями с валидатором.

### Article

| Поле | Тип | Обязательность | Ограничения/валидация | Пример |
|---|---|---|---|---|
| `id` | string | обязательно | Уникальный неизменяемый ID; legacy IDs сохраняются. Новые — lowercase ASCII kebab-case. | `fish-perch-eu` |
| `type` | `ArticleType` | обязательно | Из enum выше и разрешён для `primaryCategoryId`. Неизвестный тип делает эту статью недоступной, не переводя каталог в другую схему. | `SPECIES_PROFILE` |
| `title` | string | обязательно | Непустой; проектный максимум 160 Unicode code points. | `Окунь речной` |
| `summary` | string | обязательно | Непустой; максимум 500 Unicode code points. | Текущее summary из v1. |
| `contentBlocks` | array[ContentBlock] | обязательно | Непустой; только известные типы, стабильные уникальные block ID. Без HTML, скриптов и скрытых сетевых ресурсов. | см. пример |
| `primaryCategoryId` | string | обязательно | Существует в `taxonomy`, ровно одна категория. | `direction:fish` |
| `subcategoryId` | string or null | опционально; default null | Если указан, существует и принадлежит указанному направлению; неизвестный/не принадлежащий подкатегории ID — ошибка этой Article, не заменять другой подкатегорией. | `subcategory:fish.freshwater` |
| `tagIds` | array[string] | опционально; default `[]` | Повторы — ошибка Article. Неизвестный tag ID — warning: сохранить raw ID, исключить неизвестный тег из отображаемых/поисковых тегов, Article остаётся доступной. | `[` `tag:freshwater` `]` |
| `canonicalEntityId` | string or null | опционально; default null | Если указан, ID должен разрешаться в `entities`; неизвестный ID — warning и unresolved entity link (не приписывать статью другой сущности), Article остаётся доступной. Для общего/сравнительного материала допустим null. | `taxon:perch-river` |
| `regionScopes` | array[RegionScope] | опционально; default `[]` | Пустой массив означает «применимость не задана», не «весь мир». | см. раздел 6 |
| `seasonality` | array[SeasonScope] | опционально; default `[]` | Период не выводится автоматически из prose или региона. | см. раздел 6 |
| `relatedArticles` | array[ArticleLink] | опционально; default `[]` | Уникальные пары target ID/relation; target может быть unresolved, см. раздел 7. | `[{"articleId":"tracks-fox","relationType":"TRACKS_OF"}]` |
| `sourceRefs` | array[ArticleSourceLink] | опционально; default `[]` | Все sourceId существуют. Только эта связь указывает, какие блоки/темы рассматривались с данным источником. | см. раздел 5 |
| `verificationStatus` | enum | обязательно | `UNVERIFIED`, `REFERENCE`, `VERIFIED`, `STALE`, `CONFLICTING`. | `UNVERIFIED` |
| `verifiedAt` | ISO date `YYYY-MM-DD` or null | обязательно | Дата последней полной содержательной проверки: обязательна для `VERIFIED` и для `STALE`, если оно ранее было VERIFIED; для `UNVERIFIED`, `REFERENCE`, `CONFLICTING` — null. Не заполнять датой сборки/обращения к URL. | `null` |
| `verificationNote` | string or null | обязательно | Для `VERIFIED`, `STALE`, `CONFLICTING` — непустая причина/объём/состояние проверки. Для `UNVERIFIED` и `REFERENCE` может быть null; для примеров указано пояснение, что внешняя проверка не проводилась. | `null` для v1-примера |
| `editorialScopeReview` | object or null | опционально; default null | Только явные сохранённые редакторские подтверждения отсутствия региональных/сезонных утверждений и подтверждения отсутствия конечной даты. Каждое подтверждение содержит reviewerId, confirmedAt и SHA-256 точного `verificationNote`; не выводится автоматически. | см. ниже |
| `revision` | integer | обязательно | Положительная ревизия статьи, увеличивается при изменении содержимого. | `1` |
| `offlineAvailability` | object | обязательно | Фактическая упаковка текста/обязательных ресурсов; не пользовательское состояние. | `{"textBundled":true,"requiredAssetIds":[]}` |
| `media` | array[MediaAsset] | опционально; default `[]` | Все локальные media ID уникальны; при наличии ресурса обязательны метаданные ниже. | `[]` |
| `lifecycle` | enum | обязательно | `ACTIVE` или `ARCHIVED`; не задаёт достоверность. | `ACTIVE` |

`editorialScopeReview` имеет optional-поля `noRegionalClaims` и `noSeasonalClaims`, каждое — `{reviewerId, confirmedAt, verificationNoteSha256}` или null. `noEndDateEvidence` — optional array до 100 элементов `{regionScopeId, sourceId, reviewerId, confirmedAt, verificationNoteSha256}`. Дата должна быть валидной ISO date не позже `verifiedAt`; reviewerId непустой; SHA-256 считается от точной UTF-8 строки `verificationNote`. Для `NO_END_DATE_STATED` требуется такой элемент, `Source` со статусом `CONTENT_REVIEWED`, `checkedAt`, совпадающим географическим и временным охватом и `SUPPORTS` для соответствующего региона; любая противоречащая reviewed-ссылка блокирует подтверждение. Эти поля не изменяют V1 и отсутствуют у старых Article; отсутствие подтверждения никогда не считается согласием редактора.

Строковые поля — Unicode plain text; считать длину в Unicode code points, не UTF-16 code units. Для перечисленных ниже полей лимиты являются максимальными, пустые/пробельные строки запрещены, если явно не указано обратное. Лимиты не основание обрезать legacy/user data: при превышении запись не проходит валидацию, автоматическое усечение запрещено.

### Синтаксис ID, лимиты и даты

- Глобальные registry IDs (`article.id`, taxonomy/subcategory, tag, entity, source, media) — уникальны в пределах своего соответствующего каталога/namespace. Форматы: article `^[a-z0-9]+(?:-[a-z0-9]+)*$` (legacy ID допустим, если он уже существует и уникален); direction `direction:<slug>`; subcategory `subcategory:<direction-slug>.<subcategory-slug>`; tag `tag:<slug>`; source `source:<slug>`; media `media:<slug>`; entity — regex выше. Slug — lowercase ASCII, сегмент 1..64 символа. Registry ID целиком — не более 160 символов. ID не переиспользовать для другой сущности.
- `ContentBlock.id` — `b-<stable-kebab-id>`, 3..80 ASCII символов, уникален только внутри одной Article. RegionScope и SeasonScope ID — соответственно `region:<slug>` и `season:<slug>`, уникальны внутри массива своего владельца (см. раздел 5). Ссылки не делают локальные ID глобальными.
- `schemaVersion` — ровно integer 2; root `revision` и Article `revision` — integer 1..2 147 483 647, без дробной части. Все счётчики, размеры и индексы должны быть конечными целыми в указанных диапазонах.
- Массивы: каталог `articles` ≤ 10 000; `taxonomy` ≤ 100, `tags` ≤ 2 000, `entities` ≤ 20 000, `synonyms` ≤ 100 000, `sources` ≤ 10 000; сумма Article `media[]` по каталогу ≤ 10 000. В taxonomy ≤ 100 subcategories и ≤ 9 allowedArticleTypes на одну запись. В Article: `contentBlocks` 1..500; `tagIds` ≤ 100; `regionScopes` ≤ 100; `seasonality` ≤ 100; `relatedArticles` ≤ 200; `sourceRefs` ≤ 500; `media` ≤ 100. Один block: list `items` 1..100, steps 1..100; table `columns` 1..20, `rows` 0..500, каждая строка строго равна числу columns. Размер сериализованного UTF-8 каталога ≤ 50 MiB, одной Article ≤ 1 MiB. Превышение — ошибка документа, статья или массива соответствующего владельца по области повреждения; не усекать.
- Максимумы строк (code points): `id` 160; Article `title` 160, `summary` 500; ContentBlock `text`/item/step text 8 000 каждый; суммарный текст одной Article 100 000; таблица cell 2 000; Region/Season `label` 200, `applicabilityNote`/`note` 2 000; Source `title` 300, `limitations` 2 000; ArticleSourceLink `limitations` 2 000; synonym `term` 200; Entity `canonicalName` 200, `scientificName` 200; tag `label` 100. Остальные свободные строки — максимум 2 000, если поле не определено иначе. URL ≤ 2 048 символов.
- Все даты — календарная Gregorian ISO date `YYYY-MM-DD`, с реальной проверкой дня/месяца (не только regex). Timestamp в этом контракте не принимается. Некорректные даты — ошибка записи-владельца. Для интервала `from/to` границы включительны и from ≤ to. Дата в будущем допустима лишь если источник явно описывает будущий период действия; иначе warning для правового scope.
- Массивы по умолчанию применяются только для отсутствующих optional полей согласно таблице Article; превышение лимита и `null` вместо массива не трактовать как пустой список. Дополнительные registry поля, унаследованные от данных, должны соблюдать соответствующие поля/лимиты.


### ContentBlock — единственный источник текста статьи

Каждый блок имеет `id: string` (уникален внутри статьи) и `type`. Любое предупреждение или практическая рекомендация хранится только как соответствующий content block. В Article **нет** массивов `warnings` и `practicalRecommendations`.

| Тип блока | Поля | Проверка |
|---|---|---|
| `heading` | `id`, `type`, `level` (1..3), `text` | Непустой text. |
| `paragraph` | `id`, `type`, `text` | Непустой plain text. |
| `list` | `id`, `type`, `ordered` (boolean), `items[]` | Не менее одного непустого item. |
| `recommendation` | `id`, `type`, `text`, `appliesWhen` (string or null) | Рекомендация — блок статьи; не копировать её в отдельный массив. Проверка зависит от тематики. |
| `warning` | `id`, `type`, `severity` (`INFO`, `CAUTION`, `HIGH_RISK`), `text` | Текст предупреждения хранится здесь один раз. `HIGH_RISK` не означает медицинскую проверку. |
| `steps` | `id`, `type`, `steps[]` объектов `{text}` | Порядок значим; источники привязываются через ArticleSourceLink, не дублируются в шаге. |
| `table` | `id`, `type`, `columns[]: string`, `rows[][]: string` | `columns` — непустые строки заголовков; каждая row — массив строк, число ячеек равно числу columns. Пустая строка допустима как пустая ячейка; null, числа, boolean, вложенные массивы/объекты запрещены. Не интерпретировать ячейки как HTML/Markdown/формулы. |

`sourceRefs` связываются с `contentBlocks[].id`; сами блоки не хранят дублирующие source lists. Связанный материал — ArticleLink, не копия его содержания.

### ArticleLink

`ArticleLink = {articleId, relationType}`. `relationType` — закрытый enum `RELATED`, `TRACKS_OF`, `PROFILE_OF`, `PRACTICE_FOR`, `REGULATES`; relation описывает редакционную навигацию, не доказательство достоверности связанного материала. Для пары `(articleId, relationType)` допускается одна запись; self-link запрещён. Неизвестный target articleId сохраняется как unresolved, по правилам раздела 8. Неизвестный relationType — ошибка этой Article, так как смысл ссылки нельзя безопасно интерпретировать.

### Taxonomy, Tag, Entity, Synonym

- `Taxonomy`: `{id, label, subcategories[], allowedArticleTypes[]}`. ID соответствует направлению из раздела 2; подпись может локализоваться, ID — нет.
- `Subcategory`: `{id, label}`. ID должен принадлежать одному parent direction; ID из таблицы выше — единственные принятые в этой спецификации.
- `Tag`: `{id, label}`; ID `tag:<slug>`, уникален, label локализуемый.
- `Entity`: `{id, entityType, canonicalName, scientificName}`. `id` соответствует `^(taxon|sign|gear|place-type|concept):[a-z0-9]+(?:-[a-z0-9]+)*$`; это локальный ID приложения, а не внешний authority ID. `entityType` — `TAXON`, `SIGN`, `GEAR`, `PLACE_TYPE`, `CONCEPT`. `canonicalName` обязателен; `scientificName` допускает null и заполняется только после проверки. Не добавлять внешние IDs/научные имена по предположению.
- Связь Entity ↔ Article хранится только на Article: необязательный `canonicalEntityId`. Обратный индекс статей вычисляется. Одно сравнение нескольких объектов может иметь null, если у него нет одного канонического subject.
- `Synonym`: `{term, language, targetType, targetId}`; `language` — валидный BCP-47, `targetType` — `ENTITY` или `TAG`; target обязан существовать. В Entity не хранить `aliasIds`/`aliases`: единственный источник — root `synonyms[]`.
- Для поиска вычислять ключ без изменения отображаемых `term` и `language`: term key = Unicode NFC → trim → последовательности Unicode White_Space свести к одному ASCII-пробелу → locale-independent Unicode Default Full Case Folding → NFC. Диакритику, пунктуацию и транслитерацию автоматически не удалять/не менять. `language` валидировать как BCP-47 (RFC 5646), в ключе сравнивать ASCII case-insensitively; приводить к ASCII lowercase, не применять alias/deprecated-tag rewrite.
- Уникальность synonym key — `(lowercaseLanguageTag, normalizedTerm)`. Повтор одной пары с тем же target — дубликат записи, лишнюю запись пропустить с диагностикой. Одинаковая пара, ведущая к разным target, неоднозначна: не выбирать target, исключить все конфликтующие записи из словаря поиска и выдать warning; каталог и статьи остаются пригодными. Невалидный язык или неразрешимый target даёт warning и исключает только synonym из индекса. Сохранять исходный term и язык.
- В Entity не хранить `aliasIds`/`aliases`: это исключает двойной источник синонимов.

## 4. Источники и объяснимый статус проверки

### Source registry

| Поле | Тип | Обязательность | Валидация |
|---|---|---|---|
| `id` | string | да | Стабильный локальный ID формата `source:<slug>`, уникален. |
| `title` | string | да | Непустое отображаемое название из фактически доступных данных. |
| `url` | HTTPS URL or null | да | Только HTTPS; null возможен для описанного локального/печатного источника. URL не равен проверке. |
| `sourceType` | enum | да | `PRIMARY_OFFICIAL`, `SCIENTIFIC`, `SPECIALIST`, `EMERGENCY_OFFICIAL`, `SECONDARY`, `LOCAL_DATASET`, `OTHER`. Классифицировать после проверки, не по доменному имени. |
| `organizationOrAuthor` | string or null | да | Null, если не установлено; не выводить автора по URL. |
| `regionScopes` | array[RegionScope] | да; default `[]` | Пусто значит область источника не установлена. |
| `accessedAt` | ISO date or null | да | Фактическая дата обращения; не восстанавливать задним числом. |
| `checkedAt` | ISO date or null | да | Фактическая проверка релевантной страницы/содержимого. |
| `sourceStatus` | enum | да | `UNVERIFIED`, `URL_CHECKED`, `CONTENT_REVIEWED`, `UNAVAILABLE`, `RETIRED`. |
| `limitations` | string | да | Что источник не подтверждает/какой у него охват. Не оставлять пустым до проверки. |

### ArticleSourceLink

Единственная связь источника с конкретным материалом: `{sourceId, relation, supportsBlockIds[], supportsRegionScopeIds[], supportsSeasonScopeIds[], limitations}`.

- `sourceId` — ID из Source registry. В Article допускается не более одной связи на пару `(sourceId, relation)`; объединять покрываемые block IDs в один список.
- `relation`: `LISTED_IN_V1`, `CANDIDATE`, `SUPPORTS`, `CONTRADICTS`, `CONTEXT_ONLY`.
- При `SUPPORTS` и `CONTRADICTS` `supportsBlockIds` непустой и содержит только ID блоков этой статьи. Для остальных relation список пустой. Он показывает, какие части материала соотносятся с источником, а не отдельную научную claim database.
- `supportsRegionScopeIds` содержит только ID RegionScope этой статьи; `supportsSeasonScopeIds` — только ID SeasonScope той же Article. В `SUPPORTS`/`CONTRADICTS` связь задаёт декартово покрытие: каждый указанный block ID сочетается с каждым перечисленным региональным и сезонным scope; объединять IDs допустимо лишь когда источник поддерживает каждую полученную комбинацию. Пустой region/season scope list означает, что данной связью не заявлено подтверждение региональной/сезонной применимости, не «весь мир»/«все сезоны». При relation кроме `SUPPORTS`/`CONTRADICTS` оба scope list пустые.
- `limitations` — краткое ограничение применимости к данной статье.
- `LISTED_IN_V1`/`CANDIDATE` — только указание/кандидат источника; они ничего не подтверждают. `CONTENT_REVIEWED` у Source без ArticleSourceLink `SUPPORTS` для нужных блоков тоже не подтверждает статью.

### Статусы статьи и условия VERIFIED

- `UNVERIFIED`: материал ещё не прошёл редакционную проверку структуры, назначения и безопасности формулировок.
- `REFERENCE`: редактор проверил структуру, ясность и справочное назначение, но не подтвердил все фактические утверждения. Статус не равен фактической верификации.
- `VERIFIED`: выполнена проверка всего содержимого, которое может повлиять на понимание, решение или действие читателя.
- `STALE`: материал ранее был проверен, но утратил актуальность либо вышел за установленный период действия. Это status достоверности, не lifecycle.
- `CONFLICTING`: обнаружены несовместимые релевантные утверждения источников, и их нельзя разрешить в рамках редакционной проверки. Основание описывается в `verificationNote`; unresolved `CONTRADICTS` для существенного блока исключает `VERIFIED`. Если противоречие разрешено документированной проверкой, это само по себе не запрещает VERIFIED, но все остальные его условия обязательны.

Для `VERIFIED` необходимы все условия:
1. `verifiedAt` и непустой `verificationNote` записывают дату и краткое основание/объём проверки.
2. Каждый содержательный ContentBlock любого типа, включая `heading`, `paragraph`, `list`, `recommendation`, `warning`, `steps` и `table`, покрыт хотя бы одной связью `SUPPORTS`. Исключается только явно чисто декоративный heading без утверждения; по умолчанию heading считается содержательным. Для смешанного блока разделить текст на меньшие блоки, чтобы не оставить непроверенную часть под общей ссылкой.
3. У каждого покрывающего SourceLink есть разрешённый Source со `sourceStatus=CONTENT_REVIEWED`, `checkedAt` и подтверждаемой областью. Наличие HTTPS URL, дата обращения или общее ревью страницы недостаточны.
4. Для каждого Article RegionScope, затрагиваемого блоком, SourceLink явно указывает его в `supportsRegionScopeIds`; заявленный регион Article должен покрываться проверенным scope источника. Нельзя выводить покрытие более узкой территории из общего country scope без явного основания в Source.
5. Если блок заявляет сезонность/календарный период, он должен быть связан с соответствующим SeasonScope в Article, а `SUPPORTS`-ссылка — включать его ID в `supportsSeasonScopeIds`; источник должен подтверждать этот сезон и региональную привязку (если задана). Пустая сезонность не означает круглогодичность: требуется явный `noSeasonalClaims` с reviewer/date/hash, связанный с `verificationNote`.
6. Для `direction:regulations` проверены действующий первичный источник, территориальный охват и дата действия. В каждой соответствующей RegionScope должны быть известны начало и смысл окончания периода действия. Непроверенные нормы не могут быть VERIFIED. Правовой период нельзя вывести из SeasonScope.
7. Для `direction:safety` все рекомендации и предупреждения также входят в проверяемое покрытие; требуется отдельное компетентное review. `HIGH_RISK` предупреждение не заменяет проверку инструкции.
8. Если `regionScopes` пуст, это не всемирная применимость. VERIFIED допустим только при явном сохранённом `noRegionalClaims` с reviewer/date/hash, связанным с `verificationNote`; подтверждение не создаётся автоматически.
9. Если фактический/операционный блок не получил достаточного подтверждения, статья не VERIFIED: после структурно-редакторской проверки допускается REFERENCE, иначе UNVERIFIED. Предупреждения и рекомендации не освобождаются от покрытия.
10. Источник должен покрывать точную географию и временной интервал Article, быть `CONTENT_REVIEWED`, иметь `checkedAt` не позже даты утверждения Article и подтверждать конкретные блоки через `SUPPORTS`. `validFrom`/`validTo`, дата утверждения и применимость проверяются вместе; истёкший или не начавшийся источник не подтверждает текущий VERIFIED.
11. Эффективный runtime-статус отдельно от сериализованного `verificationStatus`: `VERIFIED_CURRENT`, `VERIFIED_FUTURE`, `EXPIRED`, `UNVERIFIED` (также REFERENCE/STALE/CONFLICTING для сохранения различий исходной редакционной оценки). Будущий `validFrom` не выдаётся пользователю как текущая VERIFIED-актуальность; истечение Article scope даёт EXPIRED.

Если обязательная для VERIFIED связь источника отсутствует или не разрешается при чтении, сохранить Article для отображения с warning, считать его эффективный статус не выше `UNVERIFIED` и не переписывать исходный JSON. `STALE` и `CONFLICTING` не понижаются автоматически до VERIFIED; сначала нужна новая редакционная проверка.

## 5. Единый формат региона и сезонности

### RegionScope

`RegionScope = {id, countryCode, adminRegionId, territoryId, label, applicabilityNote, validityStatus, validFrom, validTo}`.

- `id`: формат `region:<slug>`, уникален в массиве RegionScope **одного владельца** (конкретной Article либо Source); не глобален. `SeasonScope.regionScopeId` может ссылаться только на RegionScope той же Article.
- `countryCode`: ISO 3166-1 alpha-2 string или null. Null допустим только если страна действительно неизвестна; причина обязательна в `applicabilityNote`. Null не означает мир/универсальную область.
- `adminRegionId`: string или null из утверждённого локального справочника административных регионов. Не генерировать код по подписи/географии и не использовать непроверенную аббревиатуру.
- `territoryId`: string или null из утверждённого локального справочника конкретных территорий/водоёмов/участков; задавать только при прямом подтверждении источником. Не создавать ID по пользовательской локации.
- `label`: человекочитаемое название известной области; `applicabilityNote` поясняет, что именно подтверждено и с какими ограничениями.
- `validityStatus`: `UNKNOWN`, `DATED` или `NO_END_DATE_STATED`. При `UNKNOWN` обе даты null. При `DATED` обе даты ISO `YYYY-MM-DD` и `validFrom <= validTo` включительно. При `NO_END_DATE_STATED` `validFrom` обязателен, `validTo=null`, а Source должен прямо подтверждать, что на дату проверки конечная дата не указана; это не гарантирует бессрочную актуальность после `checkedAt`. Null без этого enum не означает бессрочное действие.
- При оценке scope на дату D значение `DATED` применимо только если `validFrom <= D <= validTo`; до начала/после окончания не показывать его как действующее. Это не переписывает JSON автоматически. Если актуальность Article зависит от вышедшего из срока scope, effective status не выше `STALE` до новой проверки; не продлевать срок по предположению.
- Для неюридической географической применимости обычно `validityStatus=UNKNOWN`, даты null: сезон наблюдений не является периодом действия нормы.
- `regionScopes: []` означает «регион не установлен», никогда — «весь мир».
- Старые `regionalNotes` сохраняются как legacy-текст; автоматическое преобразование в country/admin/territory codes запрещено.

### SeasonScope

`SeasonScope = {id, seasonId, regionScopeId, startMonth, endMonth, note}`.

- `id`: формат `season:<slug>`, уникален в `seasonality` одной Article.
- `seasonId`: одно из `spring`, `summer`, `autumn`, `winter`.
- `regionScopeId`: nullable ID, если не установлен; `null` означает явно глобальную сезонную применимость ко всем RegionScope данной Article. Если не null — сезон применим только к указанному RegionScope **этой же Article**, не к Source и не к другой статье; season-specific coverage не переносится между регионами.
- `startMonth` и `endMonth`: оба null (месяцы неизвестны) или оба целые 1..12, включительно. `startMonth <= endMonth`; переход через Новый год допускается только для `winter` с `startMonth=12` и `endMonth` в 1..2. Другие интервалы с обратным порядком невалидны.
- `note`: пояснение; месяцы — ориентировочный сезонный период, а не юридический срок.
- Период правовой нормы указывается только в `RegionScope.validityStatus/validFrom/validTo` после проверки первичного источника. Его нельзя выводить из seasonId или месяцев.

## 6. Отображение старых данных и совместимость

Миграция здесь не выполняется. Таблица задаёт только безопасное отображение при будущей реализации.

| Текущий источник | Будущая трактовка | Неизвлекаемые сведения / правило сохранности |
|---|---|---|
| Root `revision` в catalog-v1 | Остаётся revision содержимого; v2 добавляет отдельный `schemaVersion`. | Не трактовать revision 1 как schemaVersion. |
| `articles[]`, `id` | Article сохраняет прежний ID без изменений. | Не генерировать новые IDs из названий и не менять действующие. |
| `title`, `summary` | Кандидаты в одноимённые поля. | Наличие строки не подтверждает точность. |
| `category` | Маппинг через утверждённую таблицу: FISH→`direction:fish`; BIRDS/MAMMALS→`direction:fauna`; PLANTS→`direction:flora`; TRACKS→`direction:tracks`; GEAR→`direction:gear`; GUIDES→`direction:methods`; SAFETY→`direction:safety`; REGULATIONS→`direction:regulations`; SEASONAL→`direction:seasonal`. | Подкатегория требует редакционного выбора; не выводится автоматически из enum. |
| `body` | Сохраняется дословно. Редактор может разметить в ContentBlocks. | Разбиение по пустым строкам не определяет автоматически warning/recommendation/list/steps/table. |
| `regionalNotes` | Сохраняется как legacy-текст/paragraph. | Не восстановить точный country/admin/territory scope и доказанную применимость. |
| `seasonalNotes` | Сохраняется как legacy-текст/paragraph. | Не восстановить точные месяцы, даты или правовые периоды. |
| `imageAssetPath` | Если заполнен — кандидат на MediaAsset после проверки файла. Сейчас у всех 23 записей null. | Нет подписи, alt, прав, автора, размера, checksum или подтверждения наличия. |
| `sourceTitle`, `sourceUrl` | Источник регистрируется со статусом `UNVERIFIED`; отношение `LISTED_IN_V1`; supportsBlockIds пустой до проверки. | Не восстановить конкретную страницу, дату обращения, автора, claim support или лицензию. Один title может упоминать несколько источников при одном URL. |
| `sourceStatus=NEEDS_VERIFICATION` | `verificationStatus=UNVERIFIED`. | Не повышать до `REFERENCE`/`VERIFIED` на основании старой метки. |
| `verifiedAt` | Сохранить, если не null; текущие 23 значения null. | Отсутствующая дата не восстанавливается. |
| `isOfflineAvailable` | Кандидат на `offlineAvailability.textBundled`, после проверки сборки/asset. Все 23 записи помечены true. | Не является пользовательской отметкой и не подтверждает наличие медиа. |
| `catalogRevision` | Сохранить как происхождение/revision статьи после определения смысла при реализации. | Нет полного журнала редакций. |
| `isArchived` / архив из Repository | `lifecycle=ARCHIVED`; не менять verificationStatus автоматически. | Причина архивирования не записана отдельно. |
| `personal_v1` | Оставить отдельным хранилищем по articleId: `isFavorite`, `note`, `isSavedOffline`, `lastViewedAt`. | Не переносить данные в публичную статью. `isSavedOffline` — выбор пользователя, не подтверждение локального файла; история хранит последнее время, не события. |
| `collections_v1` в текущем рабочем дереве | Сохранять UUID подборки, поля name/description/dates и упорядоченные articleIds без копирования статей. | Отсутствующий articleId не удалять автоматически и не заменять снимком/названием. |
| Экспорт `KNOWLEDGE/PERSONAL_RECORD` | Оставить поля `articleId`, `isFavorite`, `note`, `isSavedOffline`, `lastViewedAt`; формат экспорта не меняется в этом проектном документе. | Этот экспорт не содержит каталог, Sources, Media и подборки. |

Нельзя достоверно восстановить из v1 подкатегории, теги, synonyms, canonical entities, relations, семантическую структуру тела, source evidence, нормализованные регионы/сезоны, metadata изображений и основание статуса VERIFIED.

## 7. Архивные, устаревшие и неизвестные записи

- `ACTIVE` — Article присутствует в текущем поддерживаемом каталоге; это не утверждение о достоверности.
- `ARCHIVED` — Article больше не активен в текущей редакции, но сохранённая версия содержимого ещё может быть доступна. Это lifecycle, не verification status.
- `STALE` — содержание/источник или период применимости устарел. Это verification status; запись может одновременно оставаться lifecycle ACTIVE или быть ARCHIVED.
- **Отсутствующий ID** — ссылка существует в personal record/collection, но Article не найден в активном или доступном архивном наборе. Это unresolved reference, не основание для удаления.
- **Неизвестный пользовательский ID** — любой ID из personal/collection, который текущий каталог не распознаёт. Хранить дословно, показывать как недоступную ссылку и дать пользователю отдельное действие удаления.
- Заметки, избранное, история и офлайн-отметки сохраняются по старому articleId, даже если статья архивирована или недоступна.
- Ссылка на `ARCHIVED` открывает сохранённое содержимое с заметной меткой архива, если содержимое действительно имеется. Если нет содержимого — показать placeholder, не подставлять новый материал с похожим названием.
- Подборки сохраняют исходный порядок и неизвестные ссылки. Никакой автоматической очистки или переназначения ID.

## 8. JSON-валидация и поведение Android

### Совместимость схемы

- Reader поддерживает только явно известные `schemaVersion`. Неизвестная версия — ошибка всего документа: не пытаться читать как v2, не менять и не перезаписывать его.
- При неизвестной/повреждённой версии приложение может показать последний сохранённый каталог, если он отдельно валиден и совместим; иначе — понятное состояние ошибки. Никакого автоисправления/записи пустого каталога.
- Неизвестные **необязательные поля** в поддерживаемой schemaVersion игнорируются при чтении. Поскольку каталог read-only в приложении, неизвестные поля не должны попадать в destructive read-modify-write. При будущей записи каталога сохранять оригинальный payload/использовать миграцию в новую схему, а не молча терять поля.
- Отсутствующее optional поле можно заменить безопасным default только когда это не меняет смысл: например, `tagIds`, `regionScopes`, `seasonality`, `relatedArticles`, `sourceRefs`, `media` → пустой список; optional nullable поля → null. Нельзя default-ить отсутствующие `id`, `type`, `title`, `summary`, `contentBlocks`, `primaryCategoryId`, `verificationStatus`, `offlineAvailability`, `lifecycle`.
- Неизвестный enum в обязательном поле/неизвестный ContentBlock type: соответствующая статья недоступна с диагностикой; не молча пропускать потенциально важное содержание/предупреждение.

### Фатальные ошибки каталога и ошибки одной статьи

**Каталог целиком непригоден:** невалидный JSON/root; `schemaVersion` не равен поддерживаемому целому 2; отсутствующие/неверные обязательные корневые массивы; `revision` не положительное целое; повтор ID в глобальном registry `taxonomy`, `tags`, `entities`, `sources`, `media` или `articles`; либо повреждение глобальной taxonomy, из-за которого нельзя безопасно классифицировать записи. Не записывать поверх исходного документа.

**Изолируемая ошибка записи-владельца:** невалидная структура/ID/enum или повтор ID в одной Article, Source или Entity; некорректные date/region/season scope; unsupported ArticleType/ContentBlock; несуществующий `primaryCategoryId`/`subcategoryId`; структурно невалидный блок или дублирующиеся block IDs — соответствующая Article недоступна; аналогичная ошибка Source/Entity исключает только эту запись и порождает предупреждения для ссылок на неё. Остальные валидные записи читаются. Для optional relation в Article, который не может быть безопасно интерпретирован, Article недоступна.


**Классификация неизвестных ссылок (без подмены ID):**

| Ссылка | Последствие неизвестного ID | Fallback |
|---|---|---|
| `tagIds[]` → `tags` | Warning, не ошибка Article/каталога. | Сохранить исходную строку, не включать неизвестный тег в отображение и поиск; остальные теги и статья работают. |
| `sourceRefs[].sourceId` → `sources` | Warning; ссылка не является доказательством. Если Article помечена `VERIFIED`, effective status при чтении не выше `UNVERIFIED`. | Сохранить link и ID; не удалять и не подменять Source. |
| `canonicalEntityId` → `entities` | Warning, Article остаётся доступной; связь сущности unresolved и не учитывается при поиске/обратном индексе. | Сохранить ID дословно, не выбирать похожую Entity. |
| `subcategoryId` → подкатегории указанного направления | Ошибка этой Article; статья недоступна до исправления, остальной каталог читается. | Не подставлять parent/похожую подкатегорию и не переписывать JSON. |
| `relatedArticles[].articleId` → `articles` | Warning, не ошибка каталога/статьи. | Хранить как unresolved link, показывать недоступную ссылку с исходным ID; не удалять, не искать замену по названию. |

Эти правила относятся к syntactically valid, но отсутствующим target IDs. Неверный тип/формат поля или повтор ID в глобальном реестре — отдельная структурная ошибка владельца/каталога. Нельзя скрывать или удалять пользовательские ID при ошибке reference.

### Минимальная валидация

Проверять уникальность и формат ID, enum-значения, обязательность полей, максимумы текста/массивов, наличие taxonomy/tag/entity/source targets, соответствие подкатегории направлению, совместимость ArticleType с направлением, block IDs, source supportsBlockIds, даты ISO, целостность таблиц, MediaAsset пути/checksum и разрешённые HTTPS URL. Для `VERIFIED` дополнительно проверять дату/пояснение, Source `CONTENT_REVIEWED` + checkedAt и SourceLink `SUPPORTS` для проверяемых блоков.

## 9. Метаданные медиа

`MediaAsset = {id, assetPath, caption, altText, mimeType, width, height, byteSize, credit, license, sha256}`.

- `id` уникален в каталоге; `assetPath` относительный путь внутри assets, без абсолютного пути/сети.
- Для изображения обязательны MIME, положительные width/height, byteSize ≥ 0, непустые altText и credit, непустая license/правовое основание, SHA-256 в hex фиксированной длины. caption допускает null.
- Статья может иметь `media: []`; отсутствие изображения не делает текст недоступным офлайн.
- `offlineAvailability = {textBundled: Boolean, requiredAssetIds: string[]}` описывает комплектность. Для `textBundled=true` title/summary/content должны быть локальными. Required asset ID должны существовать и быть включены в поставку. Это не пользовательская настройка «сохранить».

## 10. Проверяемые JSON-примеры

Ниже — две валидные JSON-записи Article, а не самостоятельные полные каталоги. Все их reference IDs заранее определены в registries этого раздела и в таблице таксономии выше. Обе записи демонстрационные и `UNVERIFIED`; формулировки унаследованы/переформатированы из соответствующих v1 статей, но не подтверждены внешними источниками.

### Реестры, на которые ссылаются примеры

**Taxonomy IDs:** `direction:fish` → `subcategory:fish.freshwater`; `direction:safety` → `subcategory:safety.emergency-communication`. Эти пары объявлены в разделе 2.  
**Tag IDs:** `tag:freshwater`, `tag:identification`, `tag:handling`, `tag:release`, `tag:safety`, `tag:emergency-contact`, `tag:route-plan` — все объявлены в разделе 2.  
**Entity:** `taxon:perch-river` — `{entityType:"TAXON", canonicalName:"Окунь речной", scientificName:null}`. ID локальный и не кодирует научную классификацию.  
**Sources:**

| ID | Название из v1 | URL из v1 | Type | Organization/author | Region | accessedAt / checkedAt | sourceStatus | Limitations |
|---|---|---|---|---|---|---|---|---|
| `source:laji-v1` | Finnish Biodiversity Information Facility (Laji.fi), база видов; краткое описание требует сверки | `https://laji.fi/en/` | `OTHER` до проверки | null | `[]` — применимость не проверена | null / null | `UNVERIFIED` | В v1 указан общий портал; связь с утверждениями не проверена. |
| `source:emergency-112-v1` | Finnish Emergency Response Centre Agency — официальный портал 112 | `https://112.fi/en/` | `OTHER` до проверки | null | `[]` — применимость источника не проверена | null / null | `UNVERIFIED` | Описание перенесено из v1; URL и соответствие тезисов не проверялись в этом этапе. |

### Пример 1 — `fish-perch-eu`

```json
{
  "id": "fish-perch-eu",
  "type": "SPECIES_PROFILE",
  "title": "Окунь речной",
  "summary": "Полосатая пресноводная рыба; полезно рассматривать форму тела, плавники и рисунок вместе.",
  "contentBlocks": [
    {"id":"b-description","type":"paragraph","text":"Окунь речной (Perca fluviatilis) обычно узнаётся по высокому, сжатому с боков телу и тёмным поперечным полосам. Спинной плавник состоит из двух частей; передняя часть несёт колючие лучи."},
    {"id":"b-identification-caution","type":"warning","severity":"CAUTION","text":"Окраска меняется в зависимости от водоёма и возраста, поэтому один признак не гарантирует определение."},
    {"id":"b-handling","type":"recommendation","text":"При отпускании рыбы избегай долгого пребывания на воздухе и поддерживай тело мокрыми руками. Если вид определён неуверенно, сфотографируй несколько ракурсов и сравни с надёжным определителем.","appliesWhen":null}
  ],
  "primaryCategoryId": "direction:fish",
  "subcategoryId": "subcategory:fish.freshwater",
  "tagIds": ["tag:freshwater", "tag:identification", "tag:handling", "tag:release"],
  "canonicalEntityId": "taxon:perch-river",
  "regionScopes": [
    {"id":"region:fi-v1-note","countryCode":"FI","adminRegionId":null,"territoryId":null,"label":"Финляндия","applicabilityNote":"Указано в v1; фактическая применимость не проверена.","validityStatus":"UNKNOWN","validFrom":null,"validTo":null}
  ],
  "seasonality": [],
  "relatedArticles": [],
  "sourceRefs": [
    {"sourceId":"source:laji-v1","relation":"LISTED_IN_V1","supportsBlockIds":[],"supportsRegionScopeIds":[],"supportsSeasonScopeIds":[],"limitations":"Общий портал указан в v1; источник и его поддержка отдельных блоков не проверялись."}
  ],
  "verificationStatus": "UNVERIFIED",
  "verifiedAt": null,
  "verificationNote": "Содержимое и источник не проверялись в рамках проектного этапа.",
  "revision": 1,
  "offlineAvailability": {"textBundled":true,"requiredAssetIds":[]},
  "media": [],
  "lifecycle": "ACTIVE"
}
```

### Пример 2 — `safety-emergency-plan`

```json
{
  "id": "safety-emergency-plan",
  "type": "SAFETY_GUIDE",
  "title": "Связь и действия при чрезвычайной ситуации",
  "summary": "Перед выходом оставь маршрут и время возвращения; при непосредственной угрозе в Финляндии используй номер 112.",
  "contentBlocks": [
    {"id":"b-plan","type":"paragraph","text":"Перед поездкой сообщи близкому человеку, куда направляешься, с кем идёшь и когда планируешь вернуться."},
    {"id":"b-contact-checks","type":"list","ordered":false,"items":["Уточни, как и когда вы свяжетесь, если планы изменятся.","Возьми заряженный телефон и не считай его единственным средством навигации или спасения."]},
    {"id":"b-current-instructions","type":"warning","severity":"HIGH_RISK","text":"Перед поездкой проверь актуальные инструкции экстренной службы: эта офлайн-заметка не заменяет их и может устареть."}
  ],
  "primaryCategoryId": "direction:safety",
  "subcategoryId": "subcategory:safety.emergency-communication",
  "tagIds": ["tag:safety", "tag:emergency-contact", "tag:route-plan"],
  "canonicalEntityId": null,
  "regionScopes": [
    {"id":"region:fi-v1-note","countryCode":"FI","adminRegionId":null,"territoryId":null,"label":"Финляндия","applicabilityNote":"Формулировка из v1; актуальность/применимость не проверены.","validityStatus":"UNKNOWN","validFrom":null,"validTo":null}
  ],
  "seasonality": [],
  "relatedArticles": [],
  "sourceRefs": [
    {"sourceId":"source:emergency-112-v1","relation":"LISTED_IN_V1","supportsBlockIds":[],"supportsRegionScopeIds":[],"supportsSeasonScopeIds":[],"limitations":"В v1 источник перечислен, но его актуальность и поддержка блоков не проверялись."}
  ],
  "verificationStatus": "UNVERIFIED",
  "verifiedAt": null,
  "verificationNote": "Содержимое и источник не проверялись в рамках проектного этапа.",
  "revision": 1,
  "offlineAvailability": {"textBundled":true,"requiredAssetIds":[]},
  "media": [],
  "lifecycle": "ACTIVE"
}
```

В примерах все category/subcategory/tag/entity/source IDs определены; обязательные поля и типы соответствуют этому контракту; статус, дата и source relations не противоречат друг другу. Текст примеров — только демонстрация разметки исходного v1 текста, не редакционное одобрение. Научное имя в теле первого примера присутствует в старом каталоге, но его точность отдельно не подтверждалась; поэтому Entity.scientificName оставлен null.

## 11. Безопасность архивов и пользовательских данных

- Каталог и personal/collections остаются раздельными хранилищами.
- Перенос Article v1→v2 не меняет articleId; personal и collection records продолжают ссылаться на него.
- `ARCHIVED` разрешает открытие имеющегося архивного snapshot с соответствующей меткой. `STALE` предупреждает о достоверности/сроке, но не меняет ID и сам по себе не удаляет материал.
- Unresolved ID остаётся в пользовательском JSON неизменным. UI показывает «материал недоступен» и явную команду удаления ссылки.
- Не заменять отсутствующую статью похожей статьёй, не удалять заметки/избранное/подборки автоматически и не выполнять миграцию поверх повреждённого документа.
- При записи личных данных неизвестные пользовательские ID сохраняются как opaque strings; каталог не должен применять whitelist по текущим статьям к personal/collection storage.
- Изменения через SharedPreferences могут дать неопределённость записи; требуется read-back и отдельный результат операции. Не заявлять абсолютную атомарность нескольких файлов/ключей.

## 12. Порядок расширения каталога после утверждения

1. Зафиксировать текущие 23 ID и таблицу маппинга; сохранить все старые ID.
2. Утвердить direction/subcategory/tag registry и JSON validator на существующем небольшом наборе.
3. Перенести структуру текущих материалов вручную, оставляя status UNVERIFIED; не размечать свободный текст как точные региональные/сезонные поля автоматически.
4. Расширять сначала canonical profiles видов и отдельные материалы идентификации/следов; проверять дубли по canonical entity и смыслу статьи.
5. Затем расширять растения/среду, экипировку и практические руководства.
6. Безопасность/первую помощь выпускать после отдельного экспертного review; право — только с первичными официальными источниками, конкретным регионом и периодом действия.
7. Назначать `VERIFIED` только по правилам раздела 4; иначе `UNVERIFIED`, `REFERENCE` (если материал справочный, но не полностью проверен), `STALE` или `CONFLICTING`.
8. Проверять references, даты, медиа-пути, лицензии и размер; отсутствие/ошибка необязательного медиа не должна ломать текстовый каталог.

Массовое наполнение каталога и изменение приложения в рамках этапа 13.1.2 не выполняются.

## 13. Оставшиеся неоднозначности для утверждения до реализации

1. Локальные коды и подписи административных регионов Финляндии: в контракте предусмотрено поле, но registry и его источник ещё не утверждены.
2. Какие конкретно источники считаются достаточными для каждой темы и кто выполняет/подписывает редакционный review.
3. Период повторной проверки для `VERIFIED` материалов. До решения — нет автоматического срока годности, кроме явно указанных правовых дат/STALE решений редактора.
4. Финальный controlled tag dictionary шире тегов, используемых двумя примерами; кандидаты в реестре статей не являются ID до отдельного утверждения.
5. Лицензии изображений, способ поставки медиа и допустимый суммарный размер APK не определены.
6. Предложенные верхние лимиты каталога/полей в разделе 3 фиксированы для реализации; суммарный лимит APK/поставки медиа отдельно не определён.

Эти вопросы не отменяют заданные fallback и форматы, но до заполнения данных нельзя выдумывать коды, источники, даты проверки или сроки действия.

## 14. Git и соблюдённые ограничения

- Branch: `arena/2eba2d1b-dikora`; HEAD: `302161c1253f42edaa4f174f2f4c3ab3d718e619`; upstream: `origin/arena/2eba2d1b-dikora`.
- На этапе 13.1.2 изменялся только этот контракт. Kotlin-исходники, тесты, `app/src/main/assets/knowledge/catalog-v1.json`, ресурсы и пользовательские данные не редактировались; имевшиеся незакоммиченные изменения сохранены.
- Не выполнялись миграции, commit/push, смена ветки, Gradle, тесты, Lint, CI и APK build.
- Локально проверена синтаксическая корректность обоих Article JSON примеров стандартным parser; это не проверка Android-приложения, источников или достоверности содержания.

Снимок полного `git status --untracked-files=all` после правок:

```text
On branch arena/2eba2d1b-dikora
Your branch is up to date with 'origin/arena/2eba2d1b-dikora'.

Changes not staged for commit:
  (use "git add <file>..." to update what will be committed)
  (use "git restore <file>..." to discard changes in working directory)
	modified:   app/src/main/java/ru/dikora/app/DikoraApp.kt
	modified:   app/src/main/java/ru/dikora/app/ui/screens/JournalScreen.kt
	modified:   app/src/main/java/ru/dikora/app/ui/screens/KnowledgeScreen.kt

Untracked files:
  (use "git add <file>..." to include in what will be committed)
	app/src/main/java/ru/dikora/app/data/journal/JournalHistoryFilter.kt
	app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeCollectionModels.kt
	app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeCollectionRepository.kt
	app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeCollectionStorage.kt
	app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeReaderPreferences.kt
	app/src/main/java/ru/dikora/app/ui/screens/KnowledgeCollectionPresentation.kt
	app/src/test/java/ru/dikora/app/data/journal/JournalHistoryFilterTest.kt
	app/src/test/java/ru/dikora/app/data/knowledge/KnowledgeCollectionRepositoryTest.kt
	app/src/test/java/ru/dikora/app/ui/screens/KnowledgeCollectionPresentationTest.kt
	docs/KNOWLEDGE_V2_CONTRACT.md

no changes added to commit (use "git add" and/or "git commit -a")
```

## 15. Этап 13.2.4 — границы parser, persisted evidence и безопасные представления

Этот раздел является техническим дополнением к проектной спецификации выше. Он фиксирует ограничения текущей read-only реализации V2 и не утверждает, что V2 уже подключён к пользовательскому UI или хранилищу.

### 15.1. Parser и ограничение памяти

- JSON проверяется в пределах общего лимита каталога 50 MiB. До декодирования iterative scanner полностью проверяет грамматику исходного документа (object/array separators, strings/escapes, literals, number syntax, nesting, trailing content), ограничивая глубину `MAX_JSON_DEPTH = 128` и число values. Некорректный или усечённый JSON — контролируемый fatal `Failure`; к неограниченной материализации при неудаче scanner fallback нет.
- Scanner находит границы Article и измеряет UTF-8 длину исходного сериализованного фрагмента, не создавая его поддерево/копию. Article свыше 1 MiB подменяется `null` в Reader после полной грамматической проверки; соседи сохраняются. Для oversized записи создаётся `json.article_size` с Article ID, если он был ограниченно извлечён.
- Структурные массивы ограничиваются до материализации; необязательное `media` сверх Article-лимита пропускается отдельно, с ограничением на общее число пропусков. Превышение критических лимитов каталога/структуры закрывается fail-closed.
- Это ограничивает промежуточные allocations, но не означает потоковое хранение всего каталога: сам исходный `String` уже находится в памяти, а записи в допустимых пределах всё ещё материализуются для валидации. Лимиты не заменяют профилирование на целевом Android-устройстве.

### 15.2. VERIFIED: ограниченное покрытие и редакционные подтверждения

- Один `VerificationWorkBudget` на весь `Validator.validate` резервирует верхнюю оценку до дорогих проходов; предел — 1 000 000 операций. Формула оценки: root records + UTF-16 code units traversed in validated text + nested record/scope/block/link/evidence/synonym/safe-view elements + Σ(max(1, UTF-16 code-unit length) for each non-null `verificationNote`, reserved once for its per-Article SHA-256) + Σ(declared MediaAsset byteSize reserved for SHA-256) + Σ(article blocks × max(1, regions) × max(1, seasons)) + Σ(SUPPORTS block IDs × max(1, article regions) × max(1, article seasons)) + Σ(linked source-scope count × article region count) + source-link region eligibility scans + Σ(no-end evidence × source links × maximum region IDs per link) + Σ(article regions × unknown-country evidence). Для Regulations учитывается ещё одна матрица block×region×season. Счёт насыщается на limit+1; превышение или direct-model collection over-limit — fatal и закрывает safe catalog до обхода. Оценка намеренно консервативна; лимиты не увеличены.
- SHA-256 текущего `verificationNote` вычисляется не более одного раза для каждой Article в рамках одного `Validator.validate` и передаётся всем её persisted-evidence проверкам (`noEndDateEvidence`, `unknownCountryEvidence`, `noRegionalClaims`, `noSeasonalClaims`, `competentSafetyReview`). Hash локален обработке этой Article; межвызовный кэш не используется. Отсутствующая заметка передаётся как отсутствие hash и не может подтвердить evidence. Стоимость одного digest scan резервируется отдельно ровно один раз на каждую Article с non-null заметкой.
- Coverage проверяется по применимым block × region × season ячейкам. `SeasonScope.regionScopeId=null` — явный global season для всех регионов; ненулевой scope применим только к этому региону. Неявное объединение seasons разных регионов запрещено. Regulations требуют primary-official coverage каждой требуемой ячейки; несколько первичных источников могут совместно покрывать непересекающиеся ячейки только когда каждый явно объявляет собственные block/region/season IDs.
- Для пустого `regionScopes` и `seasonality` `noRegionalClaims` / `noSeasonalClaims` требуют reviewer/date/note hash и точной связи к текущей revision, полному ordered ContentBlock fingerprint и ordered region/season scope fingerprint. Старые записи без новых fingerprint недействительны; callbacks не создают evidence.
- `NO_END_DATE_STATED` требует persisted `noEndDateEvidence` для пары `sourceId` + `regionScopeId`: revision, точный RegionScope fingerprint, claims fingerprint, поддерживающие SourceLink fingerprint, note hash, reviewer/date. Требуются тот же reviewed Source, `CONTENT_REVIEWED`, подходящий `checkedAt`, совпадающий регион и `SUPPORTS`; конфликтующие региональные SourceLinks проверяются. Старое evidence без привязок недействительно.
- `countryCode: null` требует `unknownCountryEvidence` для текущей revision, точного RegionScope fingerprint, ordered claims fingerprint, действительной даты/reviewer и текущего verificationNote hash. Callback может только запретить использование.
- Для `direction:safety` `competentSafetyReview` хранит SHA-256 length-prefixed canonical fingerprint: Article ID/revision, порядок блоков, block ID/type и полное вложенное содержимое, плюс region/season scopes. Изменение любого поля/порядка инвалидирует review. Старые записи без fingerprint недействительны; callback не создаёт и не заменяет evidence.
- Ошибочная/отсутствующая запись evidence не превращает V2-данные в VERIFIED. Эти проверки не утверждают фактическую компетентность reviewer; идентичность и полномочия остаются редакционным процессом.

### 15.3. Decoded и safe views

- `decodedCatalog` содержит известные схеме декодированные поля и сохраняет ссылки/ID, насколько они декодировались. Это **не исходный JSON и не lossless representation**: неизвестные будущие поля игнорируются, недекодируемые записи отсутствуют, oversized Article пропускается, а избыточное необязательное media может быть отброшено.
- Поэтому `decodedCatalog` нельзя использовать как основание для редактирования с последующей перезаписью JSON: неизвестные поля и исходное форматирование уже потеряны. V2 Writer, merge/round-trip редактирование и миграция в этот этап не входят.
- `safeCatalog` и `usable*` views исключают неоднозначные synonyms, невалидные optional media и непригодные статьи; внутри Article фильтруются dangling tag/entity/source/related references. Исходные IDs остаются в `decodedCatalog`; safe-view rebuilding не кэшируется, потому что Kotlin data classes не гарантируют глубокой иммутабельности переданных collections.
- Required asset IDs не подменяются и не считаются разрешёнными при отсутствии MediaAsset/файла: `offlineCompleteness=INCOMPLETE` при доказанном missing/invalid asset и `UNKNOWN`, если наличие не проверено. Optional media failure само по себе не делает текст Article непригодным.
- При любом fatal, включая Parser-added diagnostics fatal, `Failure.report` закрыт: ни один effective status не выше `UNVERIFIED`, synonym map/index пусты, usable ID sets пусты, safe catalog отсутствует. Сохранённые исходные ссылки остаются только в decoded/internal data и диагностике.

### 15.4. Границы изменения и проверка

Изменения этапа 13.2.4 изолированы в V2 parser/models/validator, V2 contract и регрессионных тестах. Модели и repository V1, `catalog-v1.json`, personal/collections V1, UI, `DikoraApp`, Room schema и данные пользователя не являются частью этой реализации; миграции и V2 Writer не выполняются. Регрессионные тесты добавлены, но не запускались. Выполнен только статический обзор файлов, ссылок и diff/whitespace; Gradle, KSP, компиляция, unit tests, Lint, CI и APK build запрещены и не запускались. Runtime/build корректность здесь не заявляется.

### 15.5. Уточнения этапа 13.2.6

- Strict scanner валидирует полную исходную JSON-грамматику до oversized Article omission; повреждение/усечение не переводится на full-tree fallback. Reader не копирует поддерево oversized Article.
- Валидация Kotlin-моделей выполняет preflight размеров и единый консервативный work reservation на весь каталог; превышение — fatal `validation.complexity_limit`, без safe catalog.
- Persisted evidence без текущих revision/scope/claims fingerprints недействительно. Изменения Article ID/revision, полного ordered block content, региона/сезона или применимого SourceLink инвалидируют соответствующее решение.
- Safe Article sanitizes только consumer view: dangling IDs удаляются из tag/entity/source/related ссылок, обязательные asset IDs сохраняются с явной `INCOMPLETE`/`UNKNOWN` полнотой, optional media можно опустить без потери текста. Safe views пересобираются при каждом обращении; глубокая иммутабельность входных Kotlin collections не предполагается.
- Изменения проверялись только статическим чтением/diff. Источники тестов добавлены, но Gradle/KSP/компиляция/tests/Lint/CI/APK не запускались; runtime корректность не заявляется.
