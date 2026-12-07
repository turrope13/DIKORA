# DIKORA MAP — Routes and Navigation Architecture

**Stage 25.1 decision:** routes and navigation are explicitly not implemented.
**Date:** 5 December 2026

## Current boundary

The current MAP product is the existing personal-place library, its coordinate/photo editor, visit history and the optional renderer interface. A place has its existing stable ID and remains authoritative in `PlaceRepository`/`PlaceStorage`. `PlaceVisitStore` remains authoritative for existing MAP–JOURNAL links. A basemap catalog entry is only an app-owned file reference; it is neither a place nor a route.

The map presentation contract (`MapViewRequest` and `MapPlacePoint`) can carry valid persisted points and their stable place IDs to a future renderer. No renderer is connected, so the points do not currently appear on a basemap. There is no route entity, route repository, geometry persistence, waypoint editor, routing engine, road/trail network or turn guidance in Stage 25.1.

## Safe future separation

Any later route stage requires separate approval and a versioned model. At minimum it should decide:

- a stable immutable route ID, version and explicit route ownership;
- ordered waypoints and whether they refer to existing place IDs, raw user-entered coordinates, or both;
- provenance for each geometry (`manual sketch`, imported, or engine-calculated), plus timestamps and an optional travel profile;
- optional Planner/JOURNAL references and their lifecycle rules without changing `PlaceVisitStore` keys or semantics;
- deletion/archive behavior that cannot cascade into place records, photos or outings;
- separate data-source and routing-engine licensing, attribution, offline coverage and update rules;
- whether line geometry represents only a user sketch or a graph-derived route, with corresponding UX terminology.

A line drawn between two coordinates is a direct segment only. It is not a road/trail route, safe path, terrain profile, distance-by-road, or navigation instruction. Do not infer roads, trails, elevation or access rights from a renderer or point marker.

## Position and save-as-place

The current editor already owns coordinate entry and a user-requested one-shot GPS operation. Stage 25.1 adds a map-overview action that opens that existing editor; it does not read location automatically. A user can request GPS there, inspect/edit the values and save through the existing `PlaceRepository`. Existing maximum accepted accuracy remains 100 m. Manual coordinates are not silently overwritten. There is no background permission, continuous tracking, route recording or automatic save.

A future rendered map may distinguish the transient current-position fix from persisted place markers and show fix quality/time and accuracy radius. It must use foreground, explicit permission/request behavior, handle denial/stale/no-fix states, and only persist a new place after explicit confirmation through the existing editor. Current-position display is not connected in this stage because no map surface exists.

## Four-tab integration

No bottom navigation item is added or renamed. `Главная`, `Дневник`, `Места` and `Профиль` remain the existing four tabs. Map-related controls live under `Места` → `Геопредставление`; the catalog is separate from list/detail/editor state. `DikoraApp.kt` continues not to pass a basemap provider, so absence of a real basemap remains explicit.

## Deferred navigation requirements

Before any routing/navigation claim, independently validate a selected routing engine and its exact Android/runtime compatibility, legal status and data requirements. Define offline graph acquisition and updates, route coverage and profile limitations, route recalculation/off-route behavior, GPS quality and battery impact, permission/privacy implications, failure modes, and user-safety language. Test on real devices and with airplane mode. A map renderer alone does not route.
