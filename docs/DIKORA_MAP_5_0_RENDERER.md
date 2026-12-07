# DIKORA 5.0 MAP — Renderer Decision (Stage 25.2)

**Decision made before implementation:** use Mapsforge Android `0.25.0` for the existing user-imported Mapsforge `.map` catalog. This is a pinned first implementation choice, not a claim that the repository has been compiled or device-validated.

## Short comparison

| Candidate | Pinned evidence checked | Fit for DIKORA 5.0 | Decision |
|---|---|---|---|
| **Mapsforge Android** | `org.mapsforge:mapsforge-map-android:0.25.0` is published on Maven Central with Gradle metadata. Its published POM directly declares `mapsforge-map-reader:0.25.0` and `com.caverock:androidsvg:1.4`; the tagged 0.25.0 Android sample opens a `FileInputStream` with `MapFile`, creates a `TileRendererLayer`, and adds it to Android `MapView`. The tagged `MapFile` has `File`/`FileInputStream` constructors, validates the header on open, exposes `close()`, and exposes parsed map metadata. Tagged `MapView` implements built-in pan/zoom touch handling, rotation, geographic projection, layers and `destroyAll()`. | Directly consumes the existing candidate format; no style JSON, hosted glyphs, native graphics backend choice or network requests are inherent. The project source targets Java 8 and declares Android min SDK 21 (DIKORA minSdk 26); these are compatible at the published API level. Compose integration is through Android's `View` interop, not a Compose-specific SDK. Runtime/device validation remains outstanding because Gradle/build execution is prohibited in this task. | **Selected.** Keep `.map` as the only accepted map format in this renderer path. |
| **MapLibre Native Android** | Official Android release `13.8.0` exists. Exact OpenGL coordinate is `org.maplibre.gl:android-sdk-opengl:13.8.0`; the separate Vulkan and combined artifacts have different native backend/device/size tradeoffs. Official docs describe local `mbtiles://` support and PMTiles examples; a fully local style, glyphs and sprites are still required. Android MapView lifecycle is explicit. | Strong maintained alternative if DIKORA had MBTiles/PMTiles archives and a vetted local style. It cannot read Mapsforge `.map`; choosing it would require a new format/import pathway and independent local style/assets licensing. The OpenGL native AAR is a materially larger native addition than the Mapsforge Java-oriented renderer. | Not selected for this step because it would strand the existing `.map` candidate catalog or require dual-format scope. |
| **Other renderer** | Mapsforge VTM is a separate renderer with additional OpenGL/native/runtime and artifact gates. osmdroid is archived. No other candidate inspected offers a better match with a closed, exact Android artifact/API path for this repository. | Expanding the engine search after the direct format-matching candidate is confirmed would not improve this scope. | Not selected. |

## Exact dependencies and repository

Maven Central is already configured as a dependency repository in `settings.gradle.kts`. Pin the Mapsforge release; do not use JitPack, a snapshot, GitHub Packages, a floating version or an extra repository.

```kotlin
implementation("org.mapsforge:mapsforge-core:0.25.0")
implementation("org.mapsforge:mapsforge-map:0.25.0")
implementation("org.mapsforge:mapsforge-map-reader:0.25.0")
implementation("org.mapsforge:mapsforge-themes:0.25.0")
implementation("org.mapsforge:mapsforge-map-android:0.25.0")
implementation("com.caverock:androidsvg:1.4")
```

The Android artifact's published metadata directly includes `mapsforge-map-reader:0.25.0` and `androidsvg:1.4`. The explicit lines above make the used Mapsforge modules visible and version-pinned. No dependency resolution/build was run, so the complete resolved transitive graph and artifact hashes have not been locally verified in this restricted no-build stage.

## API/lifecycle findings from the exact 0.25.0 tag

- `org.mapsforge.map.android.view.MapView` is a native Android `ViewGroup`, has a `Context` constructor, accepts layers through `getLayerManager().getLayers().add(...)`, supports pan/zoom gestures, `setCenter`, `setZoomLevel`, `rotate`, `getMapViewProjection`, and `destroyAll()`.
- `org.mapsforge.map.reader.MapFile(File)` opens and parses a file header; the tagged class also has `MapFile(FileInputStream)` and `close()`. It does not load the whole file into a byte array. Opening/reading the header is not a full-file integrity guarantee; later tile read/render errors must remain recoverable.
- The tagged `MapFileInfo` exposes `boundingBox`, `fileVersion`, `fileSize`, `mapDate`, `comment`, `createdBy`, `startPosition`, `startZoomLevel`, zoom limits and tile size. Coverage is bounded by that metadata; it does not imply road/trail completeness.
- `AndroidUtil.createTileCache(...)` and `createTileRendererLayer(...)` are present in the tagged Android source. `TileRendererLayer` renders through the Mapsforge layer pipeline; tile cache and layer/file ownership must be explicit and torn down when a renderer instance is replaced.
- Tagged `MapView.destroyAll()` removes/destroys its layers and tile caches and destroys the view model/frame buffer. Compose interop must dispose this view exactly once; lifecycle/process state and viewport are DIKORA-owned and restored by coordinates/zoom/rotation, not by retaining a destroyed View.
- Tagged `MapViewProjection.fromPixels/toPixels` and Mapsforge `LatLong` provide the native view's projection path. Use those APIs rather than hand-written screen-to-coordinate math.

## Licensing and data decision

Mapsforge software is LGPL v3; upstream states an Android combined-work waiver of LGPL v3 §4(d)/(e), but ship the exact notices and have distribution terms reviewed. The Maven POM declares GNU Lesser GPL. This does not license a `.map` data file. No test map is bundled or redistributed: the sample's Berlin file is described as coming from the Mapsforge download server, but Stage 25.0 did not establish commercial redistribution permission. Testing is limited to files a user supplies under a product/legal-approved policy; source/license/attribution remain “unknown” until entered or established. OSM attribution and ODbL obligations apply if the selected file is OSM-derived. No public tile downloading, remote services, or Internet permission is added.

## Known unclosed checks

No Gradle resolution, compilation, APK inspection, emulator/device run, map fixture acquisition or runtime render was permitted or performed. AGP/Kotlin/Compose compatibility is assessed from the dependency shape (published Java/Android artifacts, no Compose compiler/plugin coupling) and tagged upstream Java 8/minSdk support, not a local build result. This is an implementation decision with a clear verification boundary, not a fabricated claim of successful execution.

## Sources

- [Maven Central Mapsforge Android 0.25.0 and POM](https://central.sonatype.com/artifact/org.mapsforge/mapsforge-map-android/0.25.0)
- [Mapsforge 0.25.0 integration guide](https://github.com/mapsforge/mapsforge/blob/0.25.0/docs/Integration.md)
- [Mapsforge 0.25.0 Android sample](https://github.com/mapsforge/mapsforge/blob/0.25.0/mapsforge-samples-android/src/main/java/org/mapsforge/samples/android/GettingStarted.java)
- [Mapsforge 0.25.0 `MapView`](https://github.com/mapsforge/mapsforge/blob/0.25.0/mapsforge-map-android/src/main/java/org/mapsforge/map/android/view/MapView.java)
- [Mapsforge 0.25.0 `MapFile`](https://github.com/mapsforge/mapsforge/blob/0.25.0/mapsforge-map-reader/src/main/java/org/mapsforge/map/reader/MapFile.java)
- [Mapsforge 0.25.0 `MapFileInfo`](https://github.com/mapsforge/mapsforge/blob/0.25.0/mapsforge-map-reader/src/main/java/org/mapsforge/map/reader/header/MapFileInfo.java)
- [Mapsforge 0.25.0 `AndroidUtil`](https://github.com/mapsforge/mapsforge/blob/0.25.0/mapsforge-map-android/src/main/java/org/mapsforge/map/android/util/AndroidUtil.java)
- [Mapsforge LGPL statement](https://github.com/mapsforge/mapsforge)
- [MapLibre Android 13.8.0 release](https://github.com/maplibre/maplibre-native/releases/tag/android-v13.8.0)
- [MapLibre rendering backends](https://maplibre.org/maplibre-native/docs/book/platforms/android/android-rendering-backends.html)
- [MapLibre Android artifacts](https://maplibre.org/maplibre-native/android/examples/artifacts/)
- [MapLibre PMTiles example](https://maplibre.org/maplibre-native/android/examples/data/PMTiles/)
