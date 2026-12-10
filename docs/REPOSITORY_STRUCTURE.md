# Repository structure

Current development: roadmap/007-ux-stability.

| Path | Purpose |
|---|---|
| app/src/main | Production Kotlin, native code and Android resources |
| app/src/test | JVM regression tests |
| app/src/androidTest | Device tests |
| gradle | Build configuration and validation guards |
| .github/workflows | Primary CI and controlled packaging |
| scripts | Development automation |
| docs | Architecture, development history and release evidence |

## Cleanup inventory
At commit 8a9f48d: 501 tracked files, including 271 under app and 195 under docs. SOURCE_FILES_MANIFEST.csv and SOURCE_FILES_MANIFEST.txt describe a historical December 5 transfer, not the current source tree. GitLab CI and Codemagic target the old arena/2eba2d1b-dikora branch. CircleCI is an alternative build configuration; external usage has not been verified.

## Cleanup policy
Keep production code, resources, migrations, tests, licenses and release evidence. Before deleting or moving files, verify references, build inputs and external CI usage. Preserve historical evidence in Git history or an explicitly labelled archive. Do not delete backup implementation merely because its name contains backup. GitHub Actions is the primary validation path for cycle 007. No external CI service is disabled by this document.

## Completed cleanup — cycle 007
The two historical source transfer manifests were moved from the repository root to `docs/archive/stage-074/`. Both archived blobs were verified against the originals before removal. External references to the former paths have not been verified.


## Cycle 007 — CI ownership

- `.github/workflows/ai-validation.yml`: primary unit-test and lint gate; no APK packaging.
- `.github/workflows/device-test-apk.yml`: separate device-testing APK, tests and lint before packaging, signature and SHA-256 verification.
- `.gitlab-ci.yml` and `codemagic.yaml`: legacy branch-specific configurations targeting `arena/2eba2d1b-dikora`; archive candidates pending external integration verification.
- `.circleci/config.yml`: alternative build pipeline; retain until external usage and wrapper requirements are verified.

Do not remove external CI configurations solely because GitHub Actions succeeds. Verify integration ownership and references first. No external CI service was disabled during this audit.
