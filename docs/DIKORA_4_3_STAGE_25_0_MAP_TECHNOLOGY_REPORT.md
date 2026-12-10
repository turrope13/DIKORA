# DIKORA 4.3 — Stage 25.0 MAP Technology Audit and Architecture

**Status:** research and architecture recommendation; no implementation in this stage  
**Research checked:** 5 December 2026  
**Scope:** MAP basemap technology, offline map acquisition and storage, GPS/place overlay, future route data and rollout plan

## 1. Executive summary

DIKORA already has a MAP place store and a small renderer boundary, but no map SDK, basemap, or route model is wired in. The lowest-risk direction for a no-mandatory-subscription, offline-first MAP is to keep places in their existing repository and treat basemap files as a separate, replaceable rendering resource. Stage 25.1 should begin with **user-selected local map-file import**, not a public tile-server download client or bundled commercial map pack.

**Primary candidate:** Mapsforge Android renderer reading user-imported `.map` files. Its native file format and Android rendering path are a particularly direct fit for SAF import and true offline use. This is a candidate, not yet an approved end-to-end supply chain: the commercial redistribution terms of any specific map file must be established, and the Mapsforge project's newer release availability through a dependable dependency channel must be resolved before implementation. The current audit found active upstream releases but inconsistent Maven publication after OSSRH ended.

**Fallback / alternative:** MapLibre Native Android with user-imported, compatible MBTiles or PMTiles archives and a locally available style. MapLibre is BSD-2-Clause software and can read local archives, but it does **not** read Mapsforge `.map` files. A map archive, style, glyphs, sprites, and their licences/attribution must all be evaluated separately. Network-hosted style or source resources would violate Stage 25.0's no-network-client constraint unless expressly deferred to a separately scoped future decision.

**No data source is approved for bundling or mirroring in DIKORA.** OSM data is commercially usable under ODbL subject to obligations, but that does not grant a right to use the OSM public tile service for bulk/offline download, nor does it settle the rights to third-party rendered maps, styles, fonts, or packages. Use of any prebuilt map archive must be decided on its own terms. OpenAndroMaps must not be bundled or commercially redistributed without written permission.

No Kotlin, manifest, Gradle, schema, preference, or existing data-format changes were made. No paid service, API key, network client, or second MAP place store is proposed.

## 2. Current application audit

| Area | Current state and implication |
|---|---|
| `MapBasemapProvider.kt` | Defines `MapBasemapProvider`, `MapViewRequest`, and `MapPlacePoint`. This is already a useful boundary: the renderer can be replaced without making the map SDK the authority for MAP places. A point carries the existing place identity, title, and coordinates. |
| `PlacesScreen.kt` | Owns the current places list/detail/editor and geopresentation flow. It constructs points from unique, persisted records with valid coordinates and has an optional basemap-provider seam. With no provider, the UI reports the basemap as not configured. Preserve current place/photo/editor behavior and feed the same stable IDs to any new renderer. |
| Place persistence | `PlaceRepository.kt` and `PlaceStorage.kt` are the existing MAP source of truth, including place fields and photo storage. Add no parallel map-place database or duplicate place records. |
| MAP–JOURNAL relationship | `PlaceVisitStore.kt` links outing/place IDs in existing SharedPreferences and has pending/reconciliation behavior. Preserve those IDs and semantics; map selections and route drafts must not rewrite or replace this relationship. |
| GPS | `GpsLocationProvider.kt` obtains a one-shot GPS fix, requests fine location, checks freshness, and permits accuracy up to 100 m. This can underpin a locate/save-current-position flow, but does not provide continuous tracking, background location, heading, turn-by-turn guidance, or a guarantee of a precise fix. |
| App integration | `DikoraApp.kt` wires `PlacesScreen`; its current control center identifies basemap as not configured. There is no active basemap provider to preserve. |
| Android permissions/build | Manifest currently declares fine/coarse location and no `INTERNET`. Baseline observed: AGP 8.7.3, Kotlin/Compose 2.0.21, KSP 2.0.21-1.0.28, Compose BOM 2024.12.01, Room 2.6.1, `minSdk 26`, `compileSdk 35`, Java/JVM 17. No map SDK was found in Gradle. Do not infer a new SDK is toolchain-compatible without checking its resolved artifacts and device/runtime requirements in a future implementation stage. |
| Route model | No route entity/store appeared in the audited MAP seams. A route entity is future work and needs an explicit persistence and ID/link design before implementation; it is not a reason to alter the existing place or outing formats in Stage 25.0. |

### Data invariants

1. Existing place IDs remain stable. Names, coordinates, photos, categories, favourites, and other place fields continue to be read and written through the existing repository/storage.
2. Existing outing IDs and `PlaceVisitStore` links remain authoritative for JOURNAL relationships. A map point, route waypoint, or imported basemap must never become a substitute ID.
3. Basemap catalog records/files are separate from place records. Removing a map file removes only that basemap; it must not delete places, photos, coordinates, outing links, or route records.
4. This stage makes no Room schema, SharedPreferences key, serialization, or existing file-format changes.

## 3. Technology comparison

| Candidate | Software and rendering | Offline/file path | Commercial and operating fit | Main caveats / assessment |
|---|---|---|---|---|
| **Mapsforge Android** | Android/Java vector renderer for Mapsforge `.map`; themes and overlays; upstream supports map rotation. Upstream identifies LGPL v3 and a waiver of LGPL §4(d)/(e) requirements for Android combined applications. | `.map` is a local, directly consumable map format; good fit for a SAF-selected file copied into app-private storage. Does not require network once the file is available. | No SDK subscription or API key required. Best alignment with a local-file-first MAP and avoids a permanent hosted-tile dependency. | Software licence is not a blanket licence for map files. Terms for each `.map`, POI, DEM or theme source still need checking. Upstream release 0.31.0 exists (28 Oct 2026), but official release history says Maven publication was disabled after OSSRH sunset; Maven Central results showed older releases. Confirm reproducible artifact delivery, version and transitive licences before adopting. Do not hardcode an unverified “latest” coordinate. |
| **MapLibre Native Android** | BSD-2-Clause native SDK; Android View API can be embedded through Compose `AndroidView`. Offline Manager supports region downloads from a style; local MBTiles via `mbtiles://` and PMTiles via `pmtiles://` are supported by current Android releases. | Local user-imported MBTiles/PMTiles can render offline when a compatible local style and all referenced resources are present. SDK offline-region downloads can save style-referenced resources, but a provider's storage/download terms apply. | Commercial use of the SDK itself is permitted under BSD-2-Clause; no paid SDK subscription or key is inherent. A local-only archive path can work without an app network client. | Does not support Mapsforge `.map`. A free SDK is not map data. Style/source/fonts/sprites/tiles each have separate terms and attribution requirements. MapLibre Android 13 uses distinct Vulkan/OpenGL artifacts (the default artifact changed to Vulkan); choose and validate an artifact against the intended device range. Dependency metadata and toolchain compatibility need a Stage 25.1 check against this project's Kotlin/AGP baseline. |
| **OpenFreeMap hosted tiles + MapLibre** | Hosted vector-tile service and style, normally rendered with MapLibre. Site terms state commercial use is allowed for the public hosted instance. | The service allows user-started offline downloads only within its published limits: each download at most 3,000 tiles and 50 MB, at most four parallel requests, and a unique app-identifying User-Agent; larger areas or routes require separate user-started downloads within those limits or contacting the provider. | Advertised as free, no registration/API key, and no charge per ordinary view at the time checked. It may be an optional future network-backed route, not the required default. | It is a network service with no SLA/warranty and terms allow service discontinuation. Its hosted-style operation needs a network source. Stage 25.0 explicitly prohibits adding network clients. Offline limits are not permission for unbounded bulk download. Its MIT project licence does not replace OSM/other data obligations. Weekly planet files do not by themselves grant DIKORA permission to redistribute them. |
| **Mapsforge VTM** | OpenGL vector renderer, LGPL v3 with stated Android combined-app waiver; can read Mapsforge data and offers another renderer/rotation route. | Local map files; a possible alternative if VTM-specific rendering behavior or performance proves better. | No required paid map subscription. | Separate project from Mapsforge's standard Android renderer; native/runtime, artifact, Android compatibility, and app integration must be validated. Not necessary for first implementation unless a measured requirement justifies it. |
| **BRouter (later routing candidate)** | Active Java/Android offline OSM router; MIT-licensed engine; profile-configurable, useful especially for cycling/energy-aware routes. | Uses preprocessed `.rd5` segment data and routing profiles, which require their own acquisition, installation, storage, coverage and update design. | No mandatory paid routing API is inherent. Could support a later offline routing phase after integration and data rights are established. | Not a map renderer. MIT covers the engine, not automatically the OSM-derived segment datasets or their redistribution. No integration or runtime compatibility has been tested here; do not promise navigation now. |
| **osmdroid / GraphHopper mobile** | osmdroid is archived; current GraphHopper documentation no longer provides an officially supported offline Android mobile flow. | Not recommended as the Stage 25.1 foundation. | Avoids building on unsupported/archived assumptions. | Do not treat these as production-ready substitutes without new evidence and a separate review. |

### Decision and gates

Proceed to Stage 25.1 with **Mapsforge as the primary renderer candidate and user-imported `.map` as the candidate initial format**, subject to two explicit gates before dependency or product commitments:

1. **Artifact gate:** identify a reproducible, supportable way to consume a pinned Mapsforge Android release with this repository's build setup. Verify exact coordinates/source, transitive dependencies, checksums or dependency-verification policy if present, Android compatibility, rotation/label behavior, and licence notices. If this cannot be established without an unacceptable build/toolchain change, reassess rather than using an unverified coordinate.
2. **Map-file gate:** define the accepted file providers and license/attribution evidence. Do not pre-bundle, mirror, or imply commercial redistribution rights for a downloaded file based solely on its availability. User import should still require a compatible file and retain source/licence/attribution information where available.

If either gate fails, assess **MapLibre Native + imported MBTiles/PMTiles** as the alternative, with a vetted local style and local resources. That option has current Maven Central artifacts and upstream local archive support, but verify native package size, OpenGL/Vulkan selection, Android compatibility, Kotlin/AGP/dependency metadata, and archive/style licenses. Do not silently substitute a MapLibre renderer for Mapsforge files or add a network source.

These are architecture recommendations only; neither candidate is integrated or claimed tested.

## 4. Licensing, attribution, and data sourcing

Separate each layer of rights and obligations; record them in implementation documentation/notice material only when the implementation stage selects concrete assets:

1. **Renderer/library:** Mapsforge LGPL v3 with its project-stated Android waiver, or MapLibre Native BSD-2-Clause, or another chosen SDK's own licence. Review included/transitive libraries too.
2. **Underlying geographic data:** OSM data is ODbL 1.0. Commercial use is possible subject to ODbL conditions, including attribution and applicable database/share-alike obligations. Display clear credit to “© OpenStreetMap contributors” and link or otherwise clearly point to the ODbL/copyright information as appropriate to the product. Review whether a derived database is produced and what obligations attach to it.
3. **Pre-rendered tile/map archive:** check the specific archive supplier's licence and terms for downloading, local storage, offline use, commercial app use, redistribution, mirroring and updates. A public download URL is not permission to redistribute the file in an app.
4. **Style, glyphs/fonts, sprites, POI, elevation and themes:** each may have a different author and licence. Attribute the sources required by their licences and ensure the style does not depend on remote assets in an offline-only configuration.
5. **Service terms:** distinguish interactive online tile use from bulk acquisition, offline caching and redistribution. Service limits and terms can be stricter than the underlying open-data licence.

Source-specific conclusions from the official materials checked:

- **OpenStreetMap:** OSM copyright page identifies ODbL 1.0 and the attribution requirement. Data being open does not mean that the public tile server is an offline download service.
- **OSM public tile service:** the OSM Foundation tile usage policy prohibits bulk downloading/prefetch and offline use of `tile.openstreetmap.org`. Do not use this service for offline packs or tile prefetch. For any ordinary online use in another stage, comply with its attribution, caching, identifiable User-Agent and other current policy conditions; it has no SLA.
- **Geofabrik:** provides regional raw OSM extracts under ODbL terms. A PBF extract is raw source data, not a ready Mapsforge `.map` or an in-app renderer dataset. A conversion/build pipeline, data attribution, output obligations and any redistribution are separate questions. Do not promise user PBF import or ship Geofabrik-derived packs in the initial rollout.
- **Mapsforge download server:** hosts `.map`, POI and elevation-related data generated from OSM and identifies OSM attribution; it warns that its server is not suitable for mass downloads. The reviewed page did not clearly grant DIKORA a commercial right to bundle or mirror those files. Treat it only as a possible source to evaluate for direct user acquisition after terms are confirmed; no bulk mirroring.
- **OpenAndroMaps:** its licence describes maps as free for private use and prohibits selling/bundling them with an app/product absent written permission. Do not bundle or commercially redistribute OpenAndroMaps files without that permission. Its terms do not establish a blanket licence for other datasets.
- **OpenFreeMap:** current public terms allow commercial app use and describe limited, user-initiated offline downloads under the precise limits above. It is a separately operated hosted service, as-is, without SLA or availability/accuracy warranties, and may be discontinued. It is not an approved network integration in this stage.

A Stage 25.1 UI must not label a file “commercially approved” merely because the renderer can open it. If the app cannot establish the source's rights or required attribution, it should allow a technically compatible user-provided map only under a clear user-supplied-file policy approved by product/legal review, or decline that source. This report is a technical review, not legal advice.

## 5. Proposed MAP architecture

### 5.1 Responsibility boundaries

```text
PlacesScreen / map presentation
    ├── MapBasemapProvider (existing renderer seam)
    │     ├── selected local basemap + theme/style + attribution
    │     └── overlays generated from MapViewRequest
    ├── PlaceRepository / PlaceStorage (existing MAP source of truth)
    ├── PlaceVisitStore (existing outing-place ID links)
    └── GpsLocationProvider (existing one-shot GPS fix)

Separate basemap catalog/storage (new later; not a second MAP place store)
    ├── imported file metadata + stable local catalog key
    ├── app-private copied file, size, format, attribution/source note
    └── explicit remove/replace operation isolated from place data

Future route subsystem (not present / not Stage 25.1 persistence)
    ├── route ID + ordered waypoint/place references + geometry/profile metadata
    ├── links to stable existing MAP place IDs and, if required, JOURNAL outing ID
    └── routing engine/data source only after independent licence and capability review
```

`MapViewRequest` remains a presentation request, not a persistence model. The basemap renderer receives a snapshot of valid `MapPlacePoint`s from existing places and returns user interactions using those stable IDs. A basemap file contains map geography only; it does not create or own DIKORA places.

### 5.2 Import and catalog lifecycle

1. User explicitly chooses **Import offline map** and selects one supported file via Android Storage Access Framework (SAF) `ACTION_OPEN_DOCUMENT`/equivalent picker. Do not scan storage or assume a filesystem path from the returned content URI.
2. Validate the selected extension and actual file signature/format and enforce a documented size/free-space limit before copying. Do not trust a filename or provider MIME type alone. Fail safely on truncated, unsupported, encrypted, malformed or over-limit inputs; preserve the source file and existing catalog on failure.
3. Copy to a uniquely named temporary file under app-private storage using streaming I/O and bounded buffers; validate the copy; then atomically promote it to the catalog entry. Avoid holding map bytes in memory. Keep app-private copies so renderer access does not depend on a transient URI permission or provider availability.
4. Store only catalog metadata needed to rediscover the local file: an app-generated stable catalog key, display name, supported format/version, byte size, import timestamp, optional source/licence/attribution note and a relative private path. Do not store a SAF URI as a place coordinate, JOURNAL key or map data field. Stage 25.1 must choose a persistence mechanism without modifying existing data schemas/preferences or conflating catalog metadata with Places.
5. List maps with format, size, active/inactive state, and source/attribution information when known. Provide explicit activate/switch and delete actions, and confirmation for deletion. Deleting the active map first switches to no basemap or another selected map. Never delete, rewrite, or cascade into MAP place/photo/JOURNAL data.
6. Report missing files and storage errors as recoverable catalog states. Do not infer that a file is valid because it imported previously. Define cleanup of abandoned temporary files without touching unrecognized files.
7. Keep import/export rights distinct: SAF import is not app redistribution, and catalog presence does not imply permission to export or share the map.

**Format note:** Mapsforge's `.map` is not interchangeable with MBTiles or PMTiles. If MapLibre is selected instead, validate the archive's tile scheme, source-layer names, style, local glyphs/sprites, zoom range, and `mbtiles://`/`pmtiles://` path behavior. PMTiles requires a supported MapLibre Android version; do not assume old SDKs have the current protocol. For style resources, use a wholly local style/resource graph in offline mode, not an online style JSON that silently fetches glyphs or sprites.

### 5.3 Rendering and place overlays

- Implement the chosen engine behind `MapBasemapProvider`; keep engine types out of repository and JOURNAL models.
- Embed a native map view with explicit lifecycle handling (create, resume, pause, stop/destroy as required by the chosen SDK) inside the Compose screen. Avoid recreating the map and reloading a large archive on every recomposition; key renderer state to the selected catalog map and viewport.
- Draw place markers from `MapViewRequest.points`; associate taps by the existing stable place ID. Selection and initial center/zoom should use the request contract and valid coordinates. Handle overlapping points, long titles and empty point sets without mutating stored places.
- Present a clear offline/no-map state when no basemap is configured. Place list/detail/editor functions must remain available without a map file.
- Provide visible map attribution in the map screen, with required data/source credits and a reachable licence/copyright detail. Do not hide attribution behind a transient screen or renderer logo alone if the chosen data licence requires more.
- Validate display at low/high zoom, panning, rotation if supported, multiple adjacent files, missing geographic coverage, process recreation and device rotation. No claim of roads/trails/terrain should be made where the chosen map lacks that data.

### 5.4 GPS and saving a point

Stage 25.1 can add a foreground, explicit “locate” action using existing permission/fix infrastructure and show fix quality/time. If a user saves that coordinate, create/update the MAP place only through the existing repository/editor, with the existing stable place ID behavior and explicit user confirmation. An uncertain/stale fix must be labelled and rejected or confirmed according to a documented accuracy policy; preserve the existing 100 m maximum acceptance policy unless a later requirement changes it. Do not silently replace a manually entered coordinate. Do not add background or continuous tracking in the first map rollout.

Show the user's current point and the fix accuracy radius when available; distinguish it from persisted place markers. A straight-line distance/bearing to a place may be labelled as approximate/direct only. It is not a route, road distance, trail direction, or navigation instruction.

## 6. Routes, Planner and JOURNAL relationships

No route entity was found in the audited MAP persistence seams. Keep manual route authoring and route persistence out of the Stage 25.1 basemap MVP unless separately scoped. Before a route-writing stage, agree a model that could include:

- immutable route ID and versioned route metadata;
- an ordered list of waypoint IDs/positions, with an optional reference to existing MAP place IDs (not copied place records);
- geometry as an explicit user-authored path, with provenance (`manual`, imported, or engine-generated), creation/edit timestamps and optional travel profile;
- optional stable Planner plan ID and JOURNAL outing ID references only where existing domain ownership permits; document deletion/archival behavior and avoid changing the existing `PlaceVisitStore` semantics;
- separate route instructions and a computed route line, if introduced later, clearly distinguished from a straight-line connection between places.

A manually authored route can be drawn as a line connecting user-selected waypoints; label it as a user sketch/straight segment unless it has been derived from a road/trail network. Do not call that road routing or promise a safe/accessible path. Future routing requires a separately licensed and maintained network dataset, routing profile, off-route/update/error behavior, battery/permission/privacy review, offline coverage handling and device tests. BRouter is a candidate for later research, especially cycling, but its engine licence does not settle the `.rd5` data licence or app integration. Do not promise full navigation from a one-shot GPS fix or a renderer's point-to-point bearing.

## 7. Stage 25.1 rollout plan

### Phase 0 — close the gates

- Select renderer and supported file format (primary Mapsforge `.map`; explicit fallback MapLibre + MBTiles/PMTiles).
- Resolve exact dependency/artifact delivery, licence notices, toolchain compatibility, native backend/ABI/device requirements, and reproducibility. For MapLibre 13.x, check Kotlin/AGP metadata and pick OpenGL or Vulkan deliberately; 13.x's default `android-sdk` is Vulkan, while OpenGL has a separate artifact. No SDK version is prescribed by this Stage 25.0 report.
- Select a permitted demonstration/test map and document its data, style, attribution and redistribution terms. Do not use OpenAndroMaps for commercial bundling absent written permission, and do not bulk-download OSM public tiles.
- Define supported file size/free-space limits, failure handling, catalog persistence, and deletion behavior before coding.

### Phase 1 — local import/catalog, no place migration

- Add SAF import for the selected format only, defensive validation, app-private copy, size reporting, map catalog, activation, removal and failure recovery.
- Keep catalog storage separate from place/outing stores. Add no migration or changes to existing place/photo/relationship formats.
- Verify import and delete cases against synthetic/test files, including cancellation, duplicate names, missing storage, insufficient space, corrupt file, oversized file and process restart.

### Phase 2 — renderer and places overlay

- Implement the selected `MapBasemapProvider` using the current request/point seam; maintain Compose/native view lifecycle and render performance.
- Add local theme/style resources, visible attribution, place markers and selection callbacks mapped to stable place IDs.
- Keep MAP list/detail/editor and photos usable when no map is installed or an imported map has no coverage.

### Phase 3 — GPS, coordinate capture and quality UX

- Add an explicit foreground locate action, permission denial/permanent denial handling, GPS unavailable/stale/low-accuracy states, and accuracy/time presentation.
- Let the user save a fix through the existing place editor/repository only after confirmation. Test permission changes, approximate vs precise permission, no fix and map-without-GPS operation. Do not add background tracking.

### Phase 4 — offline and robustness acceptance

- Demonstrate airplane-mode rendering from a local file with no hidden style/font/sprite network dependency. Verify that no INTERNET permission or network client is introduced under this scope.
- Test archive/map switching, process death/recreation, storage cleanup, map deletion, coverage gaps, UI lifecycle, rotation, locale/text, low-memory behavior and representative API 26+ devices.
- Verify no place, photo, coordinate, outing link or stable ID changes when a basemap is imported, switched, corrupted or removed. Verify attribution and source-policy behavior for every test dataset.

### Later separately scoped stages — routes and online sources

- Design and persist manual route entities with stable IDs and MAP/PLANNER/JOURNAL references only after domain ownership and deletion/link rules are approved.
- Research and integrate routing engine plus data separately; distinguish a hand-drawn line from a network-calculated route and do not promise missing road/trail/terrain coverage.
- If online tiles are ever considered, obtain a separate product/privacy/network permission decision, use only a provider whose terms allow the intended use, and comply with current quotas, offline restrictions, attribution, caching, app-identifying User-Agent and service availability limits. No online source is part of this recommendation.

## 8. Acceptance checklist for the next stage

- [ ] Existing stable MAP place IDs and fields remain the source of truth; no duplicate place store.
- [ ] Existing photos and MAP–JOURNAL outing/place ID relationships remain unchanged.
- [ ] User can use MAP list/details/photos without a basemap.
- [ ] Only explicitly selected supported map files are copied; malformed/oversized files fail safely.
- [ ] Catalog sizes and delete/switch actions are visible; map deletion cannot cascade to places or outings.
- [ ] The selected map renders offline with its complete local style/resource dependencies.
- [ ] Required attribution and source/licence information are visible and accurate.
- [ ] GPS is foreground, permission-aware and quality-labelled; saving a point uses the existing repository/editor.
- [ ] No straight-line indication is misrepresented as road/trail navigation.
- [ ] No public OSM tile prefetch, paid service, API key or unapproved network client is introduced.
- [ ] If manual routes are included in a later stage, their stable IDs and MAP/PLANNER/JOURNAL links are explicitly designed first.

## 9. References checked

Official or project-maintained pages reviewed on or before 5 December 2026. Repository discussions/issues are used only for implementation details, not as map-data permission.

### Current DIKORA implementation

- `app/src/main/java/ru/dikora/app/ui/map/MapBasemapProvider.kt`
- `app/src/main/java/ru/dikora/app/ui/screens/PlacesScreen.kt`
- `app/src/main/java/ru/dikora/app/data/PlaceRepository.kt`
- `app/src/main/java/ru/dikora/app/data/PlaceStorage.kt`
- `app/src/main/java/ru/dikora/app/data/PlaceVisitStore.kt`
- `app/src/main/java/ru/dikora/app/data/GpsLocationProvider.kt`
- `app/src/main/java/ru/dikora/app/DikoraApp.kt`
- `app/src/main/AndroidManifest.xml`, `app/build.gradle.kts`, root `build.gradle.kts`

### Software and map data

- [Mapsforge project and licence](https://github.com/mapsforge/mapsforge)
- [Mapsforge 0.31.0 release](https://github.com/mapsforge/mapsforge/releases/tag/0.31.0)
- [Mapsforge map-writer guide](https://github.com/mapsforge/mapsforge/blob/master/docs/Getting-Started-Map-Writer.md)
- [Mapsforge release history](https://github.com/mapsforge/mapsforge/releases) (includes the note disabling Maven publication after OSSRH sunset)
- [MapLibre Native Android API](https://maplibre.org/maplibre-native/android/api/)
- [MapLibre Android offline API](https://maplibre.org/maplibre-native/android/api/-map-libre%20-native%20-android/org.maplibre.android.offline/index.html)
- [MapLibre Android PMTiles example](https://maplibre.org/maplibre-native/android/examples/data/PMTiles/)
- [MapLibre Android release 13.8.0](https://github.com/maplibre/maplibre-native/releases/tag/android-v13.8.0)
- [MapLibre Android rendering backends](https://maplibre.org/maplibre-native/docs/book/platforms/android/android-rendering-backends.html)
- [MapLibre Native Android artefacts](https://maplibre.org/maplibre-native/android/examples/artifacts/)
- [MapLibre discussion: local MBTiles](https://github.com/maplibre/maplibre-native/discussions/393) and [local MBTiles issue](https://github.com/maplibre/maplibre-native/issues/17)
- [MapLibre Compose releases](https://github.com/maplibre/maplibre-compose/releases) (Compose wrapper API is evolving; use the native Android SDK boundary unless a wrapper is separately evaluated)
- [Mapsforge VTM](https://github.com/mapsforge/vtm)
- [BRouter](https://github.com/abrensch/brouter)
- [OpenStreetMap copyright and ODbL](https://www.openstreetmap.org/copyright)
- [OSM Foundation tile usage policy](https://operations.osmfoundation.org/policies/tiles/)
- [OSM Foundation attribution guidelines](https://osmfoundation.org/wiki/Licence/Attribution_Guidelines)
- [Geofabrik download and licensing](https://www.geofabrik.de/en/data/download.html)
- [Mapsforge download server](https://download.mapsforge.org/)
- [OpenAndroMaps licence](https://www.openandromaps.org/en/license)
- [OpenFreeMap](https://openfreemap.org/), [current Terms of Service](https://openfreemap.org/tos/) (last updated 24 November 2026), and [Quick Start/offline limits](https://openfreemap.org/quick_start/)
- [Maven Central: MapLibre Android 11.13.5 POM](https://central.sonatype.com/artifact/org.maplibre.gl/android-sdk/11.13.5) and [13.8.0 OpenGL POM](https://central.sonatype.com/artifact/org.maplibre.gl/android-sdk-opengl/13.8.0); verify whichever version is selected at implementation time.
- [Kotlin Gradle compatibility table](https://kotlinlang.org/docs/gradle-configure-project.html) and [Android AGP 8.7 release notes](https://developer.android.com/build/releases/agp-8-7-0-release-notes)

## 10. Stage 25.0 scope and Git state

This deliverable is documentation only. No Kotlin, Android manifest, Gradle, database schema, preference key, or existing data-format changes were made. No build, Gradle, KSP, compile, test, lint, APK, CI or GitHub Actions command was run. No Git add/commit/push or branch operation was performed. Existing changes and untracked/recovery material were preserved.

**Final check after writing this report:** branch `arena/2eba2d1b-dikora`; HEAD `265aefe3bad5165764720b707031685969b83fc1`. `git status --short --branch`:

```text
## arena/2eba2d1b-dikora
 M README.md
?? .github/
?? .gitignore
?? app/
?? build.gradle.kts
?? docs/
?? gradle.properties
?? recovery/
?? settings.gradle.kts
```

`M README.md` and the initial untracked paths were present before this report was created; `docs/` now also contains this new report. `settings.gradle.kts` is included because it appears in the final status check and was not modified by this task. No pre-existing user work was overwritten.
