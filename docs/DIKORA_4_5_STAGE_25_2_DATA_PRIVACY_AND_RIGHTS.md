# Stage 25.2 — Data, privacy and rights boundaries

## Local map files

Maps are selected by the user through Android's Storage Access Framework. DIKORA copies selected bytes into an app-private MAP catalog and never interprets a content URI as a filesystem path. The source document is not modified. The catalog stores a generated internal ID, display name, copied byte count, import timestamp, SHA-256 fingerprint, Mapsforge header-derived fields, status and any available creator/comment/attribution hint. An entry can be deleted only through the catalog and only its own app-private file/index record is removed.

The `.map` suffix is a picker gate, not proof of the Mapsforge format. A SHA-256 value identifies the copied bytes at import time but does not prove integrity after import, authenticity, safety, origin or licensing. A successful Mapsforge `MapFile` open means the reader accepted enough file/header structure for metadata extraction; it does not validate all map blocks or prove a complete render. Source comments and creator fields can be inaccurate or absent and are not legal attribution verification.

No included sample map, map archive, commercial content or map-data redistribution is part of this increment. Users are responsible for selecting content they are permitted to use. Software license and NOTICE obligations for Mapsforge/AndroidSVG are separate and must be reviewed against the actual resolved artifacts before release. Any future bundled map requires recorded exact source URL, version/date, hash, geographic coverage, applicable license, attribution text, redistribution permission, generation process and renewal/removal plan. Public OSM tile endpoints must not be scraped, bulk downloaded or repackaged as an offline map.

## Location and other app data

Location is requested only after an explicit foreground user action. The app requests one fresh fix, checks validity and the existing accuracy rule of no worse than 100 metres, and keeps it in UI state. The user may choose to open the existing editor and save through the existing PlaceRepository. There is no background location, continuous recording, automatic coordinate replacement, network client, API key or coordinate transmission in this map implementation.

Map viewport persistence uses a new map-specific private preferences file and map ID prefix; it does not repurpose existing SharedPreferences keys or existing JSON/export formats. Place marker IDs are existing place IDs in presentation state only. The map feature does not mutate `PlaceVisitStore`, outing records, photos or unrelated module data.

## Release gates

- Resolve and review exact dependency graph and notices; no dependency verification has been performed in this stage.
- Test a legally distributable or user-provided test fixture; do not treat a random `.map` as licensed.
- Verify attribution presentation against source terms, not just embedded metadata.
- Test import rejection, cancellation, low-storage, corrupt-index and safe-delete behavior on device.
- Confirm manifest remains free of `INTERNET` and no runtime network requests or coordinates are emitted.
