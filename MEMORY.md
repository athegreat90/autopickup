# Decisions behind this project

Record of why things are the way they are (versions, release automation, language, and the 4.0 redesign), for future
contributors. Current behaviour is documented in README.md and CLAUDE.md; the changelog lists what changed.

## Version 26.3 support

- Added official support for Minecraft 26.3 / NeoForge 26.3.0.83 on 2026-10-18.
- Updated version constraints in `gradle.properties`:
  - `minecraft_version`: 26.2 → 26.3
  - `minecraft_version_range`: [26.1.2,26.2] → [26.1.2,26.3]
  - `neo_version`: 26.2.0.88 → 26.3.0.83
- Java 25 remains the target (unchanged; 26.3 ships with Java 25 like earlier 26.x versions).
- KotlinLangForge 2.14.1 (language provider 3.1) already covers MC 1.21.9-26.x, so no dependency update needed.
- Parchment mappings (2024.11.17) remain compatible with 26.3.
- ModDevGradle plugin (2.0.147) remains compatible.
- No code changes were required; compatibility verified through `./gradlew build` and `./gradlew runServer`.

## Release automation (current, since 4.0)

- Authoritative description: README "Distribution" and CLAUDE.md "Build & run commands". Summary: `release.yml` runs on
  push to `main` when `src/**`, `build.gradle` or `gradle.properties` change, and on manual dispatch (optionally as a
  pre-release). Nothing is committed back (`main` is protected); the version is computed in the workflow and passed
  as `-Pmod_version`. An unreleased `mod_version` is released as is, otherwise the patch after the highest
  `MAJOR.MINOR.*` tag/release (drafts included) is used.
- GitHub Releases is the only distribution channel. Modrinth publishing was removed in 4.0 (it was the single place that
  published there); no CurseForge or Maven publishing.
- Keep `minecraft_version_range` in `gradle.properties` aligned with the versions stated in `release.yml`'s release notes
  and in the README.
- Delivery used short-lived branches merged through PRs.

## Branch history

- The repo once had `main`, `26.1`, `26.2` and later `26`; all development is now on `main` (the default branch), with
  short-lived feature branches. The unmerged remote branch `feat/sonar-curseforge` is the origin of the Sonar/JaCoCo
  design reused in 4.0; its CurseForge parts and Python release scripts were deliberately not adopted.

## Kotlin migration

- The mod's source (`src/main/java` → `src/main/kotlin`, `src/test/java` → `src/test/kotlin`) was migrated
  from Java to Kotlin, using [KotlinLangForge](https://github.com/btwonion/KotlinLangForge) (KLF) as the
  NeoForge Kotlin language adapter (`modLoader="klf"` / `loaderVersion="[1,)"` in `neoforge.mods.toml`,
  dependency `dev.nyon:KotlinLangForge:2.14.1-k2.4.20-3.1+neoforge` from `https://repo.nyon.dev/releases`).
- This was a language migration only — not a response to a bug or limitation in the prior Java code.
- `build.gradle` / `settings.gradle` were deliberately **kept as Groovy**, not converted to Kotlin DSL
  (`.kts`) — only the mod's own source was migrated, to minimize build-tooling risk.
- What were static-only Java classes (`ModConfig`, `ConfigEvents`, `BlacklistHelper`, `PickupEvents`)
  became Kotlin `object`s; NeoForge event-bus registration switched from `modBus.register(X.class)` to
  `modBus.register(X)` (the singleton instance) — no `@JvmStatic` needed on `@SubscribeEvent` methods.
  Former package-private methods became Kotlin `internal`, relying on Kotlin's default main/test "friend"
  association so tests can still call them directly.
- Tests kept plain JUnit 5 + Mockito (`org.mockito.Mockito.mock(...)` / `` `when`(...) `` called from
  Kotlin) — no new test dependency (e.g. `mockito-kotlin`) was introduced.
- The `feat/Kotlin-Migration` → `26` PR was merged with a regular merge commit (not squashed), to preserve
  the migration's commit history on `26`.
- `mod_version` was bumped from `2.0.0-rc1` to `3.0.0-RC1` as part of this change — treated as a major,
  breaking release because server operators now need the KLF mod installed alongside this one for the jar
  to load at all.
- Error handling in the migrated Kotlin sources prefers `runCatching` over `try`/`catch`, and skips a
  single invalid/missing item (logging a warning) rather than aborting the whole operation — see
  `BlacklistHelper.rebuildCacheFromList` (skips unknown/invalid blacklist ids) and
  `ServerAutoPickupMod`'s config-folder creation (logs and continues into config registration on failure
  instead of crashing mod startup).
- KLF is only `implementation`, not `jarJar`-embedded, so players must install it separately or the mod won't load
  (the README and the release notes say so).

- The repo moved from three branches (`main`, `26.1`, `26.2`) to two: `main` and `26`. `26` was created
  from `26.2` (a strict superset of `26.1`), replacing the per-minor-version branch naming so the branch
  doesn't need to be re-cut every time the targeted NeoForge minor version bumps.
- `26` became the new GitHub default branch, replacing `26.1`.
- `main` was deliberately **left untouched** (not fast-forwarded to match `26`) — it continues to exist as
  a branch name only, not as a mirror of current development.
- `26.1`, `26.2`, and the `feat/Kotlin-Migration` branch used for this change were deleted (locally and on
  `origin`) once merged.

## 4.0 work (branch `feat/autopickup-performance-hybrid`)

Decisions are appended here as they were made, in order. Where an entry is later superseded it says so (for example
the per-slice approach to inserting items); the sections above were brought up to date at the end of the 4.0 work.

- 2026-12-14, Phase 0: all work lives on `feat/autopickup-performance-hybrid`, never on `main`; local commits only.
- `CHANGELOG.md` was reconstructed from the 32 commits and 4 tags (`2.0.0-rc1`, `3.0.0-RC1`, `3.1.0`, `3.1.1`) and
  is updated under `[Unreleased]` with every phase. Baseline numbers are in `docs/BASELINE.md`.
- Hypothesis to verify in Phase 2: `PickupEvents` discards the item entity when `Inventory.add` returns `true`,
  but vanilla returns `true` on partial insertion too, which would destroy the remainder.
- Phase 1: Modrinth publishing removed (`publish.yml`, `mc-publish`, `publish` job in `release.yml`). GitHub Releases
  is the only distribution channel; no CurseForge/Maven. `repo.nyon.dev` stays: it resolves KotlinLangForge for
  compilation, unrelated to publishing. Remote cleanup left to the owner: secret `MODRINTH_TOKEN`, Modrinth project
  `kwPeYwav`. Installation docs now point to GitHub Releases and list KotlinLangForge as required.
- Phase 2 (slice 1): hypothesis F1 confirmed in the decompiled 26.3 `Inventory.add`: it returns `itemStack.count < lastSize`
  (true on partial insert) and mutates the stack to the remainder. `PickupEvents` now trusts only `toInsert.isEmpty`.
  RED test `partial insert reported as true keeps the remainder in the world` failed first, then passed. The older
  mock test "partial pickup" stubs `add` as `false`, which does not match real behaviour; kept, but the new test is
  the authoritative one. Still open in Phase 2: eligibility policy, pickup events, real-inventory GameTest.
- Phase 2 (slice 2), supersedes the slice-1 approach: instead of patching our own `Inventory.add` handling, the loop
  calls vanilla `ItemEntity.playerTouch(player)` (decompiled 26.3: fires `fireItemPickupPre/Post`, checks pickup delay
  and `target`, inserts, `player.take`, stats, `onItemPickup`, discards only when empty). Less code, and the
  conservation invariant is vanilla's. Eligibility: alive, not spectator, not NeoForge `FakePlayer`. Creative players
  stay eligible (vanilla picks up for them too); making that configurable is Phase 7. Tests are still mock-based:
  a real-inventory GameTest for the invariant `original = inserted + remaining` is still missing (Phase 9).
- Phase 3 (slice 1): `PlayerTickEvent.Post` replaces `EntityTickEvent.Post`. New keys `general.scan_interval_ticks`
  (default 5) and `general.max_items_per_scan` (default 64). Decision: no special migration that keeps interval 1
  for existing installs; the new key simply defaults to 5 and the changelog documents the cadence change (users can
  set 1). Config values stay plain `@Volatile` fields (not one immutable snapshot object) to match the existing
  pattern; torn reads between fields are harmless here. Stagger = `(tickCount + entityId) % interval`; budget start
  offset rotates with the scan number. NOT measured yet: no spark/JFR numbers, so no CPU claim is made; only the
  query count drops ~80% by construction (1 -> 5 ticks). Full `gradlew test` took 6-11 min on this machine.
- Phase 4 (slice 1): confirmed in the 26.3.0.83 NeoForge sources: `BlockDropsEvent` (`getBreaker`, mutable
  `getDrops`, cancellable), `LivingDropsEvent` (`getSource`, `getDrops`), `LivingExperienceDropEvent`. DIRECT lives in
  `DirectPickupEvents` at LOWEST priority so other mods change/cancel drops first. It cannot reuse vanilla
  `playerTouch` because unspawned drops still carry a pickup delay, so it inserts with `Inventory.add` on a copy and
  trusts only the remainder (conservation tested: moved + remaining = original). Known gaps vs vanilla pickup: no
  `ItemEntityPickupEvent`, no pickup stat/sound for DIRECT. Attribution: `breaker as ServerPlayer` for blocks,
  `source.entity` (the owner for projectiles) for mobs; player deaths skipped (grave mods). Mode is a plain enum in
  `general.mode`; default MAGNET keeps existing installs unchanged. Test note: real `ItemStack`s cannot be built in
  unit tests ("Components not bound yet"), so stacks are mock-backed; a GameTest is still needed for real behaviour.
  XP/Mending for DIRECT is Phase 6, not done.
- Phase 4 (slice 2, closing the gaps found in review): verified in `CommonHooks.handleBlockDrops` that the event is
  posted once, a cancelled event spawns nothing, and the (possibly reduced) `getDrops()` list is what gets spawned, so
  removing inserted drops cannot duplicate loot. Added `PickupService` (shared eligibility/collectable rules; DIRECT
  insertion with `fireItemPickupPre/Post` + `Stats.ITEM_PICKED_UP` + one pickup sound per batch). Creative players are
  skipped in DIRECT: `Inventory.add` zeroes the stack when `hasInfiniteMaterials()` (confirmed in source), which would
  delete mob loot. Added `general.require_line_of_sight` (`LivingEntity.hasLineOfSight(Entity)`). README documents the
  keys, modes and limits. Deliberately NOT done here: whitelist/per-player settings (Phase 7-8), XP orbs and DIRECT
  XP (Phase 6), ownership/thrower protection (Phase 5), real-server GameTest and farm/vein-miner verification (Phase
  9). `RegisterGameTestsEvent` exists in 26.3 but needs a structure template and TestData wiring: a separate task.
  The "no `take` animation for DIRECT" gap stays: the drop entity is not in the world, so a take packet would
  reference an unknown entity id.
- Phase 4 (slice 3, real-server verification): `runGameTestServer` works in 26.3. GameTests live in
  `src/test/kotlin/.../AutoPickupGameTests.kt` (test source set is bound to the mod in the run configs, not shipped).
  Wiring that worked: `@EventBusSubscriber` object; test functions via `RegisterEvent` for `Registries.TEST_FUNCTION`
  (guarded with `containsKey`, the registry is filled twice); `RegisterGameTestsEvent` guarded with a once-flag
  (fires twice into the same registries); structure `minecraft:empty`. Lessons: the helper's mock player defaults to
  CREATIVE (so tests must `setGameMode(SURVIVAL)`, otherwise DIRECT skips and weak assertions pass vacuously); place
  it in the test area for MAGNET range; the default config blacklists dirt, so use sand for block tests. Verified on a
  real server: conservation (64 in inventory + 6 left for a 60+10 stone case) for DIRECT and MAGNET, full inventory
  leaves the drop, creative skipped, a player-broken block goes to the inventory through the real event bus, a block
  broken without a breaker still spawns its item. Still unverified: vein-miner/hammer mods (third-party), real
  farms, HYBRID double-collection in-game.
- Phase 4 (slice 4): GameTests also cover HYBRID (break + two magnet ticks leaves exactly one item, no entity) and
  `ConfigEvents.refreshCaches` against the real loaded spec. 9/9 pass on `runGameTestServer`.
- Phases 5-7 core, pulled forward at the user's request (slice 5): thrower protection = `ItemEntity.owner is Player`
  and `age < general.player_drop_protection_ticks` (default 100; covers death drops, which carry a thrower; dispenser
  or dropper items have no owner and cannot be told apart, documented). Whitelist/blacklist: empty whitelist allows
  all, blacklist wins (`BlacklistHelper.isAllowed`). XP: vanilla `ExperienceOrb.playerTouch` is the only path that
  applies Mending (`repairPlayerItems` is private), so DIRECT XP wraps the amount in a transient, never-spawned
  orb and calls `absorb` (resets the 2-tick `takeXpDelay` for bulk collection, restores it after). Options default
  to false, as in the proposed config. Verified in-game: 10 xp on a 500-damage Mending pickaxe repairs exactly 20 and
  leaves 0 xp; without the option the event xp stays 10; MAGNET orbs are absorbed (12/12 GameTests pass). No separate
  `mending_support` option: Mending is vanilla behaviour of the orb path, not something to toggle.
  Still open: per-player preferences + commands (Phases 7-8), config migration, mob XP in-game test, third-party
  vein-miner mods, take-animation for DIRECT (no entity in the world, deliberately skipped).
- Phase 7-8 core (slice 6): per-player preference = set of opted-out UUIDs in a `SavedData`
  (`PlayerPreferences`, `SavedDataType(id, Supplier, Codec)`), loaded on `ServerStartedEvent` into a volatile
  `current` so the tick path never touches `DimensionDataStorage`. Only opt-outs are stored. Resolution order
  implemented: `general.enabled` (server) -> `allow_player_toggle` (if false everyone follows the server) -> player
  choice. Commands: `/autopickup [on|off|toggle|status]` for everyone; messages use
  `Component.translatableWithFallback` because clients without the mod cannot resolve keys (so no lang entries for
  them). DELIBERATELY not built: admin subcommands and per-player admin overrides, `/autopickup mode|range|xp`
  (they need per-player value storage and a permission model; the TOML hot reload already covers server-wide
  changes). Config migration is also not needed: keys are only added with defaults, and none was renamed.
  Verified on a real server: `/autopickup off` and `toggle` through the dispatcher change eligibility (13/13
  GameTests); codec round trip and dirty-flag covered by unit tests. Restart persistence relies on vanilla
  `SavedData` saving and was not exercised across a real restart.
- Phase 11-12/15-17 (slice 7): JaCoCo + Sonar reuse the design already on the unmerged remote branch
  `feat/sonar-curseforge` (reusable `sonar-scan.yml`, `sonar-pull-request.yml` via `workflow_run`, `sonar-inputs`
  artifact), minus CurseForge/Python. Findings: SonarQube lives at `SONAR_HOST_URL` (tailnet address) and a direct
  request from this machine timed out, so the quality gate was NOT run and cannot be claimed. Repo has the variable
  `SONAR_HOST_URL`; `gh secret list` shows only `MODRINTH_TOKEN`, so `SONAR_TOKEN` and `TS_SONAR_*` may be missing
  (they may live in the `sonar-trusted` environment, not checked: environment secrets need admin). Remote leftovers to
  clean manually: secret `MODRINTH_TOKEN`, environment `curseforge`, Modrinth project `kwPeYwav`. Locally measured
  JaCoCo (unit tests only): lines 220/264 = 83%, branches 113/176 = 64%, instructions 73%; GameTests are not part of
  the report. Release flow: version -> build once (-Pmod_version) -> exact-name jar, extra-file check, embedded
  `version=` check, `sha512sum --check` -> sonar gate -> attest (`actions/attest-build-provenance` v4.2.2, SHA-pinned)
  -> draft release -> download uploaded assets through the API and `sha512sum --check` + `cmp` -> publish; the draft is
  deleted on failure, so a partial release never appears. Docs-only PRs: the `Build` job still reports success but skips
  the build, and `sonar-pull-request` skips when `sonar-inputs` is absent (avoids the classic required-check-never-
  reported trap of `paths-ignore`). Evaluated and NOT adopted: dependency-review action (the dependency graph does not
  parse Gradle manifests without a submission step, so it would be noise), Gradle dependency verification (NeoForge
  and Minecraft artifacts are generated per build, metadata would be huge and brittle) and a CycloneDX SBOM (extra
  plugin, no consumer yet). Lint: actionlint is clean; the workflows have NOT been run on GitHub (no push authorized).
- Phase 13 (final slice): version 4.0.0 chosen as a major because of the new config schema, modes, commands and the
  scan-cadence change, even though old configs keep working (SemVer: behaviour change for operators, new public
  surface). CHANGELOG now has a dated 4.0.0 entry; the date is the planned release day and the tag only exists once
  the release workflow runs on `main`. Removed template leftovers (`maven-publish`/`publishing{}`, example
  dependencies, `localRuntime`, unused parchment properties, `examplemod` lang). Licensing untouched
  (`mod_license=All Rights Reserved`). Performance section in the README states that nothing was measured. Final
  state of what is NOT verified: Sonar gate (server unreachable), the workflows on GitHub (never pushed), MC 26.1.2
  and 26.2 runtime, third-party mods, benchmarks, restart persistence of `PlayerPreferences`.
- Autonomous runtime testing (policy in docs/qa/AUTONOMOUS_RUNTIME_TESTING.md): gameplay validation is delegated to an
  independent agent (Codex 0.177.4, logged in, `codex exec -s workspace-write --json -o`). No MCP controller for
  Minecraft 26.3 was verified (a search for "MCTest" found nothing; the MCP mods found target 1.21.1), so the control
  layer is `.qa/scripts/mcctl.py`: ctypes + `mss`, DPI-aware, targets the one window titled `Minecraft*`. Lessons: not
  DPI-aware gives a cropped capture; Git Bash rewrites a leading `/` in arguments (use `MSYS_NO_PATHCONV=1`); the game
  pauses when it loses focus, so every command refocuses the window first. The manual run showed that vanilla pickup
  (walking into an item) looks like the mod; QA tasks must keep the player at least 2 blocks from drops.
- Runtime QA results (artifact SHA-512 ab94dc90..., Minecraft 26.3, mod 4.0.0, DIRECT mode, disposable world). The first
  Codex run came back BLOCKED: its sandbox cannot see desktop windows, and approvals are rejected in `codex exec`. Fix
  without loosening the sandbox: `.qa/scripts/mcbroker.py` runs outside it and executes only allow-listed requests from
  `.qa/queue/` (chat roots gamemode/autopickup/clear/setblock/summon/tp/data/xp/give-for-setup, `/kill @e[type=item]`,
  keys, clicks, bounded look, screenshots under `.qa/evidence/screenshots/`); the agent uses `mcreq.py`. Stop old brokers
  with PowerShell (`pkill` does not exist here) or two brokers race on the queue. PASS, validated by me against the
  screenshots: AP-WHITELIST-DIRECT (sand collected; gravel, wool and mutton left alone; the earlier manual "gravel in
  hotbar" was vanilla walk-over pickup, the agent stayed ~3 blocks away) and AP-INVENTORY-DIRECT (full inventory: the
  drop stays, nothing lost; one free slot: exactly one sand fits and the second stays, 2304 + 1 = 2303 + 2; merge into an
  existing stack: 11 in one stack).
- SonarQube (https://sonarqube.alexandermora.de, v26.11, token valid, scanned with `npx @sonar/scan`, config from
  sonar-project.properties): quality gate PASSED. 0 bugs, 0 vulnerabilities, 0 hotspots, 0 duplication, ratings A, 965
  ncloc, coverage 75.7% (lines 83.3%, branches 64.2%, unit tests only). 98 open code smells, 0 in Kotlin, all
  `yaml:*` style rules on the workflow files (69 line length, 18 comment spacing, 4 document-start, 4 `on:` truthy,
  2 empty-values, 1 newline). Not suppressed or excluded; deciding between excluding `.github/workflows` from
  `sonar.sources` (actionlint already covers them) and reformatting is left to the owner.
- F4 fixed: the config type was `Type.entries.firstOrNull()` (enum position). FML 12 renamed the enum to LOCAL, CLIENT,
  SYNCED, STARTUP (it was COMMON, CLIENT, SERVER, STARTUP). The first entry happens to be LOCAL, so runtime behaviour is
  unchanged; it is now selected by name (`ServerAutoPickupMod.configType()`, LOCAL or COMMON). SYNCED is wrong here: it
  would push the config to clients that do not have this server-side mod. Pinned by a unit test.
- Coverage work: full-suite JaCoCo before this step was lines 221/265 (83%), branches 114/180 (63%). `AutoPickupCommand` was
  0%; now covered with a mocked `CommandSourceStack` and a real Brigadier dispatcher (assertions on the translation key and
  English fallback, not on rendered text, because language files are not loaded in unit tests). Remaining branch gaps:
  `DirectPickupEvents` (18/52), `PickupEvents` (14/44), `PickupService` (6/18) and `BlacklistHelper` (5/26); real
  inventories, events and entities stay in the GameTests.
- AP-ENCHANT-DIRECT: PASS, validated against the screenshots (DIRECT, disposable world). Fortune III diamond ore: 3 rounds,
  every drop in the inventory (4, 8, 12 cumulative), no item entity, XP level rising; Silk Touch: 1 diamond_ore, 0 diamonds,
  no entity; Looting III on two NoAI sheep: mutton and wool in the inventory (7 and 2), no entity. Open observation: all three
  Fortune rounds gave exactly 4 diamonds (about 1/64 if uniform 1-4). It could be chance; more rounds would settle it. The
  mod does not touch drop counts (it only moves the list), so this is vanilla loot behaviour, not a pickup defect.
  The broker now allows /give only for sand, cobblestone and three exact enchanted QA tools.
- AP-LIFECYCLE-DIRECT: PASS after a rerun, validated against the screenshots. Run 1 was BLOCKED for T2/T3 (700 ms hand clicks
  never broke the sand; my own 1500 ms break worked, so the cause was the test input, not the mod) and passed T1: after
  `/kill Dev` and respawn the inventory is empty and the 64 cobblestone is a ground stack (only the nearest stack was
  inspected, the total and exact death spot were not). Run 2: pickup works after respawn (1 sand, no entity) and in the Nether
  (dimension confirmed with `/data get entity Dev Dimension`; 1 sand, no entity), then back in the overworld. Lesson: hand-breaking
  sand needs a 1500 ms hold and a `/clear <item> 0` check after each click. The broker allows three exact extra commands:
  `/kill Dev` and two `/execute in <dimension> run tp` forms. The player was at 1.5 hearts in the Nether; irrelevant to pickup.
- Decision (owner): exclude `.github/workflows` from Sonar. `sonar.sources` is now `src/main/kotlin` only. Reason: the 98
  open smells were all yaml style rules (80 columns on SHA-pinned `uses:` lines, `on:` flagged as truthy) that cannot or
  should not be fixed; actionlint remains the workflow linter. Tradeoff: Sonar no longer sees workflow content.
- GameTests after F4: 13/13 pass (2m18s) once fixed. First run failed 1/13, `direct_block_experience_is_untouched_when_disabled`,
  because `runGameTestServer` loads the dev `run/config/autopickup/autopickup-server.toml` (where manual QA set
  `direct_block_experience = true`). Not a mod regression: the test relied on the default. It now pins the option and restores
  it. Lesson: GameTests and manual QA share `run/config`, so tests must set their own preconditions.
- AP-LOCKED-TOGGLE: PASS (validated). With `allow_player_toggle=false`, `/autopickup off`, `toggle` and `on` all answer "The server
  does not allow changing auto pickup."; status stays on; DIRECT pickup still works.
- AP-LOS-MAGNET: PASS (validated), plus my own control. MAGNET with `require_line_of_sight=true`: an open-air item 3.5 blocks away
  is collected; an item behind a 3x2 stone wall stayed on the ground (age 433 s, OnGround). Control: flipping the option to false
  (hot reload, ~8 s) pulled the same walled-off sand into the inventory, so the wall was the reason. The dev config was restored to
  DIRECT / line of sight off / toggle allowed afterwards. Reconnect was NOT automated: `mcctl.py` cannot locate menu buttons.
- Benchmark (phase 10) run, written up in `docs/PERFORMANCE.md`: `/tick query` windows with 16 hovering blacklisted dirt items
  (the intended 64 did not all spawn: chat input drops commands; spawn by chained `/execute as @e[type=item] at @s run summon`
  doublings is the fast way, one summon per chat message took ~3 s each). Result: all configs within the ~0.4 ms drift of the
  baseline except MAGNET every tick (+0.3 to +0.8 ms, a hint only). No speed-up is claimed; the README already says so. A
  focused spark/JFR run with hundreds of items would be the real test.
- Version range check (owner approved killing the dev server; one scratch server per version outside the repo, port 25570,
  offline mode): the built 4.0.0 jar + KLF 2.14.1 boots and reaches "Done" on NeoForge 26.1.2.109 (the declared floor, MC 26.1.2)
  and 26.2.0.95 (MC 26.2), creates its config, logs "Pickup range loaded", and stops cleanly. Static linkage (`linkcheck.py`:
  javap over the jar, every net/minecraft, net/neoforged, com/mojang reference looked up, with supertypes, in the target's
  libraries): 121 references, 0 missing on 26.1.2.109, 26.2.0.95 and the 26.3.0.83 control. The checker first reported 17
  false positives on the control (generic return types and constructors broke my javap parsing); it was only trusted after the
  control reached 0. NOT verified: any player-driven behaviour on 26.1.2 / 26.2 (no client for those versions was installed),
  other builds in the range (26.1.2.71-.130, 26.2.0.82-.95), and behavioural differences with identical signatures. The declared
  range is kept; the README says exactly this. Netty kqueue/epoll "Could not initialize class" log lines are vanilla noise.
- Coverage after the DIRECT guard tests: lines 247/265 (93%), branches 141/180 (78%) from the full unit suite (was 221/265 and
  114/180). `DirectPickupEvents` branches missed 18 -> 4. Two of my first tests were wrong, not the mod (nested Mockito
  stubbing inside `thenReturn`; `playerAccepting(n)` caps per `add` call, not in total). The experience-award success path builds a
  real `ExperienceOrb` and stays covered by the GameTests only. Next gaps: `PickupEvents` (14 branches), `BlacklistHelper` (5).
- Coverage after the MAGNET guard and orb tests: lines 257/265 (97%), branches 148/180 (82%) from the full unit suite. Remaining
  misses: `BlacklistHelper` 5 branches, `PickupEvents` 7, `DirectPickupEvents` 4, `PickupService` 3, `ModConfig` 6 (spec
  plumbing), `AutoPickupCommand` 2 plus 1 line, `PlayerPreferences$Companion` 3 lines (SavedData wiring, GameTest territory).
- JFR benchmark (heavier benchmark done): scratch 26.3.0.83 server driven through stdin (fast, reliable item spawning, `tick query`
  output readable in the console) plus the dev client as the only player. Per-config `jcmd JFR.start/stop` with 1 ms execution
  sampling; scan cost = samples with `PickupEvents.onPlayerTick` in the stack / ticks. Result: below ~0.05 ms per tick at 1024
  items even scanning every tick, ~0.003 ms at the default interval, DIRECT 0. The whole tick is dominated by item entities
  (about 9 ms at 1024 with the mod off). Spark was not used (no 26.x build verified). Limits: samples are few (17 at most), blacklisted items
  only, one player, line of sight off. The console `Count:` text is blank in the server log, so item counts were checked
  through the `Killed N entities` lines instead.
- AP-RECONNECT (A then B): PASS, validated. No menu clicks needed: `runClientConnect` auto-joins on launch, so closing the client
  process (found by its window title, `Get-Process` MainWindowTitle like 'Minecraft*') and launching a new one is a real new
  session on the running server. Part A opted out (sand stayed on the ground); after the new session the first
  `/autopickup status` said "Auto pickup is off (mode DIRECT)." and the sand still stayed on the ground; `/autopickup on` then made the
  pickup work again. This is a reconnect, not a server restart (that persistence was proven manually earlier). Gotcha: client and server
  share `run/logs/latest.log`, a new client rotates it, so a monitor grepping that file for the server's join line can miss it.

- Real gameplay on 26.1.2 and 26.2: PASS (validated against screenshots). Method: scratch server of that version (installed by the NeoForge
  installer, `.qa/scripts/serverd.py` keeps stdin open and reads console commands from `cmdq/*.txt`) running the FROZEN 26.3-built jar
  (sha512 starts 907859d9...), plus a dev client built with `gradlew runClientConnect -Pneo_version=<build>` (the `-P` override
  recompiles the mod against that version and starts a client of that Minecraft version). Scenario AP-VERSION-SMOKE in HYBRID: sand
  block to inventory with no entity, sheep loot (wool, mutton) to inventory, loose sand pulled in while a blacklisted dirt stays on the
  ground, `/autopickup off` leaves the drop on the ground and `on` restores it. 26.1.2: T1, T3, T4 PASS; T2 was marked BLOCKED only
  because MY scenario put the sheep 3.45 blocks away (melee reach is 3); the agent moved it closer and wool + mutton were collected with no
  entity, so the behaviour is correct and the scenario now uses 2.5 blocks. 26.2: all five checks PASS. Findings along the way: (1) my F4
  unit test hard-coded `Type.LOCAL`, which does not exist on 26.1.2 (COMMON there) and broke test compilation for that version; it now
  checks the name against LOCAL/COMMON. The by-name selection in main code compiled and booted on 26.1.2 as designed. (2) Three gamerule names
  changed in 26.x; irrelevant here. Not covered: other builds in the range, the other scenarios on those versions.
- Multiplayer: PASS (6/6, 26.3, two real clients, MAGNET, range 8). Checks: 40 items shared between two players are all collected
  (12+28, none lost, none duplicated); a player who opted out gets nothing while the other gets all 20; both opted out leaves all 9 on
  the ground; an item THROWN by Dev stays untouched for ~2 s and is collected by ~10 s (drop protection applies to everyone); an item
  whose pickup target is Dev goes only to Dev even with Dev2 closer. Driven through the server console (no desktop control), evidence
  in `.qa/evidence/AP-MULTIPLAYER/` (report JSON + transcript, git-ignored). Lessons: (1) NBT `Owner` on an ItemEntity is the pickup
  TARGET and `Thrower` is the thrower (checked in the 26.3 source); my first M4 used `Owner` and wrongly looked like a bug. (2) A stray
  chicken egg polluted an "any item left" check; checks now filter on sand. (3) A scratch server dir can carry an old `whitelist.json`
  with `white-list=true`; `whitelist add` in offline mode resolved a real Mojang account, so turn the whitelist off instead.
  (4) A second client in a fresh game dir needs the first client's `options.txt` copied or it stalls at resource load. Not covered:
  more than two players, 26.1.2/26.2 multiplayer, latency/packet loss.
- Admin commands (owner said yes to admin commands at all; scope chosen by me, smallest useful): `/autopickup admin player <player> on|off|status`,
  game master (`Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)`, the 26.x PermissionCheck API), online players only (`EntityArgument.player()`),
  reuses `PlayerPreferences`. Deliberately NOT built: mode/range/xp at runtime (needs writing the config file from a command), offline
  players, "force on" overriding a player's choice beyond the stored flag. Behaviour to know: with `allow_player_toggle=false` the stored choices
  are ignored by design (`isEnabledFor`), so an admin override only matters while players may toggle; `status` prints that flag. Verified:
  unit tests (permission gating via `canUse`, set affects only the target), link check 132 refs 0 missing on 26.1.2/26.2/26.3, and a real
  server: console parse/set/status/unknown player, effect on the player's own `/autopickup status`, and a de-opped Dev typing the command in
  the client got "Incorrect argument for command" at `admin` with state unchanged (screenshot `.qa/evidence/screenshots/AP-ADMIN/denied2.png`).
  Gotcha: `execute as <player> run ...` from the console keeps the console's permissions, so it cannot test denial. Not verified:
  the admin subtree running on a 26.1.2/26.2 server (only the link check).
- CI after merging PR 11 (`d1f4de7`): `release.yml` runs on every push to main (paths filter) and publishes by itself, so a merge can release.
  Its Sonar job failed with `jq: Could not open .../sonar-inputs/build/sonar-metadata.json`, which skipped `release`: nothing was published.
  Cause (from the upload log "least common ancestor is .../build"): the artifact is rooted at `build/`, so there is no `build/` prefix.
  Fix on `fix/sonar-artifact-layout`: `sonar-scan.yml` reads `$INPUTS/sonar-metadata.json` and copies `$INPUTS/.` into
  `src-under-analysis/build/`. The same consumer serves the PR gate, whose `workflow_run` could not run before the merge because the file
  was not on main. Simulated locally with a fake artifact; real proof only comes from the next CI run. Later steps (tailnet, scanner, gate wait)
  have never run in CI either, so more failures there are possible. A `release.yml` run that gets past Sonar will PUBLISH 4.0.0.
- Sonar gate, state after PR 16 (`1a25eed`) and a throwaway PR 17 (comment-only change in `src/`, closed, branch deleted): the artifact
  step now passes (`Verify artifact provenance and place inputs`), the run fails next at `Join the tailnet`: `failed to exchange JWT for access
  token: token exchange failed with status 403` on 5 attempts. The repo side is right (job in `sonar-trusted`, `id-token: write`,
  `tags: tag:ci-sonar`); the Tailscale trust credential rejects the GitHub OIDC token. Owner action in the Tailscale admin console, not
  verified by me (no access, remote): issuer `https://token.actions.githubusercontent.com`, audience = `TS_SONAR_AUDIENCE`, subject
  `repo:athegreat90/autopickup:environment:sonar-trusted`, tag `tag:ci-sonar` allowed, secrets in the environment. Documented in the README.
  Still unproven in CI: scanner run, quality-gate wait, and the release job behind it. `release.yml` only runs on pushes touching `src/**`,
  `build.gradle` or `gradle.properties`, so docs and workflow-only merges do not start a release (I had said otherwise once, wrongly).
  Gotchas: `workflow_run` workflows run main's copy of the file, so a PR cannot test its own change to them; Git Bash rewrites a lone `/`
  inside quoted strings unless `MSYS_NO_PATHCONV=1` is set; `gh run list --branch` does not list `workflow_run` runs under the PR branch.
- Automatic releases from main (modelled on minecraft-modsync, simplified). modsync: `reconcile-main-releases` runs after its `validate` CI on main
  (`workflow_run`), hourly (cron) and on dispatch, requires a green validation of the tip, and dispatches `release.yaml` for every main commit without a
  release (dev tags `vX.Y.Z-dev.<time>.<sha>`, 204-line script with cooldowns). Too heavy here: autopickup releases stable versions from its own
  build. What I took: the hourly retry and a "only if the tip needs it" guard. `release.yml` now has `schedule: 17 * * * *` and a `decide` step in the
  `version` job: push and schedule runs proceed only if `git diff <last release tag> HEAD -- src build.gradle gradle.properties` is not empty (a release
  tag is created with `--target <sha>`, so the tag is the released commit); dispatch always proceeds; the `build` job has
  `if: needs.version.outputs.proceed == 'true'` and sonar/release skip with it. This also stops a second queued run (same concurrency group) from
  publishing the same code again under a bumped patch. Tested the extracted shell with the real state and a simulated released tip (5 cases, temporary
  tag removed). Trade-off: while Sonar or the build keeps failing, an hourly run repeats (a few minutes of CI each, nothing published). No
  cooldown was built. Not verified in Actions: the first scheduled run (schedules only start once the file is on main).
- Sonar quality gate failed on `new_coverage` = 73.0% (threshold 80%); the other conditions (duplication, violations) were OK. History of the
  failure chain: artifact path (PR 16) -> Tailscale 403 (owner fixed the trust credential) -> SonarQube 26.12 `DB_MIGRATION_NEEDED` 404 (owner
  ran the migration) -> coverage gate. The API token can read `qualitygates/project_status` but not `measures/component_tree`
  ("Insufficient privileges"), so the uncovered lines come from the local JaCoCo XML instead. Sonar's formula is (covered lines + covered
  branches) / (lines + branches). The weakest files were the newest code: `AutoPickupCommand.kt` 75% (admin subtree) and
  `ServerAutoPickupMod.kt` 73%. Fix on `test/cover-new-code`: `ServerAutoPickupMod.pick` (testable choice of LOCAL/COMMON) and tests that drive
  `/autopickup admin player ...` through the real dispatcher with a mocked `MinecraftServer`/`PlayerList` (`EntityArgument.player()` resolves a plain
  name via `getPlayerByName`) and `PermissionSet.NO_PERMISSIONS/ALL_PERMISSIONS`. Local result: AutoPickupCommand 94%, ServerAutoPickupMod 87%,
  total 88.8% -> 92.0%. Not provable locally: Sonar's own new-code number, which only the next CI analysis gives. `ConfigEvents.onConfigReloading`
  stays uncovered on purpose (`ModConfig` is final and cannot be mocked here).

## Minecraft 26.4 support (branch `feat/minecraft-26.4-support`)

- NeoForge has only `-beta` builds for 26.4 (33, latest 26.4.0.33-beta; installer SHA-1 checked against Maven). Owner decision: widen the
  range if everything passes, worded "tested on 26.4.0.33-beta". Owner requirement: run the Sonar scan against
  `https://sonarqube.alexandermora.de` before the commit.
- Baseline first: the released 4.0.0 jar (SHA-512 verified) booted on 26.3.0.83 with KLF 2.14.1 and passed the 5-check smoke test, so the Kotlin
  2.5.0 compile vs Kotlin 2.4.20 runtime mix is fine. Server log had no mod or Kotlin errors.
- Findings on 26.4 that only booting or a link check could show (the 26.3 unit tests could not):
  1. The declared range refused 26.4 (expected).
  2. KotlinLangForge 2.14.1 refuses 26.4 at startup; 2.20.2-k2.5.0-3.1 lists 26.4 and works. The build pin moved to it.
  3. `Commands.LEVEL_GAMEMASTERS` is gone (use `Permissions.COMMANDS_GAMEMASTER`, present 26.1.2-26.4) and `EntityArgument.player()` changed its
     return type (reflective call).
  4. 26.4 only accepts Minecraft's `SerializableArgument` types and `CustomSuggestion` providers in command nodes: a raw Brigadier
     `StringArgumentType` (my first workaround) crashed the server at command-tree build, `Invalid argument type: string()`. Dropped.
- Evidence on 26.4.0.33-beta, candidate jar SHA-512 `0722204a6531e984f73e1118...`: link check 135 references, 0 missing on 26.1.2, 26.2, 26.3 and 26.4;
  clean boot (`Done`), real-client smoke 5/5 (screenshots reviewed), admin command from the console (status and unknown player). The QA report's
  `artifactSha512` names the `build/libs` jar that Gradle rebuilt for the client run, not the jar the server loaded; the server hash above is right.
- Not verified: other 26.4 builds, 26.4.1, the admin command typed by a de-opped client on 26.4, the other scenarios beyond the smoke test.
- Pre-commit Sonar scan (owner requirement), local `npx @sonar/scan` with the CI properties against sonarqube.alexandermora.de: gate OK, `new_coverage` 93.5%
  (threshold 80), duplication 0.0%, 0 new violations. It analyses the feature branch as the single `main` analysis until CI replaces it. GameTests on 26.4.0.33-beta: all 13 passed.
