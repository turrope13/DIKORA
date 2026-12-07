# DIKORA 6.4 — Stage 29 report: Data Contract Audit & Export Completion

Дата: 2026-12-05 (UTC). Выполнен статический аудит исходников и дополнены export contract/test sources/docs. Restore и merge apply не включались; merge analyzer остаётся read-only.

## Финальный статус полноты

| Module | Status | Проверенная область | Главный блокер для COMPLETE |
|---|---|---|---|
| JOURNAL | **PARTIAL** | Room outing/event/photo rows, legacy/favorite/gear sidecars, photo metadata | Room vs sidecar/media snapshot generation, legacy normalization, stale links |
| MAP | **PARTIAL** | saved places, viewport raw snapshot, visits, offline-map catalog, place photos | viewport remains raw; offline-map transfer compatibility and exhaustive filesystem scan not proven |
| GEAR | **PARTIAL** | item/kit, favorites, maintenance events, item photos | separate stores and unresolved dangling IDs; media ownership scope |
| PLANNER | **PARTIAL** | plan/checklist, favorites/prep/trip-link sidecars, explicit MAP/JOURNAL/GEAR/SAFETY/KNOWLEDGE references | independent stores, orphan references and workflow/schema completeness |
| KNOWLEDGE | **PARTIAL** | personal/collection/search/catalog local snapshot, article fields, reader scale | bundled catalog/assets aren't embedded; external references/search identity/default semantics |
| WEATHER | **PARTIAL** | locations, observations, forecasts/cache, MAP/JOURNAL links, photos | forecast provenance/freshness and independently generated snapshot |
| SAFETY | **PARTIAL** | plans, contacts, checklist groups/items | OS reminders/permissions excluded; sensitive contact handling; separate planner links |
| COMMUNITY | **PARTIAL** | local profile/settings/drafts, photos, explicit references | no server/published-media state; privacy/consent and cross-store validation |
| INTELLIGENCE | **PARTIAL** | preferences, conversation/message/context/source data | unresolved target entity type, sensitive retention/consent and provider state |

На контрактах с ожидаемыми payload все девять адаптеров намеренно возвращают `PARTIAL`; никакой module status `COMPLETE` не заявлен. При missing mandatory snapshot module отмечается `UNSUPPORTED`. Ошибки media read/validation не переводятся в успешный complete archive. Media source list и detailed field/edge inventories находятся в сопутствующих audit docs.

## Проверенные поля, связи и media

- Сверены модели и raw serializers для JOURNAL Room schema v1, MAP `saved_places`, GEAR snapshot/maintenance/favorites, PLANNER plans/checklists/preparation/trip links, KNOWLEDGE stores/catalog, WEATHER v1 observations/forecasts, SAFETY v1 plans/contacts/checklists, COMMUNITY v1 local drafts/profile/settings, INTELLIGENCE v1 conversations/messages/preferences.
- Проверены nullable/default-sensitive fields, stable IDs, epoch-millisecond timestamps, enums and separate sidecar stores. Заметные потери/риски сохранены как `PARTIAL` reasons, а не замаскированы.
- Явные relationship graph: JOURNAL event/photo and gear/visit sidecars; MAP visits; GEAR kit/maintenance; PLANNER links to MAP/JOURNAL/GEAR/SAFETY/KNOWLEDGE; WEATHER MAP/JOURNAL; KNOWLEDGE collection/personal/article; COMMUNITY explicit draft references; INTELLIGENCE context/source references. FIELD MODE only passes transient navigation IDs; durable store/edge not found, поэтому edge не выдуман.
- Relationship statuses preserve `VALID`, `ORPHAN` via missing source/target, `DUPLICATE`, `INVALID` via forbidden cycle, `UNKNOWN`/external-unverified; orphan edges are not deleted or repaired.
- Media path, owner fields, MIME-signature detection, archive mapping, streaming SHA-256, media IDs, duplicate checksum paths, read failure behavior and immediate-directory warning limits documented. Target-local names are not portable identity. Originals are not moved/deleted. Nested/unknown files remain unresolved and bar completeness.

## Кодовые изменения этого этапа

- `BackupArchive.kt`: local KNOWLEDGE catalog preference included in archive snapshot; reader preference included and counted; unreferenced media warning applied to more existing media directories; current source remains stream-oriented.
- `PortableDataContract.kt`: KNOWLEDGE catalog/article/search/reader preference records; more accurate WEATHER and SAFETY limitations; media owner uncertainty represented with validation-failing sentinel instead of dropping manifest entry; media reference order position serialized/parsed and validated; contract completeness remains gated by module/relationship statuses.
- `BackupMergePolicy.kt`: deterministic comparisons include media-reference position, external relationship flags, and handling for untrusted/unsupported snapshots stays conflict/skip-only; no mutation.
- `BackupCenterSection.kt`: previously updated Stage 29 status/date/count/fullness visibility; not runtime-validated in this stage.
- Test source edits: `BackupArchiveTest.kt` checks manifest record/relationship/stable-ID counts; `PortableDataContractTest.kt` includes KNOWLEDGE full article/search/preference fixtures, stable ordering and media-position encode/decode assertions, alongside existing module/relationship/media/conflict fixtures. These are source additions only.

## Static checks performed

- Read actual serializers and model declarations for fields listed in this report; grepped constructor/media call sites and inspected adapter outputs and manifest/validator paths.
- Cross-checked KNOWLEDGE catalog `catalog_v1` and reader preference key/type against `KnowledgeStorage.kt` and `KnowledgeReaderPreferences.kt`.
- Cross-checked photo owner/local reference producers against source creation in `BackupArchive.kt`; checked contract media parse/serialize consumers and merge equality call sites.
- Reviewed archive format/version constants, SHA-256, streaming loop, cancellation and size checks by source inspection.
- Confirmed six requested documentation files exist after creation. No automated static analyzer, compiler, test runner, Lint, APK/AAB, CI, or server was run.
- No Git command was run, including status/diff; therefore no Git status is asserted or reported.

## Changed deliverables

Source/tests:
- `app/src/main/java/ru/dikora/app/data/backup/BackupArchive.kt`
- `app/src/main/java/ru/dikora/app/data/backup/PortableDataContract.kt`
- `app/src/main/java/ru/dikora/app/data/backup/BackupMergePolicy.kt`
- `app/src/main/java/ru/dikora/app/ui/screens/BackupCenterSection.kt`
- `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt`
- `app/src/test/java/ru/dikora/app/data/backup/PortableDataContractTest.kt`

Audit documents:
- `docs/DIKORA_6_4_EXPORT_FIELD_AUDIT.md`
- `docs/DIKORA_6_4_MEDIA_AUDIT.md`
- `docs/DIKORA_6_4_RELATIONSHIP_AUDIT.md`
- `docs/DIKORA_6_4_MANIFEST_AUDIT.md`
- `docs/DIKORA_6_4_EXPORT_COMPLETENESS.md`
- `docs/DIKORA_6_4_STAGE_29_REPORT.md`

Recovery snapshots are under `recovery/stage-29-pre-edit/snapshot-001..003/`; no prior recovery material was deleted or treated as a clean baseline. SHA-256 of the current changed files and this report is indexed in `recovery/stage-29-final/sha256.txt` (report self-hash is external to this markdown to avoid self-reference).

## Verification status / explicit non-claims

**Ничего не скомпилировано и не протестировано.** Не выполнялись Gradle/KSP, unit/instrumentation tests, Lint, APK/AAB, CI, runtime archive generation, restore или merge application. Значит новая Kotlin code/test source consistency не подтверждена компилятором. Все статусы и выводы выше — статический review; unsupported versions, large files, device media, cancellation races, file mutation races and Backup Center rendering still require later permitted verification. No claim of a complete/production-safe export is made.
