# Changelog

All notable changes to this project are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/). Entries before 3.1.1 were reconstructed from the git history.

## [Unreleased]

### Changed
- Declared range widened to Minecraft 26.1.2–26.4 (`minecraft_version_range=[26.1.2,26.4]`). Tested on NeoForge 26.4.0.33-beta only (a beta
  build; no stable NeoForge 26.4 existed yet). Minecraft 26.4 needs KotlinLangForge 2.20.2 or newer; the build now uses 2.20.2 (Kotlin 2.5.0).
- Admin command: the permission check uses `Permissions.COMMANDS_GAMEMASTER` (`Commands.LEVEL_GAMEMASTERS` was removed in 26.4) and the player
  argument is created reflectively (`EntityArgument.player()` changed its return type in 26.4, so a direct call from a 26.3 build throws
  `NoSuchMethodError` there). Behaviour on 26.1.2–26.3 is unchanged.

### Added
- `release.yml` also runs hourly and releases only when `main` differs from the last published release in `src/**`, `build.gradle` or
  `gradle.properties` (a failed or interrupted release retries by itself; an idle hour releases nothing). Manual dispatch always releases.
- Unit tests for the admin command (real Brigadier parse with a mocked server, permission gating, unknown player) and for the config-type
  choice, raising coverage of the new code for the SonarQube quality gate (`new_coverage` was 73%, threshold 80%).
- README: how to diagnose a `403` from the tailnet login in the Sonar workflows (the Tailscale trust-credential settings it needs).
- Autonomous runtime testing policy (`docs/qa/AUTONOMOUS_RUNTIME_TESTING.md`), a Windows control script for the
  Minecraft client (`.qa/scripts/mcctl.py`) and a QA report schema. Development tooling only; nothing changes in the mod.

- Unit tests for the MAGNET guard paths and orb collection (non-server players, DIRECT mode, off-interval ticks, orb budget):
  `PickupEvents` is at 34 of 34 lines and 37 of 44 branches.
- Unit tests for the DIRECT guard paths (dead, spectator, fake and opted-out players, master switch, experience options, killer
  types, pickup sound): `DirectPickupEvents` branches 34 of 52 -> 48 of 52 covered.
- Unit tests for the `/autopickup` command (status, on, off, toggle, locked by the server, master switch off): the
  class had no unit coverage (0% -> 21 of 22 lines, 10 of 12 branches).

- JFR benchmark up to 1024 items (`.qa/scripts/bench_jfr.py`, results in `docs/PERFORMANCE.md`): the pickup scan costs below
  about 0.05 ms per tick even when scanning every tick; DIRECT does no scan work.
- `docs/PERFORMANCE.md`: first MSPT measurement of the pickup modes (16 items, noisy, no speed-up claimed) and the script
  that produced it (`.qa/scripts/bench.py`).

- Real-gameplay smoke tests of the 4.0.0 jar on Minecraft 26.1.2 (NeoForge 26.1.2.109) and 26.2 (NeoForge 26.2.0.95) with a
  client of each version; scenario `.qa/scenarios/AP-VERSION-SMOKE.md`, daemon `.qa/scripts/serverd.py`.
- `/autopickup admin player <player> on|off|status` (game master): set or read another online player's choice. Hidden from
  players without permission.
- Multiplayer QA with two real clients (`Dev`, `Dev2`) on one server: `.qa/scripts/mp_test.py` (console-driven, six checks) and the
  `clientConnect2` run configuration (own game directory `run2/`, user `Dev2`).
- Compatibility check scripts (`.qa/scripts/runserver.py`, `.qa/scripts/linkcheck.py`): boot a NeoForge dedicated server with the
  built jar and verify statically that every referenced Minecraft/NeoForge member exists in that version.

### Changed
- SonarQube no longer analyzes `.github/workflows` (98 yaml style smells such as the 80-column limit and `on:`); the
  workflows stay covered by `actionlint`.

### Fixed

- The Sonar gate in CI failed on its first real run: the consumer looked for `build/sonar-metadata.json` in the downloaded artifact, but
  `upload-artifact` roots a multi-path artifact at the paths' common ancestor (`build/`), so the file sits at the artifact root.- The GameTest for disabled block experience no longer depends on the developer's `run/config`: it pins
  `direct_block_experience = false` itself (it failed when the dev config had the option on).
- The server config is now registered with an explicit config type chosen by name instead of the first entry of the
  `ModConfig.Type` enum, which is not a contract. No behaviour change on 26.3.

## [4.0.0] - 2026-12-14

Major release: new configuration keys, three collection modes and commands. Existing 3.x configs keep working
(see *Upgrade notes*). GitHub Releases is now the only distribution channel.

### Upgrade notes
- Players are scanned every **5 ticks** instead of every tick (`general.scan_interval_ticks`). Set it to `1` for the
  old cadence.
- Items thrown by a player are left alone by MAGNET for 100 ticks (`general.player_drop_protection_ticks`, `0`
  disables).
- The default mode is `MAGNET`, which keeps the 3.x behaviour. New keys are added with defaults; nothing is renamed or
  removed, so no migration is needed and the 3.1.1 jar still starts with a 4.0 config.
- Download the jar from [GitHub Releases](https://github.com/athegreat90/autopickup/releases). KotlinLangForge is still
  required.

### Added
- `general.mode`: `MAGNET` (default), `DIRECT` and `HYBRID`. DIRECT moves drops caused by a player (blocks they break,
  mobs they kill, including through projectiles) into the inventory before the item entities spawn, with no world
  scanning. What does not fit spawns normally. Drops without a player (dispensers, pistons, fire, farms) and player
  deaths are left alone; creative players are skipped.
- `general.scan_interval_ticks`, `max_items_per_scan` (rotating start offset so unpickable items cannot starve the
  rest) and `require_line_of_sight`.
- `general.player_drop_protection_ticks`, `whitelisted_items` (the blacklist always wins), `enabled` and
  `allow_player_toggle`.
- Experience: `collect_experience_orbs` (MAGNET), `direct_block_experience` and `direct_mob_experience` (DIRECT), all
  off by default. They go through vanilla `ExperienceOrb.playerTouch`, so `PlayerXpEvent.PickupXp` and Mending work as
  usual.
- `/autopickup [on|off|toggle|status]`: players can opt out; stored per UUID in the world data; messages work for
  clients without the mod.
- DIRECT fires `ItemEntityPickupEvent.Pre/Post`, awards the picked-up statistic and plays the pickup sound.
- In-game tests (`gradlew runGameTestServer`) on a real server and inventories: item conservation on partial
  insertion (DIRECT and MAGNET), full inventory, creative skip, block break with and without a player, HYBRID without
  double collection, config refresh, Mending, XP orbs and the command. JaCoCo coverage report (83% of lines from unit
  tests alone).
- CI/CD: SonarQube analysis with a mandatory Quality Gate before releasing (design reused from the unmerged
  `feat/sonar-curseforge` branch, without CurseForge), SHA-512 checksums, a build provenance attestation, draft
  release verified against the uploaded bytes before publishing, Dependabot for Actions and Gradle.
- This changelog, reconstructed from the git history, and `docs/BASELINE.md` with the pre-4.0 measurements.

### Changed
- Pickup runs on `PlayerTickEvent.Post` instead of `EntityTickEvent.Post` (which fired for every entity) and calls
  vanilla `ItemEntity.playerTouch`, so pickup delay, item targets, `ItemEntityPickupEvent`, statistics and
  advancements behave as for a normal pickup. Spectators, dead players and fake players are skipped.
- `build.yml` runs on pull requests and manual dispatch instead of every push; documentation-only pull requests skip
  the build. `main` is built once, by the release workflow, which no longer rebuilds anywhere else and verifies the
  jar's embedded mod version.
- Documentation rewritten (README, CLAUDE.md, MEMORY.md); unused template code and the `examplemod` language file were
  removed.

### Fixed
- Item loss on partial pickup: `Inventory.add` returns `true` when only part of a stack fits, and the item entity was
  discarded anyway, destroying the remainder.

### Removed
- Modrinth publishing: `publish.yml`, the `mc-publish` action and the `publish` job of the release workflow.
- The unused `maven-publish` publication and template example dependencies from `build.gradle`.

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

[Unreleased]: https://github.com/athegreat90/autopickup/compare/4.0.0...HEAD
[4.0.0]: https://github.com/athegreat90/autopickup/compare/3.1.1...4.0.0
[3.1.1]: https://github.com/athegreat90/autopickup/compare/3.1.0...3.1.1
[3.1.0]: https://github.com/athegreat90/autopickup/compare/3.0.0-RC1...3.1.0
[3.0.0-RC1]: https://github.com/athegreat90/autopickup/compare/2.0.0-rc1...3.0.0-RC1
[2.0.0-rc1]: https://github.com/athegreat90/autopickup/releases/tag/2.0.0-rc1
