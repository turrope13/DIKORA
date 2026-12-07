# Stage 25.2 — Prepared acceptance tests (not run)

These are a manual/test-design checklist only. No Gradle, KSP, compile, unit/instrumented test, lint, assembly, APK, CI or GitHub Actions command was run, in accordance with the task constraint. No pass is claimed.

## Catalog and file lifecycle

1. On a clean app install, open MAP → Геопредставление → Карты. Confirm empty state, local-only explanation and no placeholder basemap.
2. Pick a non-`.map` document. Confirm rejection and that the source and all app data remain unchanged.
3. Pick a valid, rights-cleared Mapsforge fixture. Confirm app-private copy, byte size, SHA-256 fingerprint and header-check status; verify that no automatic activation occurs.
4. Pick a renamed non-Mapsforge file with `.map` suffix and a truncated/corrupt Mapsforge file. Confirm that extension screening alone does not grant `RENDERER_OPENED`, activation or a false “valid map” claim.
5. Verify a candidate, explicitly activate it, confirm, then check it is the active map and real local tiles render. Confirm saved places overlay only when their stored coordinates are valid and stable IDs are unique.
6. Switch between two verified maps; ensure the previous is no longer active and each map ID restores its own viewport. Remove an inactive map and confirm only that catalog entry/file disappears.
7. Remove the active map. Confirm it is deactivated and renderer resources are released; places, photos, JOURNAL, GEAR, PLANNER and visit links remain unchanged.
8. Exercise SAF cancellation, permission/provider failure, stream error, low storage, maximum-size boundary, process death during import, unreadable index, duplicate names and deletion failure. Confirm only the current temporary/imported map file is affected and errors are recoverable.
9. Force low-memory, map-file header-valid/block-corrupt, outside-coverage, missing theme/assets and actual tile-render exceptions. Verify honest UI errors and no crash/data mutation.

## Map interaction and lifecycle

10. Pan, pinch zoom, use +/- and rotation controls. Background/resume, rotate device, navigate away/back and kill/relaunch. Confirm viewport center/zoom/rotation persists per active map, with no existing preference or place data loss.
11. Tap a marker; check it resolves to the existing place stable ID and opens the current place detail flow. Check overlapping markers can be cycled, selected-place card and photo are correct, and cards/quick-access entries still open detail.
12. Toggle only the available saved-place and current-GPS overlays. Confirm no unsupported basemap/terrain/road/trail layer is offered and toggles do not mutate place state.
13. Check `MapView` lifecycle pause/resume and resource release under Activity pause/resume and Compose disposal/recomposition; ensure no duplicate tile layers or observers.

## GPS, accuracy, persistence and privacy

14. Deny coarse/fine permission, grant coarse only, grant fine, disable location services, and simulate no fresh fix/30-second timeout. Confirm clear messaging, no background request and no save unless the user elects it.
15. Supply valid fixes at and below 100 m, just over 100 m, invalid coordinates and stale fixes. Confirm the existing policy rejects unacceptable accuracy and never overwrites manual place coordinates.
16. For a selected place, compare displayed direct distance to a trusted geodesic calculation. Confirm Russian label includes “по прямой” and “не маршрут”; do not present a route or travel distance.
17. Save accepted coordinates through the existing editor; verify existing validation, repository, stable ID, photo handling, export and visit-link semantics are unchanged.
18. Inspect manifest/dependency/runtime behavior to confirm no `INTERNET`, map tile network requests, API key, coordinate transmission, tracking service or location update outside the explicit foreground action.
19. Review actual artifact licenses/notices and test-map source rights separately from renderer code before a release or redistribution.

## Required later automation

Before implementation is release-ready, add isolated tests for the catalog state machine, verification-not-activation rule, per-map viewport validation/round-trip, direct-distance formatting, invalid/duplicate place IDs and GPS acceptance boundary. Use only test fixtures with documented rights. These tests are recommendations and have not been created or executed here.
