# DIKORA 3.0 Stage 19.0 — GLOBAL SEARCH & DISCOVERY

**Status: implementation present in source; runtime/build validation intentionally not performed.** This report records source-level findings only. It does not certify a working build, tested navigation, complete data coverage, or production readiness.

## Scope and behavior

Global Search is an offline, read-only entry point on HOME and in the feature catalog. It fans out across existing local repositories/stores; it does not create a duplicate repository, persistent index, or query-history store. A blank query returns no results. Nonblank queries wait 250 ms after the latest edit, then search. Changing query cancels the prior Compose `LaunchedEffect`; each result-construction loop also checks coroutine cancellation. Source reads are launched concurrently under a `supervisorScope`, use `Dispatchers.IO`, and convert source failures into module-specific errors while preserving cancellation. Result shaping/filtering runs on `Dispatchers.Default`.

Matching is case-folded literal substring matching: exact title first, title prefix next, then another indexed field. There is no fuzzy matching. Results are ranked by that match class, then descending available timestamp, then title. The implementation caps each module at 40 rows (eight searchable modules, 320 maximum) and exposes a capped-module notice; a global 320 cap is also present. Existing repository/list APIs can materialize full local collections before this display cap is applied; very large histories may therefore cost time/memory. Photos and photo bytes are not loaded.

The coordinator caches source snapshots in memory. Retry forces a source refresh. Search close and result/FIELD MODE entry invalidate the cache; the coordinator instance itself is retained by the shell. No persistent search history or index is created.

## Indexed local fields, result labels, and destinations

Only fields listed below are assembled into searchable/display metadata. Results carry the source module, title, concise description, available category/status/date, and an internal stable source ID that is not rendered.

| Module | Locally searchable fields and display metadata | Existing destination |
|---|---|---|
| JOURNAL | Outing title, outing kind/name, note, final comment, text place, resolved linked MAP name; event title/type/comment/species/lure/tackle/animal/place fields and owning outing title. | Existing outing detail by outing ID. An event match has an event-specific UI row key; it opens the owning outing, not a separate event screen. No event photos/media are read. |
| MAP | Saved place name, description, category, favourite state; saved coordinate text is included for local matching only. | Existing MAP detail by place ID. |
| GEAR | Item name, brand, model, category, description; kit name and resolvable member item names. | Existing GEAR detail by item/kit ID. Cost and photos are omitted. |
| PLANNER | Plan title, type, status, goals, notes, and the name of a saved MAP place resolved from the plan's `placeId`. | Existing plan detail by plan ID. |
| KNOWLEDGE | Active, non-archived and non-withdrawn article title, summary, body, category, source title/URL, regional/seasonal notes, source status, and personal note. Personal favourite is shown only when personal data was readable. | Existing article detail by article ID. Search opening suppresses the initial last-viewed write. Existing repository loading/catalog synchronization behavior is not altered. Verification status is shown as stored; search does not upgrade it. |
| WEATHER | Saved observation location name, comment, observed date, actual observation kind, and currently resolvable linked outing/place names. | Existing observation detail by observation ID. Forecasts are not indexed as observations and no provider is queried. |
| SAFETY | Plan title, type, status, place, notes, and return/creation date. | Existing SAFETY plan by stable ID. Trusted-contact and participant fields are not indexed. |
| COMMUNITY | Non-published local drafts: title/body/type/status/tags/region and existing stable outing/place references for navigation. A profile is included only when user-entered profile data differs from the default guest profile. | Existing local draft or profile view by local stable ID. No server posts/activity are represented; draft photos are not opened. |

Some display dates are source-specific timestamps (for example, outing start, event occurrence, plan start, observation time, or draft update). If the existing source has no reliable timestamp, the result may omit the date. Source status/category values are the stored module values, not inferred assessments.

## Filters and caps

- Module filter: All plus JOURNAL, MAP, GEAR, PLANNER, KNOWLEDGE, WEATHER, SAFETY, COMMUNITY.
- Favourites-only: only rows with a known true favourite flag remain. Modules without a stored favourite do not get an invented value and are omitted when this filter is on.
- Recent: timestamps in the previous seven days through the current time.
- Period: any, previous 30 days through now, or current local calendar year through now.
- Type/category: the actual category/type labels available in the current query results, displayed only when there is more than one category; the chip list is limited to eight values.
- Per-module result limit: 40; total limit: 320. The screen shows a notice for modules whose pre-cap match count exceeded 40. Existing list-based repositories still load their local metadata before this cap.

Filters are applied to the loaded result set. Categories only describe existing source fields; there are no unsupported material/task/availability filters.

## Relationships and FIELD MODE

Only existing stable-ID relationships are used. Explicit `PlannerTripLinksStore` relations are used for KNOWLEDGE article and SAFETY plan links. A unique existing PLANNER outing relation may connect an outing, event, weather observation, or community draft to a plan. GEAR kit/item relationships are derived only from saved plan kit IDs and saved kit item IDs, and are suppressed if more than one plan matches. Weather/draft place and outing IDs are resolved only when the target source record exists. Missing or ambiguous target records do not create a guessed result relationship. A real plan, outing, or place reference can provide the existing FIELD MODE action; standalone items without such a reference do not get a fabricated link.

Search does not create/repair associations. The ordinary module screens remain responsible for displaying missing/deleted records and their existing errors.

## Privacy, storage, errors, and known limitations

- Search remains local. No network search, coordinate network transfer, AI submission, media indexing, new persistent store, query history, schema/version change, SharedPreferences key/format change, stable-ID rewrite, or record mutation is introduced by the search coordinator.
- Stored MAP coordinates can participate in local matching, but coordinate pairs are sanitized from result text. SAFETY contact/participant properties are not passed to search metadata. Phone-like strings and coordinate pairs are redacted from result display/search fields. These are textual heuristics, not a formal guarantee against every possible private string format; the code has not been security-tested.
- Category/status/title/description rendering uses existing module labels and stored content; user-provided prose can still contain sensitive information other than recognized phone/coordinate patterns. The feature does not upload it.
- A repository read failure appears as that module's error; it is not silently converted into a successful empty source. Optional ancillary reads (such as favourites/links) may instead produce a warning and leave those optional fields unavailable. The UI shows visible module errors/warnings and offers retry.
- The result cap is not a query-level database limit. Existing `observeOutings().first()`/analytics event and other repository list APIs may load complete metadata collections. Search does not load photo bytes, but large metadata collections remain a performance limitation.
- Result opening and FIELD MODE callbacks invalidate cached reads. Search Back returns to the prior HOME/catalog entry; JOURNAL and MAP detail Back have explicit return-to-search callbacks. Other modules are overlays above the retained search state. FIELD MODE uses the existing shell return path. These routes were reviewed statically only and have not been exercised on-device.
- Existing KNOWLEDGE load behavior may perform its pre-existing bundled catalog synchronization. This increment adds no network search, but it does not replace or claim to remove unrelated existing module load behavior.

## Relevant files

- `app/src/main/java/ru/dikora/app/data/search/GlobalSearchCoordinator.kt` — source fan-out, local fields, stable result keys, cancellation, ranking/caps, sanitization, source error/warning mapping, and in-memory snapshot cache.
- `app/src/main/java/ru/dikora/app/ui/screens/GlobalSearchScreen.kt` — query field, debounce/retry, module/favourite/date/type filters, errors, accessible result actions, result cap notice.
- `app/src/main/java/ru/dikora/app/DikoraApp.kt` — HOME/catalog entry callbacks, stable-ID destination routing, cache invalidation, Back and FIELD MODE return wiring.
- `app/src/main/java/ru/dikora/app/ui/screens/Screens.kt` — HOME search entry and feature catalog search action.
- `app/src/main/java/ru/dikora/app/ui/screens/JournalScreen.kt` and `PlacesScreen.kt` — explicit initial-detail Back callbacks for returning to Search.
- `app/src/main/java/ru/dikora/app/ui/screens/KnowledgeScreen.kt` — optional suppression of initial article-view recording for search navigation.
- `app/src/main/java/ru/dikora/app/ui/screens/WeatherScreen.kt` and `CommunityScreen.kt` — existing initial stable-ID observation/draft destination handling used by Search.
- `docs/ROADMAP.md`, `docs/ARCHITECTURE.md` — Stage 19 source-status summary and architecture details.
- `recovery/stage-19-0-pre-edit/` — verified pre-edit copies/checksums for seven application source files and two docs. The manifest does **not** include pre-edit copies of `GlobalSearchCoordinator.kt` or `GlobalSearchScreen.kt`; those were not present in the recovery directory and no pre-edit copy can now be claimed for them. SHA-256 verification of the nine files that are present passed when run from the recovery directory.

## Source-only checks and repository state

- Inspected source navigation, Search UI state, coordinator source reads/result construction, model/store declarations, selected-result destination wiring, cache invalidation, and relevant documentation.
- Checked duplicate imports in nine relevant Kotlin files: none found.
- Grepped the app/module entry points for Search callbacks and initial destination parameters; the expected Search route references are present.
- Verified the pre-edit recovery manifest with `cd recovery/stage-19-0-pre-edit && sha256sum -c SHA256SUMS.txt`: all nine copies matched. A first invocation from the repository root used the manifest's relative paths from the wrong directory and failed; the correctly rooted verification passed.
- Read-only repository identity/status check: branch `arena/2eba2d1b-dikora`, HEAD `265aefe3bad5165764720b707031685969b83fc1`. Status showed `README.md` modified and `.github/`, `.gitignore`, `app/`, `build.gradle.kts`, `docs/`, `gradle.properties`, `recovery/`, and `settings.gradle.kts` as untracked. Those pre-existing files/directories were preserved; this report is inside the already-untracked `docs/` tree. No clean/restore operation was performed.
- No Gradle, KSP, compiler, tests, lint, CI/GitHub Actions, APK build, or device/runtime verification was run, as required. No `git add`, commit, push, checkout, switch, reset, clean, merge, or rebase was run.

**Acceptance status:** source implementation and documentation are recorded, but Stage 19.0 must remain marked runtime/build-unverified. In particular, actual compile/API compatibility, search behavior against populated stores, performance at scale, privacy edge cases, and all navigation/Back/FIELD MODE interactions remain unverified.