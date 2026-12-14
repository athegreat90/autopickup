"""Multiplayer checks for AutoPickup, driven entirely through the scratch server console (serverd.py).

usage: mp_test.py <server dir> <evidence dir>
Needs two connected players, Dev and Dev2 (survival, MAGNET mode, pickup_range 8, scan interval 5, dirt blacklisted).
Each check records the console lines it relied on. Deterministic: no desktop control, no screenshots.
"""
import json, pathlib, re, sys, time, uuid

d, ev = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
ev.mkdir(parents=True, exist_ok=True)
log, q, n = d / "serverd.log", d / "cmdq", [0]
transcript = []

def ask(cmd, wait=1.2):
    start = len(log.read_text(errors="replace").splitlines())
    n[0] += 1
    (q / f"mp{n[0]:04d}.txt").write_text(cmd)
    time.sleep(wait)
    lines = log.read_text(errors="replace").splitlines()[start:]
    out = [l.split("]: ", 1)[-1] for l in lines]
    transcript.append((cmd, out))
    return out

def sand(player):
    out = " ".join(ask(f"data get entity {player} Inventory"))
    return sum(int(c) for c in re.findall(r"count: (\d+), (?:Slot: \d+b, )?id: \"minecraft:sand\"", out) + re.findall(r"id: \"minecraft:sand\"[^}]*?count: (\d+)", out))

def items_on_ground():
    out = " ".join(ask('execute if entity @e[type=item,nbt={Item:{id:"minecraft:sand"}}]'))
    return "Test passed" in out

def reset():
    ask("kill @e[type=item]"); ask("clear Dev"); ask("clear Dev2")
    ask("tp Dev 38.5 100 -7.95 0 30"); ask("tp Dev2 40.5 100 -7.95 0 30")
    for p in ("Dev", "Dev2"): ask(f"execute as {p} run autopickup on")

def spawn_sand(cols, rows, extra=""):
    for i in range(cols):
        for j in range(rows):
            ask(f"summon item {37.5 + 0.6 * i:.2f} 100.5 {-10.5 - 0.6 * j:.2f} {{Item:{{id:\"minecraft:sand\",count:1}},PickupDelay:0s{extra}}}", 0.05)

checks = []
def check(cid, expected, actual, ok):
    checks.append({"id": cid, "expected": expected, "actual": actual, "status": "PASS" if ok else "FAIL", "evidence": []})
    print(cid, "PASS" if ok else "FAIL", "|", actual, flush=True)

for c in ("kill @e[type=!player,type=!item]", "gamerule spawn_mobs false", "fill 34 99 -14 46 99 -2 minecraft:stone", "fill 34 100 -14 46 106 -2 minecraft:air", "gamemode survival Dev", "gamemode survival Dev2"): ask(c)
joined = " ".join(l for l in log.read_text(errors="replace").splitlines() if "joined the game" in l)
check("PREP", "Dev and Dev2 are connected", f"Dev joined: {'Dev joined' in joined}, Dev2 joined: {'Dev2 joined' in joined}", "Dev joined" in joined and "Dev2 joined" in joined)

# M1: two players compete for the same 40 loose items. Conservation: nothing lost, nothing duplicated, nothing left.
reset(); spawn_sand(8, 5); time.sleep(10)
a, b, left = sand("Dev"), sand("Dev2"), items_on_ground()
check("M1-conservation", "Dev + Dev2 hold exactly 40 sand and no item entity remains", f"Dev={a}, Dev2={b}, sum={a + b}, items left on ground={left}", a + b == 40 and not left)

# M2: Dev2 opted out; Dev is not. Dev2 must get nothing, Dev everything.
reset(); ask("execute as Dev2 run autopickup off"); spawn_sand(5, 4); time.sleep(8)
a, b, left = sand("Dev"), sand("Dev2"), items_on_ground()
check("M2-per-player-opt-out", "Dev2 (opted out) gets 0, Dev gets all 20, nothing left", f"Dev={a}, Dev2={b}, items left={left}", a == 20 and b == 0 and not left)
ask("execute as Dev2 run autopickup on")

# M3: both opted out -> nothing is collected, nothing is lost.
reset(); ask("execute as Dev run autopickup off"); ask("execute as Dev2 run autopickup off"); spawn_sand(3, 3); time.sleep(8)
a, b, left = sand("Dev"), sand("Dev2"), items_on_ground()
check("M3-both-opted-out", "nobody collects; the 9 items stay on the ground", f"Dev={a}, Dev2={b}, items left={left}", a == 0 and b == 0 and left)
ask("execute as Dev run autopickup on"); ask("execute as Dev2 run autopickup on")

# M4: an item THROWN by Dev (NBT `Thrower`) is protected for 100 ticks from everyone, then collected.
# (NBT `Owner` is the pickup target, not the thrower: that is M5.)
dev = uuid.UUID("380df991-f603-344c-a090-369bad2a924a").int
words = [(dev >> s) & 0xFFFFFFFF for s in (96, 64, 32, 0)]
words = [w - (1 << 32) if w >= 1 << 31 else w for w in words]
reset()
ask(f'summon item 39.5 100.5 -11.5 {{Item:{{id:"minecraft:sand",count:1}},PickupDelay:0s,Thrower:[I;{words[0]},{words[1]},{words[2]},{words[3]}]}}', 0.1)
time.sleep(2.0)
early = sand("Dev") + sand("Dev2"); still = items_on_ground()
time.sleep(8)
late = sand("Dev") + sand("Dev2"); gone = not items_on_ground()
check("M4-drop-protection", "thrown item untouched at about 2 s, collected by about 10 s", f"at ~2 s: held={early}, on ground={still}; at ~10 s: held={late}, on ground={not gone}", early == 0 and still and late == 1 and gone)

# M5: an item whose pickup target is Dev (NBT `Owner`) is only ever taken by Dev, even with Dev2 standing closer.
reset(); ask("tp Dev2 38.5 100 -9.5 0 30")
ask(f'summon item 38.5 100.5 -11.0 {{Item:{{id:"minecraft:sand",count:1}},PickupDelay:0s,Owner:[I;{words[0]},{words[1]},{words[2]},{words[3]}]}}', 0.1)
time.sleep(8)
a, b, left = sand("Dev"), sand("Dev2"), items_on_ground()
check("M5-pickup-target", "item targeted at Dev goes to Dev only, though Dev2 is closer", f"Dev={a}, Dev2={b}, items left={left}", a == 1 and b == 0 and not left)

(ev / "mp-transcript.txt").write_text("\n".join(f"> {c}\n" + "\n".join("  " + o for o in out) for c, out in transcript))
status = "PASS" if all(c["status"] == "PASS" for c in checks) else "FAIL"
report = {"runId": "AP-MULTIPLAYER", "testId": "AP-MULTIPLAYER", "agent": "orchestrator console script (.qa/scripts/mp_test.py)",
          "environment": {"minecraft": "26.3", "neoforge": "26.3.0.83", "modVersion": "4.0.0", "player": "Dev, Dev2"},
          "startedAt": "", "finishedAt": "", "checks": checks, "status": status, "defects": [], "blockers": []}
(ev / "AP-MULTIPLAYER.json").write_text(json.dumps(report, indent=2))
print("STATUS", status)
