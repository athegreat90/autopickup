# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A NeoForge mod for Minecraft (`autopickupmod` / "Auto Pickup Mod") that puts items into a player's inventory
server-side. Three modes: MAGNET (scan nearby item entities), DIRECT (move drops caused by a player before they
spawn) and HYBRID (both), plus experience/Mending support, filters, drop protection and a `/autopickup` opt-out.
Targets Minecraft 26.1.2–26.4 / NeoForge 26.1.2.109–26.4.0.33-beta (built against 26.3), Java 25. Written in Kotlin, loaded
via the [KotlinLangForge](https://github.com/btwonion/KotlinLangForge) (KLF) language adapter (`modLoader="klf"`).
Distributed only through GitHub Releases.

## Working rules for this repo

- All changes go on a branch, never on `main`. No push, merge or release without the owner's explicit say-so.
- Every change updates `CHANGELOG.md` (under `[Unreleased]`) and records decisions in `MEMORY.md`.
- Verify Minecraft/NeoForge behaviour in the decompiled sources (`~/.gradle/caches/neoformruntime/intermediate_results/
  mergeWithSources_*.jar` for Minecraft, `modules-2/.../neoforge-<version>-sources.jar` for NeoForge) instead of
  assuming it. Example: `Inventory.add` returns true on partial insertion.

## Build & run commands

Use the Gradle wrapper (`gradlew.bat` on Windows, `./gradlew` in bash).

- `gradlew build` — compile, run unit tests, write the JaCoCo report, package the jar.
- `gradlew test` — JUnit 5 unit tests inside the NeoForge environment (FMLLoader + Bootstrap). Also writes
  `build/reports/jacoco/test/jacocoTestReport.xml`, which SonarQube imports. Takes 2–10 minutes.
- `gradlew runGameTestServer` — in-game tests (`AutoPickupGameTests.kt`) on a real server with real inventories.
  About 3.5 minutes. Not part of CI yet.
- `gradlew runServer` — dedicated server with the mod loaded (`--nogui`).
- `gradlew runData`, `gradlew clean`, `gradlew --refresh-dependencies` — as usual.

CI: `build.yml` (pull requests: build + tests + JaCoCo, skips docs-only changes), `sonar-pull-request.yml` and
`sonar-scan.yml` (SonarQube through the tailnet; needs `SONAR_TOKEN`, `TS_SONAR_*`, variable `SONAR_HOST_URL` in the
`sonar-trusted` environment), `release.yml` (build once, SHA-512, Sonar gate, attestation, draft → verify → publish),
`dependabot.yml`. Actions are pinned to commit SHAs. Lint workflows with actionlint.

## Testing

Unit tests are in `src/test/kotlin/de/alexandermora/autopickupmod/` (JUnit 5, Mockito inline mock maker; see
`src/test/resources/mockito-extensions`). Keep `-XX:+EnableDynamicAgentLoading` and `-Dnet.bytebuddy.experimental=true`
in the `test` task for Java 25. Real `ItemStack`s cannot be created in unit tests ("Components not bound yet"), so
they are mocks; anything that needs real inventories, events or entities belongs in `AutoPickupGameTests.kt`.

GameTest gotchas: the helper's mock player is CREATIVE (call `setGameMode(SURVIVAL)`), it must be moved into the test
area, the default config blacklists dirt (use sand), and `RegisterEvent`/`RegisterGameTestsEvent` fire more than once
(registration is guarded). The test source set is part of the mod only for run configurations, never in the jar.

## Runtime testing (mandatory for gameplay features)

Gameplay behaviour is validated on a real client and dedicated server by an independent AI agent, following
[docs/qa/AUTONOMOUS_RUNTIME_TESTING.md](docs/qa/AUTONOMOUS_RUNTIME_TESTING.md). Do not ask the owner to type commands or
take screenshots. Control script: `.qa/scripts/mcctl.py` (set `MSYS_NO_PATHCONV=1` in Git Bash). Runtime output under
`.qa/` is not versioned.

## Architecture

Everything lives under `src/main/kotlin/de/alexandermora/autopickupmod/`. Singletons are Kotlin `object`s registered
on the event bus directly (e.g. `NeoForge.EVENT_BUS.register(PickupEvents)`).

- `ServerAutoPickupMod` — `@Mod` entry point: creates `config/autopickup/`, registers the server config spec as
  `autopickup/autopickup-server.toml`, registers `ConfigEvents` on the mod bus.
- `ServerAutoPickupDedicatedServer` — second `@Mod`, `Dist.DEDICATED_SERVER` only: registers `PickupEvents`,
  `DirectPickupEvents`, `AutoPickupCommand` and the server start/stop hooks for `PlayerPreferences`.
- `ModConfig` — the `ModConfigSpec` plus `@Volatile` cached copies of every value (read on the hot path). Values are
  copied into the cache by `ConfigEvents` on load/reload, never read from the spec per tick.
- `BlacklistHelper` — resolves blacklist/whitelist ids to `Item`s; `isAllowed` (blacklist wins, empty whitelist allows
  all).
- `PickupMode` — MAGNET / DIRECT / HYBRID with `magnet` and `direct` flags.
- `PickupService` — rules shared by both strategies: `isEligible` (enabled, alive, not spectator, not `FakePlayer`,
  player preference), `isCollectable`, `insert` (DIRECT insertion with pickup Pre/Post events and stats), `absorb` /
  `awardExperience` (vanilla `ExperienceOrb.playerTouch`, so Mending applies).
- `PickupEvents` — MAGNET: `PlayerTickEvent.Post`, staggered by entity id every `scan_interval_ticks`, at most
  `max_items_per_scan` items starting at a rotating offset, then calls vanilla `ItemEntity.playerTouch`.
- `DirectPickupEvents` — DIRECT: `BlockDropsEvent`, `LivingDropsEvent`, `LivingExperienceDropEvent` at LOWEST priority;
  only drops with an identifiable `ServerPlayer`; creative players skipped; remainder stays in the drop list.
- `PlayerPreferences` — `SavedData` with the UUIDs that opted out; loaded into a volatile `current` on server start.
- `AutoPickupCommand` — Brigadier `/autopickup [on|off|toggle|status]`; messages use `translatableWithFallback`.

Invariant to preserve: never trust `Inventory.add`'s boolean; only the remaining count of the stack. Item
conservation (inserted + remaining = original) is covered by the GameTests.

`src/main/templates/META-INF/neoforge.mods.toml` is expanded by `generateModMetadata` from `gradle.properties`.

## Config

Project-wide values live in `gradle.properties`. The mod id (`autopickupmod`) must match `@Mod(MODID)`. All keys are
under `general.` in `config/autopickup/autopickup-server.toml` (see README for the list). Config values must stay
cached in plain volatile fields at load/reload time.
