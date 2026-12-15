# QA task AP-ENCHANT-DIRECT

You are an independent QA agent. Test AutoPickup (DIRECT mode) with Fortune, Silk Touch and Looting through REAL gameplay
input on the running client. Edit nothing except your own report and screenshots. Do not delegate.

## Environment (already running, do not restart)
Minecraft 26.3, NeoForge 26.3.0.83, mod autopickupmod 4.0.0, server localhost:25565 (disposable world), player Dev
(operator), survival. Config: mode DIRECT, whitelisted_items = [], blacklisted_items = ["minecraft:dirt"], AutoPickup on.
Do NOT change config/autopickup/autopickup-server.toml.

## Controls
`.qa/venv/Scripts/python.exe .qa/scripts/mcreq.py <shot <png> | chat "<text>" | key <name> [ms] | click left|right <ms> | look <dx> <dy>>`
(run from the repository root with MSYS_NO_PATHCONV=1; it talks to a broker outside your sandbox). Allowed slash commands:
gamemode, autopickup, clear, setblock, summon, tp, data, xp, `/kill @e[type=item]`, and for SETUP only `/give Dev ...`
with exactly these items: `minecraft:sand <n>`, `minecraft:cobblestone <n>`,
`minecraft:diamond_pickaxe[enchantments={"minecraft:fortune":3}]`,
`minecraft:diamond_pickaxe[enchantments={"minecraft:silk_touch":1}]`,
`minecraft:diamond_sword[enchantments={"minecraft:looting":3}]`. Save screenshots under
`.qa/evidence/screenshots/AP-ENCHANT-DIRECT/`. Look at every screenshot before concluding. Esc closes a pause menu.
Select a hotbar slot with `key 1`..`key 9`. Aim: `chat "/tp @s 38.5 100 -7.95 0 30"` (a lit stone platform; build one with
/setblock if missing). That faces south, pitched down 30 degrees; a block placed with `/setblock ~ ~ ~2 ...` is then under
the crosshair. Break blocks by hand with `click left 1500` (diamond ore needs time even with a diamond pickaxe; repeat the
click until the block is gone). Stay at least 2 blocks from dropped items (closer means vanilla pickup, not the mod).
If the player dies, respawn, repeat PREP and note it in the report.

## PREP
`/gamemode survival`, `/autopickup status` (expect `Auto pickup is on (mode DIRECT).`), `/clear Dev`,
`/kill @e[type=item]`, `/xp set Dev 0 levels`. Screenshot.

## T1 Fortune III keeps every drop
Give the Fortune pickaxe and select it. `/setblock ~ ~ ~2 minecraft:diamond_ore`, break it. Expected: inventory has
between 1 and 4 `minecraft:diamond` (`/clear Dev minecraft:diamond 0`), NO item entity on the ground
(`/data get entity @e[type=item,limit=1,sort=nearest]` answers "No entity was found"). Repeat 3 times in total and
record each diamond count (do not `/clear` between rounds, accumulate and compute the per-round difference). Screenshot
each round.

## T2 Silk Touch gives the block itself
`/clear Dev`, give the Silk Touch pickaxe, select it, `/setblock ~ ~ ~2 minecraft:diamond_ore`, break it. Expected:
inventory has exactly 1 `minecraft:diamond_ore` and 0 `minecraft:diamond`; no item entity on the ground. Screenshot.

## T3 Looting III keeps every mob drop
`/clear Dev`, `/kill @e[type=item]`, give the Looting sword, select it.
`/summon minecraft:sheep ~ ~ ~2 {NoAI:1b,Silent:1b}` and kill it with `click left 150` repeats (about 2 hits; verify its
health with a screenshot between hits). Expected: wool and mutton end up in the inventory
(`/data get entity Dev Inventory` or `/clear Dev minecraft:white_wool 0`), NO item entity left on the ground. Repeat once
more with a second sheep. Screenshot after each kill.

## Rules
A check you cannot observe is BLOCKED. Never fake state. Report JSON per `.qa/schemas/report.schema.json` to
`.qa/results/AP-ENCHANT-DIRECT.json` (check ids PREP, T1, T2, T3, each with expected, actual, status, screenshot paths).
Timeout 25 minutes. Finish by printing the report path and overall status.
