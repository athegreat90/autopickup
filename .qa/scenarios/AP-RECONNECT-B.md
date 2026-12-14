# QA task AP-RECONNECT-B (after the reconnect)

You are an independent QA agent. The client process was closed and restarted by the orchestrator, so Dev is a brand new
session on the same server. Part A opted the player out with `/autopickup off`. Edit nothing except your own report and
screenshots. Do not delegate.

## Environment
Same as part A (mode DIRECT, toggle allowed, survival). Controls and aiming: same as part A. Screenshots under
`.qa/evidence/screenshots/AP-RECONNECT/` with the prefix `b-`.

## PREP
`/gamemode survival`, `/clear Dev`, `/kill @e[type=item]`. Take a screenshot of the world to show that the session is live.

## B1 the opt-out survived the reconnect
`/autopickup status`: expect `Auto pickup is off (mode DIRECT).` Break the sand block (set it with
`/setblock 38 100 -6 minecraft:sand` if needed): expected NO sand in the inventory and one sand entity on the ground.
Then `/kill @e[type=item]`.

## B2 opting back in works in the new session
`/autopickup on`, expect `Auto pickup is now on.`; place sand again and break it: expected 1 sand in the inventory
(`/clear Dev minecraft:sand 0`) and no item entity. Screenshot each step.

## Rules
Never fake state. Report JSON per `.qa/schemas/report.schema.json` to `.qa/results/AP-RECONNECT-B.json` (check ids PREP, B1, B2).
Timeout 15 minutes. Print the report path and status.
