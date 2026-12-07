# DIKORA 6.0 — release readiness checklist

**Current assessment:** not Release Candidate; not built, signed, tested, or submitted. This is a preparation checklist, not a store compliance declaration.

## 1. Build identity and toolchain (observed)

- `applicationId`: `ru.dikora.app`.
- Gradle `versionCode=2`, `versionName=1.1.0`.
- `minSdk=26`, `compileSdk=35`, `targetSdk=35`, Java/Kotlin target 17.
- Root plugins: Android Gradle Plugin 8.7.3; Kotlin/Compose 2.0.21; KSP 2.0.21-1.0.28. Compose BOM 2024.12.01; Room 2.6.1.
- Current branch remains `arena/2eba2d1b-dikora`; reviewed HEAD `265aefe3bad5165764720b707031685969b83fc1`.
- `compileSdk`, plugin compatibility, dependency graph resolution, reproducible build and installability have not been tested in this cycle.

## 2. Permission / privacy inventory

Current source manifest declares COARSE_LOCATION, FINE_LOCATION, POST_NOTIFICATIONS and RECEIVE_BOOT_COMPLETED. No `INTERNET` permission is present in the source manifest. It sets `allowBackup=false`, points to backup/data-extraction XML, includes a launcher icon and registers two non-exported safety receivers; launcher Activity is exported with MAIN/LAUNCHER intent.

Before release:

- Inspect the merged manifest after dependency resolution (not just source manifest), including indirect SDK permissions/services/receivers.
- Document each permission's visible user action, runtime request, denial state, data retention and purpose.
- Prove no accidental network client/coordinates upload/analytics/advertising; static source grep alone is not sufficient.
- Review photo EXIF behavior, exact GPS reveal/share, SAF provider behavior and backup/export privacy disclosure.
- Conduct a professional privacy/legal review for Russia and the intended markets; this checklist is not a 152-ФЗ conclusion.

## 3. Branding and accessibility

The app has a vector `ic_dikora` drawable and styles; no adaptive launcher icon asset was found in the inspected source inventory. App label is DIKORA. `DikoraTheme` supplies forest/nature green + warm ivory light colors, dark colors, shape tokens and system SansSerif typography. Manrope/Inter are not bundled in the inspected dependencies; the design uses system sans-serif fallbacks.

Before release:

- Confirm launcher/adaptive icon foreground/background and monochrome asset against current Android launchers.
- Run contrast, font scaling, screen-reader semantics, touch target, keyboard, landscape/small-screen and dark-theme accessibility review.
- Ensure dialogs, destructive confirmations, loading/empty/error states are consistent across modules and can be used outdoors.
- Check translated/legal strings and remove misleading “ready”, “AI”, “offline”, “route”, or “published” promises where infrastructure is absent.

## 4. Feature / infrastructure gates

- **MAP:** no bundled/licensed map; actual render, coverage, device memory, attribution and air-gap proof absent.
- **WEATHER:** default provider unconfigured; any future source needs attribution/terms/staleness behavior. No commercial API/key is allowed by current scope.
- **COMMUNITY:** local studio only; no account, backend, moderation or publication service. Do not call it an operating social network.
- **INTELLIGENCE:** deterministic local engine, not generative AI; no photo recognition.
- **BACKUP:** no full archive importer/restore/merge/rollback. Individual SAF record export does not protect all device data. `allowBackup=false` makes an explicit user-facing limitation essential.
- **ROUTES:** no route model/editor/geometry/routing engine; direct distance is not navigation.
- **Payments/Freemium:** no Billing or paywall; keep current features unblocked.

## 5. Third-party libraries and legal files

Before release create a resolved dependency/SBOM inventory (direct and transitive), verify exact artifact coordinates/checksums/repositories and review each license/NOTICE. Mapsforge Android 0.25.0 and AndroidSVG 1.4 were added in the prior stage, but no local dependency resolution or release notice check has occurred. Do not infer map-data rights from renderer software license. No bundled content may be redistributed until its exact source, hash, license, attribution and permission are cleared.

Review app title/description, content rating, target audience, privacy policy, data safety declarations, SDK disclosures, permission declarations and offline/backup claims against the exact released binary. This work is not completed and no store upload is authorized.

## 6. Signing and release pipeline

No release signing configuration or verified key-management procedure was established in this review. Do not add/commit private keystores, passwords or secrets. A later authorized release setup must use secure external secret storage and documented key backup/rotation/access control; local debug signing is not release evidence.

No CI/GitHub Actions were run. Existing workflows in the workspace should be reviewed for permissions, artifact retention, secrets, dependency caching and whether they trigger forbidden release operations before enabling them. No workflow has been changed by this cycle.

## 7. Release acceptance gates

- [ ] Baseline debug/release build resolves on approved CI/toolchain.
- [ ] Unit/repository/Room migration tests pass; no destructive fallback.
- [ ] UI and cross-module navigation tests pass; stable-ID deleted/ambiguous states are tested.
- [ ] Backup/export/import/rollback and process-death fault injection tested before any restore claim.
- [ ] API 26 minimum plus current Android/OEM matrix smoke-tested; lifecycle/notifications verified.
- [ ] Real-device offline map tested with rights-cleared map package and accurate attribution.
- [ ] Weather provider status/stale cache and user observations verified independently.
- [ ] Accessibility/privacy/permissions/data deletion/export reviewed.
- [ ] Third-party licenses, content rights, policy/disclosure and store materials reviewed.
- [ ] Release key and reproducible artifact process approved.
- [ ] Final product status and known limitations shown to users.
- [ ] User has explicitly authorized release build/sign/upload; this task forbids these actions.

No checkbox is represented as passed merely because a class, UI screen, workflow or checklist exists.
