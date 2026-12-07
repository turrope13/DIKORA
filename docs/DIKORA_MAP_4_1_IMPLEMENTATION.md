# DIKORA MAP 4.1 — Implementation Notes

**Stage:** 25.1 foundation
**State:** offline-map renderer intentionally not connected
**Checked:** 5 December 2026

## Outcome

Stage 25.1 adds an isolated, app-private catalog for SAF-selected `.map` candidate files and exposes it in the existing Places → Геопредставление surface. It does **not** select or integrate a renderer. A selected file is copied and catalogued, but its actual format, integrity as a Mapsforge map, license, map coverage and renderability are not certified. The UI says this plainly. The `.map` candidate path does not accept MBTiles or PMTiles.

The renderer gate remains open: Central confirms Mapsforge 0.25.0 core/map/map-reader/themes artifacts, but the Android artifact's exact metadata/dependency graph and the tagged Android API/lifecycle/compatibility gates have not all been closed for this project. The 0.25.0 sample's `FileInputStream` → `MapFile` route is evidence of a possible stream route, not enough evidence to add a production dependency. No dependency was added. There is no fake canvas, static-map image, grid, or network-backed fallback.

## User-visible flow

- The existing `Мои места` bottom tab and `Геопредставление` subview remain in place; the four bottom tabs are unchanged.
- With no provider, the current explicit “real map not connected” empty state is retained. Existing valid persisted place points are still prepared through the existing `MapViewRequest`/`MapPlacePoint` seam and retain their stable place IDs; they are not rendered as a map in this stage.
- `Добавить место или запросить GPS` opens the current place editor. GPS remains a user-triggered action inside that editor. Saving continues through `PlaceRepository` and the existing editor; no coordinate is silently replaced. Existing one-shot GPS quality policy remains the 100 m maximum accepted accuracy. No background permission or tracking was added.
- SAF `OpenDocument` lets the user choose a candidate `.map` file. The app copies bytes into `filesDir/offline-map-catalog/`; the external source remains untouched. The installed-map catalog is independent from places, outing links and photos.
- Each catalog entry reports the user-selected display name, byte size and locally computed SHA-256. SHA-256 is an import fingerprint, not a format-validity, safety, source-license or redistribution attestation. The entry remains marked unvalidated and cannot be activated or rendered.
- Explicit deletion removes only the app-owned catalog file and its index record. It does not touch places, photos, JOURNAL, GEAR, PLANNER or other data.

## Import and recovery behavior

`data/map/OfflineMapCatalog.kt` uses the SAF `content://` URI only with `ContentResolver`; it never converts the URI to a path or scans external storage. The catalog index is an app-private `Properties` file, and catalog listing reads that index rather than enumerating the directory. Import streams with a fixed-size buffer to a unique same-directory temporary file, checks cancellation, enforces a 2 GiB upper bound and checks currently available app-storage space while copying. It compares known source size with bytes read, rejects empty or non-`.map` files, computes SHA-256, fsyncs the temporary file, and promotes with an atomic move. It then atomically replaces the index. Failures/cancellation clean only the temporary file created by that import; the source is never deleted.

A process kill can leave a uniquely named unindexed temporary file. It is not considered an installed map and is not scanned or adopted. Automatic abandoned-temp reclamation is deferred until it can be implemented without touching unknown files. A missing indexed file is omitted from catalog results; a malformed/unreadable index is reported to the UI and does not trigger a directory scan. An atomic promotion failure is reported rather than falling back to a non-atomic copy. Imported files are not parsed, so corrupt or forged content can be catalogued as a candidate; it is never passed to a renderer in this stage.

## Architecture and invariants

- Places, coordinates, photos and stable place IDs remain owned by `PlaceRepository`/`PlaceStorage` and existing editor behavior.
- The catalog has its own model (`OfflineMapCatalogEntry`) and app-private index; it is not another place store and is not written into existing Room, preferences, exports or schemas.
- The existing `MapBasemapProvider` interface stays optional and has no implementation wired by `DikoraApp.kt`.
- MAP–JOURNAL links remain owned by `PlaceVisitStore`; catalog deletion has no access to that store.
- The Stage 25.1 implementation adds no `INTERNET` permission, network client, tile prefetch, key, server, analytics or telemetry.
- No route persistence, route calculation, road/trail guidance, terrain interpretation, distance-to-destination or turn-by-turn navigation is implemented. A straight-line relation is not labelled as navigation.

## Deferred before renderer activation

1. Close the pinned Mapsforge Android artifact and transitive metadata gate against this Gradle/Kotlin/AGP baseline.
2. Verify the exact tagged Android API and view lifecycle, close/reopen and cancellation behavior, and map-reader handling of app-private streams.
3. Design actual file-format parsing/validation and recoverable malformed-file handling; validate size/free-space behavior on devices, including low storage and process death.
4. Choose a permitted sample data source and retain source, license and attribution evidence. Renderer and map-data rights are independent.
5. Wire a real renderer behind the existing provider, show required attribution and verified status, and test airplane-mode rendering, coverage gaps, lifecycle, accessibility and stable-ID marker selection.
6. Add current-position display only with a real map surface and explicit foreground GPS request; save a fix only through the current editor/repository after user action.

## Static verification performed

- Source review and `git diff --check` only (see Stage report for final results).
- No Gradle, KSP, compile, test, lint, assemble, APK, CI or GitHub Actions commands were run, per task constraint.
