# QA task AP-LOS-MAGNET

You are an independent QA agent. Test MAGNET pickup with `require_line_of_sight = true` through REAL gameplay input on the
running client. Edit nothing except your own report and screenshots. Do not delegate.

## Environment (already running, do not restart)
Minecraft 26.3, mod autopickupmod 4.0.0, server localhost:25565 (disposable world), player Dev (operator), survival.
Config (already set by the orchestrator, do NOT change it): mode MAGNET, require_line_of_sight = true, pickup_range = 5.0,
scan_interval_ticks = 5, blacklisted_items = ["minecraft:dirt"], enabled = true, allow_player_toggle = true.

## Controls
`.qa/venv/Scripts/python.exe .qa/scripts/mcreq.py <shot <png> | chat "<text>" | key <name> [ms] | click left|right <ms> | look <dx> <dy>>`
(run from the repository root with MSYS_NO_PATHCONV=1). Allowed slash commands: gamemode, autopickup, clear, setblock,
summon, tp, data, xp, `/kill @e[type=item]`. Screenshots go under `.qa/evidence/screenshots/AP-LOS-MAGNET/`. Look at every
screenshot before concluding. Do NOT walk or move after the `/tp`: stay still for the whole test.

## PREP
`/gamemode survival`, `/clear Dev`, `/kill @e[type=item]`, `/autopickup status` (expect mode MAGNET). Then
`/tp @s 38.5 100 -7.95 0 30`. Make sure there is solid floor (stone at y=99) under every spot used below, with
`/setblock x 99 z minecraft:stone`. Screenshot.

## T1 a visible item within range is collected (control)
Summon `/summon item 38.5 100.5 -11.5 {Item:{id:"minecraft:sand",count:1}}` (3.5 blocks behind you, open air).
Wait about 3 seconds. Expected: `/clear Dev minecraft:sand 0` reports 1 and no sand entity remains. Screenshot.

## T2 an item behind a wall is NOT collected
`/clear Dev`. Build a wall between you and the item with setblock: stone at x in 37,38,39 and y in 100,101 and z = -6
(6 blocks). Put floor stone at y=99 for x 37..39, z=-5 and z=-4. Summon
`/summon item 38.5 100.5 -4.5 {Item:{id:"minecraft:sand",count:1}}` (3.5 blocks from you, behind the wall). Wait 15 seconds
(take a screenshot at start and end). Expected: `/clear Dev minecraft:sand 0` reports 0 and
`/data get entity @e[type=item,limit=1,sort=nearest]` shows the sand with OnGround 1b. Screenshot both. Leave it there.

## Rules
A check you cannot observe is BLOCKED. Never fake state. Report JSON per `.qa/schemas/report.schema.json` to
`.qa/results/AP-LOS-MAGNET.json` (check ids PREP, T1, T2). Timeout 20 minutes. Print the report path and status.
