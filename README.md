# Auto Pickup Mod

A server-side [NeoForge](https://neoforged.net/) mod that automatically pulls nearby dropped items into a
player's inventory. Pickup range and an item blacklist are configurable.

Pickup logic runs on **dedicated servers only**. Players do not need the mod installed on their client.

## Requirements

| Component | Version              |
|-----------|-----------------------|
| Minecraft | 26.1.2–26.3           |
| NeoForge  | 26.1.2.109–26.3.0.83  |
| Java      | 25                    |

## Installation

1. Download the jar from [GitHub Releases](https://github.com/athegreat90/autopickup/releases) or build it (see below).
2. Install [KotlinLangForge](https://github.com/btwonion/KotlinLangForge) in the same `mods/` folder (required).
3. Place the jar in your server's `mods/` folder.
4. Start the server. The config file is generated on first launch.

## Configuration

The config file is `config/autopickup/autopickup-server.toml`. It is reloaded when the file changes, so a
restart is not needed.

| Key                              | Default              | Description |
|----------------------------------|----------------------|-------------|
| `general.enabled`                | `true`               | Master switch for the whole mod. |
| `general.allow_player_toggle`    | `true`               | Let players opt out with `/autopickup`. If `false`, everyone follows the server. |
| `general.mode`                   | `MAGNET`             | `MAGNET` pulls nearby item entities in. `DIRECT` puts drops caused by the player (blocks they break, mobs they kill) straight into the inventory, with no scanning. `HYBRID` does both. |
| `general.pickup_range`           | `5.0`                | Distance in blocks (0.5 to 16.0) around the player within which items are picked up (MAGNET). |
| `general.scan_interval_ticks`    | `5`                  | Ticks between scans per player (1 to 100; 20 ticks = 1 second). Players are staggered. Use `1` for the pre-4.0 behaviour. |
| `general.max_items_per_scan`     | `64`                 | Maximum item entities handled per scan (1 to 1024); the rest wait for the next scan. |
| `general.require_line_of_sight`  | `false`              | MAGNET only: ignore items behind walls (one ray cast per item). |
| `general.player_drop_protection_ticks` | `100` | MAGNET only: items thrown by a player (including a dying player's drops) are not auto-picked up until they are this many ticks old; 0 disables. Walking over them still picks them up. |
| `general.collect_experience_orbs` | `false` | MAGNET only: also pull nearby experience orbs in, through vanilla pickup (Mending applies). |
| `general.direct_block_experience` | `false` | DIRECT only: give the experience of blocks the player breaks straight to them (Mending applies). |
| `general.direct_mob_experience` | `false` | DIRECT only: same for mobs the player kills. |
| `general.whitelisted_items` | `[]` | If not empty, only these items are auto-picked up. The blacklist always wins. |
| `general.blacklisted_items`      | `["minecraft:dirt"]` | Item ids (`namespace:path`) that are never auto-picked up. Unknown ids are logged and skipped. |

### Commands

Any player can use `/autopickup` (shows the status), `/autopickup on`, `off`, `toggle` and `status`. The choice is
stored per player UUID in the world data and survives restarts. Messages work for clients without the mod.
There are no admin commands: edit the config file (it reloads automatically) to change server-wide behaviour, and
set `allow_player_toggle = false` to forbid opting out. Per-player overrides by an admin are not implemented.

### Modes and limits

- MAGNET picks up through vanilla `ItemEntity.playerTouch`, so pickup delay, item targets, `ItemEntityPickupEvent`,
  statistics and advancements behave as usual. Spectators, dead players and fake players are skipped. It cannot tell
  where an item came from, so it can also take items from nearby automated farms. Thrown items are protected for
  `player_drop_protection_ticks`; dispenser and dropper output has no owner and cannot be told apart.
- DIRECT only handles drops that have an identifiable player (the breaker of a block, or the killer of a mob, including
  through projectiles). Dispensers, pistons, fire, farm output and player deaths are left alone. Creative players are
  skipped (their inventory would delete the loot). Whatever does not fit spawns normally. Other mods can change or
  cancel drops first (DIRECT runs at the lowest priority); the pickup event can veto individual stacks. Experience is opt-in.
- HYBRID combines both, so MAGNET's farm caveat applies to it.

Items that do not fit in the inventory are left in the world; a partially fitting stack is picked up as far as
it fits.

## Building and testing

Use the Gradle wrapper (`gradlew.bat` on Windows, `./gradlew` elsewhere):

- `gradlew build` — compile and package the mod jar.
- `gradlew test` — run the JUnit 5 unit tests inside the NeoForge environment (also part of `build`).
- `gradlew runServer` — start a dedicated server with the mod loaded.
- `gradlew --refresh-dependencies` — refresh the dependency cache if your IDE reports missing libraries.
- `gradlew clean` — reset build outputs without touching source.

## Distribution

GitHub Releases is the only official distribution channel:
https://github.com/athegreat90/autopickup/releases

Every push to the default branch (`main`) that changes `src/**`, `build.gradle` or `gradle.properties` runs
`.github/workflows/release.yml`: it resolves the version, builds and tests the jar **once**, checks its SHA-512,
waits for the SonarQube Quality Gate of that commit, attests the jar, stages a draft release, verifies the uploaded
bytes and only then publishes. `main` is protected, so nothing is committed back: `mod_version` in `gradle.properties`
is the base version, and the release number is the patch after the highest existing `MAJOR.MINOR.*` tag, passed to
Gradle as `-Pmod_version`. To release a new minor/major version, set `mod_version` to an unreleased version in a pull
request. The workflow can also be started by hand, optionally as a pre-release.

Each release contains exactly two files:

```text
autopickupmod-X.Y.Z.jar
autopickupmod-X.Y.Z.jar.sha512
```

### Verifying a download

The checksum detects a corrupted or altered download. It does not prove who built the file; for that, verify the
build provenance attestation (needs the [GitHub CLI](https://cli.github.com/)).

Linux:

```bash
sha512sum --check autopickupmod-X.Y.Z.jar.sha512
```

macOS:

```bash
shasum -a 512 -c autopickupmod-X.Y.Z.jar.sha512
```

Windows PowerShell:

```powershell
$Jar = ".\autopickupmod-X.Y.Z.jar"
$Expected = (Get-Content "$Jar.sha512" -Raw).Trim().Split()[0]
$Actual = (Get-FileHash $Jar -Algorithm SHA512).Hash

if ($Actual -ne $Expected) {
    throw "SHA-512 checksum validation failed"
}

Write-Host "SHA-512 checksum validation passed"
```

Provenance (any platform):

```bash
gh attestation verify autopickupmod-X.Y.Z.jar --repo athegreat90/autopickup
```

### Continuous integration

Pull requests run `build.yml` (build, unit tests, JaCoCo). Documentation-only changes skip the build but still report
the check. After a successful build, `sonar-pull-request.yml` analyses the pull request in a separate trusted workflow
so pull request code never sees Sonar credentials. SonarQube is only reachable inside the tailnet, so those workflows
need the `SONAR_TOKEN`, `TS_SONAR_OAUTH_CLIENT_ID` and `TS_SONAR_AUDIENCE` secrets and the `SONAR_HOST_URL` variable in
the `sonar-trusted` environment. The in-game tests (`gradlew runGameTestServer`) are not part of CI yet.

## Mapping names

The project uses the official Mojang mapping names for methods and fields in the Minecraft codebase. These names
are covered by a specific license; see https://github.com/NeoForged/NeoForm/blob/main/Mojang.md.

## Additional resources

- Community documentation: https://docs.neoforged.net/
- NeoForged Discord: https://discord.neoforged.net/

## License

All Rights Reserved.
