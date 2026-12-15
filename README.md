# Auto Pickup Mod

A server-side [NeoForge](https://neoforged.net/) mod that puts items into a player's inventory automatically. It has
three collection modes (`MAGNET`, `DIRECT`, `HYBRID`), optional experience and Mending support, item filters, a
protection window for items players throw, and a `/autopickup` command so players can opt out.

Pickup logic runs on **dedicated servers only**. Players do not need the mod installed on their client. The mod
requires [KotlinLangForge](https://github.com/btwonion/KotlinLangForge) on the server.

## Requirements

| Component | Version              |
|-----------|-----------------------|
| Minecraft | 26.1.2–26.4           |
| NeoForge  | 26.1.2.109–26.4.0.33-beta |
| Java      | 25                    |

## Installation

1. Download the jar from [GitHub Releases](https://github.com/athegreat90/autopickup/releases) or build it (see below).
2. Install [KotlinLangForge](https://github.com/btwonion/KotlinLangForge) in the same `mods/` folder (required). On Minecraft 26.4 use
   KotlinLangForge 2.20.2 or newer: 2.14.1 stops the server at startup with "supports Minecraft … 26.3, but Minecraft 26.4 is running".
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
Game masters (permission level 2) can also use `/autopickup admin player <player> on|off|status` to set or read the
choice of an online player. While `allow_player_toggle = false` every stored choice is ignored, an admin's too, and
everyone follows the server; `status` shows that flag. Server-wide behaviour is changed in the config file (it reloads
automatically).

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

### Upgrading from 3.x

Nothing has to be migrated: your `pickup_range` and `blacklisted_items` keep working, and the new keys are added with
their defaults the next time the server writes the file. Two defaults change what you will notice:

- Players are scanned every **5 ticks** instead of every tick (`general.scan_interval_ticks`). Set it to `1` to get the
  old cadence back.
- Items thrown by a player are left alone for 100 ticks (`general.player_drop_protection_ticks`; set `0` to disable).

To roll back, install the 3.1.1 jar from GitHub Releases; the extra keys in the config file are ignored by it.

### Compatibility and known limits

- Built against Minecraft 26.3 / NeoForge 26.3.0.83 and declared for 26.1.2 to 26.4 (NeoForge 26.1.2.109 or newer).
  Minecraft 26.4 was tested only on NeoForge 26.4.0.33-beta (NeoForge had published beta builds only when this was written): clean boot with
  KotlinLangForge 2.20.2, a static check that every Minecraft/NeoForge member the jar uses exists there (135 references, 0 missing), the
  same real-client smoke test as below (5 of 5 checks) and the `/autopickup admin player` command from the console. Minecraft 26.4.1 and
  later NeoForge 26.4 builds are not covered.
  Gameplay was tested on 26.3 in depth. On 26.1.2 (NeoForge 26.1.2.109, the declared floor) and 26.2 (NeoForge 26.2.0.95) the
  unchanged 26.3-built 4.0.0 jar was also run on a real dedicated server with a real client of that version and passed a smoke
  test in HYBRID mode (block drop and mob loot straight into the inventory, a loose item pulled in, a blacklisted item left alone,
  opt-out and opt-in), plus a clean boot and a static check that every Minecraft/NeoForge member the jar uses exists there
  (121 references, 0 missing). Other builds in the range and the remaining scenarios (whitelist, full inventory, enchantments,
  line of sight, dimensions) were exercised only on 26.3.
- No third-party mod is required or specially supported. Mods that harvest several blocks at once (vein miners,
  hammers, tree choppers) work with DIRECT only if they fire NeoForge's block-drop event with the player as the
  breaker, which has not been verified with any specific mod.
- MAGNET cannot tell where an item came from, so it can take output from automated farms inside the pickup range.
  DIRECT leaves unattributed drops (dispensers, pistons, fire) alone. HYBRID inherits MAGNET's caveat.
- DIRECT does not play the item "fly to the player" animation, because the drop does not exist in the world yet.
- `/autopickup mode|range|xp` and admin overrides for offline players are not implemented; use the config file.

### Performance

The 4.0 scanning model (player tick event, 5-tick interval, per-scan budget, no work in DIRECT mode) issues roughly
80% fewer proximity queries than the 3.x per-tick scan by construction. Measurements so far ([docs/PERFORMANCE.md](docs/PERFORMANCE.md)): a JFR profile with up to 1024 items in range puts the scan
below about 0.05 ms per tick even when scanning every tick (about 0.003 ms at the default of 5), and DIRECT does no scan work.
No comparison with 3.x, no multi-player and no full-inventory load was measured, so **no speed-up is claimed**. To measure it yourself, profile a dedicated server with
[spark](https://spark.lucko.me/) while changing `scan_interval_ticks` and `mode`.

### Troubleshooting

- *Nothing is picked up:* check `general.enabled`, the mode, `/autopickup status`, the whitelist and the blacklist
  (the default blacklist contains `minecraft:dirt`), and that the player is not in creative or spectator mode.
- *The server does not start:* KotlinLangForge is missing or too old.
- *Items are picked up late:* lower `scan_interval_ticks`, or use `DIRECT`/`HYBRID`.
- *Config warnings in the log:* unknown or malformed item ids are logged and skipped.

## Building and testing

Use the Gradle wrapper (`gradlew.bat` on Windows, `./gradlew` elsewhere):

- `gradlew build` — compile and package the mod jar.
- `gradlew test` — run the JUnit 5 unit tests inside the NeoForge environment (also part of `build`); writes the
  JaCoCo report to `build/reports/jacoco/test/`.
- `gradlew runGameTestServer` — run the in-game tests on a real server (about 3.5 minutes).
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

Releases start by themselves: `release.yml` runs on every push to `main` that touches `src/**`, `build.gradle` or `gradle.properties`, and
once an hour as a retry. A push or hourly run publishes only if `main` differs from the last published release in those paths (the release tag
is the commit it was built from); a manual dispatch always releases. A release needs the build, the Sonar quality gate and the verification of
the uploaded assets to pass, so a failing gate is retried every hour until it is fixed.

Pull requests run `build.yml` (build, unit tests, JaCoCo). Documentation-only changes skip the build but still report
the check. After a successful build, `sonar-pull-request.yml` analyses the pull request in a separate trusted workflow
so pull request code never sees Sonar credentials. SonarQube is only reachable inside the tailnet, so those workflows
need the `SONAR_TOKEN`, `TS_SONAR_OAUTH_CLIENT_ID` and `TS_SONAR_AUDIENCE` secrets and the `SONAR_HOST_URL` variable in
the `sonar-trusted` environment. The in-game tests (`gradlew runGameTestServer`) are not part of CI yet.

The tailnet login uses a Tailscale trust credential (workload identity federation, no stored auth key). If the
`Join the tailnet` step fails with `token exchange failed with status 403`, the credential does not accept the GitHub
token. In the Tailscale admin console (Settings, Trust credentials) check that:

- the issuer is `https://token.actions.githubusercontent.com`;
- the audience equals the `TS_SONAR_AUDIENCE` secret exactly;
- the subject matches the job's token, `repo:athegreat90/autopickup:environment:sonar-trusted` (the job runs in the
  `sonar-trusted` environment, so a branch- or pull-request-based subject is rejected);
- the credential may use `tag:ci-sonar`, and that tag exists in the tailnet policy;
- `TS_SONAR_OAUTH_CLIENT_ID` and `TS_SONAR_AUDIENCE` are set in the `sonar-trusted` environment, not only at repository level.

## Mapping names

The project uses the official Mojang mapping names for methods and fields in the Minecraft codebase. These names
are covered by a specific license; see https://github.com/NeoForged/NeoForm/blob/main/Mojang.md.

## Additional resources

- Community documentation: https://docs.neoforged.net/
- NeoForged Discord: https://discord.neoforged.net/

## License

All Rights Reserved.
