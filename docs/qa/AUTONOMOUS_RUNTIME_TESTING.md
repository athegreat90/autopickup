# Autonomous runtime testing

Gameplay features are validated on a real Minecraft client and dedicated server by an independent AI agent, not by
asking the owner to type commands and take screenshots. A green build or passing unit tests never replaces it.

## Roles

- **Orchestrator** (the development agent): implements, builds, provisions the test environment, writes the QA task,
  delegates it, validates the returned evidence itself, diagnoses defects and re-tests. The only agent that edits code.
- **QA agent** (independent provider): executes one task through real gameplay input, captures evidence, returns a JSON
  report. Never edits production code, never delegates, never changes the configuration under test.
- Use a second client and QA agent only for multiplayer or concurrency scenarios.

Provider choice: prefer a different provider than the orchestrator (Claude Code -> Codex; Codex -> Claude Code;
Antigravity -> Codex or Claude Code). Check `--version`, authentication and non-interactive support from the CLI's own
help, not from memory. Run the QA agent with the narrowest sandbox that still lets it drive the game.

## Controlling Minecraft

1. Deterministic scripts in `.qa/scripts/` and `.qa/scenarios/` for scenarios that already passed once.
2. An instrumented Minecraft MCP, if one supports the exact Minecraft/NeoForge version (none verified for 26.3 yet;
   never ship it in the production jar).
3. `.qa/scripts/mcctl.py`: Windows desktop automation of the one window titled `Minecraft*` (focus, screenshot of the
   client area, chat, keys, mouse). Setup: `python -m venv .qa/venv && .qa/venv/Scripts/python.exe -m pip install mss`.
   In Git Bash set `MSYS_NO_PATHCONV=1`, or a leading `/` is rewritten into a Windows path.
4. Ask the owner only after documenting why 1-3 cannot work.

Reuse the running server and client. Restart only when the artifact, version or configuration requires it. Test worlds
are disposable; offline-mode servers stay on localhost.

## Task and evidence

Every task states: test ID, feature, Minecraft/NeoForge/mod versions, artifact SHA-512, server and player, active
configuration, preconditions, steps, expected results, required evidence, allowed and forbidden actions, timeout and
report path. The report follows `.qa/schemas/report.schema.json` with status `PASS`, `FAIL`, `BLOCKED` or
`NOT_APPLICABLE`. Runtime output (tasks, results, evidence, agent output) lives under `.qa/` and is not versioned;
scenarios, schemas and scripts are.

The orchestrator never accepts a report on its word: it opens the screenshots, checks the artifact hash and, where a
command can show authoritative state (`/data get`, `/xp query`), requires that evidence. `BLOCKED` is never `PASS`. A QA
agent must not use `/give` or `/kill` to fake an outcome, and must not confuse vanilla pickup (walking into an item)
with the mod: keep outside about 2 blocks of dropped items.

## Defects

Reproduce, find the root cause, make the smallest fix, add a regression test, rebuild, record the new SHA-512, redeploy
only what changed, and have a QA agent re-run the failed scenario plus affected ones. At most three cycles per defect;
change the diagnostic approach before repeating. Never edit expectations to hide a failure.

## Done

Build and unit tests pass, mandatory scenarios passed on real instances with evidence, no known item loss or
duplication, quality gate passed when reachable, QA tooling absent from the production jar, docs updated. Releases,
pushes and merges still need the owner's explicit approval.
