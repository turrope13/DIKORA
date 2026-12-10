# Cycle 007 — Map architecture

## Existing implementation
MapBasemapProvider is the renderer boundary. MapViewRequest contains local places, GPS and camera state. Mapsforge remains the offline renderer. Android INTERNET permission exists; cleartext traffic is disabled.

## Proposed integration (not implemented)
Use a separately configured HTTPS online provider when no offline map is selected and network maps are enabled. Preserve local overlay rendering and fallback without network. Do not send place names, journal records or raw GPS coordinates as API parameters; tile requests still disclose viewed areas and IP addresses. Document this before enabling network maps.

Provider selection is pending verification of terms, coverage, attribution, caching, quotas and offline redistribution rights. Public OpenStreetMap tile servers must not be used for bulk offline downloads. Offline region downloads require a source explicitly permitting them. No embedded secret keys.

## Acceptance criteria
- Map opens without importing a file when network provider is available.
- Visible attribution; explicit network setting; graceful failure without connectivity.
- Imported Mapsforge files and existing saved places remain usable.
- Offline downloads have progress, cancellation, storage checks and integrity verification.
- Test camera transitions, permission denial, process recreation and offline fallback.
- No analytics or location uploads added by default.
