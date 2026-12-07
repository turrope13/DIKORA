# DIKORA 4.5 — Stage 25.2 report

**Status:** renderer selected and implementation drafted; not compiled or runtime-verified
**Date:** 5 December 2026
**Branch:** `arena/2eba2d1b-dikora`
**Base / last inspected HEAD:** `265aefe3bad5165764720b707031685969b83fc1`

## Summary

Mapsforge Android `0.25.0` was selected for user-supplied Mapsforge `.map` candidates after comparing it with MapLibre Native and tile-oriented alternatives. This is a renderer selection only. The implementation provides the import/catalog/verification/activation boundary, a real Mapsforge Android view path, place/GPS overlays, camera state and UI entry points. No map artifact was acquired, rights-checked, bundled, validated end-to-end, rendered or redistributed. No compatibility/compilation claim is made.

## Changed and added implementation files

- `app/build.gradle.kts` — pinned Mapsforge `0.25.0` modules and AndroidSVG `1.4`.
- `app/src/main/java/ru/dikora/app/data/map/OfflineMapCatalog.kt` — user-selected app-private catalog, bounded copy and header verification, explicit activation/deactivation/removal.
- `app/src/main/java/ru/dikora/app/data/map/MapViewportStore.kt` — new map-ID-keyed viewport preferences isolated in `dikora_map_viewport_v1`.
- `app/src/main/java/ru/dikora/app/ui/map/MapBasemapProvider.kt` — stable-ID request/renderer seam.
- `app/src/main/java/ru/dikora/app/ui/map/MapsforgeMapProvider.kt` — Mapsforge Android view, layer/marker taps, overlap cycling, location accuracy overlay, viewport and lifecycle wiring.
- `app/src/main/java/ru/dikora/app/ui/screens/PlacesScreen.kt` — MAP catalog and layer controls, explicit GPS, map camera actions, selected-place card/detail/editor entry, direct-distance wording and existing repository flow.

No intentional edits were made to `DikoraApp.kt`, `OfflineCenterScreen.kt`, `PersonalControlCenterScreen.kt`, manifest, Room schemas, existing preference keys, existing JSON/export, IDs, `PlaceVisitStore` semantics or photo paths. No bottom tab was added or removed.

## Stage 25.2 documentation

1. `docs/DIKORA_4_5_STAGE_25_2_RENDERER_EVALUATION.md`
2. `docs/DIKORA_4_5_STAGE_25_2_IMPLEMENTATION.md`
3. `docs/DIKORA_4_5_STAGE_25_2_DATA_PRIVACY_AND_RIGHTS.md`
4. `docs/DIKORA_4_5_STAGE_25_2_ACCEPTANCE_TESTS.md` — prepared, explicitly not run.
5. `docs/DIKORA_4_5_STAGE_25_2_REPORT.md`

## Constraints and acceptance notes

- The renderer path is offline and format-specific. Mapsforge `.map` is not MapLibre PMTiles/MBTiles.
- Import suffix and SHA-256 are not map validity, complete integrity, safety or rights checks. Mapsforge header open does not prove full-file readability/renderability or lawful use.
- Active map selection requires user confirmation after reader verification. The catalog does not bundle data or provide a default basemap.
- Pan/zoom/rotation and map-keyed viewport storage are implemented but need compile/device validation. No route, trail, road network or navigation is claimed.
- Place points use unique, extant stable IDs and valid existing coordinates. Marker tap uses existing place detail. Photos and visit/outings remain on their existing flows.
- GPS remains an explicit foreground one-shot action; the existing <=100 m accuracy policy is retained. Position is not automatically saved or used to replace manual coordinates. Haversine distance is labelled “по прямой · не маршрут”.
- Available overlays are saved places and a current one-shot GPS position only. No network basemap, online tiles, `INTERNET`, API key, paid service or coordinate transmission was introduced.

## Checks, tests and recovery

`git diff --check` produced no tracked-diff whitespace errors. A separate trailing-whitespace scan of the implementation and Stage 25.2 docs reported clean. Pre-edit backup SHA-256 values were checked against the preserved mappings; all matched. Post-edit hashes for modified existing files and newly created implementation files are recorded in `recovery/stage-25-2-pre-edit/SHA256SUMS-post-edit.txt`.

No Gradle/dependency resolution, KSP, compile, unit/instrumented test, lint, assemble/APK, CI or GitHub Actions was run. No acceptance checklist item is claimed as passed. No map file was available for validation.

## Git status and scope note

The current branch remains `arena/2eba2d1b-dikora`; HEAD was not moved. Git status at report time shows `README.md` modified plus project directories/files as untracked (including `app/`, `docs/`, `recovery/`, build configuration and `.github/`). These workspace-level untracked items are left untouched by staging/commit operations; no `git add`, commit, push, checkout, reset, clean, rebase, merge or PR action was performed. Recheck the exact status before any future repository operation.

## Limitations and Stage 25.3 plan

1. First, resolve the pinned artifacts and fix any compile/API issues under the project’s ordinary approved validation workflow; Stage 25.2 did not run that workflow.
2. Exercise verified, rights-cleared fixture maps on physical Android devices in airplane mode; test import failures, large-file memory/storage behavior, lifecycle, map coverage and deletion/resource handling.
3. Confirm source attribution and legal terms for every map data source; review resolved software dependency licenses/notices before release.
4. Add focused tests for catalog state transitions (especially verify ≠ activate), viewport validation/round-trip, GPS accuracy boundaries, direct-distance formatting and duplicate/stale place IDs.
5. Consider Offline Center as a read-only catalog health/space entry point only if it can avoid duplicating MAP catalog state. Preserve four tabs and all existing storage contracts.
6. Do not ship a bundled or redistributed map until exact artifact, format, compatibility, provenance, license and attribution gates all pass.
