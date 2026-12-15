"""MSPT benchmark: 64 hovering blacklisted dirt items near a stationary player, each config measured with /tick query.

The items are blacklisted so the scan examines them but never collects them: the item count stays constant.
Run with the dev server and client up. Screenshots land in .qa/evidence/screenshots/bench/ and are read by a human or agent.
"""
import pathlib
import re
import sys
import time

sys.path.insert(0, str(pathlib.Path(__file__).parent))
import mcctl  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[2]
CFG = ROOT / "run" / "config" / "autopickup" / "autopickup-server.toml"
OUT = ROOT / ".qa" / "evidence" / "screenshots" / "bench"
ITEM = '{Item:{id:"minecraft:dirt",count:1},NoGravity:1b,Motion:[0.0,0.0,0.0]}'
STEP = 0.52  # above the 0.5 block merge radius


def chat(text):
    mcctl.run("chat", [text])


def setcfg(**kv):
    s = CFG.read_text()
    for key, value in kv.items():
        s = re.sub(rf"(?m)^(\s*){key} = .*$", rf"\g<1>{key} = {value}", s)
    CFG.write_text(s)


def spawn():
    chat("/kill @e[type=item]")
    chat("/clear Dev")
    chat("/tp @s 38.5 100 -7.95 0 30")
    chat(f"/summon item 36.7 101 -10.15 {ITEM}")
    for k in (1, 2, 4):
        chat(f"/execute as @e[type=item] at @s run summon item ~{STEP * k:.2f} ~ ~ {ITEM}")
    for k in (1, 2, 4):
        chat(f"/execute as @e[type=item] at @s run summon item ~ ~ ~-{STEP * k:.2f} {ITEM}")


def measure(label, samples=2):
    for n in range(1, samples + 1):
        time.sleep(6)
        chat("/tick query")
        time.sleep(1)
        mcctl.run("shot", [str(OUT / f"{label}-{n}.png")])


setcfg(pickup_range="8.0", max_items_per_scan="64", require_line_of_sight="false", enabled="true")
spawn()
chat("/execute if entity @e[type=item]")
time.sleep(1)
mcctl.run("shot", [str(OUT / "count.png")])
plans = [
    ("off", dict(mode='"MAGNET"', scan_interval_ticks="5", enabled="false")),
    ("magnet-1", dict(mode='"MAGNET"', scan_interval_ticks="1", enabled="true")),
    ("magnet-2", dict(mode='"MAGNET"', scan_interval_ticks="2", enabled="true")),
    ("magnet-5", dict(mode='"MAGNET"', scan_interval_ticks="5", enabled="true")),
    ("magnet-10", dict(mode='"MAGNET"', scan_interval_ticks="10", enabled="true")),
    ("magnet-20", dict(mode='"MAGNET"', scan_interval_ticks="20", enabled="true")),
    ("direct", dict(mode='"DIRECT"', scan_interval_ticks="5", enabled="true")),
    ("hybrid-5", dict(mode='"HYBRID"', scan_interval_ticks="5", enabled="true")),
    ("off-again", dict(mode='"MAGNET"', scan_interval_ticks="5", enabled="false")),
]
for label, cfg in plans:
    setcfg(**cfg)
    time.sleep(3)
    print(label, flush=True)
    measure(label)
print("DONE", flush=True)
