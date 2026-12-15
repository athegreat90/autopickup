# QA task AP-WHITELIST-DIRECT

You are an independent QA agent. Test the AutoPickup mod through REAL gameplay input on the Minecraft client that is
already running. Do not edit any file except your own report and screenshots. Do not delegate to other agents.

## Environment (already running, do not restart)
- Minecraft 26.3, NeoForge 26.3.0.83, mod autopickupmod 4.0.0, artifact SHA-512 ab94dc900d31d1def63b76426304d2e821ef29d8b66285c0361527a6a0796375899185e53e9ccd7d3de8d2ef43b2a303fcb2d1b9dab85094a56a12f503815ca3 (build/libs/autopickupmod-4.0.0.jar; the running server loads the equivalent build/classes output)
- Dedicated server localhost:25565 (disposable world), player Dev (operator), survival.
- Config: mode DIRECT, whitelisted_items = ["minecraft:sand"], blacklisted_items = ["minecraft:dirt"], AutoPickup on.
- Server log: run/logs/latest.log (read-only). Do NOT change config/autopickup/autopickup-server.toml.

## How to control the game
Always run from the repository root with MSYS_NO_PATHCONV=1 when using Git Bash. Tool:
`.qa/venv/Scripts/python.exe .qa/scripts/mcreq.py <command>` (your sandbox cannot see the desktop; this client sends your
request to a broker that runs outside it and answers `ok` or `ERROR: ...`. Only whitelisted slash commands are accepted:
gamemode, autopickup, clear, setblock, summon, tp, data, xp and `/kill @e[type=item]`.)
- `shot <png>`: screenshot of the client area. Save under `.qa/evidence/screenshots/AP-WHITELIST-DIRECT/`.
- `chat "<text>"`: opens chat, types, sends (use for slash commands, e.g. `chat "/autopickup status"`).
- `key <name> [hold_ms]`: t enter esc f2 q e w a s d space shift 0-9.
- `click left|right <hold_ms>`: mouse button held for hold_ms at the current aim (sand breaks by hand in about 0.5 s;
  gravel about 0.8 s; hold longer if the block does not break).
- `look <dx> <dy>`: relative camera movement in raw mouse counts.
Look at every screenshot with your image viewer before concluding anything. If the game shows a pause menu, press esc.

## Aiming recipe (deterministic)
`chat "/tp @s ~ ~ ~ 0 30"` faces south, pitched 30 degrees down. A block placed with `/setblock ~ ~ ~2` is then under
the crosshair (about 2 blocks away). If the position has no solid ground there, first move with `/tp @s <x> <y> <z>` to
flat ground. Stay at least 2 blocks from dropped items: standing closer lets vanilla pick them up, which is NOT the mod.

## Preparation
1. `/gamemode survival`, `/autopickup status`, screenshot. Expected message: `Auto pickup is on (mode DIRECT).`
2. `/clear Dev`, `/kill @e[type=item]`, screenshot. Inventory must be empty and no items on the ground.

## T1 sand is whitelisted
Aim recipe, `/setblock ~ ~ ~2 minecraft:sand`, break it by hand with `click`. Screenshot `01-whitelist-sand.png`.
Expected: exactly 1 sand in the inventory, no sand item on the ground. Confirm with `/data get entity Dev Inventory`
and a screenshot.

## T2 gravel is excluded
`/setblock ~ ~ ~2 minecraft:gravel`, break it by hand. Do not walk toward the drop. Screenshot `02-whitelist-gravel.png`.
Expected: inventory still exactly 1 sand; a gravel OR flint item lies on the ground (gravel can drop flint, both are
valid); neither gravel nor flint is in the inventory. Confirm with `/data get entity Dev Inventory` and
`/data get entity @e[type=item,limit=1,sort=nearest]`.

## T3 mob loot is excluded
`/summon sheep ~ ~ ~3 {NoAI:1b}` (south, in front of you), aim at it, attack by hand with `click left 100` repeated
about every 700 ms until it dies. Do not use /kill. Screenshot `03-whitelist-sheep.png`.
Expected: wool and mutton on the ground, inventory still exactly 1 sand (XP going to the player is fine and expected).
Confirm with `/data get entity Dev Inventory`.

## Rules
- Never use /give. Never use /kill to replace the attack. Never edit the mod or its config.
- A check you cannot observe is BLOCKED, never PASS. A failed check is FAIL with the evidence path.
- Report: write JSON matching `.qa/schemas/report.schema.json` to `.qa/results/AP-WHITELIST-DIRECT.json`
  (checks with ids PREP, T1, T2, T3; each with expected, actual, status and screenshot paths). Timeout: 25 minutes.
- Finish by printing the report path and the overall status.
