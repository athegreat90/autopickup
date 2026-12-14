# Performance measurements

Status: **one small, noisy measurement; no speed-up is claimed.** Date 2026-12-14, mod 4.0.0.

## Setup (what was actually run)

- Dedicated server and the Minecraft client on the same Windows 11 machine, Java 25, Minecraft 26.3, NeoForge 26.3.0.83,
  disposable world, one player standing still.
- **16** hovering `minecraft:dirt` item entities around the player (intended 64: part of the chat-driven spawn was dropped,
  the count was read back with `/execute if entity @e[type=item]`). Dirt is blacklisted, so the pickup scan examines every item
  and never collects one: the item count stays constant.
- `pickup_range = 8.0`, `max_items_per_scan = 64`, line of sight off, nothing else configured.
- Metric: vanilla `/tick query` (average, P50, P95, P99 over the last 100 ticks, 0.1 ms resolution), two windows per config
  taken 6 s apart, after a 3 s config reload. Script: `.qa/scripts/bench.py`; screenshots are not versioned.
- This is the MSPT of the **whole server**, not the mod's own cost. No spark or JFR profile was taken.

## Results (average / P50 / P95 / P99 in ms; window 1 then window 2)

| Config | Window 1 | Window 2 |
|---|---|---|
| mod off | 2.6 / 2.4 / 3.5 / 4.2 | 2.6 / 2.5 / 3.7 / 4.1 |
| MAGNET, every 1 tick | 3.4 / 2.6 / 4.2 / 53.7 | 3.2 / 3.1 / 4.6 / 6.4 |
| MAGNET, every 2 ticks | 2.7 / 2.4 / 4.0 / 4.8 | 2.7 / 2.5 / 4.0 / 4.2 |
| MAGNET, every 5 ticks | 2.6 / 2.3 / 3.9 / 6.3 | 2.7 / 2.5 / 4.1 / 4.3 |
| MAGNET, every 10 ticks | 2.7 / 2.5 / 4.0 / 8.6 | 2.6 / 2.4 / 3.7 / 4.2 |
| MAGNET, every 20 ticks | 2.6 / 2.5 / 3.9 / 4.8 | 2.6 / 2.5 / 3.4 / 4.2 |
| DIRECT | 2.6 / 2.4 / 4.0 / 5.6 | 2.6 / 2.5 / 3.6 / 4.1 |
| HYBRID, every 5 ticks | 2.6 / 2.5 / 3.8 / 4.2 | 2.8 / 2.5 / 4.2 / 5.1 |
| mod off again (drift check) | 3.0 / 2.7 / 4.2 / 8.4 | 2.9 / 2.6 / 4.3 / 7.9 |

## Second measurement: JFR, up to 1024 items (2026-12-14)

Instead of spark (no NeoForge 26.x build was checked), a Java Flight Recorder profile of the **server thread** with
`jdk.ExecutionSample#period=1ms`, 20 s per config (about 400 ticks), taken with `jcmd JFR.start/stop` on a scratch 26.3.0.83
dedicated server driven through stdin (`.qa/scripts/bench_jfr.py`), one stationary survival player on the dev client.
Items are hovering blacklisted dirt at least 3 blocks east of the player (never collected, so the count is constant),
`pickup_range = 16`, `max_items_per_scan = 64`. Item counts: 1, 256 (confirmed: the server log shows `Killed 256 entities`
for that level) and 1024 (by construction from the same doubling; the whole-server tick time rising to about 9 ms with the mod
off shows the load is real). The scan cost is the number of samples whose stack contains `PickupEvents.onPlayerTick`
divided by the ticks (1 sample = 1 ms).

| Items | Config | Samples in the scan | Scan cost per tick | Whole-server MSPT (`/tick query`) |
|---|---|---|---|---|
| 1 | MAGNET every tick | 1 | 0.003 ms | 2.9 ms (mod off: 3.1) |
| 256 | MAGNET every tick | 6 | 0.015 ms | 3.3 ms (mod off: 3.5) |
| 256 | MAGNET every 5 ticks | 0 | 0.000 ms | 3.5 ms |
| 256 | MAGNET every 20 ticks | 0 | 0.000 ms | 3.3 ms |
| 1024 | MAGNET every tick | 17 | 0.043 ms | 8.7 ms (mod off: 9.1) |
| 1024 | MAGNET every 5 ticks | 1 | 0.003 ms | 8.7 ms |
| 1024 | MAGNET every 20 ticks | 3 | 0.008 ms | 8.8 ms |
| 1024 | DIRECT | 0 | 0.000 ms | 8.7 ms |

Reading: the scan is invisible next to the cost of the item entities themselves (about 9 ms per tick at 1024 items with the
mod off). Even scanning every tick with 1024 items in range costs about 0.04 ms per tick; at the default of every 5 ticks it is
about 0.003 ms. DIRECT does no scan work at all (0 samples). With 1 sample per ms these small counts are statistically thin: read
them as "below about 0.05 ms per tick", not as exact values.

Not covered by this run: items the player **can** collect but cannot take (full inventory), where up to 64 `playerTouch` calls per
scan happen; several players at once; line of sight on (one ray cast per item); and a comparison with the 3.x per-tick scan.

## What the first measurement does and does not show

- The "mod off" baseline drifted from 2.6 to 2.9-3.0 ms between the first and last run, so differences below about 0.4 ms
  are noise. Every config except one is inside that band, including MAGNET at intervals of 2 ticks and above, DIRECT and HYBRID.
- MAGNET scanning **every tick** read 0.6-0.8 ms above the first baseline (and a P50 of 3.1 ms in one window), but it is only
  about 0.3 ms above the drifted baseline. It is a hint, not a result.
- 16 items is a light load. It says nothing about hundreds of item entities, many players or farms, and a 64-item run was not
  achieved. The cost of the scan with a large number of items is **not** measured.
- Not measured: baseline against the previous 3.x implementation (not run; the old binary was not obtained), memory,
  garbage collection, TPS under real player counts.

Reproduce: start the dev server and client, run `.qa/venv/Scripts/python.exe .qa/scripts/bench.py` and read the
`/tick query` screenshots, or profile with spark / JFR for a real per-method breakdown.
