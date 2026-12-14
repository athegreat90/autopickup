# QA task AP-INVENTORY-DIRECT

You are an independent QA agent. Test AutoPickup item conservation through REAL gameplay input on the running client.
Edit nothing except your own report and screenshots. Do not delegate.

## Environment (already running, do not restart)
Minecraft 26.3, NeoForge 26.3.0.83, mod autopickupmod 4.0.0, server localhost:25565 (disposable world), player Dev
(operator), survival. Config: mode DIRECT, whitelisted_items = [], blacklisted_items = ["minecraft:dirt"], AutoPickup on.
Do NOT change config/autopickup/autopickup-server.toml.

## Controls
`.qa/venv/Scripts/python.exe .qa/scripts/mcreq.py <shot <png> | chat "<text>" | key <name> [ms] | click left|right <ms> | look <dx> <dy>>`
(run from the repository root with MSYS_NO_PATHCONV=1; it talks to a broker outside your sandbox). Allowed slash commands:
gamemode, autopickup, clear, setblock, summon, tp, data, xp, `/kill @e[type=item]`, and, for inventory SETUP only,
`/give Dev minecraft:sand <n>` or `/give Dev minecraft:cobblestone <n>`. Save screenshots under
`.qa/evidence/screenshots/AP-INVENTORY-DIRECT/`. Look at every screenshot before concluding. Esc closes a pause menu.
Aim: `chat "/tp @s 38.5 100 -7.95 0 30"` (a lit stone platform; if missing, build one with /setblock). That faces south,
pitched down 30 degrees; a block at `/setblock 38 100 -5 ...` relative form `~ ~ ~2` is then under the crosshair. Break
blocks by hand with `click left 700`. Stay at least 2 blocks from dropped items (closer means vanilla pickup, not the mod).
If the player dies, respawn, repeat PREP and note it in the report.

## PREP
`/gamemode survival`, `/autopickup status` (expect `Auto pickup is on (mode DIRECT).`), `/clear Dev`,
`/kill @e[type=item]`. Screenshot.

## T1 completely full inventory loses nothing
`/give Dev minecraft:cobblestone 2304` (all 36 slots full). `/clear Dev minecraft:cobblestone 0` must report 2304 items.
Place `/setblock ~ ~ ~2 minecraft:sand`, break it. Expected: a sand item with count 1 on the ground
(`/data get entity @e[type=item,limit=1,sort=nearest]`), inventory unchanged (`/clear Dev minecraft:cobblestone 0` still
2304, `/clear Dev minecraft:sand 0` reports 0). Screenshot `t1.png`.

## T2 exactly one free slot space, then none
`/clear Dev`, `/kill @e[type=item]`, `/give Dev minecraft:sand 2303` (space for exactly 1 more sand).
Break one sand block: expected `/clear Dev minecraft:sand 0` reports 2304 and no item on the ground.
Break a second sand block: expected still 2304 in the inventory and exactly 1 sand item (count 1) on the ground.
Conservation: 2304 + 1 = 2303 + 2. Screenshot `t2a.png` and `t2b.png`.

## T3 merge into an existing partial stack
`/clear Dev`, `/kill @e[type=item]`, `/give Dev minecraft:sand 10`. Break one sand block. Expected: inventory has
sand total 11 (`/clear Dev minecraft:sand 0`), `/data get entity Dev Inventory` shows ONE stack with count 11, no item
on the ground. Screenshot `t3.png`.

## Rules
A check you cannot observe is BLOCKED. Never fake state. Report JSON per `.qa/schemas/report.schema.json` to
`.qa/results/AP-INVENTORY-DIRECT.json` (check ids PREP, T1, T2, T3, each with expected, actual, status, screenshot paths).
Timeout 25 minutes. Finish by printing the report path and overall status.
