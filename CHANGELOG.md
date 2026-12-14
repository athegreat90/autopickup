# Changelog

All notable changes to this project are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/). Entries before 3.1.1 were reconstructed from the git history.

## [Unreleased]

### Fixed
- Item loss on partial pickup: `Inventory.add` returns `true` when only part of a stack fits, and the item entity
  was discarded anyway, destroying the remainder. The entity is now discarded only when nothing is left.

### Added
- `general.mode` (`MAGNET` default, `DIRECT`, `HYBRID`). DIRECT moves drops caused by a player (block breaking via
  `BlockDropsEvent`, mob kills via `LivingDropsEvent`) into the inventory before the item entities spawn, with no
  world scanning; what does not fit spawns normally. Drops with no player (dispensers, pistons, fire, farms) and
  player deaths are left alone. HYBRID runs both. MAGNET keeps the previous behaviour.

### Added (continued)
- `/autopickup [on|off|toggle|status]`: players can opt out; stored per UUID in the world data. New keys
  `general.enabled` (master switch) and `general.allow_player_toggle`.
- Removed the unused `examplemod` language file.
- `general.player_drop_protection_ticks`, `collect_experience_orbs`, `direct_block_experience`,
  `direct_mob_experience` and `whitelisted_items` (the blacklist wins over the whitelist). Experience goes through
  vanilla `ExperienceOrb.playerTouch`, so `PlayerXpEvent.PickupXp` and Mending behave as usual.
- GameTests that run on a real server with real inventories (`gradlew runGameTestServer`): item conservation on
  partial insertion (DIRECT and MAGNET), full inventory, creative skip, block break by a player vs without a breaker,
  HYBRID without double collection, and config cache refresh from the loaded spec.
- `general.require_line_of_sight` for MAGNET.
- DIRECT fires `ItemEntityPickupEvent.Pre/Post`, awards the picked-up statistic and plays the pickup sound.

### Fixed (continued)
- DIRECT skips creative players, whose inventory would delete the loot instead of spawning it.

### Changed
- **Behaviour change:** players are scanned every 5 ticks instead of every tick (`general.scan_interval_ticks`,
  1-100), staggered by entity id, and at most `general.max_items_per_scan` (default 64) items are handled per scan,
  rotating the start offset so unpickable items cannot starve the rest. Set the interval to 1 for the old cadence.
- Pickup runs on `PlayerTickEvent.Post` instead of `EntityTickEvent.Post`, which fired for every entity.
- Pickup now calls vanilla `ItemEntity.playerTouch`, so `ItemEntityPickupEvent` Pre/Post, item targets,
  statistics, advancements and the pickup animation behave as for a normal pickup. Spectators, dead players and
  fake players are skipped.

### Added (CI/CD)
- JaCoCo XML coverage report, SonarQube analysis and a mandatory Quality Gate before releasing (reused from the
  unmerged `feat/sonar-curseforge` branch, without its CurseForge parts).
- Releases now publish `autopickupmod-X.Y.Z.jar` and `autopickupmod-X.Y.Z.jar.sha512`, a build provenance
  attestation, and are staged as a draft, verified against the uploaded bytes and only then published.
- Dependabot for GitHub Actions and Gradle.

### Changed (CI/CD)
- `build.yml` runs on pull requests (and manually) instead of every push; documentation-only pull requests skip
  the build. `main` is built once, by the release workflow.
- The release workflow no longer rebuilds or retests anywhere else, and verifies the embedded mod version.

### Removed
- Modrinth publishing: `publish.yml`, the `mc-publish` action and the `publish` job of the release workflow.
  GitHub Releases is now the only distribution channel.

### Added
- This changelog, reconstructed from the git history and tags.
- `docs/BASELINE.md` with the build, test and CI measurements taken before the 4.0 work.

## [3.1.1] - 2026-10-18

### Changed
- Documented the mod entry point (#10).

## [3.1.0] - 2026-10-18

### Added
- Official support for Minecraft / NeoForge 26.3 (`26.3.0.83`); supported range is now 26.1.2 – 26.3.
- Release workflow that creates a GitHub Release on every push that touches `src/**`, `build.gradle` or
  `gradle.properties`, with automatic patch bumping (#2, #3, #6).
- Modrinth publishing of 26.3 and release automation documentation (#4).

### Changed
- Gradle wrapper upgraded to 9.8.1.
- Server config registration uses `Type.entries`.
- Gradle configuration cache disabled for IDE run configurations.
- CI builds the jar once and attaches it to the release; workflows hardened (#7).
- Releases no longer commit back to the protected default branch (#8, #9).

## [3.0.0-RC1] - 2026-10-01

### Changed
- **Breaking:** source migrated from Java to Kotlin through KotlinLangForge (`modLoader="klf"`). Server operators
  must now install KotlinLangForge next to this mod (#1).
- Mod metadata uses `iconFile` instead of the deprecated `logoFile`.
- Mod metadata declares the mod as server-side only.
- KotlinLangForge declared as a required dependency in the Modrinth publication.

## [2.0.0-rc1] - 2026-09-22

### Added
- Mod icon.
- Unit tests (JUnit 5 and Mockito).
- GitHub Action publishing releases to Modrinth, with project id, dedicated-server environment and game-version
  fixes.

### Changed
- Upgraded to Minecraft / NeoForge 26.2.
- Upgraded to NeoForge 26.1.2.109 and Java 25 in CI.

## [Pre-2.0.0] - 2026-04-07 – 2026-08-11

### Added
- Initial mod: automatic pickup of nearby item entities with a configurable range.
- Item blacklist helper.

### Changed
- Upgraded to Minecraft / NeoForge 26.1.2 and Java 25.

[Unreleased]: https://github.com/athegreat90/autopickup/compare/3.1.1...HEAD
[3.1.1]: https://github.com/athegreat90/autopickup/compare/3.1.0...3.1.1
[3.1.0]: https://github.com/athegreat90/autopickup/compare/3.0.0-RC1...3.1.0
[3.0.0-RC1]: https://github.com/athegreat90/autopickup/compare/2.0.0-rc1...3.0.0-RC1
[2.0.0-rc1]: https://github.com/athegreat90/autopickup/releases/tag/2.0.0-rc1
