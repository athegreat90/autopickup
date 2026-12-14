# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow [Semantic Versioning](https://semver.org/).
Entries before 3.2.0 were reconstructed from the git history.

## [3.2.0] - 2026-12-14

### Added
- SonarQube analysis with a mandatory Quality Gate (`sonar-scan.yml`, `sonar-pull-request.yml`,
  `sonar-project.properties`); pull requests are analyzed after the build so their code never runs with credentials.
- JaCoCo coverage report (`jacocoTestReport`, XML) imported into SonarQube.
- CurseForge publishing (`scripts/release/curseforge_publish.py`): artifact identity check, duplicate detection,
  response validation and no automatic retry of an ambiguous upload.
- Tested release-version script (`scripts/release/next_version.py`) and tests for both release scripts.
- This changelog.

### Changed
- `release.yml` builds once, then requires the Quality Gate before creating the GitHub Release and uploading to
  CurseForge. `build.yml` no longer duplicates the build on `main`.

### Removed
- Modrinth publishing (`publish.yml`, the `Kir-Antipov/mc-publish` step and the `MODRINTH_TOKEN` usage).

## [3.1.1] - 2026-10-18

### Changed
- Release automation hardened: the jar is built once and attached to the GitHub Release, workflows use least
  privilege, and releases no longer commit back to the protected default branch (the version is passed to Gradle
  with `-Pmod_version`).
- The Modrinth duplicate guard tolerates a private project, and publishing can be run manually.

### Documentation
- Documented the mod entry points.

## [3.1.0] - 2026-10-18

### Added
- Official support for Minecraft 26.3 / NeoForge 26.3.0.83 (supported range 26.1.2 - 26.3).
- Automatic GitHub Release creation on every push to the default branch, with a manual trigger, and Modrinth
  publication for 26.3.

### Changed
- Gradle wrapper upgraded to 9.8.1; Gradle configuration cache disabled for IDE run configurations.
- Server config registration uses `Type.entries`.

## [3.0.0-RC1] - 2026-10-01

### Changed
- **Breaking:** the mod is written in Kotlin and loaded through KotlinLangForge, which must now be installed
  alongside it. KotlinLangForge is declared as a required dependency on Modrinth.
- Mod metadata declares the mod as server-side only and uses `iconFile` instead of the deprecated `logoFile`.

## [2.0.0-rc1] - 2026-09-22

### Added
- Unit tests (JUnit 5 + Mockito).
- GitHub Action publishing releases to Modrinth (server-only environment, project id).
- Mod icon.

### Changed
- Upgraded to Minecraft/NeoForge 26.1.2 on Java 25, then NeoForge 26.1.2.109 and Minecraft/NeoForge 26.2; CI uses
  JDK 25.

## [1.0.0-rc2] - 2026-07-06

### Added
- Item blacklist helper and its configuration.

## [1.0.0-rc1] - 2026-04-08

### Added
- Initial release: server-side automatic pickup of nearby dropped items with a configurable pickup range.

[3.2.0]: https://github.com/athegreat90/autopickup/compare/3.1.1...3.2.0
[3.1.1]: https://github.com/athegreat90/autopickup/compare/3.1.0...3.1.1
[3.1.0]: https://github.com/athegreat90/autopickup/compare/3.0.0-RC1...3.1.0
[3.0.0-RC1]: https://github.com/athegreat90/autopickup/compare/2.0.0-rc1...3.0.0-RC1
[2.0.0-rc1]: https://github.com/athegreat90/autopickup/releases/tag/2.0.0-rc1
