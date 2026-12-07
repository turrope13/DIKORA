# DIKORA MAP — Data, Software Licensing and Attribution

**Stage 25.1 status:** no renderer, map dataset, style or commercial redistribution source has been approved.
**Date:** 5 December 2026
**Purpose:** implementation guardrails; not legal advice.

## Rights are separate

A future offline map is a stack of distinct components. Review and record the exact version and terms for each before shipping or rendering it:

1. **Renderer/library and transitive dependencies.** Mapsforge and MapLibre have different software licences and native/runtime implications. The Mapsforge project identifies LGPL v3 with an Android-specific waiver; MapLibre Native is BSD-2-Clause. Verify exact release notices and every bundled dependency at the time an artifact is selected.
2. **Geographic database.** OpenStreetMap data is licensed under ODbL 1.0 with attribution and other conditions, including applicable database/share-alike obligations. A renderer licence does not grant a map-data licence.
3. **Prebuilt map/archive.** A particular `.map`, MBTiles or PMTiles file has its own creator, source, terms and attribution. Check local/offline use, commercial app use, redistribution, mirroring, update rights and any attribution placement. Availability for download is not permission to bundle or redistribute.
4. **Presentation resources.** Themes/styles, fonts/glyphs, sprites, POI, elevation/DEM and derived data may each have separate terms and required credits. An offline style must not silently request online resources.
5. **Service terms.** Hosted online tile access, caching, region downloads and bulk acquisition are not interchangeable. Respect each provider's current service rules in addition to underlying data rights.

## Stage 25.1 file catalog

The implementation permits a user to select a candidate file whose name ends in `.map` through Android SAF. It privately copies it and records a fingerprint. This technical import is not a legal determination, format validation, authenticity check, or permission for DIKORA to distribute the file. The app does not prebundle, mirror, fetch, export or share map data. No source/license claims are attached to catalog entries. The catalog calls the data unvalidated and the renderer is not connected.

`.map` is the candidate Mapsforge format only. MBTiles and PMTiles are not accepted by this candidate importer. They are not renamed or treated as `.map`; a later MapLibre path would require a separately designed importer and matching renderer.

## Specific guardrails carried forward

- OSM data may be used commercially subject to ODbL obligations; show required “© OpenStreetMap contributors” attribution and the relevant copyright/licence information if an OSM-derived dataset is ever selected.
- Do not use `tile.openstreetmap.org` for bulk download, prefetch or offline packs. The Stage 25.0 audit records the OSM Foundation tile usage policy prohibition.
- Geofabrik raw OSM extracts are not ready-to-render Mapsforge files. Conversion, derived-database obligations, attribution and redistribution need separate review.
- Mapsforge-generated `.map` files are not automatically cleared for DIKORA commercial bundling by their availability from a download server. No bulk mirroring.
- Do not bundle or commercially redistribute OpenAndroMaps without written permission, consistent with its stated private-use restrictions.
- OpenFreeMap's hosted public service and its limited user-initiated offline terms were considered in Stage 25.0, but no service/network integration is allowed or included in this stage.
- Do not imply that a user-imported file is legally approved just because the software can parse it. A user-supplied-file policy still needs product/legal review.

## Minimum evidence for a future approved data source

Record source/provider and dataset version/date; geographic coverage; file format and integrity/validation method; commercial/offline/redistribution/update permissions; required attribution text and placement; terms for styles and every dependent resource; and a reproducible source for the exact test asset. Keep notices with shipped software where required. Confirm all terms as of the release date. If evidence is ambiguous, do not bundle or describe the data as approved.

Research baseline and source links are documented in `docs/DIKORA_4_3_STAGE_25_0_MAP_TECHNOLOGY_REPORT.md`; its findings are a technical snapshot, not legal advice or a grant of rights.
