# DIKORA 3.0 Stage 16.1 — safe ecosystem integration report

## Outcome

Stage 16.1 adds explicit, local-only connections around the existing PLANNER workspace, reusing the repositories, stable IDs, permission controls, and isolated `PlannerTripLinksStore` already present in the working source. The implementation is source-inspected only. No claim of compilation, runtime behavior, or device verification is made.

## Implemented transitions and data shown

- **PLANNER → SAFETY:** Plan details can link one existing SAFETY plan by ID, open that linked plan for editing by ID, or explicitly start the existing SAFETY plan form prefilled with the plan title, trip type, and saved place name. The user must review and save the SAFETY form. Only after a successful create does the app write the ID-only PLANNER association. A failed link write is reported without undoing the SAFETY plan. Missing linked IDs are shown without deleting the link. There is no implicit Safety-plan creation or field synchronization.
- **PLANNER → KNOWLEDGE:** Details show real catalog entries filtered to relevant categories for the plan type, including source title, verification status, saved-offline/favorite state, and any catalog-provided seasonal or regional notes. Suggestions avoid archived and withdrawn entries; `NEEDS_VERIFICATION` is not upgraded or hidden. Existing article IDs can be linked/opened; unavailable linked IDs remain visible until the user explicitly removes only that association. Failed reads are surfaced and do not become a successful empty catalog/link list.
- **KNOWLEDGE → PLANNER return:** A linked article is opened through the existing initial-article-ID route. The module back action returns to the same plan; missing articles are reported without changing the saved link. Normal in-article navigation continues to use Knowledge’s existing back behavior.
- **PLANNER → GEAR/WEATHER:** Opening a GEAR item or the existing WEATHER panel keeps its stable-ID route and returns to the originating Planner screen on Back. The same return context is retained when a Planner-launched AI user opens a GEAR, WEATHER, KNOWLEDGE, or SAFETY source. Missing Planner/GEAR/SAFETY/KNOWLEDGE IDs are surfaced without changing stored links. Existing gear-preparation flags remain separate from actual JOURNAL gear use.
- **Contextual AI entry:** Existing in-app AI entry points prepare a short module-specific question and carry the module/stable record ID where available. PLANNER detail has a plan-specific entry using a sanitized brief title. The AI screen does not submit a question automatically; sending remains a user action and existing module privacy permissions remain in force. The local AI remains a deterministic local feature, not a cloud model.
- **HOME:** Adds a small SAFETY module entry and up to two shortcuts for actual saved GEAR kits, with available-item counts derived from current inventory. Existing navigation is reused.
- **PLANNER detail organization:** Adds clearer headings for primary information, MAP, preparation/tasks, and the connected ecosystem. Existing explicit JOURNAL launch, multi-outing list, CRUD/checklists, favorites, and preparation markers remain in place.

## Stable-ID link format and storage

Associations use the pre-existing `PlannerTripLinksStore` and its existing version-1 SharedPreferences key/format (`dikora_planner_trip_links` / `trip_links_v1`). Records contain only `planId`, link type, and `targetId`; no module fields are copied. The store permits multiple KNOWLEDGE links and one SAFETY link per Planner plan. Read/write failures are surfaced. No storage key, schema version, identifier, Room schema, or legacy data format was changed in this stage.

## Limits and unverified scenarios

- There is no Safety return-time/participant/coordinate equivalent in the Planner model. The create form is intentionally prefilled only with title, mapped trip type, and saved place name; it does not invent a deadline or copy Planner notes/checklists.
- Knowledge matching is category-based and does not infer a region or season. Notes are displayed only when the catalog supplies them. The V1 catalog asset was not edited; a read-only JSON inspection found 23 articles, all marked `NEEDS_VERIFICATION`. This confirms current file contents, not an independent before/after comparison.
- Planner’s weather panel remains based on existing saved observations only, not forecasts. Its load state is made explicit.
- AI scenarios are prefilled, not automatically sent. No precise coordinates, contact numbers, photos, secrets, or all-personal-record payload is added by these navigation changes. The existing AI permission screen/gateway remains authoritative.
- Missing-ID, corrupt-store, storage-write, permissions, process recreation, back-stack, and device UX cases were inspected from source but not exercised at runtime. Some module transitions preserve the originating Planner plan; other existing navigation routes (for example leaving Planner for MAP/JOURNAL) remain governed by their existing navigation behavior.
- The working tree at the end contains extensive untracked project paths in addition to a modified `README.md`. The starting full Git status was not captured before implementation, so ownership of those pre-existing status entries cannot be inferred. No index or branch operations were run.

## Source files changed for this stage

- `app/src/main/java/ru/dikora/app/ui/screens/PlannerScreen.kt`
- `app/src/main/java/ru/dikora/app/ui/screens/GearScreen.kt`
- `app/src/main/java/ru/dikora/app/ui/screens/SafetyScreen.kt`
- `app/src/main/java/ru/dikora/app/ui/screens/KnowledgeScreen.kt`
- `app/src/main/java/ru/dikora/app/ui/screens/AiAssistantScreen.kt`
- `app/src/main/java/ru/dikora/app/ui/screens/Screens.kt`
- `app/src/main/java/ru/dikora/app/DikoraApp.kt`
- `docs/ROADMAP.md`
- `docs/ARCHITECTURE.md`
- `docs/DIKORA_3_0_STAGE_16_1_REPORT.md`

## Verification and prohibited operations

Performed source/API signature inspection, a lightweight delimiter-balance scan on the seven changed Kotlin files, a trailing-whitespace scan over the changed source/docs, `git diff --check` (tracked diff only; the Kotlin sources are currently untracked), and read-only JSON inspection of the V1 Knowledge asset. These are text/static checks, not compilation. **Not run:** Gradle or KSP, compilation, unit/instrumentation tests, Android Lint, CI/GitHub Actions, or APK builds. No network/API/paid SDK/server additions. No `git add`, commit, push, checkout, switch, reset, clean, merge, or rebase. No Room schema/version, SharedPreferences key/format, stable ID, or stored record migration/change was made intentionally.




## Git state snapshot

Captured after all source edits and documentation updates. Branch and HEAD remained the supplied active branch/base; status inspection was read-only and no index changes were made. This output contains 140 entries.

- Branch: `arena/2eba2d1b-dikora`
- HEAD: `265aefe3bad5165764720b707031685969b83fc1`

```text
 M README.md
?? .github/ISSUE_TEMPLATE/bug_report.yml
?? .github/ISSUE_TEMPLATE/feature_request.yml
?? .github/PULL_REQUEST_TEMPLATE.md
?? .github/workflows/android-debug.yml
?? .github/workflows/diagnose-unit-tests.yml
?? .github/workflows/room-schema-graph.yml
?? .github/workflows/room-schema.yml
?? .gitignore
?? app/build.gradle.kts
?? app/src/androidTest/java/ru/dikora/app/data/export/ExportImageDeviceCodecTest.kt
?? app/src/main/AndroidManifest.xml
?? app/src/main/assets/knowledge/catalog-v1.json
?? app/src/main/java/ru/dikora/app/DikoraApp.kt
?? app/src/main/java/ru/dikora/app/MainActivity.kt
?? app/src/main/java/ru/dikora/app/data/GpsLocationProvider.kt
?? app/src/main/java/ru/dikora/app/data/LocalStore.kt
?? app/src/main/java/ru/dikora/app/data/PlaceCoordinates.kt
?? app/src/main/java/ru/dikora/app/data/PlaceRepository.kt
?? app/src/main/java/ru/dikora/app/data/PlaceStorage.kt
?? app/src/main/java/ru/dikora/app/data/PlaceVisitHistorySource.kt
?? app/src/main/java/ru/dikora/app/data/PlaceVisitStore.kt
?? app/src/main/java/ru/dikora/app/data/ai/AiContext.kt
?? app/src/main/java/ru/dikora/app/data/ai/AiLocalEngine.kt
?? app/src/main/java/ru/dikora/app/data/ai/AiModels.kt
?? app/src/main/java/ru/dikora/app/data/ai/AiRepository.kt
?? app/src/main/java/ru/dikora/app/data/ai/AiStorage.kt
?? app/src/main/java/ru/dikora/app/data/community/CommunityModels.kt
?? app/src/main/java/ru/dikora/app/data/community/CommunityPhotoStore.kt
?? app/src/main/java/ru/dikora/app/data/community/CommunityRepository.kt
?? app/src/main/java/ru/dikora/app/data/community/CommunityStorage.kt
?? app/src/main/java/ru/dikora/app/data/export/DikoraExport.kt
?? app/src/main/java/ru/dikora/app/data/export/ExportImageFormat.kt
?? app/src/main/java/ru/dikora/app/data/export/LocalExportRecords.kt
?? app/src/main/java/ru/dikora/app/data/export/LocalExportRequest.kt
?? app/src/main/java/ru/dikora/app/data/gear/GearFavoriteStore.kt
?? app/src/main/java/ru/dikora/app/data/gear/GearMaintenanceStore.kt
?? app/src/main/java/ru/dikora/app/data/gear/GearModels.kt
?? app/src/main/java/ru/dikora/app/data/gear/GearPhotoStorage.kt
?? app/src/main/java/ru/dikora/app/data/gear/GearRepository.kt
?? app/src/main/java/ru/dikora/app/data/gear/GearStorage.kt
?? app/src/main/java/ru/dikora/app/data/journal/JournalDatabase.kt
?? app/src/main/java/ru/dikora/app/data/journal/JournalFavoriteStore.kt
?? app/src/main/java/ru/dikora/app/data/journal/JournalGearRepository.kt
?? app/src/main/java/ru/dikora/app/data/journal/JournalHistoryFilter.kt
?? app/src/main/java/ru/dikora/app/data/journal/JournalRepository.kt
?? app/src/main/java/ru/dikora/app/data/journal/LegacyJournalDecoder.kt
?? app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeCollectionModels.kt
?? app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeCollectionRepository.kt
?? app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeCollectionStorage.kt
?? app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeModels.kt
?? app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeReaderPreferences.kt
?? app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeRepository.kt
?? app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeSearchHistoryStore.kt
?? app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeStorage.kt
?? app/src/main/java/ru/dikora/app/data/knowledge/v2/KnowledgeV2CaseFoldData.kt
?? app/src/main/java/ru/dikora/app/data/knowledge/v2/KnowledgeV2Models.kt
?? app/src/main/java/ru/dikora/app/data/knowledge/v2/KnowledgeV2Parser.kt
?? app/src/main/java/ru/dikora/app/data/knowledge/v2/KnowledgeV2Validator.kt
?? app/src/main/java/ru/dikora/app/data/planner/PlannerFavoriteStore.kt
?? app/src/main/java/ru/dikora/app/data/planner/PlannerGearPreparationStore.kt
?? app/src/main/java/ru/dikora/app/data/planner/PlannerModels.kt
?? app/src/main/java/ru/dikora/app/data/planner/PlannerRepository.kt
?? app/src/main/java/ru/dikora/app/data/planner/PlannerStorage.kt
?? app/src/main/java/ru/dikora/app/data/planner/PlannerTripLinks.kt
?? app/src/main/java/ru/dikora/app/data/safety/SafetyModels.kt
?? app/src/main/java/ru/dikora/app/data/safety/SafetyReminderScheduler.kt
?? app/src/main/java/ru/dikora/app/data/safety/SafetyRepository.kt
?? app/src/main/java/ru/dikora/app/data/safety/SafetyStorage.kt
?? app/src/main/java/ru/dikora/app/data/weather/WeatherModels.kt
?? app/src/main/java/ru/dikora/app/data/weather/WeatherPhotoStore.kt
?? app/src/main/java/ru/dikora/app/data/weather/WeatherRepository.kt
?? app/src/main/java/ru/dikora/app/data/weather/WeatherStorage.kt
?? app/src/main/java/ru/dikora/app/ui/components/LocalExportButton.kt
?? app/src/main/java/ru/dikora/app/ui/components/LocalExportCoordinator.kt
?? app/src/main/java/ru/dikora/app/ui/map/MapBasemapProvider.kt
?? app/src/main/java/ru/dikora/app/ui/screens/AiAssistantScreen.kt
?? app/src/main/java/ru/dikora/app/ui/screens/CommunityScreen.kt
?? app/src/main/java/ru/dikora/app/ui/screens/GearScreen.kt
?? app/src/main/java/ru/dikora/app/ui/screens/JournalScreen.kt
?? app/src/main/java/ru/dikora/app/ui/screens/KnowledgeCollectionPresentation.kt
?? app/src/main/java/ru/dikora/app/ui/screens/KnowledgeScreen.kt
?? app/src/main/java/ru/dikora/app/ui/screens/PlaceLibraryOptions.kt
?? app/src/main/java/ru/dikora/app/ui/screens/PlacesScreen.kt
?? app/src/main/java/ru/dikora/app/ui/screens/PlannerChecklistRow.kt
?? app/src/main/java/ru/dikora/app/ui/screens/PlannerScreen.kt
?? app/src/main/java/ru/dikora/app/ui/screens/PlannerWorkspace.kt
?? app/src/main/java/ru/dikora/app/ui/screens/SafetyScreen.kt
?? app/src/main/java/ru/dikora/app/ui/screens/Screens.kt
?? app/src/main/java/ru/dikora/app/ui/screens/WeatherScreen.kt
?? app/src/main/java/ru/dikora/app/ui/theme/DikoraDesignSystem.kt
?? app/src/main/java/ru/dikora/app/ui/theme/DikoraTheme.kt
?? app/src/main/res/drawable/ic_dikora.xml
?? app/src/main/res/values-night/styles.xml
?? app/src/main/res/values/styles.xml
?? app/src/main/res/xml/backup_rules.xml
?? app/src/main/res/xml/data_extraction_rules.xml
?? app/src/test/java/ru/dikora/app/data/LocalPlaceRepositoryTest.kt
?? app/src/test/java/ru/dikora/app/data/PlaceCoordinatesTest.kt
?? app/src/test/java/ru/dikora/app/data/PlaceVisitStoreTest.kt
?? app/src/test/java/ru/dikora/app/data/export/DikoraExportTest.kt
?? app/src/test/java/ru/dikora/app/data/export/LocalExportResolverTest.kt
?? app/src/test/java/ru/dikora/app/data/gear/GearRepositoryTest.kt
?? app/src/test/java/ru/dikora/app/data/journal/JournalGearRepositoryTest.kt
?? app/src/test/java/ru/dikora/app/data/journal/JournalHistoryFilterTest.kt
?? app/src/test/java/ru/dikora/app/data/journal/JournalRepositoryTest.kt
?? app/src/test/java/ru/dikora/app/data/journal/LegacyJournalDecoderTest.kt
?? app/src/test/java/ru/dikora/app/data/knowledge/KnowledgeCollectionRepositoryTest.kt
?? app/src/test/java/ru/dikora/app/data/knowledge/KnowledgeRepositoryTest.kt
?? app/src/test/java/ru/dikora/app/data/knowledge/v2/KnowledgeV2AuditRegressionTest.kt
?? app/src/test/java/ru/dikora/app/data/knowledge/v2/KnowledgeV2Fixtures.kt
?? app/src/test/java/ru/dikora/app/data/knowledge/v2/KnowledgeV2ModelContractTest.kt
?? app/src/test/java/ru/dikora/app/data/knowledge/v2/KnowledgeV2ParserTest.kt
?? app/src/test/java/ru/dikora/app/data/knowledge/v2/KnowledgeV2ValidatorTest.kt
?? app/src/test/java/ru/dikora/app/data/planner/PlannerRepositoryTest.kt
?? app/src/test/java/ru/dikora/app/data/safety/SafetyRepositoryTest.kt
?? app/src/test/java/ru/dikora/app/ui/screens/KnowledgeCollectionPresentationTest.kt
?? build.gradle.kts
?? docs/ARCHITECTURE.md
?? docs/ARENA_AGENT_GUIDE.md
?? docs/BACKUP_DESIGN.md
?? docs/DECISIONS.md
?? docs/DEVELOPMENT_WORKFLOW.md
?? docs/DIKORA_3_0_STAGE_16_1_REPORT.md
?? docs/DIKORA_AI_1_0.md
?? docs/DIKORA_AI_1_0_FINAL_REPORT.md
?? docs/DIKORA_EXPORT_V1.md
?? docs/IMPORT_V1_DESIGN.md
?? docs/KNOWLEDGE_V2_CONTRACT.md
?? docs/KNOWLEDGE_V2_STAGE_13_2_4_REPORT.md
?? docs/PROJECT_AUDIT.md
?? docs/ROADMAP.md
?? docs/WEATHER_1_0_IMPLEMENTATION_REPORT.md
?? docs/WEATHER_PROVIDER_REVIEW.md
?? gradle.properties
?? recovery/pre-restoration/DikoraApp.pre-recovery.txt
?? recovery/pre-restoration/PlannerScreen.reconstructed.txt
?? recovery/pre-restoration/SafetyScreen.pre-recovery.txt
?? recovery/pre-restoration/Screens.reconstructed.txt
?? settings.gradle.kts
```
