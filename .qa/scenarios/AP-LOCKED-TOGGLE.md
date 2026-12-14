# QA task AP-LOCKED-TOGGLE

You are an independent QA agent. Test the `allow_player_toggle = false` server lock through REAL gameplay input on the
running client. Edit nothing except your own report and screenshots. Do not delegate.

## Environment (already running, do not restart)
Minecraft 26.3, mod autopickupmod 4.0.0, server localhost:25565 (disposable world), player Dev (operator), survival.
Config (already set by the orchestrator, do NOT change it): mode DIRECT, allow_player_toggle = false, enabled = true.

## Controls
`.qa/venv/Scripts/python.exe .qa/scripts/mcreq.py <shot <png> | chat "<text>" | key <name> [ms] | click left|right <ms> | look <dx> <dy>>`
(run from the repository root with MSYS_NO_PATHCONV=1). Allowed slash commands: gamemode, autopickup, clear, setblock,
summon, tp, data, xp, `/kill @e[type=item]`, `/give Dev minecraft:sand <n>`. Screenshots go under
`.qa/evidence/screenshots/AP-LOCKED-TOGGLE/`. Look at every screenshot before concluding. Chat messages appear bottom-left;
screenshot right after the command. Aim: `chat "/tp @s 38.5 100 -7.95 0 30"`, then `/setblock 38 100 -6 minecraft:sand`
is under the crosshair; break it with `click left 1500` and verify with `/clear Dev minecraft:sand 0` after EACH click
(repeat up to 6 times if it reports 0). Stay 2+ blocks from drops.

## PREP
`/gamemode survival`, `/clear Dev`, `/kill @e[type=item]`, `/autopickup status`. Expected status text:
`Auto pickup is on (mode DIRECT).` Screenshot.

## T1 the lock refuses off and toggle
Run `/autopickup off`. Expected chat: `The server does not allow changing auto pickup.` Run `/autopickup toggle`. Expected
the same message. Run `/autopickup on`. Expected the same message (the lock covers every change). Screenshot each.

## T2 the preference did not change
`/autopickup status` still says on. Break the sand block (see Controls). Expected: 1 sand in the inventory
(`/clear Dev minecraft:sand 0`), no item entity (`/data get entity @e[type=item,limit=1,sort=nearest]` says no entity).
Screenshot.

## Rules
A check you cannot observe is BLOCKED. Never fake state. Report JSON per `.qa/schemas/report.schema.json` to
`.qa/results/AP-LOCKED-TOGGLE.json` (check ids PREP, T1, T2). Timeout 20 minutes. Print the report path and status.
