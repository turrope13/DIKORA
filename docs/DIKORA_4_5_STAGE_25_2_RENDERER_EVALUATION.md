# Stage 25.2 — Offline renderer evaluation

**Decision:** Mapsforge Android `0.25.0` is the selected renderer for user-supplied Mapsforge `.map` files. This is a technical renderer choice, not approval or validation of any map artifact.

## Candidate comparison

| Candidate | Data contract / fit | Offline use | Stage decision |
|---|---|---|---|
| Mapsforge Android `0.25.0` | Native reader for Mapsforge binary `.map`; Android renderer, tile renderer, themes and map-file reader are separately published artifacts. This directly matches the Stage 25.1 SAF candidate format. | Can render a local Mapsforge file without a tile/network service. | Selected for implementation of the `.map` path. Tagged artifacts, dependency metadata and versioned Android sample/source were reviewed. Local dependency resolution, compilation and device rendering remain unverified and are not claimed. |
| MapLibre Native Android | Vector/raster style renderer with its own source/style/data integration. PMTiles example is a distinct data path; it does not consume Mapsforge `.map` files. | Offline use is possible only after an appropriate compatible offline source/style package is supplied and integrated. | Not selected for this candidate catalog; it would require another data-format/import contract and does not solve the existing `.map` path. This is a scope/fit decision, not a claim that MapLibre cannot render offline. |
| OSMDroid and similar tile-oriented Android renderers | Commonly consumes raster tile sources rather than Mapsforge binary maps. | Offline packages are possible but need a compatible tile package, attribution and licensing. | Not selected: incompatible with the selected existing `.map` import contract and would add another format/source flow. |
| Native/custom renderer or format conversion | Would need a separately maintained parser/renderer or conversion pipeline. | Potentially offline after engineering and data provenance work. | Rejected for this stage: greater implementation and validation surface, with no verified benefit over the native Mapsforge reader for `.map`. |

## Evidence and limits

Reviewed Mapsforge `0.25.0` Maven Central artifact metadata, the version-tagged integration guide and Android sample, and version-tagged reader/view/layer/theme APIs. The Android artifact metadata declares the matching reader and AndroidSVG dependency; the app build file pins `mapsforge-core`, `mapsforge-map`, `mapsforge-map-reader`, `mapsforge-themes`, `mapsforge-map-android` at `0.25.0` and AndroidSVG `1.4`. Project minSdk 26 is above the Mapsforge release's stated Android minimum. Source/API inspection does not prove that this project resolves or compiles against those APIs.

No Gradle command, dependency resolution, KSP, compile, test, lint, assembly, APK, CI or GitHub Actions run was made. There is no verified map file and no demonstrated render in this stage. A successful Mapsforge `MapFile` header open is a narrow reader check only; it does not validate every block, guarantee a successful render, establish complete data provenance, prove redistribution rights or make a file safe/trusted.

## Relevant sources reviewed

- Mapsforge Android artifact metadata: <https://central.sonatype.com/artifact/org.mapsforge/mapsforge-map-android/0.25.0>
- Mapsforge `0.25.0` integration guide: <https://github.com/mapsforge/mapsforge/blob/0.25.0/docs/Integration.md>
- Mapsforge `0.25.0` Android sample: <https://raw.githubusercontent.com/mapsforge/mapsforge/0.25.0/mapsforge-samples-android/src/main/java/org/mapsforge/samples/android/GettingStarted.java>
- Mapsforge project/license notices: <https://github.com/mapsforge/mapsforge>
- MapLibre Native Android release/backend docs: <https://github.com/maplibre/maplibre-native/releases/tag/android-v13.8.0> and <https://maplibre.org/maplibre-native/docs/book/platforms/android/android-rendering-backends.html>
- MapLibre PMTiles example (separate format path): <https://maplibre.org/maplibre-native/android/examples/data/PMTiles/>

Software dependency licensing and map-data licensing are separate. See `DIKORA_4_5_STAGE_25_2_DATA_PRIVACY_AND_RIGHTS.md`.
