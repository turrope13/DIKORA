# DIKORA 6.5 — Stage 30: Валидация графа связей

Дата анализа: 2026-12-05 (UTC). Статический анализ.

## 1. Спецификация Relationship Manifest

Манифест связей (`PortableRelationship`) объединяет все межсущностные и межмодульные рёбра в детерминированный список:
- `relationshipId`: уникальный идентификатор вида `rel:{sha256(source + type + target).take(32)}`.
- `sourceModule`, `sourceEntityType`, `sourceStableId`: сущность-источник.
- `relationshipType`: тип связи (например, `EVENT_OF_OUTING`, `PLAN_USES_PLACE`, `KIT_CONTAINS_ITEM`).
- `targetModule`, `targetEntityType`, `targetStableId`: сущность-цель.
- `required`: флаг обязательности цели (если `true` и цель отсутствует — связь `TARGET_MISSING`).
- `externalTargetAllowed`: разрешено ли ссылаться на внешний или системный объект (например, на встроенную статью KNOWLEDGE).
- `cycleForbidden`: флаг запрета циклических зависимостей (проверяется алгоритмом обхода графа).
- `status`: статус ребра (`VALID`, `DUPLICATE`, `SOURCE_MISSING`, `TARGET_MISSING`, `OPTIONAL_TARGET_MISSING`, `EXTERNAL_UNVERIFIED`, `UNKNOWN`, `CYCLE`).

## 2. Проверяемые связи между модулями

| Связь | Источник | Цель | Семантика и проверки |
|---|---|---|---|
| `EVENT_OF_OUTING` | `JOURNAL_EVENT` | `JOURNAL_OUTING` | Обязательная связь. Событие не существует вне выезда. При отсутствии выезда — `SOURCE_MISSING` / `TARGET_MISSING`. |
| `PHOTO_OF_OUTING` | `JOURNAL_PHOTO` | `JOURNAL_OUTING` | Обязательная связь. Фото выезда. |
| `PHOTO_OF_EVENT` | `JOURNAL_PHOTO` | `JOURNAL_EVENT` | Опциональная связь. Фото конкретного события в выезде. |
| `GEAR_SELECTION_FOR_OUTING` | `JOURNAL_GEAR_SELECTION` | `JOURNAL_OUTING` | Обязательная связь sidecar снаряжения с выездом. |
| `SELECTED_GEAR_ITEM` | `JOURNAL_GEAR_SELECTION` | `GEAR_ITEM` | Ссылка на предмет снаряжения из каталога GEAR. |
| `SELECTED_GEAR_KIT` | `JOURNAL_GEAR_SELECTION` | `GEAR_KIT` | Ссылка на комплект снаряжения. |
| `OUTING_VISITED_PLACE` | `JOURNAL_OUTING` | `MAP_PLACE` | Посещённое сохранённое место (из `PlaceVisitStore`). Если ID места пуст или ожидает синхронизации — `OUTING_VISITED_PLACE_PENDING` / `UNKNOWN`. |
| `KIT_CONTAINS_ITEM` | `GEAR_KIT` | `GEAR_ITEM` | Предмет, входящий в комплект. Обязательная связь. |
| `MAINTENANCE_FOR_ITEM` | `GEAR_MAINTENANCE_EVENT` | `GEAR_ITEM` | Запись техобслуживания конкретного предмета. Обязательная. |
| `PLAN_USES_PLACE` | `PLANNER_PLAN` | `MAP_PLACE` | Место проведения планируемого выезда. |
| `PLAN_USES_GEAR_KIT` | `PLANNER_PLAN` | `GEAR_KIT` | Комплект, назначенный в план. |
| `PLAN_LINKS_OUTING` | `PLANNER_PLAN` | `JOURNAL_OUTING` | Фактический выезд, привязанный к плану. |
| `CHECKLIST_ITEM_OF_PLAN` | `PLANNER_CHECKLIST_ITEM` | `PLANNER_PLAN` | Принадлежность пункта плана. Составной ID. |
| `PREPARATION_FOR_PLAN` | `PLANNER_GEAR_PREPARATION` | `PLANNER_PLAN` | Отметка о сборе вещи к плану. |
| `PREPARATION_FOR_ITEM` | `PLANNER_GEAR_PREPARATION` | `GEAR_ITEM` | Ссылка на собираемый предмет снаряжения. |
| `PLANNER_EXPLICIT_SAFETY_PLAN` | `PLANNER_PLAN` | `SAFETY_PLAN` | План безопасности, связанный с экспедиционным планом. |
| `PLANNER_EXPLICIT_KNOWLEDGE_ARTICLE` | `PLANNER_PLAN` | `KNOWLEDGE_ARTICLE` | Статья справочника, прикреплённая к плану (`externalTargetAllowed=true`). |
| `LOCATION_USES_PLACE` | `WEATHER_LOCATION` | `MAP_PLACE` | Локация погоды, созданная на основе сохранённого места MAP. |
| `OBSERVATION_AT_PLACE` | `WEATHER_OBSERVATION` | `MAP_PLACE` | Наблюдение погоды с привязкой к месту. |
| `OBSERVATION_DURING_OUTING` | `WEATHER_OBSERVATION` | `JOURNAL_OUTING` | Наблюдение, сделанное во время полевого выезда. |
| `FORECAST_FOR_LOCATION` | `WEATHER_FORECAST` | `WEATHER_LOCATION` | Прогноз для сохранённой локации. |
| `ARTICLE_IN_CATALOG` | `KNOWLEDGE_ARTICLE` | `KNOWLEDGE_CATALOG` | Принадлежность статьи каталогу знаний. |
| `USES_KNOWLEDGE_ARTICLE` | `KNOWLEDGE_PERSONAL` / `COLLECTION` | `KNOWLEDGE_ARTICLE` | Личные закладки и коллекции (`externalTargetAllowed=true`). |
| `CHECKLIST_ITEM_OF_GROUP` | `SAFETY_CHECKLIST_ITEM` | `SAFETY_CHECKLIST_GROUP` | Пункт чек-листа безопасности. |
| `DRAFT_REFERENCES_*` | `COMMUNITY_DRAFT` | Различные модули | Ссылки черновика на выезд, место, предмет, погоду, статью. |
| `MESSAGE_OF_CONVERSATION` | `INTELLIGENCE_MESSAGE` | `INTELLIGENCE_CONVERSATION` | Принадлежность сообщения диалогу ассистента. |
| `AI_MESSAGE_SOURCE` | `INTELLIGENCE_MESSAGE` | Различные модули | Источник информации для ответа ассистента (`UNRESOLVED_ENTITY_TYPE`, `EXTERNAL_UNVERIFIED`). |

## 3. Политика работы с Orphan и Cycle связями

- **Никакого автоматического удаления (Silent Drop / Auto-heal):** если запись ссылается на удалённый объект (например, удалённое место или предмет), связь не удаляется из архива. Ей присваивается статус `TARGET_MISSING` (или `OPTIONAL_TARGET_MISSING`), и она остаётся в диагностическом манифесте.
- **Циклические связи:** при наличии флага `cycleForbidden` запускается поиск циклов в направленном графе. При обнаружении цикла статус меняется на `CYCLE`.
- **Влияние на статус архива:** если в графе связей есть хотя бы одно ребро со статусом, отличным от `VALID`, общий статус `PortableDataSnapshot` блокируется и не может стать `COMPLETE`.
