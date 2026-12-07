# Stage 25.2 — Implementation and compatibility audit

**State:** implementation in progress; static review only. No compile or runtime claim.

## Repository audit and scope

The Stage 25.1 foundation used a SAF-selected app-private catalog and stable-ID map request seam. This increment extends it without changing the four-tab navigation model or making a new place/visit persistence contract. `PlacesScreen` remains the MAP entry point and continues to use existing place repository/editor, stable IDs, coordinates, photos, `PlaceVisitStore`, outing links and weather/field-mode callbacks. Existing MapLibre/Mapsforge files are not accepted interchangeably: this selected provider consumes Mapsforge `.map` only.

Audited/considered the existing catalog/import and metadata/error flow, map request seam, Places repository and photo access, visit-link semantics, existing GPS accuracy policy, app manifest and Gradle setup, MAP/Offline Center integration, and existing app navigation. The existing manifest already requests foreground coarse/fine location and has no `INTERNET` permission. No network client, API key, service or coordinate upload is introduced. No existing Room schema/version, existing preference key, JSON/export contract, place ID, photo path or visit-store semantics is intentionally changed.

## Changed behavior

- `OfflineMapCatalog` screens selected SAF files by `.map` display-name extension, copies them into an isolated app-private directory, tracks file size/SHA-256 and header metadata, and verifies by opening a Mapsforge `MapFile`. The entry remains a candidate until verified; verification no longer automatically activates it. Only explicit user activation makes a verified file the current basemap. Catalog removal affects only its own file/index; active removal first deactivates.
- `PlacesScreen` exposes the local map catalog, verification status, metadata/coverage, attribution/source text when available, activation confirmation, deletion confirmation, and the available saved-place/current-GPS layers. No base layer or terrain/road/trail data is fabricated when no file is active.
- The Mapsforge provider offers pan/zoom, rotation controls, place marker rendering and hit-testing, overlap cycling, selected-place card/detail entry, current-position accuracy overlay and viewport callbacks. Camera state is saved after a short idle debounce in a new private `dikora_map_viewport_v1` preferences file, keyed by map ID. Existing preference keys are untouched.
- GPS remains explicit, one-shot and foreground: the user taps the action, grants fine location, waits up to 30 seconds for a fix, and the existing `GpsFixPolicy` (maximum accepted accuracy 100 m) is applied. No background permission, continuous tracking, automatic saving, or replacement of manual coordinates. Saving goes through the existing place editor and repository. Distances are Haversine estimates explicitly labelled “по прямой · не маршрут”.
- The Mapsforge `MapView` is tied to the host lifecycle for pause/resume and disposed with its map resources. This has not been verified on device.

## Limitations and risk boundaries

`.map` extension screening is not format validation. SHA-256 is an import fingerprint, not proof of authenticity, rights or complete post-copy integrity. `MapFile` open/header metadata is not a full-file/block integrity scan, malware scan, render proof or license check. The metadata's creator/comment fields are displayed as source/attribution hints only; absence is made explicit. No map data is bundled or redistributed. MBTiles and PMTiles are not opened by Mapsforge.

The implementation must still be verified with dependency resolution, a forbidden-by-user build/test set, and real device checks. Those commands are intentionally not run. In particular, Compose/Mapsforge API compatibility, Android lifecycle behavior, file locking/deletion timing, camera rotation restoration, large map memory use and actual offline rendering remain open.

## Deferred integration and follow-up

No changes to `DikoraApp.kt`, `OfflineCenterScreen.kt` or `PersonalControlCenterScreen.kt` were needed for the current MAP surface to expose the catalog. Review whether the Offline Center should later show catalog health/space as a read-only ecosystem link, without duplicating activation/import state. Do not add a new tab. Stage 25.3 should first close compile/runtime gates and source rights, then consider a separately reviewed, licensed sample map and expanded device acceptance.
