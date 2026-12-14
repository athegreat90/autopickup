# QA task AP-RECONNECT-A (before the reconnect)

You are an independent QA agent. This is part A of a reconnect test: set the player's preference, then stop. The
orchestrator will then close and restart the client process (a real new session) and give you part B.
Edit nothing except your own report and screenshots. Do not delegate.

## Environment (already running, do not restart)
Minecraft 26.3, mod autopickupmod 4.0.0, server localhost:25565 (disposable world), player Dev (operator), survival.
Config (do NOT change it): mode DIRECT, allow_player_toggle = true, enabled = true.

## Controls
`.qa/venv/Scripts/python.exe .qa/scripts/mcreq.py <shot <png> | chat "<text>" | key <name> [ms] | click left|right <ms> | look <dx> <dy>>`
(run from the repository root with MSYS_NO_PATHCONV=1). Allowed slash commands: gamemode, autopickup, clear, setblock,
summon, tp, data, xp, `/kill @e[type=item]`, `/give Dev minecraft:sand <n>`. Screenshots go under
`.qa/evidence/screenshots/AP-RECONNECT/`. Look at every screenshot before concluding.
Aim: `chat "/tp @s 38.5 100 -7.95 0 30"` then `/setblock 38 100 -6 minecraft:sand` is under the crosshair; build a stone
platform with /setblock if it is missing. Break with `click left 1500` and check `/clear Dev minecraft:sand 0` after each click.

## PREP
`/gamemode survival`, `/clear Dev`, `/kill @e[type=item]`, `/autopickup status` (expect `Auto pickup is on (mode DIRECT).`).

## A1 opt out
`/autopickup off`, expect `Auto pickup is now off.`; `/autopickup status`, expect `Auto pickup is off (mode DIRECT).`
Break the sand block: expected NO sand in the inventory (`/clear Dev minecraft:sand 0` reports 0) and one sand item entity
on the ground (`/data get entity @e[type=item,limit=1,sort=nearest]` shows it). Screenshot each step.
Then `/kill @e[type=item]` and STOP. Do not run `/autopickup on`.

## Rules
Never fake state. Report JSON per `.qa/schemas/report.schema.json` to `.qa/results/AP-RECONNECT-A.json` (check ids PREP, A1).
Timeout 15 minutes. Print the report path and status.
