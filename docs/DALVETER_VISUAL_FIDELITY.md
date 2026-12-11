# DALVETER — Visual fidelity / stage 01

Functional roadmap paused at 175. Approved visual source: original board «Главная и навигация» and brand platform (11.12.2026), with DALVETER Latin-only exception.

Compared the source board to Figma frame 3:59 and Android source:
- Hero: original photo-led header has hamburger left, centered mountain wordmark, bell right, greeting low-left. Previously Android had a left wordmark and offline button; Figma had a separate header and solid hero.
- Five tiles: original two-by-two plus full-width diary, compact labels and icons, photo backgrounds. Previous status panel interrupted this layout and tiles were too tall.
- Quick actions: original compact ivory tiles with green icons. Previous buttons were dark and two-column.
- New menu and overview use existing callbacks and actual local records; not a simulated notification log. No fictional route, weather, distances, or photo data.
- Remaining: match exact discrete photographic backgrounds, drawer scenic edge, overview as full screen, seasonal strip, route/recommendation/place cards, map and all other boards. Existing local photo assets are temporary approximations; no pixel-perfect claim before real device screenshots at matching dimensions. Safety information remains available.

## Stage 02 — home content composition
Compared the left phone in the approved home board with the actual Compose source at 84352d5. The previous inner tile min-height was still 128 dp despite the outer 76 dp modifier. Corrected it, shortened the hero, arranged recommendations, paired weather/map cards, a three-column saved-place preview, seasons and quick actions in reference order. Safety priorities remain uncollapsed; other suggestions can expand. Saved place thumbnails come from local files, not unrelated stock photos. The source board's fictional nearby distances and weather are not copied. The seasonal buttons use temporary icons and real search actions; exact seasonal photos are still missing. Route creation opens the existing editor after storage loads. Secondary legacy workspace controls remain below the reference sections. No emulator/device render was available for pixel comparison.

## Stages 03–07 — partial fidelity pass
- 03: four exact decorative seasonal crops from the approved home board, stored as WebP and linked to existing search callbacks. Original low resolution remains a limitation. Other hero/module photos not yet replaced.
- 04: decorative contour lines replace terrain photo on the map module, matching the reference's graphical rather than geographic map tile.
- 05: manually redrawn wide mountain/three-fir/wind symbol, Latin wordmark retained; separate tinted and three-color vectors, adaptive launcher foreground retains safe central placement.
- 06: five thin-outline module icons matching the reference's meanings; existing offline Manrope/Inter retained, smaller bottom-navigation typography. Other shared icons/controls need a later pass.
- 07: compact ivory/dark themed five-tab navigation with outlined inactive icons, no oversized Material pill, explicit selectable semantics and navigation-bar insets. Drawer brand mark uses the same vector. Full-screen notification overview and scenic drawer strip remain open.
Visual comparison used reference images and source; no running Android screenshot yet. Functional roadmap remains paused at 175. No paid services.

## Stages 08–12 — partial fidelity pass
Compared original home/overview, knowledge and map boards (1122×1402 PNG). Overview uses a full-screen local summary instead of a modal, with real plans, actionable reminders, saved places and offline status; no fake notification delivery log or offline toggle. Knowledge has centered brand header, compact hero, six highlighted categories and wide seasonal tile. Actual reviewed catalogue images are used where available, with generic backgrounds otherwise; no generated species photos used for identification. Reader cover/count, thumbnail strip and compact summary updated. Identifier has a real text search submit/reset, photo tab explicitly unavailable, and text matches rather than fictional confidence scores. Map uses a dark brand header, three navigation choices and floating location/zoom/layer controls; nearby distances require GPS and actual coordinates. No simulated topographic map. No device screenshots yet; Figma and CI need checking. Functional roadmap remains paused at cycle 175.

## Stages 13–14 — navigation and planner usability
- 13: scenic drawer header with existing decorative photo; home and overview scroll state retained, route launch mode saved. Exact source photo and on-device comparison remain pending.
- 14: collapsible advanced planner filters with active count and reset, expandable detailed travel statistics, location icon, adaptive preparation counters and explicit unknown/completion states. Route selection displays the linked route, stop counts and empty state; route storage and linking contracts unchanged.
- These are source-level usability refinements, not a claim of exact visual matching to the original planner board. Device rendering, accessibility and CI verification remain pending. Functional roadmap remains at cycle 175; next visual pass: gear inventory and kits.

## Stages 15–17 — gear, journal and profile usability
- 15: compact collapsible inventory filters, active count, reset, saved kit search and visible kit result count.
- 16: persist journal search, favorites and date filters across screen recreation, clarify completed outing cards and add reset near history count.
- 17: separate profile, appearance, privacy and offline/data settings; explain local data and backup access without changing storage or navigation contracts.
- Source changes only; original board fidelity, device rendering and CI remain to be verified. Functional roadmap remains paused at 175. Next: weather, safety, community and offline screens.

## Stages 18–22 — weather, safety, community, offline and backup
- 18: distinguish unavailable/error forecast states and give supplied temperature greater visual prominence; retain timestamps, provenance and missing-data behavior.
- 19: surface overdue and approaching return deadlines, sort active plans by urgency; no change to emergency or reminder behavior.
- 20: Russian community labels, local draft/ready counts and explicit filter resets; network publication remains unavailable.
- 21: distinguish offline read errors, unchecked modules, restricted and available states; move status labels onto their own line.
- 22: Russian backup verification summary and vertically arranged diagnostics; restore remains disabled even after successful archive verification.
- Existing storage contracts and navigation preserved. Source-level refinements, not yet device-verified or compared pixel by pixel with approved boards. Functional roadmap remains paused at 175. Next: shared components, accessibility, responsive layouts and navigation consistency.

## Stages 23–27 — shared UI refinement (partial)
- 23: shared confirmation dialog touch targets and error retry button border/shape aligned with design tokens.
- 24: strengthened photo header overlay contrast and increased ordinary bottom tab labels to 11 sp; existing Manrope/Inter retained.
- 25: decorative expedition and empty-state photos omitted in short windows (under 480 dp); content and actions retained.
- 26: warning and sage badges use semantic theme color pairs in both themes.
- 27: icon-only tabs expose names on the selectable element itself; added compact navigation regression test (240 dp and 2x font scale, dark theme).
- Source-level partial pass only. Full component migration, pixel comparison, device testing and CI confirmation remain open. No APK assembled; no changes to persistence or navigation destinations. Functional roadmap remains paused at 175. Next: verify CI, fix regressions, audit all screens against original boards, then continue visual acceptance.
