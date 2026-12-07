# DIKORA 4.4 — Stage 25.1 Report: Offline Map and Navigation Foundation

**Status:** foundation implemented; renderer and navigation deliberately not connected
**Date:** 5 December 2026
**Branch:** `arena/2eba2d1b-dikora`

## Summary

The renderer gates did not close sufficiently to select and ship a Mapsforge Android renderer in this stage. Mapsforge 0.25.0 common artifacts and tagged sample/source evidence make it a plausible future candidate, but exact Android artifact metadata/dependency resolution, full tagged API and lifecycle verification, project compatibility, map-file validation and permitted sample-data provenance remain open. No renderer dependency was added. DIKORA continues to say that the basemap is not configured and does not fake a map.

Stage 25.1 implements an isolated SAF import/catalog for unvalidated Mapsforge `.map` **candidate files**, expands the existing map overview with import/catalog and editor/GPS entry actions, and keeps place-point data on the existing stable-ID presentation seam. It does not claim that a catalogued file is renderable. There is no route model, routing, road/trail/terrain claim or navigation.

## Work delivered

- Added `app/src/main/java/ru/dikora/app/data/map/OfflineMapCatalog.kt` with an app-private, separately indexed candidate-map catalog, SAF stream import, 2 GiB bound, storage-space check, byte-count comparison, SHA-256 import fingerprint, same-directory temporary write, atomic promotion, cancellation cleanup and isolated deletion.
- Updated `app/src/main/java/ru/dikora/app/ui/screens/PlacesScreen.kt` to expose the SAF picker, candidate catalog list and explicit file deletion in the existing `Геопредставление` subview. An explanatory action opens the existing place editor, where GPS remains a deliberate user action and saving continues through the existing repository/editor flow.
- Existing `MapViewRequest` points continue to be generated only from unique existing place IDs and valid saved coordinates. The optional provider remains unconnected; no on-screen markers are claimed as rendered.
- Added the four requested documents: implementation notes, route architecture, data/licensing guidance and this stage report.
- No bottom tab, persistence contract, Room schema/version, SharedPreferences key, existing JSON/export format, place ID, visit-store behavior, photo path, manifest permission or unrelated module was changed. No dependency, Internet permission, network client, API key, service, telemetry or analytics was added.

## Import behavior and limitations

The picker accepts user-selected files whose display name ends in `.map`, copies bytes from the SAF stream to app-private storage without treating the content URI as a path, and preserves the source. It does not parse the Mapsforge signature, validate archive structure, check geographic coverage, prove license, or make the file active. MBTiles/PMTiles are explicitly not accepted. Files remain unvalidated candidates because no compatible renderer is connected.

Only the current operation's uniquely named temporary file is removed on normal failure or coroutine cancellation. A process kill may leave an unindexed temp file; it is not scanned/adopted. Atomic promotion failure is reported without a non-atomic fallback. A corrupt/unreadable index is reported to the screen; no directory scan is used. Deleting an indexed candidate affects only its app-owned catalog file/index, never Places, photos, JOURNAL, GEAR, PLANNER or other data.

## GPS and places

The screen action opens the existing editor instead of automatically querying GPS. The user triggers the current one-shot GPS button, may review/edit the coordinates, and saves through `PlaceRepository`. Existing max accepted accuracy of 100 m remains. No background GPS permission, continuous tracking, route recording, silent coordinate replacement or direct-write map save was added. There is no standalone current-position marker because a real map view is absent.

## Renderer/licensing decision

Mapsforge 0.25.0 remains a candidate, not a selected dependency. The tagged Android sample demonstrates a `FileInputStream`/`MapFile` path but is not a complete app lifecycle or compatibility proof. Artifact/API/lifecycle gates and the exact data source/license/attribution are still required. Mapsforge `.map` remains distinct from MBTiles/PMTiles. No commercial map pack is bundled, no public OSM tile prefetch is performed, and no renderer/data licensing conclusion is inferred from file import.

## Recovery copies and checksums

Before editing the existing `PlacesScreen.kt`, an exact pre-edit copy was made. SHA-256 mapping (original hash, source path, backup path):

```text
293c7590db0103c39e35cdaec27ccf5e94f773830ce364f465b339c166a137e2  app/src/main/java/ru/dikora/app/ui/screens/PlacesScreen.kt  recovery/stage-25-1-pre-edit/app/src/main/java/ru/dikora/app/ui/screens/PlacesScreen.kt.pre-edit
```

The pre-edit hash and file-to-backup mapping for the full set of existing files inspected/backed up before planned edits are preserved in `recovery/stage-25-1-pre-edit/SHA256SUMS-pre-edit.txt`. Only `PlacesScreen.kt` was edited among those existing files. Post-edit SHA-256 is recorded in `recovery/stage-25-1-pre-edit/SHA256SUMS-post-edit.txt`.

## Static checks and commands

Static review only. `git diff --check` was run; its result is recorded below. Repository status/diff inspection was used to confirm scoped changes and preserve pre-existing user changes. No Gradle, KSP, compile, test, lint, assemble, APK, CI, or GitHub Actions command was run. No tests are claimed as passing.

**Static result:** `git diff --check` completed successfully; a separate trailing-whitespace scan of all authored implementation and documentation files found none. The post-edit `PlacesScreen.kt` SHA-256 matches `recovery/stage-25-1-pre-edit/SHA256SUMS-post-edit.txt`. No compile or runtime correctness is asserted.

## Acceptance status

- [x] Four existing bottom tabs retained.
- [x] Existing place repository/editor/GPS flow remains authoritative; GPS is user-triggered.
- [x] Separate app-private SAF-selected candidate catalog; no filesystem scan and no content URI path assumption.
- [x] Streaming bounded copy, temporary file, atomic promotion, input size/storage checks, source preservation and isolated delete.
- [x] Mapsforge `.map` candidate is not conflated with MBTiles/PMTiles.
- [x] Honest no-renderer state; no fake map; no unverified renderer dependency.
- [x] No route/navigation claims or model added.
- [x] Required documentation files created.
- [ ] A real offline basemap renders and existing places appear as visible map markers — intentionally deferred until renderer gates pass.
- [ ] File signature/structure and renderer compatibility validation — deferred because no renderer was selected.
- [ ] Real-device, airplane-mode, cancellation/process-death and storage-failure validation — not run and prohibited build/test commands were not run.
