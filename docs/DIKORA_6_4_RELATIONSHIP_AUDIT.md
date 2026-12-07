# DIKORA 6.4 — Stage 29: аудит relationship graph

Статический аудит адаптеров и relationship stores, 2026-12-05. Relationship manifest строится из явно заданных ID references и sidecar rows, а не из похожих имён/географических значений. Никакой merge/apply/repair не выполняется. В manifest status enum: `VALID`, `DUPLICATE`, `SOURCE_MISSING`, `TARGET_MISSING`, `OPTIONAL_TARGET_MISSING`, `EXTERNAL_UNVERIFIED`, `UNKNOWN`, `CYCLE`; audit class сводит их к `VALID`, `ORPHAN`, `DUPLICATE`, `INVALID`, `UNKNOWN`.

## Обнаруженные рёбра и критерии

| Источник | Явная связь | Target | Текущая трактовка / caveat |
|---|---|---|---|
| JOURNAL event | `EVENT_OF_OUTING` | JOURNAL outing | required; Room FK and cascade delete. Missing target => orphan; no reparent |
| JOURNAL photo | `PHOTO_OF_OUTING`, optional `PHOTO_OF_EVENT` | JOURNAL outing/event | outing required; event optional in contract, but export verifies when supplied that event belongs to same outing |
| JOURNAL sidecar gear selections | selection source row → outing; selected gear item/kit IDs | JOURNAL outing, GEAR item/kit | explicit IDs only; separate preferences generation, so cross-store atomicity is not claimed |
| JOURNAL ↔ MAP visit history | `OUTING_VISITED_PLACE` from `PlaceVisitStore` | MAP place | persisted sidecar is separate from Room. Pending updates / blank place ID remain `_PENDING` and `UNKNOWN`; stale source or target remains orphan |
| GEAR kit | `KIT_CONTAINS_ITEM` | GEAR item | required; orphan kit member remains visible in edge manifest |
| GEAR maintenance | `MAINTENANCE_FOR_ITEM` | GEAR item | required; no silent purge when item missing |
| PLANNER → MAP | `PLAN_USES_PLACE` | MAP place | nullable source placeId means no edge; explicit missing target is orphan |
| PLANNER → GEAR | `PLAN_USES_GEAR_KIT`, preparation `PREPARATION_FOR_ITEM` | GEAR kit/item | IDs from plan and explicit preparation sidecar; no name matching |
| PLANNER → JOURNAL | `PLAN_LINKS_OUTING` | JOURNAL outing | explicit `linkedOutingIds`; actual deleted outing remains orphan |
| PLANNER checklist/preparation | `CHECKLIST_ITEM_OF_PLAN`, `PREPARATION_FOR_PLAN` | PLANNER plan | composite stable ID is length-prefixed `(planId,itemId)`; required parent edge |
| PLANNER sidecar trip-links | `PLANNER_EXPLICIT_SAFETY_PLAN` / `PLANNER_EXPLICIT_KNOWLEDGE_ARTICLE` | SAFETY plan / KNOWLEDGE article | links parsed from `trip_links_v1`; Knowledge target explicitly external-allowed because catalog may be bundled/external. SAFETY target must resolve locally |
| WEATHER → MAP/JOURNAL | `LOCATION_USES_PLACE`, `OBSERVATION_AT_PLACE`, `OBSERVATION_DURING_OUTING` | MAP place, JOURNAL outing | only mapPlaceId/outingId create edges; locationName/placeName are not used as identity |
| WEATHER forecast | `FORECAST_FOR_LOCATION` | WEATHER location | required; forecast stable ID derived from locationId; repeated forecasts for same location can collide and need explicit policy/version semantics |
| KNOWLEDGE | personal/collection article IDs → article; article → catalog header | KNOWLEDGE article/catalog | user collections/personal links marked external-allowed; no title-based recovery. Bundled image paths are not edges |
| COMMUNITY draft | explicit outing/place/gear item/kit/knowledge article/weather observation IDs | corresponding modules | only explicit persisted IDs generate edges; missing targets are preserved as orphan or external-unverified for Knowledge |
| INTELLIGENCE context/message sources | module + record ID, `UNRESOLVED_ENTITY_TYPE` | modules other than INTELLIGENCE | Source model persists module and ID but no entity type. Contract intentionally refuses to guess. Target edge classified `UNKNOWN`/external-unverified, not valid |
| FIELD MODE | ephemeral UI launch/return context carrying optional planner/outing/place IDs | PLANNER/JOURNAL/MAP screens | no durable Field Mode store/entity identified in export; callbacks alone are not persisted relationship proof. Therefore no graph edge or portable record is claimed |

## Orphan, duplicate, invalid, unknown semantics

- `SOURCE_MISSING` and required/optional target missing remain in manifest and map to `ORPHAN`. Relationship generation re-adds source sidecar edges whose source record is absent.
- `DUPLICATE` includes repeated deterministic relationship IDs or equivalent edge identities. Repeated IDs are not collapsed silently.
- `CYCLE` maps to audit class `INVALID` when a cycle-forbidden graph path is detected. Other malformed/blank/unsupported identities become `UNKNOWN` or fail DTO/manifest validation; there is no general relationship repair.
- `EXTERNAL_UNVERIFIED` maps to `UNKNOWN`, even when the edge is explicitly allowed to point to an external bundled catalog. Allowed means preserveable reference, not a verified target.
- `UNKNOWN` is used for pending/blank IDs and semantically unresolved targets (notably AI entity type); similarly named data never upgrades it to valid.
- The contract blocks `COMPLETE` if any relation status is not `VALID`. All current adapter results are already `PARTIAL`, so resolved edges do not independently make a module complete.

## Gaps and guardrails

1. Generic raw row copying may retain ID fields not explicitly recognized by current adapter; no automatic edge is inferred. New stored links require a reviewed reference type and stable target key.
2. Relationship stores and modules are independently read; export consistency is best-effort except JOURNAL's Room snapshot transaction. A link can change between reads.
3. Existing deletions may intentionally leave IDs in planner/community/gear sidecars. They are not removed or rewritten in this audit.
4. `required` vs optional semantics reflect current adapter declarations, not a product-wide foreign-key contract. COMMUNITY and AI external data need privacy/product policy review.
5. Stable relationship hash currently derives from source/target/type components; manifest equality/validation also includes `required`, `externalTargetAllowed`, `cycleForbidden`, and `exclusive`. No tests were executed to prove collision behavior.

No restore or merge application was run; merge planner remains read-only.
