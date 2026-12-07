# DIKORA 6.4 — Stage 29: честная оценка полноты экспорта

Дата статической оценки: 2026-12-05. Компиляция и тесты запрещены в рамках этого этапа и не выполнялись.

## Итог

Portable status по девяти обязательным модулям при наличии их ожидаемых snapshot payload: **JOURNAL PARTIAL, MAP PARTIAL, GEAR PARTIAL, PLANNER PARTIAL, KNOWLEDGE PARTIAL, WEATHER PARTIAL, SAFETY PARTIAL, COMMUNITY PARTIAL, INTELLIGENCE PARTIAL**. `COMPLETE=0`; `UNSUPPORTED=0` только для payload, для которых adapter зарегистрирован. Если обязательный module snapshot отсутствует, контракт выставит ему `UNSUPPORTED`, и глобальный статус не будет выдаваться за complete. Ошибка adapter не превращается в successful completion. Никакая фотография, неизвестная связь или поле не маскируется фиктивной записью.

## Что сохраняется, а что мешает COMPLETE

| Module | Что охватывается | Почему PARTIAL (сводка) |
|---|---|---|
| JOURNAL | Room outings/events/photos, IDs, nullable event fields, photo metadata; favorites, gear sidecar, legacy raw store; event/photo edges | Room и отдельные stores/files читаются не одним snapshot; legacy raw entries не нормализованы; cross-store generation consistency не доказана; удаление sidecar references не чинится |
| MAP | `saved_places`, stable IDs, nullable coordinates/default category, place photos, offline-map catalog, viewport raw snapshot, visit links | viewport только в raw source payload; offline-map compatibility/migration и nested/unowned file scan не доказаны; visit sidecar independent |
| GEAR | item/kit, maintenance and favorites stores, item photos | several independent preferences stores; dangling kit/maintenance references possible; photo ownership visibility limited; default built-ins need policy |
| PLANNER | plans/checklist, gear IDs, linked outing IDs, favorites, prep sidecar, explicit trip links | independent stores; stale references; raw sidecar workflow/version semantics need review; duplicate forecast/plan link policies not fully defined |
| KNOWLEDGE | personal records, collections, catalog snapshot/articles/header, search history, reader preference; external refs | bundled catalog asset not copied automatically; asset images not embedded; absent preference default implicit; search rows have no individual stable IDs; collection targets may be external-unverified |
| WEATHER | locations/observations/forecasts/cache, optional MAP/JOURNAL refs, photos | provider freshness/cache provenance and common snapshot absent; matching targets may be orphan; source semantics not independently re-fetched |
| SAFETY | plans, contacts, checklist groups/items | Android reminder alarms/notification permissions OS-owned and omitted; privacy/PII; planner trip links stored separately; no scheduler restore/apply |
| COMMUNITY | local profile, settings, drafts and associated media; explicit cross refs | no server/publication state/media export; privacy consent and location disclosure on transfer unresolved; cross-store consistency/target existence unproven |
| INTELLIGENCE | persisted conversations/messages/context/source metadata/preferences | source entity types absent; sensitive text/permission consent/retention semantics; external/provider state omitted; references remain unresolved rather than guessed |

## Media and relationship gates

- Declared photo read errors, MIME/signature mismatch, changed checksum, unsupported image content and entry-size violations cause an error, not a silent skip. A successful static design does not prove every actual filesystem media source is discovered.
- Media manifest identifies files by archive path + SHA-256-based ID or JOURNAL stable photo ID; portable records do not rely on target-local filenames. Unreferenced immediate files cause warnings; nested files and unknown owners remain a known audit boundary.
- Relationship manifest preserves only explicit stored IDs and declared relationships. Orphans, duplicates, cycles, pending links and unknown external targets remain visible. They are not repaired or deleted. Any unresolved relationship blocks COMPLETE.
- Contract/module limitations and errors are expected to be surfaced in Backup Center. Backup Center code has counts/date/status UI updates, but exact readability and usability have not been runtime-checked. Restore remains disabled; Merge analyzer remains read-only.

## Checks/changes made in this Stage 29 continuation

- KNOWLEDGE local `catalog_v1` is copied into the source snapshot and normalized into catalog/article portable records; article fields preserve source-shaped JSON, with `imageAssetPath` reference-only.
- KNOWLEDGE reader scale key is snapshotted and included in module counts; its actual stored type/range and absent default are documented.
- Media references are tied to owner IDs and local references (not local names as target identity), include stable array positions, and preserve position through portable contract encode/decode. Unknown media owner no longer disappears from portable media manifest: it carries a sentinel owner that validation rejects, making uncertainty explicit.
- Forecast and safety status limitations were made more precise; fixtures now provide exact catalog article field examples, search-array payload, reader scale, and assertions for these normalized outputs. Added media reference position round-trip assertion.
- Merge analysis keeps deterministic results, includes media-reference position in equality, and refuses trusted comparison for invalid/unsupported snapshots. This remains read-only.

## Known gaps requiring later work

1. Confirm serializers and exported schemas for every store against full actual JSON schema, including legacy version migration and unknown key policy.
2. Validate all module and relationship rows by runtime fixtures from real stores, but only after the current no-build restriction is lifted.
3. Add domain-complete audits for reminder scheduler, Field Mode context, AI permissions/consent, app asset catalogs, nested files and explicit community privacy policy.
4. Define external catalog identity/version and portable handling for app-bundled asset bytes without accidentally duplicating app assets.
5. Add archive/media integration coverage for unreadable files, symlinks/nested paths, malformed signatures, source mutation during streaming, duplicate checksum/path, large-file limits and cancellation.
6. Verify Backup Center display against generated real validation reports; no Restore/apply or merge mutation is in scope.

Completeness is intentionally not inferred from adapter registration, manifest field presence, zero warning count or passing fixture assertions. Based on source inspection, no module is honestly `COMPLETE`.
