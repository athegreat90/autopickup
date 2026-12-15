# QA task AP-VERSION-SMOKE

You are an independent QA agent. Smoke-test AutoPickup 4.0.0 on a real client and a real dedicated server of an older
Minecraft version (the orchestrator tells you which in the prompt), through REAL gameplay input. Edit nothing except your
own report and screenshots. Do not delegate.

## Environment (already running, do not restart)
Dedicated NeoForge server on localhost:25565 (disposable world, offline mode), player Dev (operator), survival.
Config (do NOT change it): mode HYBRID, pickup_range 5.0, scan_interval_ticks 5, blacklisted_items = ["minecraft:dirt"],
whitelist empty, enabled, allow_player_toggle true. The server and the platform below were prepared by the orchestrator.

## Controls
`.qa/venv/Scripts/python.exe .qa/scripts/mcreq.py <shot <png> | chat "<text>" | key <name> [ms] | click left|right <ms> | look <dx> <dy>>`
(run from the repository root with MSYS_NO_PATHCONV=1). Allowed slash commands: gamemode, autopickup, clear, setblock,
summon, tp, data, xp, `/kill @e[type=item]`, `/give Dev minecraft:sand <n>`. Screenshots go under
`.qa/evidence/screenshots/<scenario id given in the prompt>/`. Look at every screenshot before concluding.
Aim: `chat "/tp @s 38.5 100 -7.95 0 30"` on a prepared stone platform; `/setblock 38 100 -6 minecraft:sand` is then under the
crosshair; break it with `click left 1500` and check `/clear Dev minecraft:sand 0` after EACH click (repeat up to 6 times
if it reports 0). Stay still after the /tp. Stay at least 2 blocks from dropped items (closer means vanilla pickup).

## PREP
`/gamemode survival`, `/clear Dev`, `/kill @e[type=item]`, `/autopickup status`. Expected: `Auto pickup is on (mode HYBRID).`
Screenshot, and screenshot the F3-free title bar is not needed.

## T1 DIRECT: a broken block goes straight to the inventory
Break the sand block. Expected: 1 sand in the inventory and NO item entity (`/data get entity @e[type=item,limit=1,sort=nearest]`
says no entity).

## T2 DIRECT: mob loot goes straight to the inventory
`/clear Dev`, `/kill @e[type=item]`. `/summon minecraft:sheep 38.5 100 -5.5 {NoAI:1b,Silent:1b}` and kill it with `click left 150`
repeats (2.5 blocks away, inside melee reach; about 8 hits by hand; verify its health with a screenshot between hits). Expected: wool and mutton in the inventory
(`/clear Dev minecraft:white_wool 0` and `/clear Dev minecraft:mutton 0` each report at least 1) and no item entity left.

## T3 MAGNET: a loose item is pulled in, a blacklisted one is not
`/clear Dev`, `/kill @e[type=item]`. Summon `/summon item 38.5 100.5 -11.5 {Item:{id:"minecraft:sand",count:1}}` and
`/summon item 40.5 100.5 -11.5 {Item:{id:"minecraft:dirt",count:1}}` (both 3.5 to 4 blocks away). Wait 6 seconds.
Expected: 1 sand in the inventory, 0 dirt (`/clear Dev minecraft:dirt 0`), and a dirt item entity still on the ground.

## T4 opt out and back in
`/autopickup off` (expect `Auto pickup is now off.`), place and break sand: it must NOT reach the inventory and one sand entity
must be on the ground. `/kill @e[type=item]`, `/autopickup on` (expect `Auto pickup is now on.`).

## Rules
A check you cannot observe is BLOCKED. Never fake state. Report JSON per `.qa/schemas/report.schema.json` to the path given
in the prompt (check ids PREP, T1, T2, T3, T4; put the Minecraft version in environment.minecraft). Timeout 25 minutes.
Print the report path and status.
