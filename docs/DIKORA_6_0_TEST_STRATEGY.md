# DIKORA 6.0 — тестовая стратегия и карта проверок

**Состояние:** стратегия и карта coverage; текущие тесты не запускались. Unit/instrumented tests, KSP, Gradle, compile, lint, assemble/APK и CI запрещены пользователем в этом цикле.

## 1. Уровни и test oracles

1. **Pure unit:** codecs, validators, state reducers, route/query ranking, limits, domain transition rules, Haversine formatting. Oracle — явные invariants/known input-output fixtures; не UI labels alone.
2. **Storage/repository:** in-memory/fake stores и Robolectric Android APIs. Проверять initial/corrupt/write-failure/ambiguous readback/cancellation, idempotency, rollback and sidecar reference counts.
3. **Room:** use exported real schema JSON (currently no verified schema baseline located) for migration tests, transactions, FK and unique open outing. Не придумывать schema JSON; получить его из одобренного KSP цикла.
4. **UI Compose:** loading/success/empty/error separately, user confirmation, permission denial, stable-ID routing, system Back/rotation, large fonts and dark mode. Error sources must not become zero counts.
5. **Cross-module integration:** link owners stay separate; deleted/duplicate IDs never resolve by title; planned and actual data never overwrite each other.
6. **Device/offline:** API 26 baseline/current Android, process death, airplane mode, SAF providers, low storage, notifications, app background/resume, large images/maps and OEM battery restrictions.
7. **Security/privacy:** manifest merge, network observation, EXIF/coordinate redaction, contact exclusion, export path traversal, untrusted archives/zip bombs, photo deletion and permission scope.

## 2. Existing test source inventory

At the workspace snapshot the following files existed under `app/src/test`; file presence is **not** a passing result:

- MAP/place: `LocalPlaceRepositoryTest`, `PlaceCoordinatesTest`, `PlaceVisitStoreTest`.
- Export: `DikoraExportTest`, `LocalExportResolverTest`.
- GEAR: `GearRepositoryTest`, `JournalGearRepositoryTest`.
- JOURNAL: `JournalRepositoryTest`, `JournalHistoryFilterTest`, `LegacyJournalDecoderTest`.
- KNOWLEDGE V1/collections: `KnowledgeRepositoryTest`, `KnowledgeCollectionRepositoryTest`, `KnowledgeCollectionPresentationTest`.
- KNOWLEDGE V2: `KnowledgeV2AuditRegressionTest`, `KnowledgeV2ModelContractTest`, `KnowledgeV2ParserTest`, `KnowledgeV2ValidatorTest`.
- PLANNER: `PlannerRepositoryTest`.
- SAFETY: `SafetyRepositoryTest`.
- Test/support: `KnowledgeV2Fixtures` (not itself a test class).
- One `app/src/androidTest` source exists for export image device codec.

No WEATHER or COMMUNITY-specific repository test file was found in that inventory. No explicit Compose navigation/Home/Field Mode/Offline Center UI test or full backup/restore test file was found. Tests may have gaps beyond this filename inventory.

## 3. Required data-safety tests (highest priority)

### Stores and photos

- For every JSON store: missing key vs empty document, malformed JSON, unknown schema, malformed row, duplicate IDs, dangling links, oversized input, write false/throw/readback failure and cancellation.
- Verify a failure leaves exact original bytes/SharedPreferences value and does not delete photo files.
- Shared photo references: replace/delete one record while another still refers to the file; only unreferenced file may be removed.
- Multi-step operations: process interruption before/after file copy, repository transaction, link prepare/commit/rollback and post-readback.
- PlaceVisitStore pending change recovery: repeated reconcile, rollback on old/new version mismatch, unreadable/corrupt store and concurrent update.
- Corrupt Room DB and legacy JSON: never silently reset/create empty user's effective history; don't run legacy callback against restore staging.

### Archive/export

- Existing individual export: each supported module, no photos, one/many images, invalid MIME/signature, missing source, source file changed between preflight and copy, cancellation, invalid/deduplicated path, ZIP CRC and destination failure.
- Future full backup: exact manifest coverage of every store/sidecar and media, unknown module/version policy, bounded streaming, duplicate entry, traversal, symlink-like names, compressed/uncompressed limits, hash mismatch, bad AEAD tag, stale tombstones and duplicate stable IDs.
- Restore matrix: fail before active state mutation at every injected crash point; staged DB health; switch pointer only after all module/photo checks; restart recovery picks old or new complete generation, never mixed; repeat merge idempotency; rollback and read-only ambiguous state.

## 4. Cross-module acceptance matrix

| Scenario | Required assertions |
|---|---|
| JOURNAL ↔ MAP | Existing stable `placeId` resolves uniquely; deleted/ambiguous place is reported; visit history uses current `PlaceVisitStore` semantics; editing text place doesn't infer a saved place. |
| JOURNAL ↔ GEAR | Actual-use snapshot belongs to outing/history; editing current kit does not rewrite completed outing; prepared item doesn't count as used. |
| PLANNER ↔ JOURNAL | Start outing requires explicit user action; multiple outings can link to one plan; plan removal never cascades to outings; paused/completed state and links persist. |
| PLANNER ↔ MAP | Only explicit `placeId`; current place name can change without breaking ID; delete/duplicate handling is surfaced. |
| PLANNER ↔ GEAR | Preparation by `(planId,itemId)` independent of inventory; deleted gear reference remains identifiable; kit composition changes do not claim historical usage. |
| PLANNER ↔ SAFETY/KNOWLEDGE | Explicit stable-ID links only; no implicit creation, verification upgrade or copy of target record. |
| WEATHER ↔ MAP/JOURNAL | Observation remains user entry; forecast has source and valid-until; deleting MAP link does not rewrite observation; out-of-date cache clearly stale. |
| FIELD MODE | Open every linked owner then Back to original plan/outing/place; no duplicate entries; permission/read failure does not erase context. |
| GLOBAL SEARCH | Query cancellation, source-specific failures, result cap warning, privacy redaction, duplicate/stale IDs and actual target open. Benchmark large local history; search must not decode photos. |
| HOME / OFFLINE CENTER | Each source can fail independently; no failure becomes “none”; refresh after save; active safety/outing and forecast status are accurate; current catalog not called a successful map render. |
| INTELLIGENCE | Recompute only from allowed and successfully read modules; distinguish source facts/user observations/derived counts/unknowns; local template never called generative. |
| SAFETY | API 26+ notification/channel/permission denial, exact alarm constraints, reboot/update/re-schedule and missed deadline messaging; no send/call/GPS without action. |

## 5. UI/compatibility test passes

- Four tabs, root overlays, nested return contexts, system Back, rotation, process recreate and deep/context entry IDs.
- Loading/empty/error/success for each repository, including several simultaneous failures.
- TalkBack labels, 200% font, portrait/landscape, keyboard-only/IME, touch target and contrast in both themes.
- SAF picker cancellation/permission revocation and cloud-backed provider failure; no absolute URI/file-path assumptions.
- GPS denied/coarse-only/fine/no-provider/stale/invalid/100 m boundary/over-limit; no background permission, location polling or auto-save.
- Airplane mode: all declared local features remain usable; only user-selected documented providers may request network.

## 6. First test implementation sequence

1. Before source changes, add exact recovery copies and post hashes for any existing test or production files changed.
2. Establish approved Gradle/KSP baseline in a later authorized cycle; capture real v1 Room schema and verify no destructive migration.
3. Add store regression tests for failure-preservation and sidecar photo references; start from real bug findings, not speculative API expansion.
4. Add migration/legacy-import tests with actual fixtures and no live preference bleed into staging.
5. Implement full archive protocol and failure-injection tests only after the generation coordinator exists.
6. Add Compose screen tests for Home/Offline Center independently isolated repository failures.
7. Run device matrix and publish per-check results. This task does not authorize that run.

## Current result

Static file inventory and code/docs review only. No test command executed; no test is reported passing. No newly authored test source was added in this global-program cycle; the Stage 25.2 acceptance checklist remains a manual test plan, not a test execution record.
