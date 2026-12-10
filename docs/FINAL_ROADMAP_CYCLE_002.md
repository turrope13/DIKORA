# Cycle 002 — technical inventory
Snapshot: dikora/improvements after cycle 001. Evidence: MainShell in DikoraApp.kt and main...dikora/improvements comparison (300-file API limit; not exhaustive).
 
| Module | UI | Data / service | Remaining verification or gap |
|---|---|---|---|
| Shell/workspace | Screens, WorkspaceShortcutPanel, Home, Profile, FeatureCatalog | WorkspaceHealth, HomePriorities, SmartTasks, WorkspaceContext, WorkspaceShortcuts | Navigation and state lifecycle |
| Places/maps | PlacesScreen, PlaceLibraryOptions | LocalPlaceRepository, LocalStore, PlaceVisitStore, MapsforgeMapProvider, PlaceOverlayProvider, GpsLocationProvider | Device map/GPS and large datasets |
| Routes | RouteStudioDialog, RoutePreview, PlanRoutePanel | RouteStore, RouteGeometry, OfflineGeodesy | Standalone editor, GPX, full backup restore |
| Planner | PlannerScreen, PlannerWorkspace, PlannerChecklistRow | PlannerRepository, PlannerStorage, PlannerGearPreparationStore, PlannerTripLinksStore, PlannerReadiness | Cross-module lifecycle |
| Journal | JournalScreen | JournalRepository, JournalDatabase, JournalGearRepository, JournalFavoriteStore, JournalIntegrity | Photo and migration device verification |
| Gear | GearScreen | GearRepository, GearStorage, GearFavoriteStore, GearMaintenanceStore, GearInventoryAnalytics | Inventory and plan consistency |
| Weather | WeatherScreen | WeatherRepository, WeatherStorage, WeatherPhotoStore | Freshness and units |
| Safety | SafetyScreen, FieldModeScreen | SafetyRepository, SafetyReminderScheduler, SafetyDeadlineStatus, SafetyIntegrity | Alarm delivery/reboot/device tests |
| Knowledge | KnowledgeScreen, KnowledgeIdentifierDialog, KnowledgeCollectionPresentation | KnowledgeRepository, KnowledgeCollectionRepository, KnowledgeV2Parser/Validator, KnowledgeIntegrity | Content provenance and offline coverage |
| AI | AiAssistantScreen | AiRepository, AiLocalEngine, AiDialogueEngine, AiSearchEngine, CrossDomainAnalyticsEngine, provider/vision architecture | Actual native inference verification; provider architecture does not prove availability |
| Search | GlobalSearchScreen | GlobalSearchCoordinator | Ranking and large dataset performance |
| Community | CommunityScreen | CommunityRepository, CommunityStorage, CommunityPhotoStore | Offline behavior and privacy |
| Personal analytics | PersonalControlCenterScreen | JournalStatistics, FishingAnalytics, PersonalAchievements, YearReview, YearReviewReport, PersonalRouteStatistics | CSV UI, export lifecycle, reactive event updates |
| Backup/offline | BackupCenterSection, OfflineCenterScreen | BackupArchive, BackupMergePolicy, PortableDataContract, RestoreOperationJournal, OfflineMapCatalog | Full restore remains gated |
| Shared export | LocalExportButton, LocalExportCoordinator | DikoraExport, LocalExportRecords, LocalExportRequest | Device codecs and consistency with annual report export |
| Design | DikoraDesignSystem, DikoraTheme, DikoraStatusPanel | DikoraGridPolicy, DikoraImagePolicy | Accessibility and visual device audit |

## Integration boundaries
DikoraApp constructs repositories and MainShell connects screens. Journal uses Room plus internal photos; gear, planner, weather, safety and community use SharedPreferences-backed storage. Routes and places have separate stores. Cross-store restore must not be treated as atomic without evidence.
 
## Candidate duplication for cycle 003
- Annual report document picker versus shared LocalExportCoordinator (inspect contracts before unifying).
- Journal/fishing statistics versus cross-domain analytics (preserve semantics and unknown counts).
- Geodesic calculations in map overlays versus OfflineGeodesy.
- Preparation readiness across Home, Planner and FieldMode (shared review already introduced; inspect remaining duplication).
 
## Limits
This is a source-path and shell-wiring inventory, not an exhaustive method-level audit. GitHub comparison returned its 300-file ceiling; native sources, resources and all test files have not been exhaustively enumerated. No runtime source modified. Last verified CI: run 279, 607 passed, 1 skipped.
