# QA task AP-LIFECYCLE-DIRECT

You are an independent QA agent. Test AutoPickup (DIRECT mode) across death, respawn and a dimension change through REAL
gameplay input on the running client. Edit nothing except your own report and screenshots. Do not delegate.

## Environment (already running, do not restart)
Minecraft 26.3, NeoForge 26.3.0.83, mod autopickupmod 4.0.0, server localhost:25565 (disposable world), player Dev
(operator), survival. Config: mode DIRECT, whitelisted_items = [], blacklisted_items = ["minecraft:dirt"], AutoPickup on.
Do NOT change config/autopickup/autopickup-server.toml.

## Controls
`.qa/venv/Scripts/python.exe .qa/scripts/mcreq.py <shot <png> | chat "<text>" | key <name> [ms] | click left|right <ms> | look <dx> <dy>>`
(run from the repository root with MSYS_NO_PATHCONV=1; it talks to a broker outside your sandbox). Allowed slash commands:
gamemode, autopickup, clear, setblock, summon, tp, data, xp, `/kill @e[type=item]`, `/give Dev minecraft:sand <n>`,
`/give Dev minecraft:cobblestone <n>`, plus these exact commands: `/kill Dev`,
`/execute in minecraft:the_nether run tp @s 0 120 0`, `/execute in minecraft:overworld run tp @s 38.5 100 -7.95`.
Save screenshots under `.qa/evidence/screenshots/AP-LIFECYCLE-DIRECT/`. Look at every screenshot before concluding.
Aim in the overworld: `chat "/tp @s 38.5 100 -7.95 0 30"` (lit stone platform; build with /setblock if missing); a block
placed with `/setblock ~ ~ ~2 ...` is then under the crosshair. Break blocks by hand with `click left 1500`. The death
screen has a Respawn button: use `look`/`click` or the keyboard to press it and screenshot the result. Stay at least 2 blocks
from dropped items (closer means vanilla pickup, not the mod).

## PREP
`/gamemode survival`, `/autopickup status` (expect `Auto pickup is on (mode DIRECT).`), `/clear Dev`,
`/kill @e[type=item]`. Screenshot.

## T1 death drops are not hoarded or duplicated
`/give Dev minecraft:cobblestone 64`. `/kill Dev`. On the death screen take a screenshot, then respawn. Expected after
respawn: inventory empty (`/clear Dev minecraft:cobblestone 0` reports 0) and the 64 cobblestone exist as item entities at
the death place (`/data get entity @e[type=item,limit=1,sort=nearest]` shows cobblestone; sum of counts of cobblestone items
is 64 if you query each, at least confirm entities exist and none are in the inventory). Screenshot. Then
`/kill @e[type=item]`.

## T2 pickup works after respawn
`/tp` to the aim position, `/setblock ~ ~ ~2 minecraft:sand`, break it. Expected: 1 sand in the inventory
(`/clear Dev minecraft:sand 0`), no item entity (`/data get entity @e[type=item,limit=1,sort=nearest]` says no entity).
Screenshot.

## T3 pickup works in another dimension
`/clear Dev`. `/execute in minecraft:the_nether run tp @s 0 120 0`. Screenshot proving you are in the Nether (red sky/
fog or `/data get entity Dev Dimension` showing `minecraft:the_nether`). Build a platform with `/setblock 0 119 0 minecraft:stone`,
`/setblock 1 119 0 minecraft:stone` etc. if you would otherwise fall, `/tp @s 0.5 120 0.5 0 30`, then
`/setblock ~ ~ ~2 minecraft:sand` (put stone under it if needed) and break it. Expected: 1 sand in the inventory, no
item entity. Screenshot. Return with `/execute in minecraft:overworld run tp @s 38.5 100 -7.95`, confirm
`Dimension` is `minecraft:overworld`.

## Hints from run 1 (T2 and T3 were BLOCKED because 700 ms clicks never broke the sand)
Use `click left 1500` and, after EACH click, run `/clear Dev minecraft:sand 0`; if it reports 0, click again (up to 6 times) and
screenshot the crosshair. T1 already passed in run 1, so you may skip T1 and report it as NOT_APPLICABLE with the note "passed in run 1".
Do T2 and T3 only (still do PREP).

## Rules
A check you cannot observe is BLOCKED. Never fake state. Report JSON per `.qa/schemas/report.schema.json` to
`.qa/results/AP-LIFECYCLE-DIRECT.json` (check ids PREP, T1, T2, T3, each with expected, actual, status, screenshot paths).
Timeout 25 minutes. Finish by printing the report path and overall status.
